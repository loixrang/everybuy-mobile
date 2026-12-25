package com.everybuy.mobile.updater

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Thin Hilt ViewModel bridge so Composables share the singleton [UpdateController]. */
@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val controller: UpdateController,
) : ViewModel() {
    val state: StateFlow<UpdaterUiState> = controller.state

    fun maybeAutoCheck() = controller.maybeAutoCheck()
    fun checkNow() = controller.checkNow()
    fun selectChannel(channel: UpdateChannel) = controller.selectChannel(channel)
    fun openPrompt() = controller.openPrompt()
    fun dismissPrompt() = controller.dismissPrompt()
    fun startDownload(candidate: UpdateCandidate) = controller.startDownload(candidate)
    fun cancelDownload() = controller.cancelDownload()
    fun requestInstallPermission() = controller.requestInstallPermission()
    fun launchReadyInstall() = controller.launchReadyInstall()
    fun onHostResumed() = controller.onHostResumed()
}
