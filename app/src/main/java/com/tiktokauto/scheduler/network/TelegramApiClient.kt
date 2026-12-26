package com.tiktokauto.scheduler.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

data class TelegramChatInfo(
    val chatId: String,
    val label: String
)

class TelegramApiClient(
    private val httpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendHtmlMessage(
        botToken: String,
        chatId: String,
        htmlText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = botToken.trim()
            val targetChat = chatId.trim()
            require(token.isNotEmpty()) { "Не указан токен Telegram-бота" }
            require(targetChat.isNotEmpty()) { "Не указан Chat ID в Telegram" }

            val payload = JSONObject().apply {
                put("chat_id", targetChat)
                put("text", htmlText)
                put("parse_mode", "HTML")
                put("disable_web_page_preview", true)
            }.toString()

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Telegram API ${response.code}: ${extractDescription(body)}")
                }
                val root = json.parseToJsonElement(body).jsonObject
                val ok = root["ok"]?.jsonPrimitive?.booleanOrNull ?: false
                if (!ok) {
                    throw IOException("Telegram API ошибка: ${extractDescription(body)}")
                }
            }
        }
    }

    suspend fun detectLatestChat(botToken: String): Result<TelegramChatInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val token = botToken.trim()
            require(token.isNotEmpty()) { "Сначала введи токен Telegram-бота" }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$token/getUpdates?limit=25")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Telegram API ${response.code}: ${extractDescription(body)}")
                }
                val root = json.parseToJsonElement(body).jsonObject
                val ok = root["ok"]?.jsonPrimitive?.booleanOrNull ?: false
                if (!ok) {
                    throw IOException("Telegram API ошибка: ${extractDescription(body)}")
                }
                val results = root["result"]?.jsonArray.orEmpty()
                if (results.isEmpty()) {
                    throw IllegalStateException(
                        "Сообщений пока нет. Напиши /start своему боту в Telegram и попробуй ещё раз."
                    )
                }

                for (i in results.lastIndex downTo 0) {
                    val update = results[i].jsonObject
                    val chatObj = update["message"]?.jsonObject?.get("chat")?.jsonObject
                        ?: update["channel_post"]?.jsonObject?.get("chat")?.jsonObject
                        ?: update["edited_message"]?.jsonObject?.get("chat")?.jsonObject
                        ?: update["my_chat_member"]?.jsonObject?.get("chat")?.jsonObject
                    if (chatObj != null) {
                        val id = chatObj["id"]?.jsonPrimitive?.longOrNull?.toString()
                            ?: chatObj["id"]?.jsonPrimitive?.contentOrNull
                        if (!id.isNullOrBlank()) {
                            val title = chatObj["title"]?.jsonPrimitive?.contentOrNull
                            val username = chatObj["username"]?.jsonPrimitive?.contentOrNull
                            val firstName = chatObj["first_name"]?.jsonPrimitive?.contentOrNull
                            val label = when {
                                !title.isNullOrBlank() -> title
                                !username.isNullOrBlank() -> "@$username"
                                !firstName.isNullOrBlank() -> firstName
                                else -> "Chat $id"
                            }
                            return@runCatching TelegramChatInfo(chatId = id, label = label)
                        }
                    }
                }
                throw IllegalStateException("Не удалось найти чат. Отправь боту /start в Telegram.")
            }
        }
    }

    suspend fun sendTestMessage(botToken: String, chatId: String): Result<Unit> {
        val text = "🚀 <b>TikTok Auto подключён!</b>\n\n" +
            "Сюда будут приходить уведомления, когда видео улетит в черновики TikTok, " +
            "и готовое описание в удобном блоке:\n\n" +
            "<pre>Пример описания ролика — тапни, чтобы скопировать!\n\n#tiktok #реки</pre>"
        return sendHtmlMessage(botToken, chatId, text)
    }

    private fun extractDescription(body: String): String {
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            root["description"]?.jsonPrimitive?.contentOrNull ?: body.take(180)
        }.getOrDefault(body.take(180))
    }
}
