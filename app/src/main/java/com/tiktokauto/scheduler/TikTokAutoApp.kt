package com.tiktokauto.scheduler

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.tiktokauto.scheduler.data.local.AppDatabase
import com.tiktokauto.scheduler.data.settings.SettingsRepository
import com.tiktokauto.scheduler.network.TelegramApiClient
import com.tiktokauto.scheduler.network.TikTokApiClient
import com.tiktokauto.scheduler.storage.VideoStorageManager
import com.tiktokauto.scheduler.worker.NotificationHelper
import com.tiktokauto.scheduler.worker.PostScheduler
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val accountDao get() = database.accountDao()
    val postDao get() = database.scheduledPostDao()

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val tikTokApiClient: TikTokApiClient by lazy { TikTokApiClient(httpClient) }
    val telegramApiClient: TelegramApiClient by lazy { TelegramApiClient(httpClient) }
    val videoStorageManager: VideoStorageManager by lazy { VideoStorageManager(appContext) }
    val notificationHelper: NotificationHelper by lazy { NotificationHelper(appContext) }
    val postScheduler: PostScheduler by lazy { PostScheduler(appContext, postDao) }
}

class TikTokAutoApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.createChannels()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
