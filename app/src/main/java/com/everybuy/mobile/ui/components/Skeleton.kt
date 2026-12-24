package com.everybuy.mobile.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.everybuy.mobile.ui.theme.systemAnimationsEnabled

private val LocalSkeletonBrush = staticCompositionLocalOf<Brush?> { null }

@Composable
private fun rememberSkeletonBrush(): Brush {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    if (!remember { systemAnimationsEnabled() }) {
        return remember(base) { Brush.linearGradient(listOf(base, base)) }
    }
    val transition = rememberInfiniteTransition(label = "skeleton-shimmer")
    val x by transition.animateFloat(
        initialValue = -360f,
        targetValue = 1280f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeleton-x",
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(x, 0f),
        end = Offset(x + 280f, 160f),
    )
}

/** Shared shimmer for a group of skeleton placeholders. Respects reduced motion. */
@Composable
fun SkeletonGroup(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val brush = rememberSkeletonBrush()
    CompositionLocalProvider(LocalSkeletonBrush provides brush) {
        Box(modifier) { content() }
    }
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
) {
    val brush = LocalSkeletonBrush.current ?: Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
    )
    Box(modifier.background(brush = brush, shape = shape))
}

@Composable
fun SkeletonLine(
    modifier: Modifier = Modifier,
    width: Dp? = null,
    height: Dp = 12.dp,
) {
    val sized = if (width == null) modifier.fillMaxWidth() else modifier.width(width)
    SkeletonBox(
        modifier = sized.height(height),
        shape = RoundedCornerShape(50),
    )
}

@Composable
fun SkeletonSearchBar(modifier: Modifier = Modifier) {
    SkeletonBox(
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = MaterialTheme.shapes.extraLarge,
    )
}

@Composable
fun SkeletonChipRow(modifier: Modifier = Modifier, count: Int = 3) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) { index ->
            SkeletonBox(
                modifier = Modifier
                    .height(32.dp)
                    .width(if (index == 0) 68.dp else 84.dp),
                shape = MaterialTheme.shapes.small,
            )
        }
    }
}

@Composable
fun SkeletonStatCard(
    modifier: Modifier = Modifier,
    tall: Boolean = false,
) {
    TonalCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (tall) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (tall) 10.dp else 8.dp),
        ) {
            SkeletonLine(width = 72.dp, height = 12.dp)
            SkeletonLine(width = 148.dp, height = if (tall) 30.dp else 26.dp)
            SkeletonLine(width = 104.dp, height = 11.dp)
        }
    }
}

@Composable
fun SkeletonListRow(
    modifier: Modifier = Modifier,
    lines: Int = 3,
    showBadge: Boolean = true,
) {
    TonalCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SkeletonLine(width = 156.dp, height = 15.dp)
                SkeletonLine(width = 224.dp, height = 11.dp)
                if (lines >= 3) SkeletonLine(width = 118.dp, height = 11.dp)
            }
            if (showBadge) {
                SkeletonBox(
                    modifier = Modifier.width(68.dp).height(24.dp),
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
fun SkeletonSectionHeader(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SkeletonLine(width = 132.dp, height = 17.dp)
        SkeletonLine(width = 210.dp, height = 11.dp)
    }
}

@Composable
fun SkeletonStatColumn(count: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) { SkeletonStatCard() }
    }
}

@Composable
fun SkeletonAdaptiveStatTiles(count: Int, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= 612.dp && count > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                var remaining = count
                while (remaining > 0) {
                    val rowCount = minOf(2, remaining)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(rowCount) {
                            SkeletonStatCard(Modifier.weight(1f))
                        }
                    }
                    remaining -= rowCount
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(count) { SkeletonStatCard() }
            }
        }
    }
}

/** Cold-load skeleton matching the padded, search-first list screens. */
@Composable
fun SkeletonListPane(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    statCards: Int = 0,
    adaptiveStats: Boolean = false,
    showSearch: Boolean = true,
    showChips: Boolean = true,
    showSectionHeader: Boolean = true,
    rows: Int = 5,
    rowLines: Int = 3,
    showBadge: Boolean = true,
) {
    SkeletonGroup(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (statCards > 0) {
                item(key = "skeleton-stats") {
                    if (adaptiveStats) {
                        SkeletonAdaptiveStatTiles(statCards)
                    } else {
                        SkeletonStatColumn(statCards)
                    }
                }
            }
            if (showSearch) {
                item(key = "skeleton-search") { SkeletonSearchBar() }
            }
            if (showChips) {
                item(key = "skeleton-chips") { SkeletonChipRow() }
            }
            if (showSectionHeader) {
                item(key = "skeleton-header") { SkeletonSectionHeader() }
            }
            items(rows) { index ->
                SkeletonListRow(
                    modifier = Modifier.animateItem(),
                    lines = rowLines,
                    showBadge = showBadge,
                )
            }
        }
    }
}

/** Shimmer placeholder for a card block inside an existing scroll container. */
@Composable
fun SkeletonCardBlock(
    modifier: Modifier = Modifier,
    lines: Int = 3,
) {
    SkeletonGroup(modifier.fillMaxWidth()) {
        TonalCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkeletonLine(width = 148.dp, height = 16.dp)
                repeat(lines - 1) { index ->
                    SkeletonLine(width = if (index % 2 == 0) 220.dp else 164.dp, height = 12.dp)
                }
            }
        }
    }
}

/** Skeleton for read-only detail screens (product, sale, customer, movement, stocktake). */
@Composable
fun SkeletonDetailPane(
    modifier: Modifier = Modifier,
    hero: Boolean = true,
    rows: Int = 4,
    rowLines: Int = 2,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
) {
    SkeletonGroup(Modifier.fillMaxSize()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SkeletonLine(width = 190.dp, height = 22.dp)
                SkeletonLine(width = 240.dp, height = 12.dp)
                if (hero) {
                    SkeletonStatCard(tall = true)
                }
                SkeletonLine(width = 144.dp, height = 17.dp)
                repeat(rows) {
                    SkeletonCardBlock(lines = rowLines)
                }
            }
        }
    }
}

/** Skeleton for edit/create forms and multi-field setup screens. */
@Composable
fun SkeletonFormPane(
    modifier: Modifier = Modifier,
    fields: Int = 5,
    showButton: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
) {
    SkeletonGroup(Modifier.fillMaxSize()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SkeletonLine(width = 260.dp, height = 12.dp)
                repeat(fields) { index ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonLine(width = if (index % 2 == 0) 96.dp else 124.dp, height = 11.dp)
                        SkeletonBox(
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = MaterialTheme.shapes.large,
                        )
                    }
                }
                if (showButton) {
                    Spacer(Modifier.height(4.dp))
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                }
            }
        }
    }
}
