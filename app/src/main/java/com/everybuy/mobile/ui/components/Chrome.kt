package com.everybuy.mobile.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.everybuy.mobile.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/** Haze state shared by the app chrome and the currently visible screen. */
val LocalAppHazeState = compositionLocalOf<HazeState?> { null }

/** Height reserved by the compact bottom navigation bar, or 0.dp when a rail is used. */
val LocalBottomChromeHeight = compositionLocalOf { 0.dp }

/** True when the window is medium/expanded and the shell is showing a navigation rail. */
val LocalNavigationRailVisible = compositionLocalOf { false }
val LocalShellRefreshing = compositionLocalOf<ShellRefreshReporter?> { null }
val LocalShellBack = compositionLocalOf<(((() -> Unit)?) -> Unit)?> { null }

/**
 * Aggregates refresh state from every composed screen. Tokens keep an outgoing screen's
 * disposal from clearing a refresh already reported by the incoming screen.
 */
@Stable
class ShellRefreshReporter {
    private val sources = mutableStateMapOf<Any, Boolean>()

    val isRefreshing: Boolean
        get() = sources.isNotEmpty()

    fun update(source: Any, refreshing: Boolean) {
        if (refreshing) sources[source] = true else sources.remove(source)
    }
}

/**
 * Reports a screen's background refresh state to the shell bag indicator.
 * Nothing is shown for cold loads because screens only set [isRefreshing] once data exists.
 */
@Composable
fun ReportShellRefreshing(isRefreshing: Boolean) {
    val reporter = LocalShellRefreshing.current ?: return
    val token = remember { Any() }
    SideEffect { reporter.update(token, isRefreshing) }
    DisposableEffect(reporter, token) {
        onDispose { reporter.update(token, false) }
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun rememberGlassStyle(): HazeStyle = HazeMaterials.ultraThick(
    MaterialTheme.colorScheme.surface,
)

/**
 * A single-line bottom navigation label that fits narrow items and larger font scales.
 * Auto-sizing keeps every destination name whole instead of clipping the longest label.
 */
@Composable
fun BottomNavigationLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)
    Text(
        text = text,
        modifier = modifier,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        style = style,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 7.sp,
            maxFontSize = style.fontSize,
        ),
    )
}

/**
 * A blurred, high-opacity glass surface. Blur is a subtle enhancement only; the tint stays
 * opaque enough that readability holds when blur is disabled, unsupported or skipped by the OEM.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.glass(state: HazeState?): Modifier {
    if (state == null) return this
    return this.hazeEffect(state = state, style = rememberGlassStyle())
}

/** Blur enabled only where the platform can do it efficiently (API 31+). */
fun hazeBlurEnabled(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Bottom padding that clears the bottom navigation bar, the FAB and the inset. */
@Composable
fun listBottomPadding(extra: Dp = 24.dp): Dp {
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return navInset + LocalBottomChromeHeight.current + extra
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EverybuyScreen(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val haze = LocalAppHazeState.current
    val reportBack = LocalShellBack.current
    SideEffect {
        reportBack?.invoke(onBack)
    }
    ReportShellRefreshing(isRefreshing)
    Scaffold(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            if (floatingActionButton != null) {
                androidx.compose.foundation.layout.Box(
                    Modifier.padding(bottom = listBottomPadding(extra = 16.dp)),
                ) { floatingActionButton() }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .then(if (haze != null) Modifier.hazeSource(haze) else Modifier)
                .imePadding(),
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = padding.calculateTopPadding()),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.fillMaxHeight().widthIn(max = 840.dp).fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            actions()
                        }
                        subtitle?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.TopCenter,
                    ) { content(PaddingValues(0.dp)) }
                }
            }
        }
    }
}


/**
 * Shared scaffold for nested screens pushed above the main tabs. The persistent app header
 * and its shell inset are already handled above the navigation host, so nested screens must
 * not draw another status-bar inset or a second full-height Material [TopAppBar]. This keeps
 * the back-arrow/title row aligned with the compact header rhythm used by [EverybuyScreen].
 */
@Composable
fun EverybuyNestedScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
        ),
        floatingActionButton = {
            if (floatingActionButton != null) floatingActionButton()
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.fillMaxHeight().widthIn(max = 840.dp).fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            subtitle?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        actions()
                    }
                    Box(
                        Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        content(padding)
                    }
                }
            }
        }
    }
}

@Composable
fun VerticalSpacer(height: Dp) {
    androidx.compose.foundation.layout.Spacer(Modifier.height(height))
}

@Composable
fun ActionRow(content: @Composable RowScope.() -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
