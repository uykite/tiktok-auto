package com.tiktokauto.scheduler.network

object TelegramMessageFormatter {

    fun combineCopyText(caption: String, hashtags: String): String {
        val cleanCaption = caption.trim()
        val cleanTags = hashtags.trim()
        return when {
            cleanCaption.isEmpty() && cleanTags.isEmpty() -> ""
            cleanCaption.isEmpty() -> cleanTags
            cleanTags.isEmpty() -> cleanCaption
            else -> "$cleanCaption\n\n$cleanTags"
        }
    }

    fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }

    fun formatSuccessMessage(
        accountName: String,
        groupTag: String,
        caption: String,
        hashtags: String,
        soundNote: String,
        fileName: String,
        isDryRun: Boolean
    ): String {
        val header = if (isDryRun) {
            "🧪 <b>[ТЕСТ] Видео готово к публикации!</b>"
        } else {
            "✅ <b>Видео отправлено в черновики TikTok!</b>"
        }

        val normalizedAccount = if (accountName.startsWith("@")) accountName else "@$accountName"
        val sb = StringBuilder()
        sb.appendLine(header)
        sb.appendLine()
        sb.append("👤 <b>Аккаунт:</b> ").append(escapeHtml(normalizedAccount))
        if (groupTag.isNotBlank()) {
            sb.append(" (").append(escapeHtml(groupTag.trim())).append(")")
        }
        sb.appendLine()

        if (fileName.isNotBlank()) {
            sb.append("🎬 <b>Файл:</b> ").appendLine(escapeHtml(fileName))
        }

        if (soundNote.isNotBlank()) {
            sb.append("🎵 <b>Звук:</b> ").appendLine(escapeHtml(soundNote.trim()))
        }

        val copyText = combineCopyText(caption, hashtags)
        if (copyText.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("📋 <b>Описание + хэштеги</b> (тапни, чтобы скопировать):")
            sb.append("<pre>").append(escapeHtml(copyText)).append("</pre>")
        }

        return sb.toString().trim()
    }

    fun formatErrorMessage(
        accountName: String,
        groupTag: String,
        fileName: String,
        errorMessage: String
    ): String {
        val normalizedAccount = if (accountName.startsWith("@")) accountName else "@$accountName"
        val sb = StringBuilder()
        sb.appendLine("❌ <b>Ошибка отправки в TikTok</b>")
        sb.appendLine()
        sb.append("👤 <b>Аккаунт:</b> ").append(escapeHtml(normalizedAccount))
        if (groupTag.isNotBlank()) {
            sb.append(" (").append(escapeHtml(groupTag.trim())).append(")")
        }
        sb.appendLine()
        if (fileName.isNotBlank()) {
            sb.append("🎬 <b>Файл:</b> ").appendLine(escapeHtml(fileName))
        }
        sb.append("⚠️ <b>Причина:</b> ").append(escapeHtml(errorMessage.ifBlank { "Неизвестная ошибка" }))
        return sb.toString().trim()
    }
}
