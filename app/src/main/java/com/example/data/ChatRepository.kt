package com.example.data

import android.net.Uri
import com.example.data.local.ChatDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatTabEntity
import com.example.data.local.ImageAttachmentStore
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ChatRepository(
    private val chatDao: ChatDao,
    val imageStore: ImageAttachmentStore
) {
    val allTabs: Flow<List<ChatTabEntity>> = chatDao.observeAllTabs()
    val totalMessageCount: Flow<Int> = chatDao.observeTotalMessageCount()

    fun observeMessages(tabId: String): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessagesForTab(tabId)

    suspend fun getMessages(tabId: String): List<ChatMessageEntity> =
        chatDao.getMessagesForTab(tabId)

    suspend fun getTabCount(): Int = chatDao.getTabCount()

    suspend fun createNewTab(title: String = "New Chat"): ChatTabEntity {
        val now = System.currentTimeMillis()
        val tab = ChatTabEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            createdAt = now,
            updatedAt = now
        )
        chatDao.upsertTab(tab)
        return tab
    }

    suspend fun renameTab(tabId: String, newTitle: String, autoTitled: Boolean = false) {
        val trimmed = newTitle.trim().ifBlank { "New Chat" }
        chatDao.renameTab(
            tabId = tabId,
            title = trimmed.take(42),
            isAutoTitled = autoTitled,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun setPinned(tabId: String, pinned: Boolean) {
        chatDao.setPinned(tabId, pinned)
    }

    suspend fun deleteTab(tabId: String) {
        val serializedLists = chatDao.getImagePathsForTab(tabId)
        serializedLists.forEach { serialized ->
            serialized.split("|").filter { it.isNotBlank() }.forEach { path ->
                imageStore.deleteFile(path)
            }
        }
        chatDao.deleteTab(tabId)
    }

    suspend fun clearAllChats() {
        imageStore.deleteAllFiles()
        chatDao.deleteAllTabs()
    }

    suspend fun addMessage(
        tabId: String,
        role: String,
        content: String,
        imagePaths: List<String> = emptyList(),
        isError: Boolean = false,
        modelUsed: String? = null
    ): ChatMessageEntity {
        val now = System.currentTimeMillis()
        val message = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            tabId = tabId,
            role = role,
            content = content,
            imagePathsSerialized = imagePaths.joinToString("|"),
            isError = isError,
            modelUsed = modelUsed,
            createdAt = now
        )
        chatDao.insertMessage(message)
        chatDao.touchTab(tabId, now)

        val tab = chatDao.getTabById(tabId)
        if (role == "user" && tab != null && !tab.isAutoTitled && tab.title == "New Chat") {
            val autoTitle = generateTabTitle(content, hasImages = imagePaths.isNotEmpty())
            chatDao.renameTab(tabId, autoTitle, isAutoTitled = true, updatedAt = now)
        }
        return message
    }

    suspend fun deleteMessage(messageId: String) {
        chatDao.deleteMessage(messageId)
    }

    suspend fun deleteMessagesAfter(tabId: String, afterTimestamp: Long) {
        chatDao.deleteMessagesAfter(tabId, afterTimestamp)
    }

    suspend fun importPhoto(uri: Uri): String? = imageStore.importFromUri(uri)

    suspend fun removePendingPhoto(path: String) = imageStore.deleteFile(path)

    private fun generateTabTitle(text: String, hasImages: Boolean): String {
        val cleaned = text.replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) {
            return if (hasImages) "Photo Analysis" else "New Chat"
        }
        return if (cleaned.length <= 30) cleaned else cleaned.take(28).trimEnd() + "…"
    }
}
