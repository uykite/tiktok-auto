package com.tiktokauto.scheduler.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.tiktokauto.scheduler.TikTokAutoApp
import com.tiktokauto.scheduler.data.local.PostStatus
import com.tiktokauto.scheduler.network.TelegramMessageFormatter
import com.tiktokauto.scheduler.network.TikTokApiException
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException

class UploadPostWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val container = (appContext.applicationContext as TikTokAutoApp).container

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val postId = inputData.getLong(PostScheduler.KEY_POST_ID, 0L)
        val notification = container.notificationHelper.buildForegroundNotification(
            title = "TikTok Auto",
            content = "Отправка запланированного видео..."
        )
        return container.notificationHelper.createForegroundInfo(
            notificationId = (postId.toInt() and 0x7FFF) + 100,
            notification = notification
        )
    }

    override suspend fun doWork(): Result {
        val postId = inputData.getLong(PostScheduler.KEY_POST_ID, -1L)
        if (postId <= 0L) return Result.success()

        val post = container.postDao.getById(postId) ?: return Result.success()
        if (post.status == PostStatus.SENT_TO_INBOX || post.status == PostStatus.PUBLISHED_MANUAL) {
            return Result.success()
        }

        val account = container.accountDao.getById(post.accountId) ?: run {
            container.postDao.markFailed(postId, "Аккаунт удалён", post.retryCount)
            return Result.failure()
        }

        val settings = container.settingsRepository.getSettings()
        val isDryRun = settings.dryRunMode || account.isDemo

        val notifId = (postId.toInt() and 0x7FFF) + 100
        runCatching {
            val fg = container.notificationHelper.buildForegroundNotification(
                title = if (isDryRun) "Тестовая отправка" else "Отправка в TikTok",
                content = "${account.username} · ${post.originalFileName}"
            )
            setForeground(container.notificationHelper.createForegroundInfo(notifId, fg))
        }

        container.postDao.updateStatus(postId, PostStatus.UPLOADING, "", post.retryCount)

        return try {
            val publishId = if (isDryRun) {
                delay(1_500L)
                "dry_run_${System.currentTimeMillis()}"
            } else {
                val videoFile = File(post.localVideoPath)
                if (!videoFile.exists()) {
                    throw IllegalStateException("Локальный видеофайл не найден (возможно, был удалён)")
                }
                if (settings.tiktokClientKey.isBlank() || settings.tiktokClientSecret.isBlank()) {
                    throw IllegalStateException("Не заполнены Client Key / Client Secret в Настройках")
                }

                var accessToken = account.accessToken
                val expiresSoon = System.currentTimeMillis() + 10 * 60_000L >= account.accessTokenExpiresAt
                if (accessToken.isBlank() || expiresSoon) {
                    if (account.refreshToken.isBlank()) {
                        throw IllegalStateException("Токен аккаунта истёк — переподключи TikTok OAuth")
                    }
                    val refreshed = container.tikTokApiClient.refreshAccessToken(
                        clientKey = settings.tiktokClientKey,
                        clientSecret = settings.tiktokClientSecret,
                        refreshToken = account.refreshToken
                    )
                    accessToken = refreshed.accessToken
                    container.accountDao.updateTokens(
                        id = account.id,
                        accessToken = refreshed.accessToken,
                        refreshToken = refreshed.refreshToken.ifBlank { account.refreshToken },
                        accessExp = refreshed.accessTokenExpiresAt,
                        refreshExp = refreshed.refreshTokenExpiresAt
                    )
                }

                container.tikTokApiClient.uploadVideoToInbox(
                    accessToken = accessToken,
                    videoFile = videoFile,
                    onStatus = { statusText ->
                        if (statusText.contains("Обработка")) {
                            container.postDao.updateStatus(postId, PostStatus.PROCESSING, "", post.retryCount)
                        }
                        runCatching {
                            val fg = container.notificationHelper.buildForegroundNotification(
                                title = "Отправка в TikTok · ${account.username}",
                                content = statusText
                            )
                            setForeground(container.notificationHelper.createForegroundInfo(notifId, fg))
                        }
                    }
                )
            }

            // Auto-delete local copy right after successful delivery
            val deleted = container.videoStorageManager.deleteVideoFile(post.localVideoPath)
            container.postDao.markSentAndDeleted(
                id = postId,
                publishId = publishId,
                videoDeleted = deleted,
                sentAt = System.currentTimeMillis()
            )

            val fullCopyText = TelegramMessageFormatter.combineCopyText(post.caption, post.hashtags)
            if (settings.telegramBotToken.isNotBlank() && settings.telegramChatId.isNotBlank()) {
                val html = TelegramMessageFormatter.formatSuccessMessage(
                    accountName = account.username,
                    groupTag = account.groupTag,
                    caption = post.caption,
                    hashtags = post.hashtags,
                    soundNote = post.soundNote,
                    fileName = post.originalFileName,
                    isDryRun = isDryRun
                )
                container.telegramApiClient.sendHtmlMessage(
                    botToken = settings.telegramBotToken,
                    chatId = settings.telegramChatId,
                    htmlText = html
                )
            }

            container.notificationHelper.showPostSentNotification(
                postId = postId,
                accountName = account.username,
                fullCopyText = fullCopyText,
                soundNote = post.soundNote,
                isDryRun = isDryRun
            )

            Result.success()
        } catch (e: Exception) {
            val isRetryable = when (e) {
                is TikTokApiException -> e.retryable
                is IOException -> true
                else -> false
            }
            val nextRetry = post.retryCount + 1
            val message = e.message ?: "Неизвестная ошибка"

            if (isRetryable && runAttemptCount < 4) {
                container.postDao.updateStatus(
                    id = postId,
                    status = PostStatus.SCHEDULED,
                    lastError = "Повтор #$nextRetry: $message",
                    retryCount = nextRetry
                )
                Result.retry()
            } else {
                container.postDao.markFailed(postId, message, nextRetry)
                if (settings.telegramBotToken.isNotBlank() && settings.telegramChatId.isNotBlank()) {
                    val html = TelegramMessageFormatter.formatErrorMessage(
                        accountName = account.username,
                        groupTag = account.groupTag,
                        fileName = post.originalFileName,
                        errorMessage = message
                    )
                    container.telegramApiClient.sendHtmlMessage(
                        botToken = settings.telegramBotToken,
                        chatId = settings.telegramChatId,
                        htmlText = html
                    )
                }
                container.notificationHelper.showPostFailedNotification(
                    postId = postId,
                    accountName = account.username,
                    errorMsg = message
                )
                Result.failure()
            }
        }
    }
}
