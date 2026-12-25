package com.everybuy.mobile.updater

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Release channel selected by the user in Settings. */
enum class UpdateChannel {
    STABLE,
    DEV,
}

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    /** Optional GitHub digest string, e.g. "sha256:<hex>". */
    val digest: String? = null,
)

/** Parsed SemVer + Android versionCode matching `.github/scripts/version-from-tag.sh`. */
data class ParsedReleaseVersion(
    val tag: String,
    val versionName: String,
    val versionCode: Int,
    val isPrerelease: Boolean,
    val channelLabel: String?,
)

/** A concrete release candidate selected for a channel. */
data class UpdateCandidate(
    val release: GitHubReleaseDto,
    val version: ParsedReleaseVersion,
    val asset: GitHubAssetDto?,
    val releaseNotes: String,
)

/** Result of evaluating cached or fetched GitHub releases for the current app build. */
sealed interface UpdateCheckResult {
    data class UpdateAvailable(val candidate: UpdateCandidate) : UpdateCheckResult
    data class UpToDate(val latestVersionName: String? = null) : UpdateCheckResult
    data class AheadOfChannel(
        val installedVersionName: String,
        val latestChannelVersionName: String,
        val channel: UpdateChannel,
    ) : UpdateCheckResult
    data class NoCompatibleApk(val candidate: UpdateCandidate) : UpdateCheckResult
}

/** High-level UI state exposed to Settings and the update modal sheet. */
sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class Available(val candidate: UpdateCandidate) : UpdateStatus
    data class UpToDate(val latestVersionName: String? = null) : UpdateStatus
    data class AheadOfChannel(
        val installedVersionName: String,
        val latestChannelVersionName: String,
        val channel: UpdateChannel,
    ) : UpdateStatus
    data class NoCompatibleApk(val candidate: UpdateCandidate) : UpdateStatus
    data class Downloading(
        val candidate: UpdateCandidate,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : UpdateStatus {
        val progress: Float?
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }
    data class Verifying(val candidate: UpdateCandidate) : UpdateStatus
    data class ReadyToInstall(
        val candidate: UpdateCandidate,
        val apkPath: String,
        val needsInstallPermission: Boolean,
    ) : UpdateStatus
    data class Error(
        val message: String,
        val canRetry: Boolean = true,
    ) : UpdateStatus
}

data class UpdaterUiState(
    val installedVersionName: String,
    val installedVersionCode: Int,
    val channel: UpdateChannel,
    val lastCheckedAtMillis: Long?,
    val status: UpdateStatus = UpdateStatus.Idle,
    val promptVisible: Boolean = false,
)
