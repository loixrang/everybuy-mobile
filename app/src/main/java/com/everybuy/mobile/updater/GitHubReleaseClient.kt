package com.everybuy.mobile.updater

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

        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Everybuy-Android/${BuildConfig.VERSION_NAME}")
        if (!etag.isNullOrBlank()) {
            requestBuilder.header("If-None-Match", etag)
        }

        try {
            apiClient.newCall(requestBuilder.build()).execute().use { response ->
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
                    return@withContext DownloadOutcome.Failure(
                        classifyHttpError(response.code, response.header("X-RateLimit-Remaining")),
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
        internal fun mapFetchResponse(response: Response, json: Json): FetchReleasesOutcome {
            if (response.code == 304) return FetchReleasesOutcome.NotModified
            if (!response.isSuccessful) {
                val message = classifyHttpError(response.code, response.header("X-RateLimit-Remaining"))
                val rateLimited = response.code == 429 ||
                    (response.code == 403 && response.header("X-RateLimit-Remaining") == "0")
                return FetchReleasesOutcome.Failure(message, isRateLimited = rateLimited)
            }
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) return FetchReleasesOutcome.Failure("GitHub returned an empty releases response.")
            return try {
                val releases = json.decodeFromString<List<GitHubReleaseDto>>(raw)
                FetchReleasesOutcome.Success(releases = releases, etag = response.header("ETag"))
            } catch (_: Exception) {
                FetchReleasesOutcome.Failure("Could not read GitHub release details.")
            }
        }

        internal fun classifyHttpError(code: Int, rateLimitRemaining: String?): String = when {
            code == 429 || (code == 403 && rateLimitRemaining == "0") ->
                "GitHub rate limit reached. Please wait a bit before checking again."
            code == 403 -> "GitHub refused the request (403). Try again later."
            code == 404 -> "No releases were found for this repository."
            code in 500..599 -> "GitHub is having trouble right now ($code). Try again later."
            else -> "Update request failed (HTTP $code)."
        }
    }
}
