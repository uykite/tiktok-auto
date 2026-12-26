package com.tiktokauto.scheduler.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY groupTag COLLATE NOCASE ASC, displayName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TikTokAccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TikTokAccountEntity?

    @Query("SELECT * FROM accounts WHERE openId = :openId LIMIT 1")
    suspend fun getByOpenId(openId: String): TikTokAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: TikTokAccountEntity): Long

    @Update
    suspend fun update(account: TikTokAccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        UPDATE accounts
        SET accessToken = :accessToken,
            refreshToken = :refreshToken,
            accessTokenExpiresAt = :accessExp,
            refreshTokenExpiresAt = :refreshExp
        WHERE id = :id
        """
    )
    suspend fun updateTokens(
        id: Long,
        accessToken: String,
        refreshToken: String,
        accessExp: Long,
        refreshExp: Long
    )
}

@Dao
interface ScheduledPostDao {
    @Transaction
    @Query("SELECT * FROM scheduled_posts ORDER BY scheduledAtMillis ASC, id DESC")
    fun observeAllWithAccounts(): Flow<List<PostWithAccount>>

    @Query("SELECT * FROM scheduled_posts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduledPostEntity?

    @Query("SELECT * FROM scheduled_posts WHERE status = 'SCHEDULED' ORDER BY scheduledAtMillis ASC")
    suspend fun getScheduledPosts(): List<ScheduledPostEntity>

    @Insert
    suspend fun insert(post: ScheduledPostEntity): Long

    @Insert
    suspend fun insertAll(posts: List<ScheduledPostEntity>): List<Long>

    @Update
    suspend fun update(post: ScheduledPostEntity)

    @Query("DELETE FROM scheduled_posts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        UPDATE scheduled_posts
        SET status = :status,
            lastError = :lastError,
            retryCount = :retryCount
        WHERE id = :id
        """
    )
    suspend fun updateStatus(
        id: Long,
        status: PostStatus,
        lastError: String = "",
        retryCount: Int = 0
    )

    @Query(
        """
        UPDATE scheduled_posts
        SET status = 'SENT_TO_INBOX',
            publishId = :publishId,
            lastError = '',
            videoDeleted = :videoDeleted,
            sentAtMillis = :sentAt
        WHERE id = :id
        """
    )
    suspend fun markSentAndDeleted(
        id: Long,
        publishId: String,
        videoDeleted: Boolean,
        sentAt: Long
    )

    @Query("UPDATE scheduled_posts SET status = 'PUBLISHED_MANUAL', lastError = '' WHERE id = :id")
    suspend fun markPublishedManual(id: Long)

    @Query(
        """
        UPDATE scheduled_posts
        SET status = 'FAILED',
            lastError = :error,
            retryCount = :retryCount
        WHERE id = :id
        """
    )
    suspend fun markFailed(id: Long, error: String, retryCount: Int)

    @Query("SELECT localVideoPath FROM scheduled_posts WHERE videoDeleted = 0 AND localVideoPath != ''")
    suspend fun getActiveLocalPaths(): List<String>
}
