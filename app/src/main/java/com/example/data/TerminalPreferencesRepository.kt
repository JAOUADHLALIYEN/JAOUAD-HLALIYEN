package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.PromptStyle
import com.example.model.TerminalSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.terminalDataStore: DataStore<Preferences> by preferencesDataStore(name = "termai_prefs")

class TerminalPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val FONT_SIZE_SP = intPreferencesKey("font_size_sp")
        val SOFT_WRAP = booleanPreferencesKey("soft_wrap")
        val SHOW_EXTRA_KEYS = booleanPreferencesKey("show_extra_keys")
        val SHOW_TIMESTAMPS = booleanPreferencesKey("show_timestamps")
        val PROMPT_STYLE_ID = stringPreferencesKey("prompt_style_id")
        val INSTALLED_PACKAGES = stringSetPreferencesKey("installed_packages")
        val COMMAND_HISTORY = stringPreferencesKey("command_history_encoded")
    }

    private val defaultPackages = setOf("coreutils", "grep", "textutils", "hashutils", "termai-cli")
    private val historySeparator = "\u001E"

    val settingsFlow: Flow<TerminalSettings> = context.terminalDataStore.data.map { prefs ->
        val rawHistory = prefs[Keys.COMMAND_HISTORY].orEmpty()
        val history = if (rawHistory.isEmpty()) emptyList() else rawHistory.split(historySeparator).filter { it.isNotBlank() }
        TerminalSettings(
            themeId = prefs[Keys.THEME_ID] ?: "obsidian",
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 13).coerceIn(11, 18),
            softWrap = prefs[Keys.SOFT_WRAP] ?: true,
            showExtraKeys = prefs[Keys.SHOW_EXTRA_KEYS] ?: true,
            showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: false,
            promptStyleId = prefs[Keys.PROMPT_STYLE_ID] ?: PromptStyle.FULL.id,
            installedPackages = prefs[Keys.INSTALLED_PACKAGES] ?: defaultPackages,
            commandHistory = history
        )
    }

    suspend fun setTheme(themeId: String) {
        context.terminalDataStore.edit { it[Keys.THEME_ID] = themeId }
    }

    suspend fun setFontSize(sizeSp: Int) {
        context.terminalDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(11, 18) }
    }

    suspend fun setSoftWrap(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.SOFT_WRAP] = enabled }
    }

    suspend fun setShowExtraKeys(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.SHOW_EXTRA_KEYS] = enabled }
    }

    suspend fun setShowTimestamps(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.SHOW_TIMESTAMPS] = enabled }
    }

    suspend fun setPromptStyle(styleId: String) {
        context.terminalDataStore.edit { it[Keys.PROMPT_STYLE_ID] = styleId }
    }

    suspend fun addHistoryCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        context.terminalDataStore.edit { prefs ->
            val current = prefs[Keys.COMMAND_HISTORY]
                ?.split(historySeparator)
                ?.filter { it.isNotBlank() }
                ?.toMutableList()
                ?: mutableListOf()
            current.remove(trimmed)
            current.add(trimmed)
            val capped = current.takeLast(120)
            prefs[Keys.COMMAND_HISTORY] = capped.joinToString(historySeparator)
        }
    }

    suspend fun clearHistory() {
        context.terminalDataStore.edit { it[Keys.COMMAND_HISTORY] = "" }
    }

    suspend fun setInstalledPackages(packages: Set<String>) {
        context.terminalDataStore.edit { it[Keys.INSTALLED_PACKAGES] = packages }
    }
}
