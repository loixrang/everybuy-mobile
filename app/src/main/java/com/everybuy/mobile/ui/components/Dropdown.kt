package com.everybuy.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.everybuy.mobile.ui.theme.rememberSystemAnimationsEnabled

/**
 * Shared trailing control for dropdown and selector fields. The chevron sits inside a tonal
 * circular container, rotates while the picker is open, and keeps a 48dp touch target with a
 * screen-reader label and expanded state.
 */
@Composable
fun DropdownChevronButton(
    expanded: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    val floatSpec: FiniteAnimationSpec<Float> = if (animationsEnabled) tween(180) else snap()
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = floatSpec,
        label = "dropdownChevronRotation",
    )

    val scheme = MaterialTheme.colorScheme
    val containerTarget = when {
        !enabled -> scheme.surfaceContainerHighest.copy(alpha = 0.55f)
        expanded -> scheme.primaryContainer
        else -> scheme.secondaryContainer
    }
    val contentTarget = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
        expanded -> scheme.onPrimaryContainer
        else -> scheme.onSecondaryContainer
    }
    val colorSpec: AnimationSpec<Color> = if (animationsEnabled) tween(180) else snap()
    val containerColor by animateColorAsState(
        targetValue = containerTarget,
        animationSpec = colorSpec,
        label = "dropdownChevronContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = contentTarget,
        animationSpec = colorSpec,
        label = "dropdownChevronContent",
    )
    val stateLabel = if (expanded) "Expanded" else "Collapsed"

    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(48.dp)
            .semantics {
                this.contentDescription = contentDescription
                stateDescription = stateLabel
            },
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = rotation },
                )
            }
        }
    }
}
