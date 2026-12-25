package com.everybuy.mobile.ui.settings

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.everybuy.mobile.R
import com.everybuy.mobile.ui.components.ConnectedButtonGroup
import com.everybuy.mobile.ui.components.GlassModalBottomSheet
import com.everybuy.mobile.ui.components.TonalCard
import com.everybuy.mobile.ui.theme.EverybuyTheme
import com.everybuy.mobile.ui.theme.GreenDarkScheme
import com.everybuy.mobile.ui.theme.GreenLightScheme
import com.everybuy.mobile.updater.GitHubAssetDto
import com.everybuy.mobile.updater.GitHubReleaseDto
import com.everybuy.mobile.updater.ParsedReleaseVersion
import com.everybuy.mobile.updater.ReleaseNotesMarkdown
import com.everybuy.mobile.updater.UpdateCandidate
import com.everybuy.mobile.updater.UpdateChannel
import com.everybuy.mobile.updater.UpdateStatus
import com.everybuy.mobile.updater.UpdateVersionLogic
import com.everybuy.mobile.updater.UpdaterUiState

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppUpdatesCard(
    state: UpdaterUiState,
    onChannelSelect: (UpdateChannel) -> Unit,
    onCheckNow: () -> Unit,
    onViewUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stableLabel = stringResource(R.string.updates_channel_stable)
    val devLabel = stringResource(R.string.updates_channel_dev)
    val isChecking = state.status is UpdateStatus.Checking
    val isDownloading = state.status is UpdateStatus.Downloading

    TonalCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCardHeader(
                icon = Icons.Rounded.SystemUpdate,
                title = stringResource(R.string.updates_card_title),
                supporting = stringResource(R.string.updates_card_body),
            )
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LabeledValue(
                    label = stringResource(R.string.updates_installed_version),
                    value = "v${state.installedVersionName}",
                )
            }

            Text(
                text = stringResource(R.string.updates_channel_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ConnectedButtonGroup(
                options = UpdateChannel.entries.toList(),
                selected = state.channel,
                onSelect = onChannelSelect,
                label = { if (it == UpdateChannel.STABLE) stableLabel else devLabel },
            )
            Text(
                text = stringResource(
                    if (state.channel == UpdateChannel.STABLE) {
                        R.string.updates_channel_stable_hint
                    } else {
                        R.string.updates_channel_dev_hint
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()
            UpdateStatusInlineRow(state = state, onViewUpdate = onViewUpdate)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onCheckNow,
                    enabled = !isChecking && !isDownloading,
                ) {
                    if (isChecking) {
                        LoadingIndicator(modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (isChecking) R.string.updates_checking else R.string.updates_check_now))
                }
                if (state.status is UpdateStatus.Available || state.status is UpdateStatus.ReadyToInstall) {
                    Button(onClick = onViewUpdate) {
                        Text(stringResource(R.string.updates_view_update))
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateStatusInlineRow(
    state: UpdaterUiState,
    onViewUpdate: () -> Unit,
) {
    val lastCheckedText = state.lastCheckedAtMillis?.let { timestamp ->
        val relative = DateUtils.getRelativeTimeSpanString(
            timestamp,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
        )
        stringResource(R.string.updates_last_checked, relative.toString())
    }

    val statusText = when (val s = state.status) {
        UpdateStatus.Idle -> lastCheckedText ?: stringResource(R.string.updates_status_idle)
        UpdateStatus.Checking -> stringResource(R.string.updates_checking)
        is UpdateStatus.UpToDate -> stringResource(R.string.updates_status_up_to_date)
        is UpdateStatus.AheadOfChannel -> stringResource(
            R.string.updates_status_ahead_of_channel,
            s.installedVersionName,
            s.latestChannelVersionName,
        )
        is UpdateStatus.Available -> stringResource(
            R.string.updates_status_available,
            s.candidate.version.versionName,
        )
        is UpdateStatus.NoCompatibleApk -> stringResource(
            R.string.updates_status_no_compatible_apk,
            s.candidate.version.versionName,
        )
        is UpdateStatus.Downloading -> stringResource(
            R.string.updates_status_downloading,
            UpdateVersionLogic.formatFileSize(s.bytesDownloaded),
            UpdateVersionLogic.formatFileSize(s.totalBytes),
        )
        is UpdateStatus.Verifying -> stringResource(R.string.updates_status_verifying)
        is UpdateStatus.ReadyToInstall -> stringResource(
            if (s.needsInstallPermission) R.string.updates_status_needs_permission else R.string.updates_status_ready_to_install,
        )
        is UpdateStatus.Error -> s.message
    }

    val tint = when (state.status) {
        is UpdateStatus.Error, is UpdateStatus.NoCompatibleApk -> MaterialTheme.colorScheme.error
        is UpdateStatus.Available, is UpdateStatus.ReadyToInstall -> MaterialTheme.colorScheme.primary
        is UpdateStatus.UpToDate -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (state.status is UpdateStatus.Available || state.status is UpdateStatus.Error) {
                FontWeight.Medium
            } else {
                FontWeight.Normal
            },
            color = tint,
        )
        if (lastCheckedText != null && state.status !is UpdateStatus.Idle && state.status !is UpdateStatus.Checking) {
            Text(
                text = lastCheckedText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.status is UpdateStatus.Downloading) {
            val progress = state.status.progress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdatePromptSheet(
    status: UpdateStatus,
    onDismiss: () -> Unit,
    onInstall: (UpdateCandidate) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onLaunchInstaller: () -> Unit,
    onRetry: (UpdateCandidate) -> Unit,
) {
    val candidate = when (status) {
        is UpdateStatus.Available -> status.candidate
        is UpdateStatus.Downloading -> status.candidate
        is UpdateStatus.Verifying -> status.candidate
        is UpdateStatus.ReadyToInstall -> status.candidate
        is UpdateStatus.NoCompatibleApk -> status.candidate
        else -> null
    } ?: return

    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Expanded)
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f

    GlassModalBottomSheet(
        onDismissRequest = {
            if (status !is UpdateStatus.Downloading && status !is UpdateStatus.Verifying) {
                onDismiss()
            }
        },
        sheetState = sheetState,
    ) {
        UpdatePromptContent(
            status = status,
            candidate = candidate,
            onDismiss = onDismiss,
            onInstall = { onInstall(candidate) },
            onCancelDownload = onCancelDownload,
            onOpenPermissionSettings = onOpenPermissionSettings,
            onLaunchInstaller = onLaunchInstaller,
            onRetry = { onRetry(candidate) },
            modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UpdatePromptContent(
    status: UpdateStatus,
    candidate: UpdateCandidate,
    onDismiss: () -> Unit,
    onInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onLaunchInstaller: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPrerelease = candidate.version.isPrerelease
    val channelBadge = stringResource(if (isPrerelease) R.string.updates_channel_dev else R.string.updates_channel_stable)
    val sizeLabel = candidate.asset?.size?.takeIf { it > 0L }?.let { UpdateVersionLogic.formatFileSize(it) }

    Column(
        modifier = modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.padding(10.dp))
                }
                Column {
                    Text(
                        text = stringResource(R.string.updates_prompt_title, candidate.version.versionName),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChannelBadge(label = channelBadge, isDev = isPrerelease)
                        if (sizeLabel != null) {
                            Text(
                                text = sizeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (status !is UpdateStatus.Downloading && status !is UpdateStatus.Verifying) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
        }

        HorizontalDivider()

        Text(
            text = stringResource(R.string.updates_release_notes_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                ReleaseNotesMarkdown(markdown = candidate.releaseNotes)
            }
        }

        when (status) {
            is UpdateStatus.Available -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.updates_not_now))
                    }
                    Button(onClick = onInstall) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.updates_install_action))
                    }
                }
            }
            is UpdateStatus.NoCompatibleApk -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null)
                        Text(
                            text = stringResource(R.string.updates_no_compatible_apk_body),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
                }
            }
            is UpdateStatus.Downloading -> {
                val progress = status.progress
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.updates_downloading_label),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (status.totalBytes > 0L) {
                                "${UpdateVersionLogic.formatFileSize(status.bytesDownloaded)} / ${UpdateVersionLogic.formatFileSize(status.totalBytes)}"
                            } else {
                                UpdateVersionLogic.formatFileSize(status.bytesDownloaded)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (progress != null) {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onCancelDownload) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
            is UpdateStatus.Verifying -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LoadingIndicator(modifier = Modifier.size(22.dp))
                    Text(
                        text = stringResource(R.string.updates_status_verifying),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            is UpdateStatus.ReadyToInstall -> {
                if (status.needsInstallPermission) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null)
                            Text(
                                text = stringResource(R.string.updates_permission_prompt_body),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    ) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.updates_not_now)) }
                        Button(onClick = onOpenPermissionSettings) {
                            Text(stringResource(R.string.updates_allow_installs))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.updates_status_ready_to_install),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    ) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.updates_not_now)) }
                        Button(onClick = onLaunchInstaller) {
                            Text(stringResource(R.string.updates_install_now))
                        }
                    }
                }
            }
            is UpdateStatus.Error -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
                    if (status.canRetry) {
                        Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun ChannelBadge(label: String, isDev: Boolean) {
    val container = if (isDev) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val content = if (isDev) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

private val previewCandidate = UpdateCandidate(
    release = GitHubReleaseDto(
        tagName = "v1.4.0-dev.2",
        body = "## What's new\n- Faster stock lookup\n- **Cleaner** receipt preview\n- Includes `arm64-v8a` APK",
    ),
    version = ParsedReleaseVersion(
        tag = "v1.4.0-dev.2",
        versionName = "1.4.0-dev.2",
        versionCode = 10_400_002,
        isPrerelease = true,
        channelLabel = "dev",
    ),
    asset = GitHubAssetDto(
        name = "everybuy-v1.4.0-dev.2-arm64-v8a.apk",
        size = 19_200_000L,
        browserDownloadUrl = "https://github.com/loixrang/everybuy-mobile/releases/download/v1.4.0-dev.2/everybuy-v1.4.0-dev.2-arm64-v8a.apk",
    ),
    releaseNotes = "## What's new\n- Faster stock lookup\n- **Cleaner** receipt preview\n- Includes `arm64-v8a` APK",
)

@Preview(showBackground = true)
@Composable
private fun AppUpdatesCardLightPreview() {
    EverybuyTheme(colors = GreenLightScheme) {
        AppUpdatesCard(
            state = UpdaterUiState(
                installedVersionName = "1.3.0",
                installedVersionCode = 10_300_999,
                channel = UpdateChannel.STABLE,
                lastCheckedAtMillis = null,
                status = UpdateStatus.Available(previewCandidate),
            ),
            onChannelSelect = {},
            onCheckNow = {},
            onViewUpdate = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppUpdatesCardDarkPreview() {
    EverybuyTheme(colors = GreenDarkScheme) {
        AppUpdatesCard(
            state = UpdaterUiState(
                installedVersionName = "1.4.0-dev.3",
                installedVersionCode = 10_400_003,
                channel = UpdateChannel.DEV,
                lastCheckedAtMillis = null,
                status = UpdateStatus.AheadOfChannel("1.4.0-dev.3", "1.3.0", UpdateChannel.STABLE),
            ),
            onChannelSelect = {},
            onCheckNow = {},
            onViewUpdate = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UpdatePromptDownloadingPreview() {
    EverybuyTheme(colors = GreenLightScheme) {
        UpdatePromptContent(
            status = UpdateStatus.Downloading(previewCandidate, 8_400_000L, 19_200_000L),
            candidate = previewCandidate,
            onDismiss = {},
            onInstall = {},
            onCancelDownload = {},
            onOpenPermissionSettings = {},
            onLaunchInstaller = {},
            onRetry = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UpdatePromptPermissionDarkPreview() {
    EverybuyTheme(colors = GreenDarkScheme) {
        UpdatePromptContent(
            status = UpdateStatus.ReadyToInstall(previewCandidate, "/cache/updates/app.apk", needsInstallPermission = true),
            candidate = previewCandidate,
            onDismiss = {},
            onInstall = {},
            onCancelDownload = {},
            onOpenPermissionSettings = {},
            onLaunchInstaller = {},
            onRetry = {},
        )
    }
}
