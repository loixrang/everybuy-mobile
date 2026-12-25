package com.everybuy.mobile.ui.components

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.everybuy.mobile.core.util.matchesSearch
import com.everybuy.mobile.ui.theme.rememberSystemAnimationsEnabled

/**
 * Visual-only trailing indicator for dropdown fields. It sits inside a subtle tonal circle and
 * rotates while the menu is open; the surrounding field owns the single tap target and ripple.
 */
@Composable
fun DropdownChevronIndicator(
    expanded: Boolean,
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

    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center,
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

/**
 * Shared full-field dropdown/selector built on Material 3 ExposedDropdownMenuBox.
 *
 * The single clickable layer is clipped to the field's rounded shape, so its press/focus/hover
 * ripple stays inside the outline and never covers the floating label or supporting text. The
 * supporting text is rendered outside the field, and the chevron is visual-only so tapping the
 * chevron, label, value, or empty space runs the same full-field interaction.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> EverybuyDropdownField(
    label: String,
    placeholder: String,
    options: List<SheetSelectOption<T>>,
    selected: T?,
    onSelect: (T?) -> Unit,
    modifier: Modifier = Modifier,
    searchable: Boolean = false,
    searchPlaceholder: String = "Search",
    emptyMessage: String = "No match.",
    enabled: Boolean = true,
    error: String? = null,
    supportingText: String? = null,
    supportingTextColor: Color? = null,
    footerActionLabel: String? = null,
    onFooterAction: (() -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var lastDismissTimeMs by remember { mutableLongStateOf(0L) }
    var suppressNextClick by remember { mutableStateOf(false) }
    val currentExpanded by rememberUpdatedState(expanded)
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(enabled, expanded) {
        if (!enabled) expanded = false
        if (!enabled || !expanded) query = ""
    }

    val selectedOption = options.firstOrNull { it.value == selected }
    val valueLabel = selectedOption?.label ?: placeholder
    val isPlaceholder = selectedOption == null
    val filtered by remember(options, query, searchable) {
        derivedStateOf {
            if (!searchable || query.isBlank()) options
            else options.filter { matchesSearch("${it.label} ${it.sublabel.orEmpty()}", query) }
        }
    }

    val shape = MaterialTheme.shapes.large
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    val justDismissed =
                        lastDismissTimeMs > 0L &&
                            SystemClock.uptimeMillis() - lastDismissTimeMs < 200L
                    suppressNextClick = currentExpanded || justDismissed
                }
                is PressInteraction.Cancel -> suppressNextClick = false
            }
        }
    }

    val borderColor = when {
        error != null -> scheme.error
        expanded || focused -> scheme.primary
        !enabled -> scheme.onSurface.copy(alpha = 0.12f)
        else -> scheme.outline
    }
    val labelColor = when {
        error != null -> scheme.error
        expanded || focused -> scheme.primary
        !enabled -> scheme.onSurface.copy(alpha = 0.38f)
        else -> scheme.onSurfaceVariant
    }
    val valueColor = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.38f)
        isPlaceholder -> scheme.onSurfaceVariant
        else -> scheme.onSurface
    }
    val support = error ?: supportingText
    val supportColor = when {
        error != null -> scheme.error
        !enabled -> scheme.onSurface.copy(alpha = 0.38f)
        else -> supportingTextColor ?: scheme.onSurfaceVariant
    }

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = false),
            ) {
                OutlinedTextField(
                    value = valueLabel,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                    enabled = false,
                    readOnly = true,
                    singleLine = true,
                    label = { Text(label) },
                    isError = error != null,
                    trailingIcon = {
                        DropdownChevronIndicator(expanded = expanded, enabled = enabled)
                    },
                    shape = shape,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = valueColor,
                        disabledContainerColor = Color.Transparent,
                        disabledBorderColor = borderColor,
                        disabledLabelColor = labelColor,
                        disabledPlaceholderColor = scheme.onSurfaceVariant,
                        disabledTrailingIconColor = scheme.onSurfaceVariant,
                        disabledSupportingTextColor = scheme.onSurfaceVariant,
                    ),
                )
                val stateLabel = buildString {
                    append(valueLabel)
                    append(", ")
                    append(if (expanded) "Expanded" else "Collapsed")
                    if (error != null) {
                        append(", ")
                        append(error)
                    }
                }
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            enabled = enabled,
                            role = Role.DropdownList,
                            onClickLabel = if (expanded) "Collapse $label" else "Expand $label",
                            onClick = {
                                if (suppressNextClick) {
                                    suppressNextClick = false
                                    keyboard?.hide()
                                    focusManager.clearFocus()
                                    return@clickable
                                }
                                val nextExpanded = !expanded
                                expanded = nextExpanded
                                if (!nextExpanded) {
                                    keyboard?.hide()
                                    focusManager.clearFocus()
                                }
                            },
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = label
                            stateDescription = stateLabel
                        },
                )
                DropdownMenu(
                    expanded = expanded && enabled,
                    onDismissRequest = {
                        lastDismissTimeMs = SystemClock.uptimeMillis()
                        expanded = false
                    },
                    modifier = Modifier.exposedDropdownSize(matchAnchorWidth = true),
                    properties = PopupProperties(
                        focusable = true,
                        dismissOnBackPress = true,
                        dismissOnClickOutside = true,
                    ),
                    shape = MaterialTheme.shapes.large,
                    containerColor = scheme.surfaceContainer,
                    tonalElevation = 3.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    val popupFocusManager = LocalFocusManager.current
                    if (searchable) {
                        ExpressiveSearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = searchPlaceholder,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                            onSearch = {
                                keyboard?.hide()
                                popupFocusManager.clearFocus()
                            },
                        )
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            text = emptyMessage,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        )
                    } else {
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            filtered.forEach { option ->
                                key(option.key) {
                                    SheetSelectRow(
                                        label = option.label,
                                        sublabel = option.sublabel,
                                        sublabelColor = option.sublabelColor,
                                        selected = option.value == selected,
                                        leadingContent = option.leadingContent,
                                        onClick = {
                                            onSelect(option.value)
                                            expanded = false
                                            keyboard?.hide()
                                            popupFocusManager.clearFocus()
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (footerActionLabel != null && onFooterAction != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = scheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        TextButton(
                            onClick = {
                                expanded = false
                                keyboard?.hide()
                                popupFocusManager.clearFocus()
                                onFooterAction()
                            },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text(
                                text = footerActionLabel,
                                modifier = Modifier.padding(start = 8.dp),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            if (support != null) {
                Text(
                    text = support,
                    style = MaterialTheme.typography.bodySmall,
                    color = supportColor,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
                )
            }
        }
    }
}
