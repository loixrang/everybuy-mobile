package com.everybuy.mobile.ui.theme

import com.everybuy.mobile.ui.auth.AppTheme

internal enum class ThemeAppearance { LIGHT, DARK, AMOLED }

internal fun resolveThemeAppearance(
    theme: AppTheme,
    amoledDarkMode: Boolean,
    systemDark: Boolean,
): ThemeAppearance = when {
    theme == AppTheme.LIGHT -> ThemeAppearance.LIGHT
    theme == AppTheme.SYSTEM && !systemDark -> ThemeAppearance.LIGHT
    amoledDarkMode -> ThemeAppearance.AMOLED
    else -> ThemeAppearance.DARK
}
