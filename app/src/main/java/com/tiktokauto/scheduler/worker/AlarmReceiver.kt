package com.tiktokauto.scheduler.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tiktokauto.scheduler.TikTokAutoApp

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val postId = intent.getLongExtra(PostScheduler.KEY_POST_ID, -1L)
        if (postId <= 0L) return

        val app = context.applicationContext as TikTokAutoApp
        app.container.postScheduler.triggerNow(postId)
    }
}
