package com.everybuy.mobile.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.everybuy.mobile.ui.theme.systemAnimationsEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Keeps a focused text field visible when the IME opens. Scrollable parents receive
 * a bring-into-view request once the keyboard inset animation has settled, then a
 * second request in case the first happened before the window finished resizing.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.keyboardScrollIntoView(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (focused) {
            delay(120)
            requester.bringIntoView()
            delay(240)
            requester.bringIntoView()
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .onFocusChanged { focused = it.isFocused }
}

/**
 * Refreshes backend data whenever the current navigation destination resumes:
 * on first display, when returning from a pushed screen, when a key (such as the
 * active report tab) changes, and when the app returns to the foreground.
 */
@Composable
fun RefreshOnResume(key: Any? = Unit, enabled: Boolean = true, onRefresh: () -> Unit) {
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentEnabled by rememberUpdatedState(enabled)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, key, enabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && currentEnabled) currentOnRefresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (currentEnabled && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            currentOnRefresh()
        }
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/**
 * Pull-to-refresh wrapper shared by list/detail screens that do not use [EverybuyScreen].
 *
 * The refresh pill is deliberately gesture-only: it appears only while the user is
 * physically dragging a scrollable at its top edge, and never for programmatic
 * refreshes triggered by tab changes, focus/resume refreshes or post-mutation refetches.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwipeRefreshBox(
    isRefreshing: Boolean,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    if (onRefresh == null) {
        Box(modifier = modifier, contentAlignment = contentAlignment, content = content)
        return
    }

    val state = rememberPullToRefreshState()
    val reportManualRefresh = LocalShellManualRefresh.current
    val latestIsRefreshing: State<Boolean> = rememberUpdatedState(isRefreshing)
    val latestOnRefresh: State<() -> Unit> = rememberUpdatedState(onRefresh)

    val manualSession = remember { mutableStateOf(false) }
    val gestureActive = remember { mutableStateOf(false) }
    val sessionStartedAt = remember { mutableLongStateOf(0L) }

    fun beginManualSession() {
        if (!manualSession.value) {
            manualSession.value = true
            sessionStartedAt.longValue = SystemClock.uptimeMillis()
        }
        gestureActive.value = true
    }

    val latestBeginManualSession: State<() -> Unit> = rememberUpdatedState(::beginManualSession)
    val topDragConnection = remember(state) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    available.y > 0f &&
                    !state.isAnimating &&
                    !latestIsRefreshing.value
                ) {
                    latestBeginManualSession.value()
                }
                return Offset.Zero
            }
        }
    }

    val wrappedOnRefresh: () -> Unit = remember { { latestOnRefresh.value() } }

    val reportRefreshing = LocalShellRefreshing.current
    SideEffect {
        reportRefreshing?.invoke(isRefreshing)
        reportManualRefresh?.invoke(manualSession.value)
    }
    DisposableEffect(reportRefreshing, reportManualRefresh) {
        onDispose {
            reportManualRefresh?.invoke(false)
        }
    }

    // Keep the pill visible for a minimum tactile beat after a manual pull, and while
    // the resulting manual refresh is running. Programmatic refreshes never enter here.
    LaunchedEffect(manualSession.value, gestureActive.value) {
        if (!manualSession.value || gestureActive.value) return@LaunchedEffect
        val minVisibleMillis = 320L
        val elapsed = SystemClock.uptimeMillis() - sessionStartedAt.longValue
        if (elapsed < minVisibleMillis) delay(minVisibleMillis - elapsed)
        // Allow a fling-triggered refresh (which can be committed on the same pointer-up
        // frame) to propagate into composition before deciding to hide the pill.
        delay(60L)
        if (latestIsRefreshing.value) {
            snapshotFlow { latestIsRefreshing.value }.first { !it }
        }
        manualSession.value = false
        gestureActive.value = false
    }

    val animationsEnabled = remember { systemAnimationsEnabled() }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = wrappedOnRefresh,
        modifier = modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (gestureActive.value && event.changes.none { it.pressed }) {
                        gestureActive.value = false
                    }
                }
            }
        },
        contentAlignment = contentAlignment,
        state = state,
        indicator = {
            val visible = manualSession.value
            if (animationsEnabled) {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    ScallopedRefreshPill(state = state)
                }
            } else if (visible) {
                ScallopedRefreshPill(state = state, modifier = Modifier.align(Alignment.TopCenter))
            }
        },
    ) {
        Box(
            modifier = Modifier.fillMaxSize().nestedScroll(topDragConnection),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScallopedRefreshPill(
    state: PullToRefreshState,
    modifier: Modifier = Modifier,
) {
    val shape = remember { ScallopedPillShape() }
    val density = LocalDensity.current
    val animationsEnabled = remember { systemAnimationsEnabled() }
    val maxDistancePx = with(density) { 80.dp.toPx() }
    Surface(
        modifier = modifier
            .width(68.dp)
            .height(40.dp)
            .graphicsLayer {
                val fraction = state.distanceFraction.coerceIn(0f, 1f)
                translationY = fraction * maxDistancePx - size.height
                alpha = if (fraction > 0.001f) 1f else 0f
            },
        shape = shape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (animationsEnabled) {
                LoadingIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Box(
                    Modifier
                        .size(9.dp)
                        .background(MaterialTheme.colorScheme.onPrimaryContainer, CircleShape),
                )
            }
        }
    }
}

/** Capsule with gently scalloped edges, matching the Material 3 Expressive pill language. */
private class ScallopedPillShape(
    private val scallopCount: Int = 10,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect(0f, 0f, w, h))
        val radius = h / 2f
        val straight = max(0f, w - h)
        val arcLength = PI.toFloat() * radius
        val total = 2f * straight + 2f * arcLength
        val amplitude = min(w, h) * 0.06f
        val steps = 240
        for (index in 0 until steps) {
            val distance = total * index / steps
            val (point, normal) = capsulePoint(distance, w, h, radius, straight, arcLength)
            val scallop = amplitude * abs(sin(PI.toFloat() * scallopCount * distance / total))
            val x = (point.x + normal.x * scallop).coerceIn(0f, w)
            val y = (point.y + normal.y * scallop).coerceIn(0f, h)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }

    private fun capsulePoint(
        distance: Float,
        width: Float,
        height: Float,
        radius: Float,
        straight: Float,
        arcLength: Float,
    ): Pair<Offset, Offset> {
        val d = distance.coerceIn(0f, 2f * straight + 2f * arcLength - 0.0001f)
        return when {
            d < straight -> {
                val t = if (straight > 0f) d / straight else 0f
                Offset(radius + t * straight, 0f) to Offset(0f, -1f)
            }
            d < straight + arcLength -> {
                val angle = -PI.toFloat() / 2f + (d - straight) / radius
                val cx = width - radius
                val nx = cos(angle)
                val ny = sin(angle)
                Offset(cx + radius * nx, radius + radius * ny) to Offset(nx, ny)
            }
            d < 2f * straight + arcLength -> {
                val local = d - straight - arcLength
                val t = if (straight > 0f) local / straight else 0f
                Offset(width - radius - t * straight, height) to Offset(0f, 1f)
            }
            else -> {
                val angle = PI.toFloat() / 2f + (d - 2f * straight - arcLength) / radius
                val nx = cos(angle)
                val ny = sin(angle)
                Offset(radius + radius * nx, radius + radius * ny) to Offset(nx, ny)
            }
        }
    }
}
