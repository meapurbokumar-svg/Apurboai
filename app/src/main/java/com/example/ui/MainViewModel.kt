package com.example.ui

import android.app.Application
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.ai.ApurboAiRepository
import com.example.data.local.AiResponseMode
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatTabEntity
import com.example.data.local.ImageAttachmentStore
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "MainViewModel"
const val MAX_ATTACHMENTS_PER_MESSAGE = 3

sealed interface GenerationState {
    data object Idle : GenerationState
    data class Loading(val tabId: String) : GenerationState
    data class Streaming(val tabId: String, val text: String) : GenerationState
}

enum class AppScreen {
    CHAT,
    SETTINGS
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val imageStore = ImageAttachmentStore(application)
    private val chatRepository = ChatRepository(database.chatDao(), imageStore)
    private val aiRepository = ApurboAiRepository(imageStore)
    private val preferencesRepository = PreferencesRepository(application)

    private val _currentScreen = MutableStateFlow(AppScreen.CHAT)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    val tabs: StateFlow<List<ChatTabEntity>> = chatRepository.allTabs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalMessageCount: StateFlow<Int> = chatRepository.totalMessageCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeTabId
        .flatMapLatest { tabId ->
            if (tabId == null) flowOf(emptyList()) else chatRepository.observeMessages(tabId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<String>>(emptyList())
    val pendingAttachments: StateFlow<List<String>> = _pendingAttachments.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var generationJob: Job? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    init {
        viewModelScope.launch {
            chatRepository.allTabs.collect { tabList ->
                val currentActive = _activeTabId.value
                if (tabList.isEmpty()) {
                    val created = chatRepository.createNewTab()
                    _activeTabId.value = created.id
                } else if (currentActive == null || tabList.none { it.id == currentActive }) {
                    _activeTabId.value = tabList.first().id
                }
            }
        }
    }

    fun navigateToSettings() {
        _currentScreen.value = AppScreen.SETTINGS
    }

    fun navigateBackToChat() {
        _currentScreen.value = AppScreen.CHAT
    }

    fun updateComposerText(text: String) {
        _composerText.value = text
    }

    fun selectTab(tabId: String) {
        _activeTabId.value = tabId
        _currentScreen.value = AppScreen.CHAT
    }

    fun createNewTab(initialPrompt: String? = null) {
        viewModelScope.launch {
            val newTab = chatRepository.createNewTab()
            _activeTabId.value = newTab.id
            _currentScreen.value = AppScreen.CHAT
            if (!initialPrompt.isNullOrBlank()) {
                _composerText.value = initialPrompt
            }
        }
    }

    fun renameTab(tabId: String, title: String) {
        viewModelScope.launch {
            chatRepository.renameTab(tabId, title, autoTitled = true)
        }
    }

    fun togglePinTab(tabId: String, currentlyPinned: Boolean) {
        viewModelScope.launch {
            chatRepository.setPinned(tabId, !currentlyPinned)
        }
    }

    fun deleteTab(tabId: String) {
        viewModelScope.launch {
            if (_generationState.value.let {
                    (it is GenerationState.Loading && it.tabId == tabId) ||
                        (it is GenerationState.Streaming && it.tabId == tabId)
                }
            ) {
                stopGeneration(savePartial = false)
            }
            val remaining = tabs.value.filterNot { it.id == tabId }
            chatRepository.deleteTab(tabId)
            if (remaining.isEmpty()) {
                val fresh = chatRepository.createNewTab()
                _activeTabId.value = fresh.id
            } else if (_activeTabId.value == tabId) {
                _activeTabId.value = remaining.first().id
            }
        }
    }

    fun clearAllChats() {
        viewModelScope.launch {
            stopGeneration(savePartial = false)
            stopSpeaking()
            chatRepository.clearAllChats()
            val fresh = chatRepository.createNewTab()
            _activeTabId.value = fresh.id
            showMessage("All chats cleared")
        }
    }

    fun attachPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val current = _pendingAttachments.value.toMutableList()
            val remainingSlots = (MAX_ATTACHMENTS_PER_MESSAGE - current.size).coerceAtLeast(0)
            if (remainingSlots == 0) {
                showMessage("You can attach up to $MAX_ATTACHMENTS_PER_MESSAGE photos at once")
                return@launch
            }
            val toImport = uris.take(remainingSlots)
            var failed = 0
            toImport.forEach { uri ->
                val savedPath = chatRepository.importPhoto(uri)
                if (savedPath != null) {
                    current.add(savedPath)
                } else {
                    failed++
                }
            }
            _pendingAttachments.value = current
            if (uris.size > remainingSlots) {
                showMessage("Added $remainingSlots photo(s). Max $MAX_ATTACHMENTS_PER_MESSAGE per message.")
            } else if (failed > 0) {
                showMessage("Couldn't load $failed photo(s)")
            }
        }
    }

    fun removePendingPhoto(path: String) {
        viewModelScope.launch {
            _pendingAttachments.value = _pendingAttachments.value.filterNot { it == path }
            chatRepository.removePendingPhoto(path)
        }
    }

    fun sendQuickPrompt(prompt: String) {
        _composerText.value = prompt
        sendMessage()
    }

    fun sendMessage() {
        val text = _composerText.value.trim()
        val attachments = _pendingAttachments.value.toList()
        if (text.isEmpty() && attachments.isEmpty()) return
        if (_generationState.value !is GenerationState.Idle) return

        viewModelScope.launch {
            val tabId = _activeTabId.value ?: chatRepository.createNewTab().also {
                _activeTabId.value = it.id
            }.id

            val priorHistory = chatRepository.getMessages(tabId)
            _composerText.value = ""
            _pendingAttachments.value = emptyList()

            chatRepository.addMessage(
                tabId = tabId,
                role = "user",
                content = text,
                imagePaths = attachments
            )

            launchAiGeneration(
                tabId = tabId,
                historyMessages = priorHistory,
                promptText = text,
                attachedImagePaths = attachments
            )
        }
    }

    fun regenerateFromErrorOrReply(message: ChatMessageEntity) {
        if (_generationState.value !is GenerationState.Idle) return
        viewModelScope.launch {
            val tabMessages = chatRepository.getMessages(message.tabId)
            val targetIdx = tabMessages.indexOfFirst { it.id == message.id }
            if (targetIdx <= 0) return@launch

            val precedingUser = tabMessages.subList(0, targetIdx).lastOrNull { it.role == "user" }
                ?: return@launch
            val userIdx = tabMessages.indexOfFirst { it.id == precedingUser.id }
            val priorHistory = if (userIdx > 0) tabMessages.subList(0, userIdx) else emptyList()

            chatRepository.deleteMessage(message.id)
            launchAiGeneration(
                tabId = message.tabId,
                historyMessages = priorHistory,
                promptText = precedingUser.content,
                attachedImagePaths = precedingUser.imagePaths
            )
        }
    }

    private fun launchAiGeneration(
        tabId: String,
        historyMessages: List<ChatMessageEntity>,
        promptText: String,
        attachedImagePaths: List<String>
    ) {
        val currentMode = preferences.value.aiResponseMode
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _generationState.value = GenerationState.Loading(tabId)
            try {
                val result = aiRepository.streamReply(
                    historyMessages = historyMessages,
                    promptText = promptText,
                    attachedImagePaths = attachedImagePaths,
                    responseMode = currentMode,
                    onDelta = { accumulated ->
                        if (accumulated.isNotEmpty()) {
                            _generationState.value = GenerationState.Streaming(tabId, accumulated)
                        } else {
                            _generationState.value = GenerationState.Loading(tabId)
                        }
                    }
                )
                if (result.text.isNotBlank()) {
                    chatRepository.addMessage(
                        tabId = tabId,
                        role = "model",
                        content = result.text,
                        modelUsed = result.modelUsed
                    )
                } else {
                    chatRepository.addMessage(
                        tabId = tabId,
                        role = "model",
                        content = "Apurbo returned an empty response. Please try again.",
                        isError = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                chatRepository.addMessage(
                    tabId = tabId,
                    role = "model",
                    content = "Request timed out. Please check your connection and tap Retry.",
                    isError = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                val friendly = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Something went wrong while reaching Apurbo."
                chatRepository.addMessage(
                    tabId = tabId,
                    role = "model",
                    content = friendly,
                    isError = true
                )
            } finally {
                _generationState.value = GenerationState.Idle
            }
        }
    }

    fun stopGeneration(savePartial: Boolean = true) {
        val state = _generationState.value
        generationJob?.cancel()
        generationJob = null
        _generationState.value = GenerationState.Idle
        if (savePartial && state is GenerationState.Streaming && state.text.isNotBlank()) {
            viewModelScope.launch {
                chatRepository.addMessage(
                    tabId = state.tabId,
                    role = "model",
                    content = state.text.trimEnd() + "\n\n_(Stopped)_"
                )
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun toggleQuickDarkLight(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    fun setAccentTheme(accent: AccentTheme) {
        viewModelScope.launch { preferencesRepository.setAccentTheme(accent) }
    }

    fun setAiResponseMode(mode: AiResponseMode) {
        viewModelScope.launch { preferencesRepository.setAiResponseMode(mode) }
    }

    fun setShowTimestamps(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowTimestamps(show) }
    }

    fun showMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun toggleReadAloud(messageId: String, text: String) {
        if (_speakingMessageId.value == messageId) {
            stopSpeaking()
            return
        }
        val cleanText = stripMarkdownForSpeech(text)
        if (cleanText.isBlank()) return

        if (textToSpeech == null) {
            textToSpeech = TextToSpeech(getApplication()) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    speakNow(messageId, cleanText)
                } else {
                    showMessage("Text-to-speech unavailable on this device")
                }
            }
        } else if (ttsReady) {
            speakNow(messageId, cleanText)
        }
    }

    private fun speakNow(messageId: String, text: String) {
        val tts = textToSpeech ?: return
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (hasBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        val langResult = tts.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.US)
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _speakingMessageId.value = messageId
            }

            override fun onDone(utteranceId: String?) {
                if (_speakingMessageId.value == messageId) {
                    _speakingMessageId.value = null
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (_speakingMessageId.value == messageId) {
                    _speakingMessageId.value = null
                }
            }
        })
        _speakingMessageId.value = messageId
        tts.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, messageId)
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
        _speakingMessageId.value = null
    }

    private fun stripMarkdownForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[*_`#>~]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    override fun onCleared() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        super.onCleared()
    }
}
