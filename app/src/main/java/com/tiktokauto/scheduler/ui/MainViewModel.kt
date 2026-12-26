package com.tiktokauto.scheduler.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tiktokauto.scheduler.TikTokAutoApp
import com.tiktokauto.scheduler.data.local.PostStatus
import com.tiktokauto.scheduler.data.local.PostWithAccount
import com.tiktokauto.scheduler.data.local.ScheduledPostEntity
import com.tiktokauto.scheduler.data.local.TikTokAccountEntity
import com.tiktokauto.scheduler.data.settings.AppSettings
import com.tiktokauto.scheduler.domain.AutoSlotCalculator
import com.tiktokauto.scheduler.domain.SlotMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

data class BatchVideoDraft(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val fileName: String,
    val scheduledAtMillis: Long,
    val caption: String = "",
    val hashtags: String = "",
    val soundNote: String = ""
)

data class BatchConfig(
    val selectedAccountId: Long? = null,
    val slotMode: SlotMode = SlotMode.DAILY_SLOTS,
    val startDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val startTimeMinutes: Int = 18 * 60,
    val dailyTimesMinutes: List<Int> = listOf(12 * 60, 18 * 60),
    val intervalHours: Int = 6,
    val drafts: List<BatchVideoDraft> = emptyList(),
    val isSubmitting: Boolean = false,
    val submitProgressText: String = ""
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as TikTokAutoApp).container

    val accounts: StateFlow<List<TikTokAccountEntity>> = container.accountDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val posts: StateFlow<List<PostWithAccount>> = container.postDao.observeAllWithAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _batchConfig = MutableStateFlow(BatchConfig())
    val batchConfig: StateFlow<BatchConfig> = _batchConfig.asStateFlow()

    private val _usedStorageBytes = MutableStateFlow(0L)
    val usedStorageBytes: StateFlow<Long> = _usedStorageBytes.asStateFlow()

    private val _isBusyTelegram = MutableStateFlow(false)
    val isBusyTelegram: StateFlow<Boolean> = _isBusyTelegram.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        refreshStorageUsage()
    }

    private fun notify(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _usedStorageBytes.value = container.videoStorageManager.calculateUsedBytes()
        }
    }

    // --- Accounts & OAuth ---

    suspend fun startTikTokOAuth(): String? {
        val current = settings.value
        if (current.tiktokClientKey.isBlank() || current.tiktokClientSecret.isBlank()) {
            notify("Сначала укажи Client Key и Client Secret во вкладке «Настройки»")
            return null
        }
        if (current.tiktokRedirectUri.isBlank() || current.tiktokRedirectUri.contains("YOUR_USERNAME")) {
            notify("Укажи свой реальный Redirect URI (GitHub Pages callback.html) в «Настройках»")
            return null
        }
        val state = UUID.randomUUID().toString().replace("-", "")
        container.settingsRepository.setPendingOAuthState(state)
        return container.tikTokApiClient.buildAuthorizeUrl(
            clientKey = current.tiktokClientKey,
            redirectUri = current.tiktokRedirectUri,
            state = state
        )
    }

    fun handleOAuthCallback(uri: Uri) {
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            val desc = uri.getQueryParameter("error_description") ?: error
            notify("TikTok авторизация отменена: $desc")
            return
        }

        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state")
        if (code.isNullOrBlank()) {
            notify("В ответе TikTok отсутствует code")
            return
        }

        viewModelScope.launch {
            val current = container.settingsRepository.getSettings()
            if (current.pendingOAuthState.isNotBlank() && current.pendingOAuthState != state) {
                notify("Ошибка проверки state OAuth — попробуй ещё раз")
                return@launch
            }
            container.settingsRepository.setPendingOAuthState("")

            runCatching {
                val tokens = container.tikTokApiClient.exchangeCodeForTokens(
                    clientKey = current.tiktokClientKey,
                    clientSecret = current.tiktokClientSecret,
                    code = code,
                    redirectUri = current.tiktokRedirectUri
                )
                val info = container.tikTokApiClient.fetchUserInfo(tokens.accessToken)
                val existing = container.accountDao.getByOpenId(info.openId.ifBlank { tokens.openId })
                val sanitizedUsername = info.displayName
                    .lowercase()
                    .replace(Regex("[^a-z0-9_.]"), "")
                    .ifBlank { "tiktok_${tokens.openId.take(6)}" }

                val account = if (existing != null) {
                    existing.copy(
                        displayName = info.displayName,
                        avatarUrl = info.avatarUrl,
                        accessToken = tokens.accessToken,
                        refreshToken = tokens.refreshToken.ifBlank { existing.refreshToken },
                        accessTokenExpiresAt = tokens.accessTokenExpiresAt,
                        refreshTokenExpiresAt = tokens.refreshTokenExpiresAt,
                        isDemo = false
                    )
                } else {
                    TikTokAccountEntity(
                        openId = info.openId.ifBlank { tokens.openId },
                        displayName = info.displayName,
                        username = "@$sanitizedUsername",
                        avatarUrl = info.avatarUrl,
                        groupTag = "Основная",
                        defaultHashtags = "",
                        accessToken = tokens.accessToken,
                        refreshToken = tokens.refreshToken,
                        accessTokenExpiresAt = tokens.accessTokenExpiresAt,
                        refreshTokenExpiresAt = tokens.refreshTokenExpiresAt,
                        isDemo = false
                    )
                }
                container.accountDao.upsert(account)
                notify("Аккаунт ${account.displayName} подключён!")
            }.onFailure { e ->
                notify("Ошибка подключения TikTok: ${e.message}")
            }
        }
    }

    fun addDemoAccount(username: String, groupTag: String, defaultHashtags: String) {
        viewModelScope.launch {
            val cleanUser = username.trim().let { if (it.startsWith("@")) it else "@$it" }
            val entity = TikTokAccountEntity(
                openId = "demo_${UUID.randomUUID().toString().take(8)}",
                displayName = cleanUser.removePrefix("@"),
                username = cleanUser,
                groupTag = groupTag.trim().ifBlank { "Тест" },
                defaultHashtags = defaultHashtags.trim(),
                isDemo = true
            )
            val newId = container.accountDao.upsert(entity)
            if (_batchConfig.value.selectedAccountId == null) {
                _batchConfig.update { it.copy(selectedAccountId = newId) }
            }
            notify("Тестовый аккаунт $cleanUser добавлен")
        }
    }

    fun updateAccount(account: TikTokAccountEntity, username: String, groupTag: String, defaultHashtags: String) {
        viewModelScope.launch {
            val cleanUser = username.trim().let { if (it.startsWith("@")) it else "@$it" }
            container.accountDao.update(
                account.copy(
                    username = cleanUser,
                    displayName = cleanUser.removePrefix("@"),
                    groupTag = groupTag.trim().ifBlank { "Основная" },
                    defaultHashtags = defaultHashtags.trim()
                )
            )
            notify("Аккаунт обновлён")
        }
    }

    fun deleteAccount(account: TikTokAccountEntity) {
        viewModelScope.launch {
            val accountPosts = posts.value.filter { it.post.accountId == account.id }
            accountPosts.forEach {
                container.postScheduler.cancel(it.post.id)
                container.videoStorageManager.deleteVideoFile(it.post.localVideoPath)
            }
            container.accountDao.deleteById(account.id)
            if (_batchConfig.value.selectedAccountId == account.id) {
                _batchConfig.update { it.copy(selectedAccountId = null) }
            }
            refreshStorageUsage()
            notify("Аккаунт удалён")
        }
    }

    // --- Batch Upload ---

    fun selectBatchAccount(accountId: Long) {
        val acc = accounts.value.firstOrNull { it.id == accountId }
        _batchConfig.update { config ->
            val updatedDrafts = if (acc != null && acc.defaultHashtags.isNotBlank()) {
                config.drafts.map { draft ->
                    if (draft.hashtags.isBlank()) draft.copy(hashtags = acc.defaultHashtags) else draft
                }
            } else {
                config.drafts
            }
            config.copy(selectedAccountId = accountId, drafts = updatedDrafts)
        }
    }

    fun updateBatchSlotMode(mode: SlotMode) {
        _batchConfig.update { it.copy(slotMode = mode) }
    }

    fun updateBatchStartDate(epochDay: Long) {
        _batchConfig.update { it.copy(startDateEpochDay = epochDay) }
    }

    fun updateBatchStartTime(minutes: Int) {
        _batchConfig.update { it.copy(startTimeMinutes = minutes) }
    }

    fun updateBatchIntervalHours(hours: Int) {
        _batchConfig.update { it.copy(intervalHours = hours.coerceIn(1, 168)) }
    }

    fun addDailySlotTime(minutes: Int) {
        _batchConfig.update { cfg ->
            val next = (cfg.dailyTimesMinutes + minutes).distinct().sorted()
            cfg.copy(dailyTimesMinutes = next)
        }
    }

    fun removeDailySlotTime(minutes: Int) {
        _batchConfig.update { cfg ->
            if (cfg.dailyTimesMinutes.size <= 1) cfg
            else cfg.copy(dailyTimesMinutes = cfg.dailyTimesMinutes.filterNot { it == minutes })
        }
    }

    fun addVideosToBatch(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val acc = accounts.value.firstOrNull { it.id == _batchConfig.value.selectedAccountId }
        val defaultTags = acc?.defaultHashtags.orEmpty()

        val newDrafts = uris.map { uri ->
            val name = container.videoStorageManager.queryDisplayName(uri) ?: "video.mp4"
            BatchVideoDraft(
                uri = uri,
                fileName = name,
                scheduledAtMillis = System.currentTimeMillis() + 3_600_000L,
                hashtags = defaultTags
            )
        }

        _batchConfig.update { cfg ->
            val combined = cfg.drafts + newDrafts
            val slots = AutoSlotCalculator.calculateSlots(
                count = combined.size,
                mode = cfg.slotMode,
                startDateEpochDay = cfg.startDateEpochDay,
                startTimeMinutes = cfg.startTimeMinutes,
                dailyTimesMinutes = cfg.dailyTimesMinutes,
                intervalHours = cfg.intervalHours
            )
            cfg.copy(
                drafts = combined.mapIndexed { idx, draft ->
                    draft.copy(scheduledAtMillis = slots.getOrElse(idx) { draft.scheduledAtMillis })
                }
            )
        }
        notify("Добавлено видео: ${uris.size}")
    }

    fun applyAutoSlots() {
        _batchConfig.update { cfg ->
            if (cfg.drafts.isEmpty()) return@update cfg
            val slots = AutoSlotCalculator.calculateSlots(
                count = cfg.drafts.size,
                mode = cfg.slotMode,
                startDateEpochDay = cfg.startDateEpochDay,
                startTimeMinutes = cfg.startTimeMinutes,
                dailyTimesMinutes = cfg.dailyTimesMinutes,
                intervalHours = cfg.intervalHours
            )
            cfg.copy(
                drafts = cfg.drafts.mapIndexed { idx, draft ->
                    draft.copy(scheduledAtMillis = slots[idx])
                }
            )
        }
        notify("Даты и время расставлены автоматически")
    }

    fun updateDraft(draftId: String, transform: (BatchVideoDraft) -> BatchVideoDraft) {
        _batchConfig.update { cfg ->
            cfg.copy(drafts = cfg.drafts.map { if (it.id == draftId) transform(it) else it })
        }
    }

    fun removeDraft(draftId: String) {
        _batchConfig.update { cfg ->
            cfg.copy(drafts = cfg.drafts.filterNot { it.id == draftId })
        }
    }

    fun moveDraftUp(index: Int) {
        if (index <= 0) return
        _batchConfig.update { cfg ->
            val list = cfg.drafts.toMutableList()
            val item = list.removeAt(index)
            list.add(index - 1, item)
            cfg.copy(drafts = list)
        }
    }

    fun moveDraftDown(index: Int) {
        _batchConfig.update { cfg ->
            if (index >= cfg.drafts.lastIndex) return@update cfg
            val list = cfg.drafts.toMutableList()
            val item = list.removeAt(index)
            list.add(index + 1, item)
            cfg.copy(drafts = list)
        }
    }

    fun submitBatch(onDone: () -> Unit) {
        val cfg = _batchConfig.value
        val accountId = cfg.selectedAccountId ?: accounts.value.firstOrNull()?.id
        if (accountId == null) {
            notify("Сначала добавь хотя бы один аккаунт")
            return
        }
        if (cfg.drafts.isEmpty()) {
            notify("Выбери хотя бы одно видео из галереи")
            return
        }
        if (cfg.isSubmitting) return

        viewModelScope.launch {
            _batchConfig.update { it.copy(isSubmitting = true, submitProgressText = "Подготовка...") }
            var created = 0
            try {
                cfg.drafts.forEachIndexed { idx, draft ->
                    _batchConfig.update {
                        it.copy(submitProgressText = "Копирование ${idx + 1}/${cfg.drafts.size}...")
                    }
                    val copied = container.videoStorageManager.copyVideoFromUri(draft.uri)
                    val entity = ScheduledPostEntity(
                        accountId = accountId,
                        localVideoPath = copied.localPath,
                        originalFileName = copied.displayName,
                        fileSizeBytes = copied.sizeBytes,
                        caption = draft.caption.trim(),
                        hashtags = draft.hashtags.trim(),
                        soundNote = draft.soundNote.trim(),
                        scheduledAtMillis = draft.scheduledAtMillis,
                        status = PostStatus.SCHEDULED
                    )
                    val postId = container.postDao.insert(entity)
                    container.postScheduler.schedule(postId, entity.scheduledAtMillis)
                    created++
                }
                _batchConfig.update {
                    it.copy(drafts = emptyList(), isSubmitting = false, submitProgressText = "")
                }
                refreshStorageUsage()
                notify("Запланировано видео: $created")
                onDone()
            } catch (e: Exception) {
                _batchConfig.update { it.copy(isSubmitting = false, submitProgressText = "") }
                refreshStorageUsage()
                notify("Ошибка при добавлении (успешно $created): ${e.message}")
            }
        }
    }

    // --- Queue Actions ---

    fun triggerPostNow(post: ScheduledPostEntity) {
        viewModelScope.launch {
            container.postDao.updateStatus(post.id, PostStatus.SCHEDULED, "", 0)
            container.postScheduler.triggerNow(post.id)
            notify("Запущена отправка «${post.originalFileName}»")
        }
    }

    fun markPostPublishedManual(postId: Long) {
        viewModelScope.launch {
            container.postDao.markPublishedManual(postId)
            notify("Отмечено как опубликованное")
        }
    }

    fun updatePostDetails(
        post: ScheduledPostEntity,
        caption: String,
        hashtags: String,
        soundNote: String,
        scheduledAtMillis: Long
    ) {
        viewModelScope.launch {
            val updated = post.copy(
                caption = caption.trim(),
                hashtags = hashtags.trim(),
                soundNote = soundNote.trim(),
                scheduledAtMillis = scheduledAtMillis
            )
            container.postDao.update(updated)
            if (updated.status == PostStatus.SCHEDULED) {
                container.postScheduler.schedule(updated.id, updated.scheduledAtMillis)
            }
            notify("Публикация обновлена")
        }
    }

    fun deletePost(post: ScheduledPostEntity) {
        viewModelScope.launch {
            container.postScheduler.cancel(post.id)
            container.videoStorageManager.deleteVideoFile(post.localVideoPath)
            container.postDao.deleteById(post.id)
            refreshStorageUsage()
            notify("Видео удалено из очереди")
        }
    }

    // --- Settings ---

    fun setDryRunMode(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.updateDryRunMode(enabled)
            notify(if (enabled) "Включён тестовый режим (без TikTok)" else "Включён боевой режим TikTok API")
        }
    }

    fun saveTelegramSettings(botToken: String, chatId: String) {
        viewModelScope.launch {
            container.settingsRepository.updateTelegramSettings(botToken, chatId)
            notify("Настройки Telegram сохранены")
        }
    }

    fun detectTelegramChat(botToken: String, onFound: (String) -> Unit) {
        viewModelScope.launch {
            _isBusyTelegram.value = true
            container.telegramApiClient.detectLatestChat(botToken)
                .onSuccess { info ->
                    container.settingsRepository.updateTelegramSettings(botToken, info.chatId)
                    onFound(info.chatId)
                    notify("Найден чат: ${info.label} (${info.chatId})")
                }
                .onFailure { e ->
                    notify(e.message ?: "Не удалось определить Chat ID")
                }
            _isBusyTelegram.value = false
        }
    }

    fun sendTelegramTest(botToken: String, chatId: String) {
        viewModelScope.launch {
            _isBusyTelegram.value = true
            container.settingsRepository.updateTelegramSettings(botToken, chatId)
            container.telegramApiClient.sendTestMessage(botToken, chatId)
                .onSuccess { notify("Тестовое сообщение отправлено в Telegram!") }
                .onFailure { e -> notify("Ошибка Telegram: ${e.message}") }
            _isBusyTelegram.value = false
        }
    }

    fun saveTikTokSettings(clientKey: String, clientSecret: String, redirectUri: String) {
        viewModelScope.launch {
            container.settingsRepository.updateTikTokSettings(clientKey, clientSecret, redirectUri)
            notify("Настройки TikTok API сохранены")
        }
    }

    fun cleanupStorage() {
        viewModelScope.launch {
            val active = container.postDao.getActiveLocalPaths().toSet()
            val deleted = container.videoStorageManager.cleanupOrphanedFiles(active)
            refreshStorageUsage()
            notify("Очищено лишних файлов: $deleted")
        }
    }

    fun combineEpochAndTime(epochDay: Long, minutesOfDay: Int): Long {
        val date = LocalDate.ofEpochDay(epochDay)
        val time = LocalTime.of((minutesOfDay / 60).coerceIn(0, 23), (minutesOfDay % 60).coerceIn(0, 59))
        return ZonedDateTime.of(date, time, ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}
