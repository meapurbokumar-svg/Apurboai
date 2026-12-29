package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_tabs ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllTabs(): Flow<List<ChatTabEntity>>

    @Query("SELECT * FROM chat_tabs WHERE id = :tabId LIMIT 1")
    suspend fun getTabById(tabId: String): ChatTabEntity?

    @Query("SELECT COUNT(*) FROM chat_tabs")
    suspend fun getTabCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: ChatTabEntity)

    @Query("UPDATE chat_tabs SET title = :title, isAutoTitled = :isAutoTitled, updatedAt = :updatedAt WHERE id = :tabId")
    suspend fun renameTab(tabId: String, title: String, isAutoTitled: Boolean, updatedAt: Long)

    @Query("UPDATE chat_tabs SET isPinned = :isPinned WHERE id = :tabId")
    suspend fun setPinned(tabId: String, isPinned: Boolean)

    @Query("UPDATE chat_tabs SET updatedAt = :updatedAt WHERE id = :tabId")
    suspend fun touchTab(tabId: String, updatedAt: Long)

    @Query("DELETE FROM chat_tabs WHERE id = :tabId")
    suspend fun deleteTab(tabId: String)

    @Query("DELETE FROM chat_tabs")
    suspend fun deleteAllTabs()

    @Query("SELECT * FROM chat_messages WHERE tabId = :tabId ORDER BY createdAt ASC")
    fun observeMessagesForTab(tabId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE tabId = :tabId ORDER BY createdAt ASC")
    suspend fun getMessagesForTab(tabId: String): List<ChatMessageEntity>

    @Query("SELECT imagePathsSerialized FROM chat_messages WHERE tabId = :tabId AND imagePathsSerialized != ''")
    suspend fun getImagePathsForTab(tabId: String): List<String>

    @Query("SELECT COUNT(*) FROM chat_messages")
    fun observeTotalMessageCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("DELETE FROM chat_messages WHERE tabId = :tabId AND createdAt > :afterTimestamp")
    suspend fun deleteMessagesAfter(tabId: String, afterTimestamp: Long)
}
