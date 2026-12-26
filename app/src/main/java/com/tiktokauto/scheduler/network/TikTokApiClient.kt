package com.tiktokauto.scheduler.network

import com.tiktokauto.scheduler.domain.TikTokChunkMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

data class TikTokTokenResponse(
    val openId: String,
    val accessToken: String,
    val refreshToken: String,
    val accessTokenExpiresAt: Long,
    val refreshTokenExpiresAt: Long
)

data class TikTokUserInfo(
    val openId: String,
    val displayName: String,
    val avatarUrl: String
)

class TikTokApiException(
    val code: String,
    override val message: String,
    val retryable: Boolean = false
) : IOException(message)

class TikTokApiClient(
    private val httpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()
    private val mp4MediaType = "video/mp4".toMediaType()

    fun buildAuthorizeUrl(
        clientKey: String,
        redirectUri: String,
        state: String
    ): String {
        return "https://www.tiktok.com/v2/auth/authorize/".toHttpUrl().newBuilder()
            .addQueryParameter("client_key", clientKey.trim())
            .addQueryParameter("scope", "user.info.basic,video.upload")
            .addQueryParameter("response_type", "code")
            .addQueryParameter("redirect_uri", redirectUri.trim())
            .addQueryParameter("state", state)
            .build()
            .toString()
    }

    suspend fun exchangeCodeForTokens(
        clientKey: String,
        clientSecret: String,
        code: String,
        redirectUri: String
    ): TikTokTokenResponse = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("client_key", clientKey.trim())
            .add("client_secret", clientSecret.trim())
            .add("code", code)
            .add("grant_type", "authorization_code")
            .add("redirect_uri", redirectUri.trim())
            .build()

        executeTokenRequest(body)
    }

    suspend fun refreshAccessToken(
        clientKey: String,
        clientSecret: String,
        refreshToken: String
    ): TikTokTokenResponse = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("client_key", clientKey.trim())
            .add("client_secret", clientSecret.trim())
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()

        executeTokenRequest(body)
    }

    private fun executeTokenRequest(formBody: FormBody): TikTokTokenResponse {
        val request = Request.Builder()
            .url("https://open.tiktokapis.com/v2/oauth/token/")
            .post(formBody)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw TikTokApiException("invalid_json", "TikTok вернул некорректный ответ (${response.code})")

            val errorCode = root["error"]?.jsonPrimitive?.contentOrNull
            if (!errorCode.isNullOrBlank()) {
                val desc = root["error_description"]?.jsonPrimitive?.contentOrNull ?: errorCode
                throw TikTokApiException(
                    code = errorCode,
                    message = "TikTok OAuth: $desc",
                    retryable = response.code in 500..599
                )
            }

            if (!response.isSuccessful) {
                throw TikTokApiException(
                    code = "http_${response.code}",
                    message = "TikTok OAuth HTTP ${response.code}: ${raw.take(200)}",
                    retryable = response.code in 500..599 || response.code == 429
                )
            }

            val accessToken = root["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val refreshToken = root["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val openId = root["open_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val expiresIn = root["expires_in"]?.jsonPrimitive?.longOrNull ?: 86_400L
            val refreshExpiresIn = root["refresh_expires_in"]?.jsonPrimitive?.longOrNull ?: (180L * 86_400L)

            if (accessToken.isBlank()) {
                throw TikTokApiException("missing_token", "TikTok не вернул access_token")
            }

            val now = System.currentTimeMillis()
            return TikTokTokenResponse(
                openId = openId,
                accessToken = accessToken,
                refreshToken = refreshToken,
                accessTokenExpiresAt = now + expiresIn * 1000L,
                refreshTokenExpiresAt = now + refreshExpiresIn * 1000L
            )
        }
    }

    suspend fun fetchUserInfo(accessToken: String): TikTokUserInfo = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://open.tiktokapis.com/v2/user/info/?fields=open_id,avatar_url,display_name")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw TikTokApiException("invalid_json", "TikTok user/info некорректный ответ (${response.code})")

            val errObj = root["error"]?.jsonObject
            val errCode = errObj?.get("code")?.jsonPrimitive?.contentOrNull ?: "ok"
            if (errCode != "ok" || !response.isSuccessful) {
                val msg = errObj?.get("message")?.jsonPrimitive?.contentOrNull ?: raw.take(180)
                throw TikTokApiException(
                    code = errCode,
                    message = "TikTok user/info: $msg",
                    retryable = response.code in 500..599 || response.code == 429
                )
            }

            val userObj = root["data"]?.jsonObject?.get("user")?.jsonObject
                ?: throw TikTokApiException("missing_user", "TikTok не вернул профиль пользователя")

            TikTokUserInfo(
                openId = userObj["open_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                displayName = userObj["display_name"]?.jsonPrimitive?.contentOrNull ?: "TikTok аккаунт",
                avatarUrl = userObj["avatar_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
        }
    }

    suspend fun uploadVideoToInbox(
        accessToken: String,
        videoFile: File,
        onStatus: suspend (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        require(videoFile.exists() && videoFile.isFile) { "Видеофайл не найден на устройстве" }
        val totalSize = videoFile.length()
        val plan = TikTokChunkMath.plan(totalSize)

        onStatus("Инициализация загрузки...")
        val initPayload = JSONObject().apply {
            put(
                "source_info",
                JSONObject().apply {
                    put("source", "FILE_UPLOAD")
                    put("video_size", totalSize)
                    put("chunk_size", plan.chunkSize)
                    put("total_chunk_count", plan.totalChunkCount)
                }
            )
        }.toString()

        val initRequest = Request.Builder()
            .url("https://open.tiktokapis.com/v2/post/publish/inbox/video/init/")
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json; charset=UTF-8")
            .post(initPayload.toRequestBody(jsonMediaType))
            .build()

        val (publishId, uploadUrl) = httpClient.newCall(initRequest).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw TikTokApiException(
                    "invalid_json",
                    "TikTok init вернул некорректный ответ (${response.code})",
                    retryable = response.code in 500..599
                )

            val errObj = root["error"]?.jsonObject
            val errCode = errObj?.get("code")?.jsonPrimitive?.contentOrNull ?: "ok"
            if (errCode != "ok" || !response.isSuccessful) {
                val msg = errObj?.get("message")?.jsonPrimitive?.contentOrNull ?: raw.take(200)
                throw TikTokApiException(
                    code = errCode,
                    message = "TikTok init ($errCode): $msg",
                    retryable = response.code in 500..599 || response.code == 429
                )
            }

            val data = root["data"]?.jsonObject
                ?: throw TikTokApiException("missing_data", "TikTok init не вернул data")
            val pid = data["publish_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val url = data["upload_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (pid.isBlank() || url.isBlank()) {
                throw TikTokApiException("missing_upload_url", "TikTok init не вернул publish_id/upload_url")
            }
            pid to url
        }

        // Stream each chunk directly from disk without buffering whole video in RAM
        plan.ranges.forEachIndexed { index, range ->
            val isLast = index == plan.ranges.lastIndex
            onStatus("Загрузка части ${index + 1}/${plan.totalChunkCount}...")
            val length = range.last - range.first + 1L
            val chunkBody = FileSliceRequestBody(
                file = videoFile,
                offset = range.first,
                contentLengthBytes = length,
                mediaType = mp4MediaType
            )
            val putRequest = Request.Builder()
                .url(uploadUrl)
                .header("Content-Type", "video/mp4")
                .header("Content-Range", TikTokChunkMath.contentRangeHeader(range, totalSize))
                .put(chunkBody)
                .build()

            httpClient.newCall(putRequest).execute().use { response ->
                val okCodes = if (isLast) setOf(200, 201) else setOf(200, 201, 206)
                if (response.code !in okCodes) {
                    val errText = response.body?.string().orEmpty().take(200)
                    throw TikTokApiException(
                        code = "upload_${response.code}",
                        message = "Ошибка загрузки части ${index + 1}: HTTP ${response.code} $errText",
                        retryable = response.code in 500..599 || response.code == 429
                    )
                }
            }
        }

        onStatus("Обработка видео в TikTok...")
        pollPublishStatus(accessToken, publishId)
        publishId
    }

    private suspend fun pollPublishStatus(accessToken: String, publishId: String) {
        val payload = JSONObject().put("publish_id", publishId).toString()
        repeat(36) { attempt ->
            delay(if (attempt == 0) 2_500L else 5_000L)
            val request = Request.Builder()
                .url("https://open.tiktokapis.com/v2/post/publish/status/fetch/")
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json; charset=UTF-8")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            val terminal = httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code in 500..599 || response.code == 429) {
                    return@use false
                }
                val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                    ?: return@use false
                val errObj = root["error"]?.jsonObject
                val errCode = errObj?.get("code")?.jsonPrimitive?.contentOrNull ?: "ok"
                if (errCode != "ok") {
                    val msg = errObj?.get("message")?.jsonPrimitive?.contentOrNull ?: errCode
                    throw TikTokApiException(errCode, "TikTok status: $msg", retryable = false)
                }
                val data = root["data"]?.jsonObject ?: return@use false
                when (data["status"]?.jsonPrimitive?.contentOrNull.orEmpty()) {
                    "SEND_TO_INBOX_SUCCESS", "PUBLISH_COMPLETE" -> true
                    "FAILED" -> {
                        val reason = data["fail_reason"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        throw TikTokApiException(
                            code = "publish_failed",
                            message = "TikTok отклонил видео: ${reason.ifBlank { "неизвестная причина" }}",
                            retryable = false
                        )
                    }
                    else -> false
                }
            }
            if (terminal) return
        }
        // Upload succeeded and TikTok is still asynchronously finishing inbox delivery.
    }

    private class FileSliceRequestBody(
        private val file: File,
        private val offset: Long,
        private val contentLengthBytes: Long,
        private val mediaType: MediaType
    ) : RequestBody() {
        override fun contentType(): MediaType = mediaType
        override fun contentLength(): Long = contentLengthBytes

        override fun writeTo(sink: BufferedSink) {
            val buffer = ByteArray(64 * 1024)
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(offset)
                var remaining = contentLengthBytes
                while (remaining > 0L) {
                    val toRead = minOf(remaining, buffer.size.toLong()).toInt()
                    val read = raf.read(buffer, 0, toRead)
                    if (read <= 0) {
                        throw IOException("Неожиданный конец файла при чтении видео")
                    }
                    sink.write(buffer, 0, read)
                    remaining -= read
                }
            }
        }
    }
}
