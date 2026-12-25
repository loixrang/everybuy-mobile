package com.everybuy.mobile.updater

import android.os.Build
import com.everybuy.mobile.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates quiet throttled checks, manual checks, channel switching,
 * APK download/verification, and system package-installer handoff.
 */
@Singleton
class UpdateController @Inject constructor(
    private val preferences: UpdatePreferences,
    private val client: GitHubReleaseClient,
    private val installer: ApkInstaller,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val installedVersionName = BuildConfig.VERSION_NAME
    private val installedVersionCode = BuildConfig.VERSION_CODE
    private val defaultChannel = UpdateVersionLogic.defaultChannelForVersion(installedVersionName)
    private val supportedAbis = Build.SUPPORTED_ABIS.toList()

    private val _state = MutableStateFlow(
        UpdaterUiState(
            installedVersionName = installedVersionName,
            installedVersionCode = installedVersionCode,
            channel = defaultChannel,
            lastCheckedAtMillis = null,
        ),
    )
    val state: StateFlow<UpdaterUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null
    private val checkGate = UpdateCheckGate()
    private var autoCheckStarted = false
    private var waitingForInstallPermission = false

    init {
        scope.launch {
            installer.cleanupOldFiles()
            val stored = preferences.readSnapshot()
            val resolvedChannel = stored.channel ?: defaultChannel
            _state.update {
                it.copy(
                    channel = resolvedChannel,
                    lastCheckedAtMillis = stored.lastCheckedAtMillis,
                )
            }
        }
    }

    /** Quiet, throttled check run once per session after sign-in. Never interrupts with errors. */
    fun maybeAutoCheck() {
        if (autoCheckStarted) return
        autoCheckStarted = true
        scope.launch {
            val stored = preferences.readSnapshot()
            val channel = stored.channel ?: defaultChannel
            val now = System.currentTimeMillis()
            val lastChecked = stored.lastCheckedAtMillis
            if (lastChecked != null && now - lastChecked < AUTO_CHECK_INTERVAL_MILLIS) {
                evaluateAndApply(
                    releases = stored.cachedReleases,
                    channel = channel,
                    dismissedTag = stored.dismissedTag,
                    userInitiated = false,
                )
                return@launch
            }
            startCheck(userInitiated = false, channelOverride = channel)
        }
    }

    /** Manual check triggered from Settings. */
    fun checkNow() {
        if (_state.value.status is UpdateStatus.Downloading) return
        startCheck(userInitiated = true, channelOverride = _state.value.channel)
    }

    fun selectChannel(channel: UpdateChannel) {
        if (_state.value.channel == channel) return
        cancelDownload()
        scope.launch {
            preferences.setChannel(channel)
            val stored = preferences.readSnapshot()
            _state.update { it.copy(channel = channel) }
            if (stored.cachedReleases.isNotEmpty()) {
                evaluateAndApply(
                    releases = stored.cachedReleases,
                    channel = channel,
                    dismissedTag = null,
                    userInitiated = false,
                )
            }
            startCheck(userInitiated = false, channelOverride = channel, showPromptOnUpdate = false)
        }
    }

    fun openPrompt() {
        val currentStatus = _state.value.status
        if (
            currentStatus is UpdateStatus.Available ||
            currentStatus is UpdateStatus.Downloading ||
            currentStatus is UpdateStatus.Verifying ||
            currentStatus is UpdateStatus.ReadyToInstall ||
            currentStatus is UpdateStatus.NoCompatibleApk
        ) {
            _state.update { it.copy(promptVisible = true) }
        }
    }

    /** Dismisses the prompt for this release tag until a newer release appears or the user checks manually. */
    fun dismissPrompt() {
        val status = _state.value.status
        val tagToDismiss = when (status) {
            is UpdateStatus.Available -> status.candidate.version.tag
            is UpdateStatus.ReadyToInstall -> status.candidate.version.tag
            else -> null
        }
        waitingForInstallPermission = false
        _state.update { it.copy(promptVisible = false) }
        if (tagToDismiss != null && status !is UpdateStatus.Downloading) {
            scope.launch { preferences.setDismissedTag(tagToDismiss) }
        }
    }

    fun startDownload(candidate: UpdateCandidate) {
        val asset = candidate.asset ?: run {
            _state.update { it.copy(status = UpdateStatus.NoCompatibleApk(candidate), promptVisible = true) }
            return
        }
        downloadJob?.cancel()
        installer.cleanupOldFiles()
        val targetFile = installer.apkFileFor(candidate.version.tag)

        _state.update {
            it.copy(
                status = UpdateStatus.Downloading(
                    candidate = candidate,
                    bytesDownloaded = 0L,
                    totalBytes = asset.size,
                ),
                promptVisible = true,
            )
        }

        downloadJob = scope.launch {
            try {
                val downloadResult = client.downloadApk(
                    url = asset.browserDownloadUrl,
                    destinationFile = targetFile,
                    expectedSize = asset.size,
                    onProgress = { downloaded, total ->
                        _state.update { current ->
                            if (current.status is UpdateStatus.Downloading) {
                                current.copy(
                                    status = UpdateStatus.Downloading(candidate, downloaded, total),
                                )
                            } else current
                        }
                    },
                )
                when (downloadResult) {
                    is DownloadOutcome.Failure -> {
                        _state.update {
                            it.copy(status = UpdateStatus.Error(downloadResult.message, canRetry = true))
                        }
                    }
                    is DownloadOutcome.Success -> {
                        verifyAndProceed(candidate, downloadResult.file)
                    }
                }
            } catch (_: CancellationException) {
                targetFile.delete()
                _state.update {
                    it.copy(status = UpdateStatus.Available(candidate))
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun requestInstallPermission() {
        waitingForInstallPermission = true
        val opened = installer.openUnknownAppSourcesSettings()
        if (!opened) {
            waitingForInstallPermission = false
            _state.update {
                it.copy(
                    status = UpdateStatus.Error(
                        "Could not open Android install permission settings. Enable 'Install unknown apps' for Everybuy in Settings.",
                        canRetry = false,
                    ),
                )
            }
        }
    }

    fun launchReadyInstall() {
        val status = _state.value.status as? UpdateStatus.ReadyToInstall ?: return
        val file = File(status.apkPath)
        if (!file.isFile) {
            _state.update { it.copy(status = UpdateStatus.Available(status.candidate)) }
            return
        }
        if (!installer.canRequestPackageInstalls()) {
            _state.update {
                it.copy(status = status.copy(needsInstallPermission = true))
            }
            return
        }
        installer.launchInstaller(file).onFailure {
            _state.update {
                it.copy(
                    status = UpdateStatus.Error(
                        "Could not open the Android installer. Please try installing again.",
                        canRetry = true,
                    ),
                )
            }
        }
    }

    /** Re-checks unknown-app-sources permission when returning from Android Settings. */
    fun onHostResumed() {
        val status = _state.value.status as? UpdateStatus.ReadyToInstall ?: return
        if (!waitingForInstallPermission && !status.needsInstallPermission) return
        val granted = installer.canRequestPackageInstalls()
        if (granted) {
            waitingForInstallPermission = false
            _state.update {
                it.copy(status = status.copy(needsInstallPermission = false))
            }
            launchReadyInstall()
        }
    }

    private suspend fun verifyAndProceed(candidate: UpdateCandidate, file: File) {
        _state.update { it.copy(status = UpdateStatus.Verifying(candidate)) }
        when (val result = installer.verifyApk(file, candidate.asset?.digest, installedVersionCode)) {
            is ApkVerificationResult.Invalid -> {
                _state.update { it.copy(status = UpdateStatus.Error(result.message, canRetry = true)) }
            }
            ApkVerificationResult.Valid -> {
                val needsPermission = !installer.canRequestPackageInstalls()
                _state.update {
                    it.copy(
                        status = UpdateStatus.ReadyToInstall(
                            candidate = candidate,
                            apkPath = file.absolutePath,
                            needsInstallPermission = needsPermission,
                        ),
                        promptVisible = true,
                    )
                }
                if (!needsPermission) {
                    installer.launchInstaller(file).onFailure {
                        _state.update {
                            it.copy(
                                status = UpdateStatus.Error(
                                    "Could not launch the Android installer. You can retry installation.",
                                    canRetry = true,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun performCheck(
        userInitiated: Boolean,
        channelOverride: UpdateChannel,
        showPromptOnUpdate: Boolean = true,
    ) {
        val stored = preferences.readSnapshot()
        _state.update { it.copy(status = UpdateStatus.Checking) }

        var outcome = client.fetchReleases(etag = stored.etag)
        if (UpdateCheckPolicy.shouldRetryWithoutEtag(outcome, stored.cachedReleases)) {
            // A stale ETag without its matching cached payload cannot be evaluated. Retry once
            // without the validator so GitHub returns a full, usable release document.
            outcome = client.fetchReleases(etag = null)
        }
        val now = System.currentTimeMillis()
        when (outcome) {
            is FetchReleasesOutcome.Success -> {
                preferences.saveReleasesCache(
                    releases = outcome.releases,
                    etag = outcome.etag,
                    checkedAtMillis = now,
                )
                _state.update { it.copy(lastCheckedAtMillis = now) }
                evaluateAndApply(
                    releases = outcome.releases,
                    channel = channelOverride,
                    dismissedTag = if (userInitiated) null else stored.dismissedTag,
                    userInitiated = userInitiated,
                    showPromptOnUpdate = showPromptOnUpdate,
                )
            }
            FetchReleasesOutcome.NotModified -> {
                if (!UpdateCheckPolicy.canUseCachedReleases(outcome, stored.cachedReleases)) {
                    if (userInitiated) {
                        _state.update {
                            it.copy(status = UpdateStatus.Error("GitHub returned 304, but no cached releases are available. Try checking again.", canRetry = true))
                        }
                    }
                    return
                }
                preferences.touchLastChecked(now)
                _state.update { it.copy(lastCheckedAtMillis = now) }
                evaluateAndApply(
                    releases = stored.cachedReleases,
                    channel = channelOverride,
                    dismissedTag = if (userInitiated) null else stored.dismissedTag,
                    userInitiated = userInitiated,
                    showPromptOnUpdate = showPromptOnUpdate,
                )
            }
            is FetchReleasesOutcome.Failure -> {
                if (UpdateCheckPolicy.canUseCachedReleases(outcome, stored.cachedReleases)) {
                    evaluateAndApply(
                        releases = stored.cachedReleases,
                        channel = channelOverride,
                        dismissedTag = if (userInitiated) null else stored.dismissedTag,
                        userInitiated = userInitiated,
                        showPromptOnUpdate = showPromptOnUpdate,
                    )
                } else if (userInitiated) {
                    _state.update {
                        it.copy(status = UpdateStatus.Error(outcome.message, canRetry = !outcome.isRateLimited))
                    }
                }
            }
        }
    }

    private fun startCheck(
        userInitiated: Boolean,
        channelOverride: UpdateChannel,
        showPromptOnUpdate: Boolean = true,
    ) {
        if (!checkGate.tryStart()) return
        scope.launch {
            try {
                performCheck(userInitiated, channelOverride, showPromptOnUpdate)
            } finally {
                checkGate.finish()
            }
        }
    }

    private fun evaluateAndApply(
        releases: List<GitHubReleaseDto>,
        channel: UpdateChannel,
        dismissedTag: String?,
        userInitiated: Boolean,
        showPromptOnUpdate: Boolean = true,
    ) {
        val result = UpdateVersionLogic.evaluateReleases(
            releases = releases,
            channel = channel,
            installedVersionName = installedVersionName,
            installedVersionCode = installedVersionCode,
            supportedAbis = supportedAbis,
        )
        when (result) {
            is UpdateCheckResult.UpdateAvailable -> {
                val shouldShowPrompt = userInitiated ||
                    (showPromptOnUpdate && dismissedTag != result.candidate.version.tag)
                _state.update {
                    it.copy(
                        status = UpdateStatus.Available(result.candidate),
                        promptVisible = shouldShowPrompt,
                    )
                }
            }
            is UpdateCheckResult.UpToDate -> {
                _state.update {
                    it.copy(
                        status = UpdateStatus.UpToDate(result.latestVersionName),
                        promptVisible = false,
                    )
                }
            }
            is UpdateCheckResult.AheadOfChannel -> {
                _state.update {
                    it.copy(
                        status = UpdateStatus.AheadOfChannel(
                            installedVersionName = result.installedVersionName,
                            latestChannelVersionName = result.latestChannelVersionName,
                            channel = result.channel,
                        ),
                        promptVisible = false,
                    )
                }
            }
            is UpdateCheckResult.NoCompatibleApk -> {
                _state.update {
                    it.copy(
                        status = UpdateStatus.NoCompatibleApk(result.candidate),
                        promptVisible = userInitiated,
                    )
                }
            }
        }
    }

    private companion object {
        const val AUTO_CHECK_INTERVAL_MILLIS = 6L * 60L * 60L * 1000L // 6 hours
    }
}
