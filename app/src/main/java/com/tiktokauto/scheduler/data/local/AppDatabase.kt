package com.tiktokauto.scheduler.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class AppTypeConverters {
    @TypeConverter
    fun fromPostStatus(status: PostStatus): String = status.name

    @TypeConverter
    fun toPostStatus(value: String): PostStatus =
        runCatching { PostStatus.valueOf(value) }.getOrDefault(PostStatus.SCHEDULED)
}

@Database(
    entities = [TikTokAccountEntity::class, ScheduledPostEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(AppTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun scheduledPostDao(): ScheduledPostDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tiktok_auto.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
