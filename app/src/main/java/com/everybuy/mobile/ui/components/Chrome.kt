package com.everybuy.mobile.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.foundation.Canvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.everybuy.mobile.R
import androidx.graphics.shapes.Morph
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
val LocalShellRefreshing = compositionLocalOf<((Boolean) -> Unit)?> { null }
val LocalShellBack = compositionLocalOf<(((() -> Unit)?) -> Unit)?> { null }
val LocalShellManualRefresh = compositionLocalOf<((Boolean) -> Unit)?> { null }

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun rememberGlassStyle(): HazeStyle = HazeMaterials.thick(
    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
)

/**
 * A blurred, opaque-enough glass surface. Below API 31 Haze automatically falls back
 * to the solid tint, so content stays readable on older devices.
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EverybuyScreen(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val haze = LocalAppHazeState.current
    val reportRefreshing = LocalShellRefreshing.current
    val reportBack = LocalShellBack.current
    SideEffect {
        reportRefreshing?.invoke(isRefreshing)
        reportBack?.invoke(onBack)
    }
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
            SwipeRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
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

/** Thin accent wave kept in the persistent app bar while the active screen refreshes. */
@Composable
fun WavyProgressBar(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "header-wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.LinearEasing),
        ),
        label = "wave-phase",
    )
    androidx.compose.foundation.Canvas(modifier.height(3.dp)) {
        val amplitude = size.height * 0.32f
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, size.height / 2f)
            for (x in 0..size.width.toInt() step 3) {
                val y = size.height / 2f + kotlin.math.sin(x / size.width * Math.PI * 4 + phase) .toFloat() * amplitude
                lineTo(x.toFloat(), y)
            }
        }
        drawPath(path, accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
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
