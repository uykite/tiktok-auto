package com.tiktokauto.scheduler.worker

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

class CopyCaptionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra(NotificationHelper.EXTRA_COPY_TEXT).orEmpty()
        if (text.isBlank()) return

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("TikTok описание", text))
        Toast.makeText(context, "Описание скопировано", Toast.LENGTH_SHORT).show()
    }
}
