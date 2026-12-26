package com.everybuy.mobile.ui.auth

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class AppTheme { SYSTEM, LIGHT, DARK }

enum class AppFont { SYSTEM, POPPINS }

private const val LEGACY_AMOLED_THEME = "AMOLED"
private val THEME_KEY = stringPreferencesKey("theme")
private val FONT_KEY = stringPreferencesKey("font")
private val AMOLED_DARK_MODE_KEY = booleanPreferencesKey("amoled_dark_mode")

private val Context.themeStore by preferencesDataStore(
    name = "everybuy_preferences",
    produceMigrations = { listOf(LegacyAmoledThemeMigration) },
)

internal data class ThemePreferenceValues(
    val theme: AppTheme,
    val amoledDarkMode: Boolean,
)

internal fun themePreferenceValues(themeValue: String?, amoledDarkMode: Boolean?): ThemePreferenceValues {
    val legacyAmoled = themeValue == LEGACY_AMOLED_THEME
    val theme = if (legacyAmoled) {
        AppTheme.DARK
    } else {
        runCatching { AppTheme.valueOf(themeValue ?: AppTheme.SYSTEM.name) }.getOrDefault(AppTheme.SYSTEM)
    }
    return ThemePreferenceValues(theme, amoledDarkMode = legacyAmoled || amoledDarkMode == true)
}

private object LegacyAmoledThemeMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[THEME_KEY] == LEGACY_AMOLED_THEME

    override suspend fun migrate(currentData: Preferences): Preferences {
        val migrated = themePreferenceValues(currentData[THEME_KEY], currentData[AMOLED_DARK_MODE_KEY])
        return currentData.toMutablePreferences().apply {
            this[THEME_KEY] = migrated.theme.name
            this[AMOLED_DARK_MODE_KEY] = migrated.amoledDarkMode
        }
    }

    override suspend fun cleanUp() = Unit
}

@Singleton class ThemePreferences @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.themeStore
    private val values = store.data.map { prefs ->
        themePreferenceValues(prefs[THEME_KEY], prefs[AMOLED_DARK_MODE_KEY])
    }
    val theme = values.map { it.theme }
    val amoledDarkMode = values.map { it.amoledDarkMode }
    val font = store.data.map { prefs ->
        runCatching { AppFont.valueOf(prefs[FONT_KEY] ?: "SYSTEM") }.getOrDefault(AppFont.SYSTEM)
    }
    suspend fun set(theme: AppTheme) { store.edit { it[THEME_KEY] = theme.name } }
    suspend fun setAmoledDarkMode(enabled: Boolean) { store.edit { it[AMOLED_DARK_MODE_KEY] = enabled } }
    suspend fun setFont(font: AppFont) { store.edit { it[FONT_KEY] = font.name } }
}
