package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "chat_tabs")
data class ChatTabEntity(
    @PrimaryKey val id: String,
    val title: String,
    val isPinned: Boolean = false,
    val isAutoTitled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatTabEntity::class,
            parentColumns = ["id"],
            childColumns = ["tabId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["tabId"])]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val tabId: String,
    val role: String, // "user" or "model"
    val content: String,
    /** Pipe-delimited absolute file paths inside app internal filesDir/attachments/. */
    val imagePathsSerialized: String = "",
    val isError: Boolean = false,
    val modelUsed: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val imagePaths: List<String>
        get() = if (imagePathsSerialized.isBlank()) {
            emptyList()
        } else {
            imagePathsSerialized.split("|").filter { it.isNotBlank() }
        }
}
