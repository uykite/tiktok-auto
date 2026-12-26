package com.tiktokauto.scheduler.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tiktokauto.scheduler.data.local.PostStatus
import com.tiktokauto.scheduler.data.local.PostWithAccount
import com.tiktokauto.scheduler.data.local.ScheduledPostEntity
import com.tiktokauto.scheduler.data.local.TikTokAccountEntity
import com.tiktokauto.scheduler.network.TelegramMessageFormatter
import com.tiktokauto.scheduler.ui.FormatUtils
import com.tiktokauto.scheduler.ui.theme.CardDark
import com.tiktokauto.scheduler.ui.theme.CardElevated
import com.tiktokauto.scheduler.ui.theme.ErrorRed
import com.tiktokauto.scheduler.ui.theme.SuccessGreen
import com.tiktokauto.scheduler.ui.theme.TextSecondary
import com.tiktokauto.scheduler.ui.theme.TikTokCyan
import com.tiktokauto.scheduler.ui.theme.TikTokRed
import com.tiktokauto.scheduler.ui.theme.WarningAmber
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private enum class QueueFilter(val label: String) {
    ALL("Все"),
    SCHEDULED("В плане"),
    SENT("В черновиках"),
    FAILED("Ошибки"),
    PUBLISHED("Опубликованы")
}

@Composable
fun QueueScreen(
    posts: List<PostWithAccount>,
    accounts: List<TikTokAccountEntity>,
    isDryRun: Boolean,
    onTriggerNow: (ScheduledPostEntity) -> Unit,
    onMarkPublished: (Long) -> Unit,
    onEditPost: (ScheduledPostEntity, String, String, String, Long) -> Unit,
    onDeletePost: (ScheduledPostEntity) -> Unit,
    onGoToBatch: () -> Unit
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf(QueueFilter.ALL) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var editingPost by remember { mutableStateOf<ScheduledPostEntity?>(null) }
    var deletingPost by remember { mutableStateOf<ScheduledPostEntity?>(null) }

    val groups = remember(accounts) {
        accounts.map { it.groupTag }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredPosts = remember(posts, statusFilter, selectedGroup) {
        posts.filter { item ->
            val matchesGroup = selectedGroup == null || item.account.groupTag == selectedGroup
            val matchesStatus = when (statusFilter) {
                QueueFilter.ALL -> true
                QueueFilter.SCHEDULED -> item.post.status in setOf(
                    PostStatus.SCHEDULED,
                    PostStatus.UPLOADING,
                    PostStatus.PROCESSING
                )
                QueueFilter.SENT -> item.post.status == PostStatus.SENT_TO_INBOX
                QueueFilter.FAILED -> item.post.status == PostStatus.FAILED
                QueueFilter.PUBLISHED -> item.post.status == PostStatus.PUBLISHED_MANUAL
            }
            matchesGroup && matchesStatus
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Очередь публикаций", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Всего в списке: ${filteredPosts.size}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(
                onClick = onGoToBatch,
                colors = ButtonDefaults.buttonColors(containerColor = TikTokRed),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Пакет")
            }
        }

        if (isDryRun) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2B2412))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Science,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Тестовый режим: видео не уходят в TikTok, но Telegram и пуши работают по-настоящему.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFFFE4A3))
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QueueFilter.entries.forEach { filter ->
                FilterChip(
                    selected = statusFilter == filter,
                    onClick = { statusFilter = filter },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TikTokCyan.copy(alpha = 0.2f),
                        selectedLabelColor = TikTokCyan
                    )
                )
            }
        }

        if (groups.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedGroup == null,
                    onClick = { selectedGroup = null },
                    label = { Text("Все группы") }
                )
                groups.forEach { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = if (selectedGroup == group) null else group },
                        label = { Text(group) }
                    )
                }
            }
        }

        if (filteredPosts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.VideoFile,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Очередь пуста", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Перейди во вкладку «Загрузить», чтобы закинуть пачку видео и разложить их по слотам.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredPosts, key = { it.post.id }) { item ->
                    QueuePostCard(
                        item = item,
                        onCopy = {
                            val text = TelegramMessageFormatter.combineCopyText(
                                item.post.caption,
                                item.post.hashtags
                            )
                            if (text.isNotBlank()) {
                                FormatUtils.copyToClipboard(context, text)
                            }
                        },
                        onSendNow = { onTriggerNow(item.post) },
                        onMarkPublished = { onMarkPublished(item.post.id) },
                        onEdit = { editingPost = item.post },
                        onDelete = { deletingPost = item.post }
                    )
                }
            }
        }
    }

    editingPost?.let { post ->
        EditPostDialog(
            post = post,
            onDismiss = { editingPost = null },
            onSave = { caption, tags, sound, millis ->
                onEditPost(post, caption, tags, sound, millis)
                editingPost = null
            }
        )
    }

    deletingPost?.let { post ->
        AlertDialog(
            onDismissRequest = { deletingPost = null },
            title = { Text("Удалить видео?") },
            text = { Text("«${post.originalFileName}» будет снято с расписания и удалено из памяти приложения.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePost(post)
                        deletingPost = null
                    }
                ) { Text("Удалить", color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPost = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun QueuePostCard(
    item: PostWithAccount,
    onCopy: () -> Unit,
    onSendNow: () -> Unit,
    onMarkPublished: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val post = item.post
    val account = item.account
    val (statusText, statusColor) = when (post.status) {
        PostStatus.SCHEDULED -> "Запланировано" to TikTokCyan
        PostStatus.UPLOADING -> "Загрузка..." to WarningAmber
        PostStatus.PROCESSING -> "Обработка в TikTok..." to WarningAmber
        PostStatus.SENT_TO_INBOX -> "В черновиках" to SuccessGreen
        PostStatus.PUBLISHED_MANUAL -> "Опубликовано" to Color(0xFF60A5FA)
        PostStatus.FAILED -> "Ошибка" to ErrorRed
    }

    val copyText = TelegramMessageFormatter.combineCopyText(post.caption, post.hashtags)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 92.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    val file = File(post.localVideoPath)
                    if (!post.videoDeleted && file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Default.VideoFile,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = account.username,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColor.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = statusColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${account.groupTag} · ${FormatUtils.formatDateTime(post.scheduledAtMillis)}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(Modifier.height(6.dp))
                    if (copyText.isNotBlank()) {
                        Text(
                            text = copyText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = post.originalFileName,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (post.soundNote.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = TikTokCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = post.soundNote,
                                style = MaterialTheme.typography.bodySmall.copy(color = TikTokCyan),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (post.videoDeleted) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Локальный файл удалён (память освобождена)",
                            style = MaterialTheme.typography.bodySmall.copy(color = SuccessGreen)
                        )
                    } else {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = FormatUtils.formatBytes(post.fileSizeBytes),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (post.lastError.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = post.lastError,
                            style = MaterialTheme.typography.bodySmall.copy(color = ErrorRed),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (copyText.isNotBlank()) {
                    OutlinedButton(
                        onClick = onCopy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Текст", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (post.status == PostStatus.SCHEDULED || post.status == PostStatus.FAILED) {
                    Button(
                        onClick = onSendNow,
                        colors = ButtonDefaults.buttonColors(containerColor = TikTokRed),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Сейчас", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (post.status == PostStatus.SENT_TO_INBOX) {
                    Button(
                        onClick = onMarkPublished,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Опубликовано", style = MaterialTheme.typography.labelMedium, color = Color.Black)
                    }
                }

                Spacer(Modifier.weight(1f))

                if (post.status == PostStatus.SCHEDULED || post.status == PostStatus.FAILED) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Редактировать", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = ErrorRed, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun EditPostDialog(
    post: ScheduledPostEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long) -> Unit
) {
    val context = LocalContext.current
    var caption by remember { mutableStateOf(post.caption) }
    var hashtags by remember { mutableStateOf(post.hashtags) }
    var soundNote by remember { mutableStateOf(post.soundNote) }
    var scheduledAt by remember { mutableLongStateOf(post.scheduledAtMillis) }

    val zone = ZoneId.systemDefault()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Редактировать публикацию") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val zdt = Instant.ofEpochMilli(scheduledAt).atZone(zone)
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                val pickedDate = LocalDate.of(year, month + 1, day)
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        scheduledAt = ZonedDateTime.of(
                                            pickedDate,
                                            LocalTime.of(hour, minute),
                                            zone
                                        ).toInstant().toEpochMilli()
                                    },
                                    zdt.hour,
                                    zdt.minute,
                                    true
                                ).show()
                            },
                            zdt.year,
                            zdt.monthValue - 1,
                            zdt.dayOfMonth
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Время: ${FormatUtils.formatDateTime(scheduledAt)}")
                }
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Описание") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hashtags,
                    onValueChange = { hashtags = it },
                    label = { Text("Хэштеги") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = soundNote,
                    onValueChange = { soundNote = it },
                    label = { Text("Заметка про звук (необязательно)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(caption, hashtags, soundNote, scheduledAt) },
                colors = ButtonDefaults.buttonColors(containerColor = TikTokRed)
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
