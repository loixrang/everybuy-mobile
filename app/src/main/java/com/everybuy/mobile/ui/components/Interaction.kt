package com.everybuy.mobile.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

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

/** Pull-to-refresh wrapper shared by list/detail screens that do not use [EverybuyScreen]. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwipeRefreshBox(
    isRefreshing: Boolean,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentAlignment: androidx.compose.ui.Alignment = androidx.compose.ui.Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    if (onRefresh == null) {
        Box(modifier = modifier, contentAlignment = contentAlignment, content = content)
    } else {
        val state = rememberPullToRefreshState()
        val reportManualRefresh = LocalShellManualRefresh.current
        SideEffect { reportManualRefresh?.invoke(state.distanceFraction > 0.01f || state.isAnimating) }
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            contentAlignment = contentAlignment,
            state = state,
            indicator = {
                if (state.distanceFraction > 0.01f || state.isAnimating) {
                    PullToRefreshDefaults.IndicatorBox(
                        state = state,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        elevation = 0.dp,
                    ) {
                        LoadingIndicator(
                            modifier = Modifier.size(30.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            },
            content = content,
        )
    }
}
