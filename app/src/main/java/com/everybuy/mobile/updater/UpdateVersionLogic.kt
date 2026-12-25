package com.everybuy.mobile.updater

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Pure Kotlin versioning, channel filtering, APK selection, and URL trust rules.
 * Mirrors `.github/scripts/version-from-tag.sh` and `.github/scripts/collect-release-apks.py`.
 */
object UpdateVersionLogic {
    const val REPOSITORY_OWNER = "loixrang"
    const val REPOSITORY_NAME = "everybuy-mobile"
    const val RELEASES_API_URL =
        "https://api.github.com/repos/$REPOSITORY_OWNER/$REPOSITORY_NAME/releases"

    const val FALLBACK_RELEASE_NOTES = "No release notes were provided for this version."

    val TRUSTED_API_HOSTS: Set<String> = setOf("api.github.com")
    val TRUSTED_DOWNLOAD_HOSTS: Set<String> = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    private val TAG_REGEX = Regex(
        """^v?(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(-(dev|alpha|beta|rc)\.([1-9][0-9]*))?$""",
    )

    /**
     * Parses a GitHub release tag or `versionName` into the exact Android `versionCode`
     * emitted by `.github/scripts/version-from-tag.sh`:
     *   VERSION_CODE = MAJOR * 10_000_000 + MINOR * 100_000 + PATCH * 1_000 + STAGE_CODE
     */
    fun parseTag(rawTag: String): ParsedReleaseVersion? {
        val trimmed = rawTag.trim()
        val match = TAG_REGEX.matchEntire(trimmed) ?: return null
        val majorStr = match.groupValues[1]
        val minorStr = match.groupValues[2]
        val patchStr = match.groupValues[3]
        val channel = match.groupValues[5].takeIf { it.isNotEmpty() }
        val numStr = match.groupValues[6].takeIf { it.isNotEmpty() }

        if (majorStr.length > 3 || minorStr.length > 2 || patchStr.length > 2) return null
        val major = majorStr.toIntOrNull() ?: return null
        val minor = minorStr.toIntOrNull() ?: return null
        val patch = patchStr.toIntOrNull() ?: return null
        if (major > 209 || minor > 99 || patch > 99) return null

        val stageCode: Int
        val isPrerelease: Boolean
        if (channel == null || numStr == null) {
            stageCode = 999
            isPrerelease = false
        } else {
            if (numStr.length > 3) return null
            val num = numStr.toIntOrNull() ?: return null
            if (num !in 1..199) return null
            stageCode = when (channel) {
                "dev" -> num
                "alpha" -> 200 + num
                "beta" -> 400 + num
                "rc" -> 600 + num
                else -> return null
            }
            isPrerelease = true
        }

        val versionCode = major * 10_000_000 + minor * 100_000 + patch * 1_000 + stageCode
        if (versionCode !in 1..2_100_000_000) return null
        val versionName = trimmed.removePrefix("v")

        return ParsedReleaseVersion(
            tag = trimmed,
            versionName = versionName,
            versionCode = versionCode,
            isPrerelease = isPrerelease,
            channelLabel = channel,
        )
    }

    /** Default channel for a fresh install: Dev if the installed build is a prerelease, else Stable. */
    fun defaultChannelForVersion(installedVersionName: String): UpdateChannel {
        val parsed = parseTag(installedVersionName)
        return if (parsed?.isPrerelease == true) UpdateChannel.DEV else UpdateChannel.STABLE
    }

    /**
     * Filters GitHub releases for the requested channel:
     * - Drafts are always excluded.
     * - Stable excludes prereleases (both GitHub's `prerelease` flag and SemVer prerelease tags).
     * - Dev includes both prereleases and stable releases.
     */
    fun filterForChannel(
        releases: List<GitHubReleaseDto>,
        channel: UpdateChannel,
    ): List<Pair<GitHubReleaseDto, ParsedReleaseVersion>> {
        return releases.mapNotNull { release ->
            if (release.draft) return@mapNotNull null
            val parsed = parseTag(release.tagName) ?: return@mapNotNull null
            val isPre = release.prerelease || parsed.isPrerelease
            when (channel) {
                UpdateChannel.STABLE -> if (isPre) null else release to parsed
                UpdateChannel.DEV -> release to parsed
            }
        }
    }

    /**
     * Evaluates releases against the currently installed build using Android `versionCode` rules.
     * Never offers a downgrade or same-version reinstall.
     */
    fun evaluateReleases(
        releases: List<GitHubReleaseDto>,
        channel: UpdateChannel,
        installedVersionName: String,
        installedVersionCode: Int,
        supportedAbis: List<String>,
    ): UpdateCheckResult {
        val candidates = filterForChannel(releases, channel)
            .sortedByDescending { it.second.versionCode }
        val latest = candidates.firstOrNull() ?: return UpdateCheckResult.UpToDate(null)
        val (release, parsed) = latest

        return when {
            parsed.versionCode > installedVersionCode -> {
                val asset = selectCompatibleApk(release.assets, supportedAbis)
                val notes = release.body?.trim().takeUnless { it.isNullOrEmpty() } ?: FALLBACK_RELEASE_NOTES
                val candidate = UpdateCandidate(
                    release = release,
                    version = parsed,
                    asset = asset,
                    releaseNotes = notes,
                )
                if (asset == null) {
                    UpdateCheckResult.NoCompatibleApk(candidate)
                } else {
                    UpdateCheckResult.UpdateAvailable(candidate)
                }
            }
            parsed.versionCode < installedVersionCode -> {
                UpdateCheckResult.AheadOfChannel(
                    installedVersionName = installedVersionName,
                    latestChannelVersionName = parsed.versionName,
                    channel = channel,
                )
            }
            else -> UpdateCheckResult.UpToDate(parsed.versionName)
        }
    }

    /**
     * Selects the best APK asset matching `supportedAbis` in preference order,
     * falling back to a universal APK if shipped. Ignores non-APK files such as `.md`.
     */
    fun selectCompatibleApk(
        assets: List<GitHubAssetDto>,
        supportedAbis: List<String>,
    ): GitHubAssetDto? {
        val apkAssets = assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                isTrustedDownloadUrl(asset.browserDownloadUrl)
        }
        if (apkAssets.isEmpty()) return null

        for (abi in supportedAbis) {
            val normalizedAbi = abi.trim().lowercase()
            if (normalizedAbi.isEmpty()) continue
            val match = apkAssets.firstOrNull { asset -> matchesAbiToken(asset.name, normalizedAbi) }
            if (match != null) return match
        }

        return apkAssets.firstOrNull { asset -> matchesAbiToken(asset.name, "universal") }
    }

    /**
     * Matches an ABI or variant token bounded by separators so e.g. `x86` never matches `x86_64`.
     */
    private fun matchesAbiToken(fileName: String, token: String): Boolean {
        val lower = fileName.lowercase()
        // `_` can join an ABI to its bitness suffix (x86_64), so it is not a
        // trailing boundary when matching the shorter x86 token.
        val pattern = Regex("""(?:^|[-_.])""" + Regex.escape(token) + """(?:[-.]|\.apk$)""")
        return pattern.containsMatchIn(lower)
    }

    /** Returns true only for HTTPS URLs targeting trusted GitHub API hosts. */
    fun isTrustedApiUrl(url: String): Boolean = isTrustedHttpsUrl(url.toHttpUrlOrNull(), TRUSTED_API_HOSTS)

    /** Returns true only for HTTPS URLs targeting trusted GitHub download/redirect hosts. */
    fun isTrustedDownloadUrl(url: String): Boolean = isTrustedHttpsUrl(url.toHttpUrlOrNull(), TRUSTED_DOWNLOAD_HOSTS)

    fun isTrustedHttpsUrl(url: HttpUrl?, allowedHosts: Set<String>): Boolean {
        if (url == null) return false
        if (!url.isHttps) return false
        val host = url.host.lowercase()
        return allowedHosts.contains(host)
    }

    /** Extracts a lowercase SHA-256 hex string from GitHub's `digest` field if present. */
    fun parseSha256Digest(digest: String?): String? {
        if (digest.isNullOrBlank()) return null
        val trimmed = digest.trim().lowercase()
        val hex = if (trimmed.startsWith("sha256:")) trimmed.removePrefix("sha256:") else return null
        return if (hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }) hex else null
    }

    /** Formats a human-readable byte count such as "18.4 MB". */
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytes >= mb -> String.format(java.util.Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(java.util.Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
