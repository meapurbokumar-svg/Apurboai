package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apurboDataStore: DataStore<Preferences> by preferencesDataStore(name = "apurbo_prefs")

enum class AiResponseMode(val label: String, val subtitle: String) {
    SMART(
        label = "Smart",
        subtitle = "Best reasoning, coding & photo analysis with fast fallback"
    ),
    FAST(
        label = "Fast",
        subtitle = "Instant lightweight replies for quick everyday chats"
    )
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: AccentTheme = AccentTheme.OCEAN,
    val aiResponseMode: AiResponseMode = AiResponseMode.SMART,
    val showTimestamps: Boolean = false
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val AI_MODE = stringPreferencesKey("ai_mode")
        val SHOW_TIMESTAMPS = booleanPreferencesKey("show_timestamps")
    }

    val preferencesFlow: Flow<UserPreferences> = context.apurboDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.firstOrNull { it.name == name }
        } ?: ThemeMode.DARK

        val accentTheme = prefs[Keys.ACCENT_THEME]?.let { name ->
            AccentTheme.entries.firstOrNull { it.name == name }
        } ?: AccentTheme.OCEAN

        val aiMode = prefs[Keys.AI_MODE]?.let { name ->
            AiResponseMode.entries.firstOrNull { it.name == name }
        } ?: AiResponseMode.SMART

        UserPreferences(
            themeMode = themeMode,
            accentTheme = accentTheme,
            aiResponseMode = aiMode,
            showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.apurboDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentTheme(accent: AccentTheme) {
        context.apurboDataStore.edit { it[Keys.ACCENT_THEME] = accent.name }
    }

    suspend fun setAiResponseMode(mode: AiResponseMode) {
        context.apurboDataStore.edit { it[Keys.AI_MODE] = mode.name }
    }

    suspend fun setShowTimestamps(show: Boolean) {
        context.apurboDataStore.edit { it[Keys.SHOW_TIMESTAMPS] = show }
    }
}
