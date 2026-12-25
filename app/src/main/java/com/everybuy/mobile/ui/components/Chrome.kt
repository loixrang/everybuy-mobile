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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * Shared bottom navigation bar with zero inter-item gaps so five equal-width items leave
 * enough horizontal room for the longest label at its normal, uniform size. Touch targets
 * remain full-height (80dp) and each item is weighted evenly at standard and narrow widths.
 */
@Composable
fun EverybuyNavigationBar(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(modifier = modifier, color = containerColor) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.systemBars.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                )
                .defaultMinSize(minHeight = 80.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * A single-line bottom navigation label. Every destination uses the exact same normal
 * label style; no per-item font scaling or auto-sizing is applied.
 */
@Composable
fun BottomNavigationLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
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
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val haze = LocalAppHazeState.current
    ReportShellRefreshing(isRefreshing)
    Scaffold(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            if (floatingActionButton != null) {
                Box(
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = padding.calculateTopPadding()),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.fillMaxHeight().widthIn(max = 840.dp).fillMaxWidth()) {
                    // Screen titles live in the persistent shell header; only functional
                    // supporting copy and actions remain in the compact body top row.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 4.dp, bottom = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Box(Modifier.weight(1f))
                        }
                        actions()
                    }
                    Box(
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
 * owns the screen title and nested back arrow; this scaffold only contributes a compact
 * optional supporting row and the screen content.
 */
@Composable
fun EverybuyNestedScreen(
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
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 4.dp, bottom = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Box(Modifier.weight(1f))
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
