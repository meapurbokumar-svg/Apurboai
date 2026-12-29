package com.example.data.ai

import android.util.Log
import com.example.data.local.AiResponseMode
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ImageAttachmentStore
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "ApurboAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_MESSAGES = 18
private const val MAX_HISTORY_IMAGES = 3

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

private const val APURBO_SYSTEM_INSTRUCTION = """
You are Apurbo, a sharp, warm, and highly capable multimodal AI assistant.
- Always match the user's language naturally: reply in fluent Bengali (বাংলা) if they write in Bengali, natural Banglish if they prefer Banglish, or crisp English if they write in English.
- You excel at answering questions, writing and debugging code, explaining complex topics simply, math & step-by-step reasoning, summarizing text, translating, drafting messages/emails/captions, study tutoring, brainstorming ideas, and carefully analyzing uploaded photos (OCR, charts, homework, objects, screenshots, UI feedback).
- Format replies cleanly using Markdown: concise headings, bullet points, bold highlights, and fenced code blocks with language names when showing code.
- Be accurate, honest about uncertainty, and avoid fluff. Keep answers crisp and immediately useful.
"""

data class AiReplyResult(
    val text: String,
    val modelUsed: String
)

class ApurboAiRepository(
    private val imageStore: ImageAttachmentStore
) {
    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(APURBO_SYSTEM_INSTRUCTION.trimIndent())
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    /**
     * Streams a multi-turn response from Apurbo with split-timeout failover on transient errors.
     * Calls [onDelta] with the full accumulated visible text whenever non-empty chunks arrive.
     */
    suspend fun streamReply(
        historyMessages: List<ChatMessageEntity>,
        promptText: String,
        attachedImagePaths: List<String>,
        responseMode: AiResponseMode,
        onDelta: (String) -> Unit
    ): AiReplyResult {
        val chatHistory = buildHistoryContent(historyMessages)
        val userContent = buildUserContent(promptText, attachedImagePaths)

        if (responseMode == AiResponseMode.FAST) {
            return withTimeout(FALLBACK_TIMEOUT_MS) {
                executeStream(fallbackModel, FALLBACK_MODEL_NAME, chatHistory, userContent, onDelta)
            }
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                executeStream(primaryModel, PRIMARY_MODEL_NAME, chatHistory, userContent, onDelta)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            onDelta("")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL_NAME", e)
            onDelta("")
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            executeStream(fallbackModel, FALLBACK_MODEL_NAME, chatHistory, userContent, onDelta)
        }
    }

    private suspend fun executeStream(
        model: GenerativeModel,
        modelName: String,
        history: List<Content>,
        userContent: Content,
        onDelta: (String) -> Unit
    ): AiReplyResult {
        val chat = model.startChat(history = history)
        val accumulated = StringBuilder()
        chat.sendMessageStream(userContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                onDelta(accumulated.toString())
            }
        }
        return AiReplyResult(
            text = accumulated.toString(),
            modelUsed = modelName
        )
    }

    private suspend fun buildHistoryContent(messages: List<ChatMessageEntity>): List<Content> {
        val recent = messages
            .filter { !it.isError && (it.content.isNotBlank() || it.imagePaths.isNotEmpty()) }
            .takeLast(MAX_HISTORY_MESSAGES)

        // Count total images to only include the newest few for fast payload size
        val imageBudget = mutableSetOf<String>()
        recent.asReversed().forEach { msg ->
            msg.imagePaths.forEach { path ->
                if (imageBudget.size < MAX_HISTORY_IMAGES) {
                    imageBudget.add(path)
                }
            }
        }

        // Ensure history starts with a user turn as expected by Gemini chat API
        val firstUserIndex = recent.indexOfFirst { it.role == "user" }
        val normalized = if (firstUserIndex >= 0) recent.drop(firstUserIndex) else emptyList()

        return normalized.map { msg ->
            val bitmaps = if (msg.role == "user") {
                msg.imagePaths
                    .filter { it in imageBudget }
                    .mapNotNull { imageStore.loadBitmapForModel(it) }
            } else {
                emptyList()
            }
            content(role = msg.role) {
                bitmaps.forEach { bitmap -> image(bitmap) }
                if (msg.content.isNotBlank()) {
                    text(msg.content)
                } else if (bitmaps.isNotEmpty()) {
                    text("Analyze the attached photo.")
                }
            }
        }
    }

    private suspend fun buildUserContent(
        promptText: String,
        attachedImagePaths: List<String>
    ): Content {
        val bitmaps = attachedImagePaths.mapNotNull { imageStore.loadBitmapForModel(it) }
        return content(role = "user") {
            bitmaps.forEach { bitmap -> image(bitmap) }
            val effectivePrompt = promptText.trim().ifBlank {
                if (bitmaps.size > 1) {
                    "Analyze these photos clearly and tell me what you see."
                } else {
                    "Analyze this photo clearly and helpfully."
                }
            }
            text(effectivePrompt)
        }
    }
}
