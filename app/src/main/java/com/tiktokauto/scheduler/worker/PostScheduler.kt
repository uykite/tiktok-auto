package com.tiktokauto.scheduler.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.tiktokauto.scheduler.data.local.ScheduledPostDao
import java.util.concurrent.TimeUnit

class PostScheduler(
    private val context: Context,
    private val postDao: ScheduledPostDao
) {
    companion object {
        const val KEY_POST_ID = "post_id"
        fun uniqueWorkName(postId: Long) = "upload_post_$postId"
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val workManager = WorkManager.getInstance(context)

    fun schedule(postId: Long, scheduledAtMillis: Long) {
        val triggerAt = maxOf(scheduledAtMillis, System.currentTimeMillis() + 5_000L)
        val delayMs = (triggerAt - System.currentTimeMillis()).coerceAtLeast(0L)

        // Exact alarm triggers promptly even during Doze mode
        val pendingIntent = alarmPendingIntent(postId)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        }

        // Backup WorkManager job ensures upload runs with network connectivity
        val request = OneTimeWorkRequestBuilder<UploadPostWorker>()
            .setInputData(Data.Builder().putLong(KEY_POST_ID, postId).build())
            .setInitialDelay(delayMs + 3_000L, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(postId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun triggerNow(postId: Long) {
        cancelAlarmOnly(postId)
        val request = OneTimeWorkRequestBuilder<UploadPostWorker>()
            .setInputData(Data.Builder().putLong(KEY_POST_ID, postId).build())
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(postId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(postId: Long) {
        cancelAlarmOnly(postId)
        workManager.cancelUniqueWork(uniqueWorkName(postId))
    }

    suspend fun rescheduleAllPending() {
        val pending = postDao.getScheduledPosts()
        pending.forEach { post ->
            schedule(post.id, post.scheduledAtMillis)
        }
    }

    private fun cancelAlarmOnly(postId: Long) {
        alarmManager.cancel(alarmPendingIntent(postId))
    }

    private fun alarmPendingIntent(postId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(KEY_POST_ID, postId)
        }
        return PendingIntent.getBroadcast(
            context,
            postId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
