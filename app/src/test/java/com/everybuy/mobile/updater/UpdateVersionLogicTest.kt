package com.everybuy.mobile.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionLogicTest {

    private fun asset(name: String, url: String? = null, size: Long = 10_000_000L) = GitHubAssetDto(
        name = name,
        size = size,
        browserDownloadUrl = url ?: "https://github.com/loixrang/everybuy-mobile/releases/download/v1.0.0/$name",
    )

    private fun release(
        tag: String,
        draft: Boolean = false,
        prerelease: Boolean = false,
        body: String? = "Notes for $tag",
        assets: List<GitHubAssetDto> = listOf(
            asset("everybuy-$tag-arm64-v8a.apk"),
            asset("everybuy-$tag-universal.apk"),
        ),
    ) = GitHubReleaseDto(
        tagName = tag,
        draft = draft,
        prerelease = prerelease,
        body = body,
        assets = assets,
    )

    @Test
    fun parseTagMatchesVersionFromTagScriptLayout() {
        val dev = requireNotNull(UpdateVersionLogic.parseTag("v2.13.0-dev.2"))
        assertEquals("2.13.0-dev.2", dev.versionName)
        assertEquals(21_300_002, dev.versionCode)
        assertTrue(dev.isPrerelease)

        val alpha = requireNotNull(UpdateVersionLogic.parseTag("v2.13.0-alpha.1"))
        assertEquals(21_300_201, alpha.versionCode)

        val beta = requireNotNull(UpdateVersionLogic.parseTag("v2.13.0-beta.5"))
        assertEquals(21_300_405, beta.versionCode)

        val rc = requireNotNull(UpdateVersionLogic.parseTag("v2.13.0-rc.3"))
        assertEquals(21_300_603, rc.versionCode)

        val stable = requireNotNull(UpdateVersionLogic.parseTag("v2.13.0"))
        assertEquals("2.13.0", stable.versionName)
        assertEquals(21_300_999, stable.versionCode)
        assertFalse(stable.isPrerelease)

        assertTrue(dev.versionCode < alpha.versionCode)
        assertTrue(alpha.versionCode < beta.versionCode)
        assertTrue(beta.versionCode < rc.versionCode)
        assertTrue(rc.versionCode < stable.versionCode)
    }

    @Test
    fun parseTagRejectsInvalidTags() {
        assertNull(UpdateVersionLogic.parseTag("v1.0.0-dev.0"))
        assertNull(UpdateVersionLogic.parseTag("v1.0.0-dev.01"))
        assertNull(UpdateVersionLogic.parseTag("v1.0.0-dev.200"))
        assertNull(UpdateVersionLogic.parseTag("v1.0.0-nightly.1"))
        assertNull(UpdateVersionLogic.parseTag("v210.0.0"))
        assertNull(UpdateVersionLogic.parseTag("latest"))
    }

    @Test
    fun defaultChannelMatchesInstalledBuildChannel() {
        assertEquals(UpdateChannel.STABLE, UpdateVersionLogic.defaultChannelForVersion("1.3.0"))
        assertEquals(UpdateChannel.STABLE, UpdateVersionLogic.defaultChannelForVersion("1.0"))
        assertEquals(UpdateChannel.DEV, UpdateVersionLogic.defaultChannelForVersion("1.4.0-dev.2"))
        assertEquals(UpdateChannel.DEV, UpdateVersionLogic.defaultChannelForVersion("1.4.0-rc.1"))
    }

    @Test
    fun stableChannelFiltersOutDraftsAndPrereleases() {
        val releases = listOf(
            release("v1.4.0", draft = true),
            release("v1.4.0-dev.3", prerelease = true),
            release("v1.4.0-rc.1", prerelease = false), // prerelease tag must still be excluded
            release("v1.3.0", draft = false, prerelease = false),
        )
        val filtered = UpdateVersionLogic.filterForChannel(releases, UpdateChannel.STABLE)
        assertEquals(listOf("v1.3.0"), filtered.map { it.first.tagName })
    }

    @Test
    fun devChannelIncludesPrereleasesAndStableButExcludesDrafts() {
        val releases = listOf(
            release("v1.4.0", draft = true),
            release("v1.4.0-dev.3", prerelease = true),
            release("v1.3.1", draft = false, prerelease = false),
        )
        val filtered = UpdateVersionLogic.filterForChannel(releases, UpdateChannel.DEV)
        assertEquals(listOf("v1.4.0-dev.3", "v1.3.1"), filtered.map { it.first.tagName })
    }

    @Test
    fun detectsUpgradeAcrossChannels() {
        val releases = listOf(
            release("v1.4.0-dev.2", prerelease = true),
            release("v1.3.0", prerelease = false),
        )
        val devResult = UpdateVersionLogic.evaluateReleases(
            releases = releases,
            channel = UpdateChannel.DEV,
            installedVersionName = "1.3.0",
            installedVersionCode = 10_300_999,
            supportedAbis = listOf("arm64-v8a"),
        )
        assertTrue(devResult is UpdateCheckResult.UpdateAvailable)
        assertEquals("1.4.0-dev.2", (devResult as UpdateCheckResult.UpdateAvailable).candidate.version.versionName)

        val stableResult = UpdateVersionLogic.evaluateReleases(
            releases = releases,
            channel = UpdateChannel.STABLE,
            installedVersionName = "1.3.0",
            installedVersionCode = 10_300_999,
            supportedAbis = listOf("arm64-v8a"),
        )
        assertTrue(stableResult is UpdateCheckResult.UpToDate)
    }

    @Test
    fun preventsDowngradeWhenSwitchingFromNewerDevToOlderStable() {
        val releases = listOf(
            release("v1.4.0-dev.2", prerelease = true),
            release("v1.3.0", prerelease = false),
        )
        val result = UpdateVersionLogic.evaluateReleases(
            releases = releases,
            channel = UpdateChannel.STABLE,
            installedVersionName = "1.4.0-dev.2",
            installedVersionCode = 10_400_002,
            supportedAbis = listOf("arm64-v8a"),
        )
        assertTrue(result is UpdateCheckResult.AheadOfChannel)
        val ahead = result as UpdateCheckResult.AheadOfChannel
        assertEquals("1.4.0-dev.2", ahead.installedVersionName)
        assertEquals("1.3.0", ahead.latestChannelVersionName)
        assertEquals(UpdateChannel.STABLE, ahead.channel)
    }

    @Test
    fun selectsMatchingAbiFallsBackToUniversalAndIgnoresNonApk() {
        val assets = listOf(
            asset("CHANGELOG.md"),
            asset("everybuy-v1.4.0-x86_64.apk"),
            asset("everybuy-v1.4.0-armeabi-v7a.apk"),
            asset("everybuy-v1.4.0-universal.apk"),
        )
        // Must not match x86_64 for an x86-only device; falls back to universal.
        assertEquals(
            "everybuy-v1.4.0-universal.apk",
            UpdateVersionLogic.selectCompatibleApk(assets, listOf("x86"))?.name,
        )
        assertEquals(
            "everybuy-v1.4.0-armeabi-v7a.apk",
            UpdateVersionLogic.selectCompatibleApk(assets, listOf("arm64-v8a", "armeabi-v7a"))?.name,
        )
        assertNull(
            UpdateVersionLogic.selectCompatibleApk(listOf(asset("CHANGELOG.md")), listOf("arm64-v8a")),
        )
    }

    @Test
    fun reportsNoCompatibleApkWhenReleaseHasOnlyOtherAbis() {
        val releases = listOf(
            release(
                tag = "v1.4.0",
                assets = listOf(
                    asset("CHANGELOG.md"),
                    asset("everybuy-v1.4.0-x86_64.apk"),
                ),
            ),
        )
        val result = UpdateVersionLogic.evaluateReleases(
            releases = releases,
            channel = UpdateChannel.STABLE,
            installedVersionName = "1.3.0",
            installedVersionCode = 10_300_999,
            supportedAbis = listOf("arm64-v8a"),
        )
        assertTrue(result is UpdateCheckResult.NoCompatibleApk)
    }

    @Test
    fun emptyReleaseNotesUseFallbackText() {
        val releases = listOf(release("v1.4.0", body = "   \n  "))
        val result = UpdateVersionLogic.evaluateReleases(
            releases = releases,
            channel = UpdateChannel.STABLE,
            installedVersionName = "1.3.0",
            installedVersionCode = 10_300_999,
            supportedAbis = listOf("arm64-v8a"),
        ) as UpdateCheckResult.UpdateAvailable
        assertEquals(UpdateVersionLogic.FALLBACK_RELEASE_NOTES, result.candidate.releaseNotes)
    }

    @Test
    fun validatesTrustedHttpsHostsOnly() {
        assertTrue(UpdateVersionLogic.isTrustedApiUrl("https://api.github.com/repos/loixrang/everybuy-mobile/releases"))
        assertFalse(UpdateVersionLogic.isTrustedApiUrl("http://api.github.com/repos/loixrang/everybuy-mobile/releases"))
        assertFalse(UpdateVersionLogic.isTrustedApiUrl("https://evil.example.com/repos/loixrang/everybuy-mobile/releases"))

        assertTrue(UpdateVersionLogic.isTrustedDownloadUrl("https://github.com/loixrang/everybuy-mobile/releases/download/v1.0.0/app.apk"))
        assertTrue(UpdateVersionLogic.isTrustedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(UpdateVersionLogic.isTrustedDownloadUrl("https://release-assets.githubusercontent.com/123/app.apk"))
        assertFalse(UpdateVersionLogic.isTrustedDownloadUrl("http://github.com/loixrang/everybuy-mobile/releases/download/v1.0.0/app.apk"))
        assertFalse(UpdateVersionLogic.isTrustedDownloadUrl("https://attacker.com/app.apk"))
    }

    @Test
    fun parsesSha256DigestSafely() {
        val validHex = "a".repeat(64)
        assertNotNull(UpdateVersionLogic.parseSha256Digest("sha256:$validHex"))
        assertEquals(validHex, UpdateVersionLogic.parseSha256Digest("SHA256:${validHex.uppercase()}"))
        assertNull(UpdateVersionLogic.parseSha256Digest("md5:$validHex"))
        assertNull(UpdateVersionLogic.parseSha256Digest("sha256:tooshort"))
        assertNull(UpdateVersionLogic.parseSha256Digest(null))
    }
}
