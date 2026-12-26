package com.tiktokauto.scheduler.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object FormatUtils {
    private val ruLocale = Locale("ru", "RU")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm", ruLocale)
    private val dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", ruLocale)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", ruLocale)

    fun formatDateTime(millis: Long): String {
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(dateTimeFormatter)
    }

    fun formatDate(epochDay: Long): String {
        return java.time.LocalDate.ofEpochDay(epochDay).format(dateFormatter)
    }

    fun formatTime(millis: Long): String {
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 МБ"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            "${DecimalFormat("#0.00").format(mb / 1024.0)} ГБ"
        } else {
            "${DecimalFormat("#0.0").format(mb)} МБ"
        }
    }

    fun copyToClipboard(context: Context, text: String, label: String = "Описание скопировано") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("TikTok Auto", text))
        Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
    }
}
