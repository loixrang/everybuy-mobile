package com.everybuy.mobile.updater

/** Small synchronous gate shared by startup, Settings, and channel-triggered checks. */
internal class UpdateCheckGate {
    private var running = false

    @Synchronized
    fun tryStart(): Boolean {
        if (running) return false
        running = true
        return true
    }

    @Synchronized
    fun finish() {
        running = false
    }
}

internal object UpdateCheckPolicy {
    fun shouldRetryWithoutEtag(outcome: FetchReleasesOutcome, cachedReleases: List<GitHubReleaseDto>): Boolean =
        outcome is FetchReleasesOutcome.NotModified && cachedReleases.isEmpty()

    fun canUseCachedReleases(outcome: FetchReleasesOutcome, cachedReleases: List<GitHubReleaseDto>): Boolean =
        cachedReleases.isNotEmpty() && (outcome is FetchReleasesOutcome.Failure || outcome is FetchReleasesOutcome.NotModified)
}
