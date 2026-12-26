package com.tiktokauto.scheduler.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.tiktokauto.scheduler.data.settings.AppSettings
import com.tiktokauto.scheduler.ui.FormatUtils
import com.tiktokauto.scheduler.ui.theme.CardDark
import com.tiktokauto.scheduler.ui.theme.TikTokCyan
import com.tiktokauto.scheduler.ui.theme.TikTokRed

@Composable
fun SettingsScreen(
    settings: AppSettings,
    usedStorageBytes: Long,
    isBusyTelegram: Boolean,
    onDryRunChange: (Boolean) -> Unit,
    onSaveTelegram: (String, String) -> Unit,
    onDetectTelegramChat: (String, (String) -> Unit) -> Unit,
    onTestTelegram: (String, String) -> Unit,
    onSaveTikTok: (String, String, String) -> Unit,
    onCleanupStorage: () -> Unit
) {
    val context = LocalContext.current

    var tgToken by remember { mutableStateOf(settings.telegramBotToken) }
    var tgChatId by remember { mutableStateOf(settings.telegramChatId) }
    var ttKey by remember { mutableStateOf(settings.tiktokClientKey) }
    var ttSecret by remember { mutableStateOf(settings.tiktokClientSecret) }
    var ttRedirect by remember { mutableStateOf(settings.tiktokRedirectUri) }

    LaunchedEffect(settings) {
        if (tgToken.isBlank() && settings.telegramBotToken.isNotBlank()) tgToken = settings.telegramBotToken
        if (tgChatId.isBlank() && settings.telegramChatId.isNotBlank()) tgChatId = settings.telegramChatId
        if (ttKey.isBlank() && settings.tiktokClientKey.isNotBlank()) ttKey = settings.tiktokClientKey
        if (ttSecret.isBlank() && settings.tiktokClientSecret.isNotBlank()) ttSecret = settings.tiktokClientSecret
        if (ttRedirect.isBlank() && settings.tiktokRedirectUri.isNotBlank()) {
            ttRedirect = settings.tiktokRedirectUri
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Настройки", style = MaterialTheme.typography.headlineSmall)
        }

        // Dry-Run Mode
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Тестовый режим (Dry-Run)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Симулирует отправку в TikTok, но реально шлёт уведомления в Telegram и пуши. Выключи после настройки TikTok API.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.dryRunMode,
                        onCheckedChange = onDryRunChange
                    )
                }
            }
        }

        // Telegram Bot
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Telegram-бот (уведомления и текст)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "1. Открой своего бота в Telegram и нажми /start.\n2. Нажми «Найти мой Chat ID» ниже.\n3. Нажми «Отправить тест».",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = tgToken,
                        onValueChange = { tgToken = it },
                        label = { Text("Bot Token") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tgChatId,
                        onValueChange = { tgChatId = it },
                        label = { Text("Chat ID (личный чат или канал)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onDetectTelegramChat(tgToken) { found -> tgChatId = found } },
                            enabled = !isBusyTelegram,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Найти Chat ID")
                        }
                        Button(
                            onClick = { onTestTelegram(tgToken, tgChatId) },
                            enabled = !isBusyTelegram && tgToken.isNotBlank() && tgChatId.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = TikTokCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isBusyTelegram) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Тест", color = androidx.compose.ui.graphics.Color.Black)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { onSaveTelegram(tgToken, tgChatId) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Сохранить Telegram")
                    }
                }
            }
        }

        // TikTok API
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("TikTok Content Posting API (Inbox)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Данные из developers.tiktok.com (Login Kit + video.upload). Для видео домен подтверждать не нужно (FILE_UPLOAD).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = ttKey,
                        onValueChange = { ttKey = it },
                        label = { Text("Client Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ttSecret,
                        onValueChange = { ttSecret = it },
                        label = { Text("Client Secret") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ttRedirect,
                        onValueChange = { ttRedirect = it },
                        label = { Text("Redirect URI (callback.html)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveTikTok(ttKey, ttSecret, ttRedirect) },
                        colors = ButtonDefaults.buttonColors(containerColor = TikTokRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Сохранить TikTok API")
                    }
                }
            }
        }

        // Android Reliability Shortcuts
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Надёжная работа в фоне", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Чтобы Android не усыплял планировщик в час отправки, отключи оптимизацию батареи и разреши точные будильники.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                )
                            }.onFailure {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Отключить оптимизацию батареи")
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Разрешить точные будильники")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Настройки уведомлений")
                    }
                }
            }
        }

        // Storage
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Память видео", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Занято локальными копиями: ${FormatUtils.formatBytes(usedStorageBytes)}. После отправки файлы удаляются автоматически.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onCleanupStorage) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Очистить")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
