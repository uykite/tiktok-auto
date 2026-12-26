package com.tiktokauto.scheduler.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tiktokauto.scheduler.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tiktok_auto_settings")

data class AppSettings(
    val tiktokClientKey: String = "",
    val tiktokClientSecret: String = "",
    val tiktokRedirectUri: String = "https://uykite.github.io/tiktok-auto/callback.html",
    val telegramBotToken: String = BuildConfig.DEFAULT_TELEGRAM_BOT_TOKEN,
    val telegramChatId: String = "",
    val dryRunMode: Boolean = true,
    val pendingOAuthState: String = ""
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val TIKTOK_CLIENT_KEY = stringPreferencesKey("tiktok_client_key")
        val TIKTOK_CLIENT_SECRET = stringPreferencesKey("tiktok_client_secret")
        val TIKTOK_REDIRECT_URI = stringPreferencesKey("tiktok_redirect_uri")
        val TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        val DRY_RUN_MODE = booleanPreferencesKey("dry_run_mode")
        val PENDING_OAUTH_STATE = stringPreferencesKey("pending_oauth_state")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val storedBotToken = prefs[Keys.TELEGRAM_BOT_TOKEN]
        AppSettings(
            tiktokClientKey = prefs[Keys.TIKTOK_CLIENT_KEY].orEmpty(),
            tiktokClientSecret = prefs[Keys.TIKTOK_CLIENT_SECRET].orEmpty(),
            tiktokRedirectUri = prefs[Keys.TIKTOK_REDIRECT_URI]
                ?: "https://uykite.github.io/tiktok-auto/callback.html",
            telegramBotToken = if (storedBotToken.isNullOrBlank()) {
                BuildConfig.DEFAULT_TELEGRAM_BOT_TOKEN
            } else {
                storedBotToken
            },
            telegramChatId = prefs[Keys.TELEGRAM_CHAT_ID].orEmpty(),
            dryRunMode = prefs[Keys.DRY_RUN_MODE] ?: true,
            pendingOAuthState = prefs[Keys.PENDING_OAUTH_STATE].orEmpty()
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun updateDryRunMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DRY_RUN_MODE] = enabled }
    }

    suspend fun updateTelegramSettings(botToken: String, chatId: String) {
        context.dataStore.edit {
            it[Keys.TELEGRAM_BOT_TOKEN] = botToken.trim()
            it[Keys.TELEGRAM_CHAT_ID] = chatId.trim()
        }
    }

    suspend fun updateTikTokSettings(clientKey: String, clientSecret: String, redirectUri: String) {
        context.dataStore.edit {
            it[Keys.TIKTOK_CLIENT_KEY] = clientKey.trim()
            it[Keys.TIKTOK_CLIENT_SECRET] = clientSecret.trim()
            it[Keys.TIKTOK_REDIRECT_URI] = redirectUri.trim()
        }
    }

    suspend fun setPendingOAuthState(state: String) {
        context.dataStore.edit { it[Keys.PENDING_OAUTH_STATE] = state }
    }
}
