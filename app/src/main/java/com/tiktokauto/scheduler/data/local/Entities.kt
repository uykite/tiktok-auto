package com.tiktokauto.scheduler.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class PostStatus {
    SCHEDULED,
    UPLOADING,
    PROCESSING,
    SENT_TO_INBOX,
    PUBLISHED_MANUAL,
    FAILED
}

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["openId"], unique = true)]
)
data class TikTokAccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val openId: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String = "",
    val groupTag: String = "Основная",
    val defaultHashtags: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val accessTokenExpiresAt: Long = 0L,
    val refreshTokenExpiresAt: Long = 0L,
    val isDemo: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "scheduled_posts",
    foreignKeys = [
        ForeignKey(
            entity = TikTokAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["status", "scheduledAtMillis"])
    ]
)
data class ScheduledPostEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val accountId: Long,
    val localVideoPath: String,
    val originalFileName: String,
    val fileSizeBytes: Long,
    val caption: String = "",
    val hashtags: String = "",
    val soundNote: String = "",
    val scheduledAtMillis: Long,
    val status: PostStatus = PostStatus.SCHEDULED,
    val publishId: String = "",
    val lastError: String = "",
    val retryCount: Int = 0,
    val videoDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val sentAtMillis: Long? = null
)

data class PostWithAccount(
    @Embedded
    val post: ScheduledPostEntity,
    @Relation(
        parentColumn = "accountId",
        entityColumn = "id"
    )
    val account: TikTokAccountEntity
)
