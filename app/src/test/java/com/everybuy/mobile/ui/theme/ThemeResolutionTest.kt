package com.everybuy.mobile.ui.theme

import com.everybuy.mobile.ui.auth.AppTheme
import com.everybuy.mobile.ui.auth.ThemePreferenceValues
import com.everybuy.mobile.ui.auth.themePreferenceValues
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeResolutionTest {
    @Test
    fun `light preference always resolves to light`() {
        assertEquals(ThemeAppearance.LIGHT, resolveThemeAppearance(AppTheme.LIGHT, amoledDarkMode = false, systemDark = false))
        assertEquals(ThemeAppearance.LIGHT, resolveThemeAppearance(AppTheme.LIGHT, amoledDarkMode = true, systemDark = true))
    }

    @Test
    fun `dark preference uses amoled only when enabled`() {
        assertEquals(ThemeAppearance.DARK, resolveThemeAppearance(AppTheme.DARK, amoledDarkMode = false, systemDark = false))
        assertEquals(ThemeAppearance.AMOLED, resolveThemeAppearance(AppTheme.DARK, amoledDarkMode = true, systemDark = false))
    }

    @Test
    fun `system preference follows light mode regardless of amoled preference`() {
        assertEquals(ThemeAppearance.LIGHT, resolveThemeAppearance(AppTheme.SYSTEM, amoledDarkMode = false, systemDark = false))
        assertEquals(ThemeAppearance.LIGHT, resolveThemeAppearance(AppTheme.SYSTEM, amoledDarkMode = true, systemDark = false))
    }

    @Test
    fun `system dark mode applies the saved amoled preference`() {
        assertEquals(ThemeAppearance.DARK, resolveThemeAppearance(AppTheme.SYSTEM, amoledDarkMode = false, systemDark = true))
        assertEquals(ThemeAppearance.AMOLED, resolveThemeAppearance(AppTheme.SYSTEM, amoledDarkMode = true, systemDark = true))
    }

    @Test
    fun `legacy amoled theme migrates to dark with amoled enabled`() {
        assertEquals(
            ThemePreferenceValues(theme = AppTheme.DARK, amoledDarkMode = true),
            themePreferenceValues(themeValue = "AMOLED", amoledDarkMode = null),
        )
    }

    @Test
    fun `saved amoled preference remains intact when light is selected`() {
        val preferences = themePreferenceValues(themeValue = "LIGHT", amoledDarkMode = true)
        assertEquals(ThemePreferenceValues(theme = AppTheme.LIGHT, amoledDarkMode = true), preferences)
        assertEquals(
            ThemeAppearance.LIGHT,
            resolveThemeAppearance(preferences.theme, preferences.amoledDarkMode, systemDark = true),
        )
    }
}
