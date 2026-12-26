package com.tiktokauto.scheduler.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tiktokauto.scheduler.data.local.TikTokAccountEntity
import com.tiktokauto.scheduler.ui.FormatUtils
import com.tiktokauto.scheduler.ui.theme.CardDark
import com.tiktokauto.scheduler.ui.theme.CardElevated
import com.tiktokauto.scheduler.ui.theme.ErrorRed
import com.tiktokauto.scheduler.ui.theme.SuccessGreen
import com.tiktokauto.scheduler.ui.theme.TextSecondary
import com.tiktokauto.scheduler.ui.theme.TikTokCyan
import com.tiktokauto.scheduler.ui.theme.TikTokRed
import com.tiktokauto.scheduler.ui.theme.WarningAmber

@Composable
fun AccountsScreen(
    accounts: List<TikTokAccountEntity>,
    onConnectOAuth: () -> Unit,
    onAddDemoAccount: (String, String, String) -> Unit,
    onUpdateAccount: (TikTokAccountEntity, String, String, String) -> Unit,
    onDeleteAccount: (TikTokAccountEntity) -> Unit
) {
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var showAddDemoDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<TikTokAccountEntity?>(null) }
    var deletingAccount by remember { mutableStateOf<TikTokAccountEntity?>(null) }

    val groups = remember(accounts) {
        accounts.map { it.groupTag }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(accounts, selectedGroup) {
        if (selectedGroup == null) accounts else accounts.filter { it.groupTag == selectedGroup }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Аккаунты (${accounts.size})", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Подключай 10–30 аккаунтов через веб-OAuth — без лимита приложения TikTok.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConnectOAuth,
                    colors = ButtonDefaults.buttonColors(containerColor = TikTokRed),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("TikTok OAuth")
                }
                OutlinedButton(
                    onClick = { showAddDemoDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Тест-аккаунт")
                }
            }
        }

        if (groups.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedGroup == null,
                    onClick = { selectedGroup = null },
                    label = { Text("Все") }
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

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Нет аккаунтов", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Нажми «Тест-аккаунт» для быстрой проверки с Telegram-ботом или «TikTok OAuth» для реального входа.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { acc ->
                    AccountCard(
                        account = acc,
                        onEdit = { editingAccount = acc },
                        onDelete = { deletingAccount = acc }
                    )
                }
            }
        }
    }

    if (showAddDemoDialog) {
        AccountEditorDialog(
            title = "Новый тестовый аккаунт",
            initialUsername = "@test_account",
            initialGroup = "Основная",
            initialHashtags = "#tiktok #рекомендации",
            confirmText = "Добавить",
            onDismiss = { showAddDemoDialog = false },
            onConfirm = { user, group, tags ->
                onAddDemoAccount(user, group, tags)
                showAddDemoDialog = false
            }
        )
    }

    editingAccount?.let { acc ->
        AccountEditorDialog(
            title = "Редактировать аккаунт",
            initialUsername = acc.username,
            initialGroup = acc.groupTag,
            initialHashtags = acc.defaultHashtags,
            confirmText = "Сохранить",
            onDismiss = { editingAccount = null },
            onConfirm = { user, group, tags ->
                onUpdateAccount(acc, user, group, tags)
                editingAccount = null
            }
        )
    }

    deletingAccount?.let { acc ->
        AlertDialog(
            onDismissRequest = { deletingAccount = null },
            title = { Text("Удалить ${acc.username}?") },
            text = { Text("Все запланированные видео этого аккаунта также будут сняты с очереди и удалены.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAccount(acc)
                        deletingAccount = null
                    }
                ) { Text("Удалить", color = ErrorRed) }
            },
            dismissButton = {
                TextButton(onClick = { deletingAccount = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun AccountCard(
    account: TikTokAccountEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val now = System.currentTimeMillis()
    val (tokenLabel, tokenColor) = when {
        account.isDemo -> "Тестовый" to WarningAmber
        account.refreshToken.isNotBlank() && account.refreshTokenExpiresAt > now ->
            "OAuth активен" to SuccessGreen
        else -> "Нужен вход" to ErrorRed
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(CardElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = account.username.removePrefix("@").take(1).uppercase().ifBlank { "T" },
                    style = MaterialTheme.typography.titleMedium.copy(color = TikTokCyan)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(account.username, style = MaterialTheme.typography.titleMedium)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(tokenColor.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(tokenLabel, style = MaterialTheme.typography.labelMedium.copy(color = tokenColor))
                    }
                }
                Text("Группа: ${account.groupTag}", style = MaterialTheme.typography.bodySmall)
                if (account.defaultHashtags.isNotBlank()) {
                    Text(
                        text = account.defaultHashtags,
                        style = MaterialTheme.typography.bodySmall.copy(color = TikTokCyan),
                        maxLines = 1
                    )
                }
                if (!account.isDemo && account.refreshTokenExpiresAt > now) {
                    Text(
                        text = "Refresh до: ${FormatUtils.formatDateTime(account.refreshTokenExpiresAt)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Изменить", tint = Color(0xFFB8C0CE))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = ErrorRed)
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    title: String,
    initialUsername: String,
    initialGroup: String,
    initialHashtags: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var username by remember { mutableStateOf(initialUsername) }
    var group by remember { mutableStateOf(initialGroup) }
    var hashtags by remember { mutableStateOf(initialHashtags) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Юзернейм (@name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it },
                    label = { Text("Группа / папка (например, Авто, Юмор)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hashtags,
                    onValueChange = { hashtags = it },
                    label = { Text("Базовые хэштеги (шаблон)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(username, group, hashtags) },
                enabled = username.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = TikTokRed)
            ) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
