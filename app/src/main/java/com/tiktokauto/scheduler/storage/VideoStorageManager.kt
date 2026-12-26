package com.tiktokauto.scheduler.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

data class CopiedVideoInfo(
    val localPath: String,
    val displayName: String,
    val sizeBytes: Long
)

class VideoStorageManager(private val context: Context) {

    private val videosDir: File
        get() = File(context.filesDir, "scheduled_videos").apply {
            if (!exists()) mkdirs()
        }

    suspend fun copyVideoFromUri(uri: Uri): CopiedVideoInfo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(uri) ?: "video_${System.currentTimeMillis()}.mp4"
        val safeExtension = displayName.substringAfterLast('.', "mp4")
            .lowercase()
            .takeIf { it in setOf("mp4", "mov", "webm") } ?: "mp4"

        val destFile = File(videosDir, "vid_${UUID.randomUUID()}.$safeExtension")
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: throw IOException("Не удалось открыть выбранный видеофайл")

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                throw IOException("Скопированный видеофайл пуст")
            }

            CopiedVideoInfo(
                localPath = destFile.absolutePath,
                displayName = displayName,
                sizeBytes = destFile.length()
            )
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            throw e
        }
    }

    fun deleteVideoFile(path: String): Boolean {
        if (path.isBlank()) return false
        return runCatching {
            val file = File(path)
            if (file.exists()) file.delete() else true
        }.getOrDefault(false)
    }

    suspend fun cleanupOrphanedFiles(activePaths: Set<String>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        videosDir.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in activePaths) {
                if (file.delete()) deleted++
            }
        }
        deleted
    }

    suspend fun calculateUsedBytes(): Long = withContext(Dispatchers.IO) {
        videosDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
    }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
