package com.everybuy.mobile.updater

import android.util.Log
import com.everybuy.mobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

sealed interface FetchReleasesOutcome {
    data class Success(
        val releases: List<GitHubReleaseDto>,
        val etag: String?,
    ) : FetchReleasesOutcome
    data object NotModified : FetchReleasesOutcome
    data class Failure(val message: String, val isRateLimited: Boolean = false) : FetchReleasesOutcome
}

sealed interface DownloadOutcome {
    data class Success(val file: File) : DownloadOutcome
    data class Failure(val message: String) : DownloadOutcome
}

/**
 * Dedicated GitHub Releases HTTP client.
 * - Does NOT share the app's session cookie jar or Origin header.
 * - Rejects non-HTTPS URLs and any host outside the trusted GitHub allowlist (including redirects).
 */
@Singleton
class GitHubReleaseClient @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private val apiClient: OkHttpClient by lazy { createClient(UpdateVersionLogic.TRUSTED_API_HOSTS) }
    private val downloadClient: OkHttpClient by lazy {
        createClient(UpdateVersionLogic.TRUSTED_DOWNLOAD_HOSTS, readTimeoutSeconds = 60L)
    }

    private fun createClient(allowedHosts: Set<String>, readTimeoutSeconds: Long = 20L): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(if (readTimeoutSeconds > 20L) 300L else 30L, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                if (!UpdateVersionLogic.isTrustedHttpsUrl(request.url, allowedHosts)) {
                    throw IOException("Blocked untrusted host: ${request.url.host}")
                }
                chain.proceed(request)
            }
            .build()
    }

    suspend fun fetchReleases(etag: String? = null): FetchReleasesOutcome = withContext(Dispatchers.IO) {
        val url = UpdateVersionLogic.RELEASES_API_URL
        if (!UpdateVersionLogic.isTrustedApiUrl(url)) {
            return@withContext FetchReleasesOutcome.Failure("Invalid update server URL.")
        }

        val request = buildReleasesRequest(etag)

        try {
            apiClient.newCall(request).execute().use { response ->
                mapFetchResponse(response, json)
            }
        } catch (_: SocketTimeoutException) {
            FetchReleasesOutcome.Failure("Update check timed out. Check your connection and try again.")
        } catch (_: IOException) {
            FetchReleasesOutcome.Failure("Can’t reach GitHub right now. Check your internet connection.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            FetchReleasesOutcome.Failure("Could not check for updates. Please try again.")
        }
    }

    suspend fun downloadApk(
        url: String,
        destinationFile: File,
        expectedSize: Long,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        if (!UpdateVersionLogic.isTrustedDownloadUrl(url)) {
            return@withContext DownloadOutcome.Failure("Download blocked: untrusted source URL.")
        }

        destinationFile.parentFile?.mkdirs()
        val tempFile = File(destinationFile.parentFile, "${destinationFile.name}.part")
        if (tempFile.exists()) tempFile.delete()

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "Everybuy-Android/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val bodyMessage = response.body?.string().orEmpty()
                    return@withContext DownloadOutcome.Failure(
                        classifyHttpError(
                            code = response.code,
                            rateLimitRemaining = response.header("X-RateLimit-Remaining"),
                            rateLimitReset = response.header("X-RateLimit-Reset"),
                            retryAfter = response.header("Retry-After"),
                            responseBody = bodyMessage,
                        ).message,
                    )
                }
                val body = response.body
                    ?: return@withContext DownloadOutcome.Failure("GitHub returned an empty file.")
                val totalBytes = if (body.contentLength() > 0L) body.contentLength() else expectedSize
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                var lastReportedAt = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportedAt >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportedAt = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded == 0L) {
                    tempFile.delete()
                    return@withContext DownloadOutcome.Failure("Downloaded APK is empty.")
                }
                if (expectedSize > 0L && downloaded != expectedSize) {
                    tempFile.delete()
                    return@withContext DownloadOutcome.Failure(
                        "Download was incomplete (${UpdateVersionLogic.formatFileSize(downloaded)} of ${UpdateVersionLogic.formatFileSize(expectedSize)}).",
                    )
                }
                if (destinationFile.exists()) destinationFile.delete()
                if (!tempFile.renameTo(destinationFile)) {
                    tempFile.copyTo(destinationFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                DownloadOutcome.Success(destinationFile)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            tempFile.delete()
            throw e
        } catch (_: SocketTimeoutException) {
            tempFile.delete()
            DownloadOutcome.Failure("Download timed out. Please retry.")
        } catch (_: IOException) {
            tempFile.delete()
            DownloadOutcome.Failure("Download interrupted. Check your connection and retry.")
        } catch (_: Exception) {
            tempFile.delete()
            DownloadOutcome.Failure("Could not download the update. Please retry.")
        }
    }

    companion object {
        internal fun buildReleasesRequest(etag: String? = null): Request {
            val builder = Request.Builder()
                .url(UpdateVersionLogic.RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "Everybuy-Android/${BuildConfig.VERSION_NAME}")
            if (!etag.isNullOrBlank()) builder.header("If-None-Match", etag)
            return builder.build()
        }

        internal fun mapFetchResponse(response: Response, json: Json, logDebug: Boolean = true): FetchReleasesOutcome {
            if (response.code == 304) {
                if (logDebug) logResponse(response, null)
                return FetchReleasesOutcome.NotModified
            }
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                val classified = classifyHttpError(
                    code = response.code,
                    rateLimitRemaining = response.header("X-RateLimit-Remaining"),
                    rateLimitReset = response.header("X-RateLimit-Reset"),
                    retryAfter = response.header("Retry-After"),
                    responseBody = body,
                )
                if (logDebug) logResponse(response, classified.githubMessage)
                return FetchReleasesOutcome.Failure(classified.message, isRateLimited = classified.isRateLimited)
            }
            val raw = response.body?.string().orEmpty()
            if (logDebug) logResponse(response, null)
            if (raw.isBlank()) return FetchReleasesOutcome.Failure("GitHub returned an empty releases response.")
            return try {
                val releases = json.decodeFromString<List<GitHubReleaseDto>>(raw)
                FetchReleasesOutcome.Success(releases = releases, etag = response.header("ETag"))
            } catch (_: Exception) {
                FetchReleasesOutcome.Failure("Could not read GitHub release details.")
            }
        }

        internal data class ClassifiedHttpError(
            val message: String,
            val isRateLimited: Boolean,
            val githubMessage: String?,
        )

        internal fun classifyHttpError(
            code: Int,
            rateLimitRemaining: String?,
            rateLimitReset: String? = null,
            retryAfter: String? = null,
            responseBody: String = "",
            nowMillis: Long = System.currentTimeMillis(),
        ): ClassifiedHttpError {
            val githubMessage = runCatching {
                Json.parseToJsonElement(responseBody).let { element ->
                    (element as? kotlinx.serialization.json.JsonObject)?.get("message")
                        ?.let { it as? kotlinx.serialization.json.JsonPrimitive }
                        ?.content
                }
            }.getOrNull()
            val isRateLimited = code == 429 ||
                !retryAfter.isNullOrBlank() ||
                rateLimitRemaining?.trim() == "0" ||
                githubMessage?.contains("rate limit", ignoreCase = true) == true
            if (isRateLimited) {
                val retrySeconds = retryDelaySeconds(retryAfter, rateLimitReset, nowMillis)
                val retryHint = retrySeconds?.let(::formatRetryDelay)?.let { " Try again in $it." }
                    ?: " Try again later."
                return ClassifiedHttpError("GitHub rate limit reached.$retryHint", true, githubMessage)
            }
            val detail = githubMessage?.takeIf { it.isNotBlank() }?.let { " GitHub says: $it" }.orEmpty()
            val message = when (code) {
                403 -> "GitHub denied the update request (403). Check access to the public releases.$detail"
                404 -> "The Everybuy release repository or releases endpoint was not found (404).$detail"
                in 500..599 -> "GitHub is having trouble right now ($code). Try again later.$detail"
                else -> "Update request failed (HTTP $code).$detail"
            }
            return ClassifiedHttpError(message, false, githubMessage)
        }

        internal fun retryDelaySeconds(retryAfter: String?, rateLimitReset: String?, nowMillis: Long): Long? {
            val retryAfterSeconds = retryAfter?.trim()?.toLongOrNull()?.takeIf { it >= 0L }
            if (retryAfterSeconds != null) return retryAfterSeconds
            val retryDate = retryAfter?.let { raw ->
                runCatching { ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
                    .getOrNull()
            }
            if (retryDate != null) return ((retryDate - nowMillis).coerceAtLeast(0L) + 999L) / 1000L
            val resetEpochSeconds = rateLimitReset?.trim()?.toLongOrNull()?.takeIf { it > 0L } ?: return null
            return (resetEpochSeconds - Instant.ofEpochMilli(nowMillis).epochSecond).coerceAtLeast(0L)
        }

        private fun formatRetryDelay(seconds: Long): String = when {
            seconds < 60L -> seconds.coerceAtLeast(1L).let { "$it second${if (it == 1L) "" else "s"}" }
            seconds < 3600L -> ((seconds + 59L) / 60L).let { "$it minute${if (it == 1L) "" else "s"}" }
            else -> ((seconds + 3599L) / 3600L).let { "$it hour${if (it == 1L) "" else "s"}" }
        }

        private fun logResponse(response: Response, githubMessage: String?) {
            if (!BuildConfig.DEBUG) return
            Log.d(
                "EverybuyUpdater",
                "GET ${response.request.url.redact()}: HTTP ${response.code}, " +
                    "X-RateLimit-Limit=${response.header("X-RateLimit-Limit")}, " +
                    "X-RateLimit-Remaining=${response.header("X-RateLimit-Remaining")}, " +
                    "X-RateLimit-Reset=${response.header("X-RateLimit-Reset")}, " +
                    "Retry-After=${response.header("Retry-After")}, " +
                    "GitHub message=${githubMessage?.take(300) ?: "<none>"}",
            )
        }
    }
}
