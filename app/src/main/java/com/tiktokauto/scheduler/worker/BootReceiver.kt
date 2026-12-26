package com.tiktokauto.scheduler.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tiktokauto.scheduler.TikTokAutoApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
        if (intent.action !in validActions) return

        val pendingResult = goAsync()
        val app = context.applicationContext as TikTokAutoApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.postScheduler.rescheduleAllPending()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
