package com.tiktokauto.scheduler.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tiktokauto.scheduler.data.local.TikTokAccountEntity
import com.tiktokauto.scheduler.domain.AutoSlotCalculator
import com.tiktokauto.scheduler.domain.SlotMode
import com.tiktokauto.scheduler.ui.BatchConfig
import com.tiktokauto.scheduler.ui.BatchVideoDraft
import com.tiktokauto.scheduler.ui.FormatUtils
import com.tiktokauto.scheduler.ui.theme.CardDark
import com.tiktokauto.scheduler.ui.theme.CardElevated
import com.tiktokauto.scheduler.ui.theme.ErrorRed
import com.tiktokauto.scheduler.ui.theme.TextSecondary
import com.tiktokauto.scheduler.ui.theme.TikTokCyan
import com.tiktokauto.scheduler.ui.theme.TikTokRed
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun BatchUploadScreen(
    accounts: List<TikTokAccountEntity>,
    batchConfig: BatchConfig,
    onSelectAccount: (Long) -> Unit,
    onModeChange: (SlotMode) -> Unit,
    onStartDateChange: (Long) -> Unit,
    onStartTimeChange: (Int) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onAddDailyTime: (Int) -> Unit,
    onRemoveDailyTime: (Int) -> Unit,
    onAddVideos: (List<Uri>) -> Unit,
    onApplySlots: () -> Unit,
    onUpdateDraft: (String, (BatchVideoDraft) -> BatchVideoDraft) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onCombineEpochAndTime: (Long, Int) -> Long,
    onSubmitBatch: () -> Unit,
    onGoToAccounts: () -> Unit
) {
    val context = LocalContext.current
    val multiVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddVideos(uris)
        }
    }

    val effectiveAccountId = batchConfig.selectedAccountId ?: accounts.firstOrNull()?.id

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Пакетная загрузка", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Выбери аккаунт, добавь пачку видео и разложи их по авто-слотам (1 видео → 1 аккаунт).",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Account selector
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("1. Аккаунт TikTok", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (accounts.isEmpty()) {
                            Text(
                                "Сначала добавь хотя бы один аккаунт (можно тестовый).",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = onGoToAccounts) {
                                Text("Перейти к аккаунтам")
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                accounts.forEach { acc ->
                                    val selected = acc.id == effectiveAccountId
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectAccount(acc.id) },
                                        label = { Text("${acc.username} · ${acc.groupTag}") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = TikTokCyan.copy(alpha = 0.2f),
                                            selectedLabelColor = TikTokCyan
                                        )
                                    )
                                }
                            }
                            val selectedAcc = accounts.firstOrNull { it.id == effectiveAccountId }
                            if (selectedAcc != null && selectedAcc.defaultHashtags.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Шаблон хэштегов: ${selectedAcc.defaultHashtags}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TikTokCyan)
                                )
                            }
                        }
                    }
                }
            }

            // Video picker
            item {
                Button(
                    onClick = {
                        multiVideoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TikTokRed),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Выбрать видео из галереи (до 30 шт.)")
                }
            }

            // Auto-slots card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("2. Авто-слоты расписания", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = batchConfig.slotMode == SlotMode.DAILY_SLOTS,
                                onClick = { onModeChange(SlotMode.DAILY_SLOTS) },
                                label = { Text("По времени дня") }
                            )
                            FilterChip(
                                selected = batchConfig.slotMode == SlotMode.EVERY_N_HOURS,
                                onClick = { onModeChange(SlotMode.EVERY_N_HOURS) },
                                label = { Text("Каждые N часов") }
                            )
                            FilterChip(
                                selected = batchConfig.slotMode == SlotMode.MANUAL,
                                onClick = { onModeChange(SlotMode.MANUAL) },
                                label = { Text("Вручную") }
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val date = LocalDate.ofEpochDay(batchConfig.startDateEpochDay)
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d -> onStartDateChange(LocalDate.of(y, m + 1, d).toEpochDay()) },
                                    date.year,
                                    date.monthValue - 1,
                                    date.dayOfMonth
                                ).show()
                            }
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Дата старта: ${FormatUtils.formatDate(batchConfig.startDateEpochDay)}")
                        }

                        Spacer(Modifier.height(8.dp))
                        when (batchConfig.slotMode) {
                            SlotMode.DAILY_SLOTS -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    batchConfig.dailyTimesMinutes.forEach { mins ->
                                        FilterChip(
                                            selected = true,
                                            onClick = { onRemoveDailyTime(mins) },
                                            label = { Text(AutoSlotCalculator.formatMinutes(mins)) },
                                            trailingIcon = if (batchConfig.dailyTimesMinutes.size > 1) {
                                                {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = "Удалить",
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            } else null
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            TimePickerDialog(
                                                context,
                                                { _, hour, minute -> onAddDailyTime(hour * 60 + minute) },
                                                18,
                                                0,
                                                true
                                            ).show()
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Слот")
                                    }
                                }
                            }

                            SlotMode.EVERY_N_HOURS -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val h = batchConfig.startTimeMinutes / 60
                                            val m = batchConfig.startTimeMinutes % 60
                                            TimePickerDialog(
                                                context,
                                                { _, hour, minute -> onStartTimeChange(hour * 60 + minute) },
                                                h,
                                                m,
                                                true
                                            ).show()
                                        }
                                    ) {
                                        Text("Старт: ${AutoSlotCalculator.formatMinutes(batchConfig.startTimeMinutes)}")
                                    }
                                    Text("Интервал:")
                                    listOf(2, 4, 6, 12, 24).forEach { hrs ->
                                        FilterChip(
                                            selected = batchConfig.intervalHours == hrs,
                                            onClick = { onIntervalChange(hrs) },
                                            label = { Text("${hrs}ч") }
                                        )
                                    }
                                }
                            }

                            SlotMode.MANUAL -> {
                                Text(
                                    "Настрой дату и время отдельно на каждой карточке ниже.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        if (batchConfig.drafts.isNotEmpty() && batchConfig.slotMode != SlotMode.MANUAL) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onApplySlots,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Разложить по слотам")
                            }
                        }
                    }
                }
            }

            // Selected drafts
            if (batchConfig.drafts.isNotEmpty()) {
                item {
                    Text(
                        text = "3. Карточки видео (${batchConfig.drafts.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                itemsIndexed(batchConfig.drafts, key = { _, d -> d.id }) { index, draft ->
                    DraftVideoCard(
                        index = index,
                        total = batchConfig.drafts.size,
                        draft = draft,
                        onUpdate = { transform -> onUpdateDraft(draft.id, transform) },
                        onRemove = { onRemoveDraft(draft.id) },
                        onMoveUp = { onMoveUp(index) },
                        onMoveDown = { onMoveDown(index) }
                    )
                }
            }
        }

        // Bottom CTA
        if (batchConfig.drafts.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardDark)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onSubmitBatch,
                    enabled = !batchConfig.isSubmitting && accounts.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = TikTokRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (batchConfig.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(batchConfig.submitProgressText.ifBlank { "Копирование..." })
                    } else {
                        Text("Запланировать все (${batchConfig.drafts.size})")
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftVideoCard(
    index: Int,
    total: Int,
    draft: BatchVideoDraft,
    onUpdate: ((BatchVideoDraft) -> BatchVideoDraft) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = draft.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 52.dp, height = 74.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CardElevated)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${index + 1} · ${draft.fileName}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            val zdt = Instant.ofEpochMilli(draft.scheduledAtMillis).atZone(zone)
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val pickedDate = LocalDate.of(y, m + 1, d)
                                    TimePickerDialog(
                                        context,
                                        { _, h, min ->
                                            val newMillis = ZonedDateTime.of(
                                                pickedDate,
                                                LocalTime.of(h, min),
                                                zone
                                            ).toInstant().toEpochMilli()
                                            onUpdate { it.copy(scheduledAtMillis = newMillis) }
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
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            FormatUtils.formatDateTime(draft.scheduledAtMillis),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Column {
                    Row {
                        IconButton(onClick = onMoveUp, enabled = index > 0, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Вверх", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onMoveDown, enabled = index < total - 1, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Вниз", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Убрать", tint = ErrorRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft.caption,
                onValueChange = { text -> onUpdate { it.copy(caption = text) } },
                label = { Text("Описание") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = draft.hashtags,
                onValueChange = { text -> onUpdate { it.copy(hashtags = text) } },
                label = { Text("Хэштеги") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = draft.soundNote,
                onValueChange = { text -> onUpdate { it.copy(soundNote = text) } },
                label = { Text("Заметка про звук (необязательно)") },
                placeholder = { Text("Например: трек XYZ, 0:15") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
