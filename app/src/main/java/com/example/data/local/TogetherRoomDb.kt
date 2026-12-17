package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "drafts")
data class LocalDraftEntity(
    @PrimaryKey val conversationId: String,
    val draftText: String,
    val updatedAtMs: Long
)

@Entity(tableName = "scheduled_messages")
data class ScheduledMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val conversationTitle: String,
    val plaintext: String,
    val scheduledForMs: Long,
    val dispatched: Boolean = false
)

@Entity(tableName = "anti_delete_cache")
data class AntiDeleteCacheEntity(
    @PrimaryKey val messageId: String,
    val conversationId: String,
    val senderName: String,
    val plaintext: String,
    val originalTimestampMs: Long
)

@Dao
interface TogetherLocalDao {
    @Query("SELECT * FROM drafts WHERE conversationId = :conversationId LIMIT 1")
    suspend fun getDraft(conversationId: String): LocalDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDraft(draft: LocalDraftEntity)

    @Query("DELETE FROM drafts WHERE conversationId = :conversationId")
    suspend fun deleteDraft(conversationId: String)

    @Query("SELECT * FROM scheduled_messages WHERE dispatched = 0 ORDER BY scheduledForMs ASC")
    fun observePendingScheduled(): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE dispatched = 0 AND scheduledForMs <= :nowMs")
    suspend fun getDueScheduled(nowMs: Long): List<ScheduledMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduled(msg: ScheduledMessageEntity)

    @Query("UPDATE scheduled_messages SET dispatched = 1 WHERE id = :id")
    suspend fun markScheduledDispatched(id: String)

    @Query("DELETE FROM scheduled_messages WHERE id = :id")
    suspend fun deleteScheduled(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheDecryptedMessage(item: AntiDeleteCacheEntity)

    @Query("SELECT * FROM anti_delete_cache WHERE conversationId = :conversationId")
    fun observeAntiDeleteForConversation(conversationId: String): Flow<List<AntiDeleteCacheEntity>>

    @Query("SELECT COUNT(*) FROM anti_delete_cache")
    suspend fun cachedMessageCount(): Int

    @Query("DELETE FROM anti_delete_cache")
    suspend fun clearAntiDeleteCache()
}

@Database(
    entities = [
        LocalDraftEntity::class,
        ScheduledMessageEntity::class,
        AntiDeleteCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TogetherRoomDb : RoomDatabase() {
    abstract fun localDao(): TogetherLocalDao

    companion object {
        @Volatile
        private var INSTANCE: TogetherRoomDb? = null

        fun getInstance(context: Context): TogetherRoomDb {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TogetherRoomDb::class.java,
                    "together_local_vault.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
