package com.tiktokauto.scheduler.worker

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import com.tiktokauto.scheduler.R
import com.tiktokauto.scheduler.ui.MainActivity

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_PROGRESS = "uploads_progress"
        const val CHANNEL_RESULT = "uploads_result"
        const val EXTRA_COPY_TEXT = "extra_copy_text"
    }

    fun createChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val progress = NotificationChannel(
            CHANNEL_PROGRESS,
            "Загрузка видео",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Индикатор фоновой отправки видео в TikTok"
        }

        val result = NotificationChannel(
            CHANNEL_RESULT,
            "Статус публикаций",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Уведомления о доставке видео в черновики и ошибках"
        }

        manager.createNotificationChannel(progress)
        manager.createNotificationChannel(result)
    }

    fun buildForegroundNotification(title: String, content: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .setProgress(0, 0, true)
            .build()
    }

    fun createForegroundInfo(notificationId: Int, notification: Notification): ForegroundInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    fun showPostSentNotification(
        postId: Long,
        accountName: String,
        fullCopyText: String,
        soundNote: String,
        isDryRun: Boolean
    ) {
        if (!canPostNotifications()) return

        val openAppIntent = PendingIntent.getActivity(
            context,
            postId.toInt() + 10_000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val normalizedAccount = if (accountName.startsWith("@")) accountName else "@$accountName"
        val title = if (isDryRun) {
            "[ТЕСТ] Готово для $normalizedAccount"
        } else {
            "В черновиках TikTok: $normalizedAccount"
        }

        val bodyParts = mutableListOf<String>()
        if (soundNote.isNotBlank()) bodyParts.add("Звук: $soundNote")
        if (fullCopyText.isNotBlank()) bodyParts.add(fullCopyText)
        val body = bodyParts.joinToString("\n").ifBlank { "Открой TikTok, чтобы опубликовать ролик." }

        val builder = NotificationCompat.Builder(context, CHANNEL_RESULT)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)

        if (fullCopyText.isNotBlank()) {
            val copyIntent = Intent(context, CopyCaptionReceiver::class.java).apply {
                putExtra(EXTRA_COPY_TEXT, fullCopyText)
            }
            val copyPendingIntent = PendingIntent.getBroadcast(
                context,
                postId.toInt() + 20_000,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Скопировать описание", copyPendingIntent)
        }

        NotificationManagerCompat.from(context).notify(postId.toInt() + 5_000, builder.build())
    }

    fun showPostFailedNotification(
        postId: Long,
        accountName: String,
        errorMsg: String
    ) {
        if (!canPostNotifications()) return

        val openAppIntent = PendingIntent.getActivity(
            context,
            postId.toInt() + 30_000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val normalizedAccount = if (accountName.startsWith("@")) accountName else "@$accountName"
        val notification = NotificationCompat.Builder(context, CHANNEL_RESULT)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Ошибка отправки: $normalizedAccount")
            .setContentText(errorMsg)
            .setStyle(NotificationCompat.BigTextStyle().bigText(errorMsg))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        NotificationManagerCompat.from(context).notify(postId.toInt() + 5_000, notification)
    }

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }
}
