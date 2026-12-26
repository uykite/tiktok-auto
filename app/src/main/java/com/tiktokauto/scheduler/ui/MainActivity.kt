package com.tiktokauto.scheduler.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiktokauto.scheduler.ui.screens.AccountsScreen
import com.tiktokauto.scheduler.ui.screens.BatchUploadScreen
import com.tiktokauto.scheduler.ui.screens.QueueScreen
import com.tiktokauto.scheduler.ui.screens.SettingsScreen
import com.tiktokauto.scheduler.ui.theme.CardDark
import com.tiktokauto.scheduler.ui.theme.TikTokAutoTheme
import com.tiktokauto.scheduler.ui.theme.TikTokCyan
import com.tiktokauto.scheduler.ui.theme.TikTokRed
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        handleDeepLink(intent)

        setContent {
            TikTokAutoTheme {
                TikTokAutoAppScreen(
                    viewModel = viewModel,
                    onLaunchUrl = { url -> openCustomTab(url) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "tiktokauto" && data.host == "oauth") {
            viewModel.handleOAuthCallback(data)
            intent.data = null
        }
    }

    private fun openCustomTab(url: String) {
        runCatching {
            val customTabsIntent = CustomTabsIntent.Builder().build()
            customTabsIntent.launchUrl(this, Uri.parse(url))
        }.onFailure {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

private data class NavTab(
    val label: String,
    val icon: ImageVector
)

@Composable
private fun TikTokAutoAppScreen(
    viewModel: MainViewModel,
    onLaunchUrl: (String) -> Unit
) {
    val tabs = remember {
        listOf(
            NavTab("Очередь", Icons.Default.Schedule),
            NavTab("Загрузить", Icons.Default.AddCircle),
            NavTab("Аккаунты", Icons.Default.People),
            NavTab("Настройки", Icons.Default.Settings)
        )
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val batchConfig by viewModel.batchConfig.collectAsStateWithLifecycle()
    val usedStorageBytes by viewModel.usedStorageBytes.collectAsStateWithLifecycle()
    val isBusyTelegram by viewModel.isBusyTelegram.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = CardDark) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = TikTokCyan,
                            indicatorColor = TikTokRed,
                            unselectedIconColor = Color(0xFF9AA3B2),
                            unselectedTextColor = Color(0xFF9AA3B2)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> QueueScreen(
                    posts = posts,
                    accounts = accounts,
                    isDryRun = settings.dryRunMode,
                    onTriggerNow = { viewModel.triggerPostNow(it) },
                    onMarkPublished = { viewModel.markPostPublishedManual(it) },
                    onEditPost = { post, caption, tags, sound, millis ->
                        viewModel.updatePostDetails(post, caption, tags, sound, millis)
                    },
                    onDeletePost = { viewModel.deletePost(it) },
                    onGoToBatch = { selectedTab = 1 }
                )

                1 -> BatchUploadScreen(
                    accounts = accounts,
                    batchConfig = batchConfig,
                    onSelectAccount = { viewModel.selectBatchAccount(it) },
                    onModeChange = { viewModel.updateBatchSlotMode(it) },
                    onStartDateChange = { viewModel.updateBatchStartDate(it) },
                    onStartTimeChange = { viewModel.updateBatchStartTime(it) },
                    onIntervalChange = { viewModel.updateBatchIntervalHours(it) },
                    onAddDailyTime = { viewModel.addDailySlotTime(it) },
                    onRemoveDailyTime = { viewModel.removeDailySlotTime(it) },
                    onAddVideos = { viewModel.addVideosToBatch(it) },
                    onApplySlots = { viewModel.applyAutoSlots() },
                    onUpdateDraft = { id, transform -> viewModel.updateDraft(id, transform) },
                    onRemoveDraft = { viewModel.removeDraft(it) },
                    onMoveUp = { viewModel.moveDraftUp(it) },
                    onMoveDown = { viewModel.moveDraftDown(it) },
                    onCombineEpochAndTime = { epoch, mins -> viewModel.combineEpochAndTime(epoch, mins) },
                    onSubmitBatch = {
                        viewModel.submitBatch { selectedTab = 0 }
                    },
                    onGoToAccounts = { selectedTab = 2 }
                )

                2 -> AccountsScreen(
                    accounts = accounts,
                    onConnectOAuth = {
                        scope.launch {
                            val url = viewModel.startTikTokOAuth()
                            if (url != null) onLaunchUrl(url)
                        }
                    },
                    onAddDemoAccount = { username, groupTag, hashtags ->
                        viewModel.addDemoAccount(username, groupTag, hashtags)
                    },
                    onUpdateAccount = { account, username, groupTag, hashtags ->
                        viewModel.updateAccount(account, username, groupTag, hashtags)
                    },
                    onDeleteAccount = { viewModel.deleteAccount(it) }
                )

                3 -> SettingsScreen(
                    settings = settings,
                    usedStorageBytes = usedStorageBytes,
                    isBusyTelegram = isBusyTelegram,
                    onDryRunChange = { viewModel.setDryRunMode(it) },
                    onSaveTelegram = { token, chatId -> viewModel.saveTelegramSettings(token, chatId) },
                    onDetectTelegramChat = { token, onFound -> viewModel.detectTelegramChat(token, onFound) },
                    onTestTelegram = { token, chatId -> viewModel.sendTelegramTest(token, chatId) },
                    onSaveTikTok = { key, secret, uri -> viewModel.saveTikTokSettings(key, secret, uri) },
                    onCleanupStorage = { viewModel.cleanupStorage() }
                )
            }
        }
    }
}
