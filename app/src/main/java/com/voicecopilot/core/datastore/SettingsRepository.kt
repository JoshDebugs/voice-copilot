package com.voicecopilot.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * Persists user settings. For now that's just the Deepgram API key.
 *
 * NOTE: stored in a plain Preferences DataStore — acceptable for a personal,
 * single-device prototype. Hardening to an encrypted store (Tink/Jetpack Security)
 * is tracked as a later task.
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /** Deepgram (speech-to-text) key. */
    val apiKey: Flow<String> = context.settingsDataStore.data
        .map { prefs -> prefs[API_KEY] ?: "" }

    suspend fun setApiKey(value: String) {
        context.settingsDataStore.edit { prefs -> prefs[API_KEY] = value.trim() }
    }

    /** Gemini (reasoning / memory) key. */
    val geminiApiKey: Flow<String> = context.settingsDataStore.data
        .map { prefs -> prefs[GEMINI_KEY] ?: "" }

    suspend fun setGeminiApiKey(value: String) {
        context.settingsDataStore.edit { prefs -> prefs[GEMINI_KEY] = value.trim() }
    }

    /** Active coaching lens for the reasoning engine (a [CoachMode] name). */
    val coachMode: Flow<String> = context.settingsDataStore.data
        .map { prefs -> prefs[COACH_MODE] ?: "" }

    suspend fun setCoachMode(value: String) {
        context.settingsDataStore.edit { prefs -> prefs[COACH_MODE] = value.trim() }
    }

    /** Whether first-run onboarding has been completed. */
    val onboarded: Flow<Boolean> = context.settingsDataStore.data
        .map { prefs -> prefs[ONBOARDED] ?: false }

    suspend fun setOnboarded(value: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[ONBOARDED] = value }
    }

    /** OpenRouter (reasoning) key — when set it's preferred over Gemini, with higher rate limits. */
    val openRouterApiKey: Flow<String> = context.settingsDataStore.data
        .map { prefs -> prefs[OPENROUTER_KEY] ?: "" }

    suspend fun setOpenRouterApiKey(value: String) {
        context.settingsDataStore.edit { prefs -> prefs[OPENROUTER_KEY] = value.trim() }
    }

    /** OpenRouter model id (e.g. "openai/gpt-4o-mini"); blank → provider default. */
    val openRouterModel: Flow<String> = context.settingsDataStore.data
        .map { prefs -> prefs[OPENROUTER_MODEL] ?: "" }

    suspend fun setOpenRouterModel(value: String) {
        context.settingsDataStore.edit { prefs -> prefs[OPENROUTER_MODEL] = value.trim() }
    }

    private companion object {
        val API_KEY = stringPreferencesKey("deepgram_api_key")
        val GEMINI_KEY = stringPreferencesKey("gemini_api_key")
        val COACH_MODE = stringPreferencesKey("coach_mode")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val OPENROUTER_KEY = stringPreferencesKey("openrouter_api_key")
        val OPENROUTER_MODEL = stringPreferencesKey("openrouter_model")
    }
}
