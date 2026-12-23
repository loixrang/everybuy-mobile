package com.everybuy.mobile.ui.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class AppTheme { SYSTEM, LIGHT, DARK, AMOLED }

enum class AppFont { SYSTEM, POPPINS }

private val Context.themeStore by preferencesDataStore("everybuy_preferences")
private val THEME_KEY = stringPreferencesKey("theme")
private val FONT_KEY = stringPreferencesKey("font")

@Singleton class ThemePreferences @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.themeStore
    val theme = store.data.map { prefs ->
        runCatching { AppTheme.valueOf(prefs[THEME_KEY] ?: "SYSTEM") }.getOrDefault(AppTheme.SYSTEM)
    }
    val font = store.data.map { prefs ->
        runCatching { AppFont.valueOf(prefs[FONT_KEY] ?: "SYSTEM") }.getOrDefault(AppFont.SYSTEM)
    }
    suspend fun set(theme: AppTheme) { store.edit { it[THEME_KEY] = theme.name } }
    suspend fun setFont(font: AppFont) { store.edit { it[FONT_KEY] = font.name } }
}
