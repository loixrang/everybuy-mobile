package com.everybuy.mobile.updater

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckPolicyTest {
    @Test
    fun onlyRetriesUnconditionalWhen304HasNoCachedPayload() {
        assertTrue(UpdateCheckPolicy.shouldRetryWithoutEtag(FetchReleasesOutcome.NotModified, emptyList()))
        assertFalse(UpdateCheckPolicy.shouldRetryWithoutEtag(FetchReleasesOutcome.NotModified, listOf(GitHubReleaseDto(tagName = "v1.0.0"))))
        assertFalse(UpdateCheckPolicy.shouldRetryWithoutEtag(FetchReleasesOutcome.Failure("offline"), emptyList()))
    }

    @Test
    fun cachedReleasesCanBackUpNotModifiedOrNetworkFailure() {
        val cache = listOf(GitHubReleaseDto(tagName = "v1.0.0"))
        assertTrue(UpdateCheckPolicy.canUseCachedReleases(FetchReleasesOutcome.NotModified, cache))
        assertTrue(UpdateCheckPolicy.canUseCachedReleases(FetchReleasesOutcome.Failure("offline"), cache))
        assertFalse(UpdateCheckPolicy.canUseCachedReleases(FetchReleasesOutcome.Failure("offline"), emptyList()))
    }

    @Test
    fun checkGateSuppressesConcurrentDuplicateRequestsAndReopensAfterFinish() {
        val gate = UpdateCheckGate()
        assertTrue(gate.tryStart())
        assertFalse(gate.tryStart())
        gate.finish()
        assertTrue(gate.tryStart())
    }
}
