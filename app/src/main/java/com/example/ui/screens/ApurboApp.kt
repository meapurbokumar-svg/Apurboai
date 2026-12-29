package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ChatTabEntity
import com.example.ui.AppScreen
import com.example.ui.GenerationState
import com.example.ui.MAX_ATTACHMENTS_PER_MESSAGE
import com.example.ui.MainViewModel
import com.example.ui.components.ApurboMessageItem
import com.example.ui.components.ApurboTopBar
import com.example.ui.components.BrowserTabStrip
import com.example.ui.components.ChatHistoryDrawerContent
import com.example.ui.components.ClearHistoryConfirmDialog
import com.example.ui.components.ComposerBar
import com.example.ui.components.EmptyTabHero
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.RenameTabDialog
import com.example.ui.components.StreamingApurboItem
import com.example.ui.components.UserMessageBubble
import com.example.ui.theme.LocalApurboPalette
import kotlinx.coroutines.launch

@Composable
fun ApurboApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val totalMessageCount by viewModel.totalMessageCount.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val palette = LocalApurboPalette.current

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var renameTargetTab by remember { mutableStateOf<ChatTabEntity?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_ATTACHMENTS_PER_MESSAGE)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.attachPhotos(uris)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isGeneratingForActiveTab = when (val state = generationState) {
        is GenerationState.Loading -> state.tabId == activeTabId
        is GenerationState.Streaming -> state.tabId == activeTabId
        GenerationState.Idle -> false
    }

    val streamingTextForActiveTab = (generationState as? GenerationState.Streaming)
        ?.takeIf { it.tabId == activeTabId }
        ?.text

    LaunchedEffect(messages.size, streamingTextForActiveTab != null, activeTabId) {
        val targetIndex = messages.size + if (isGeneratingForActiveTab) 1 else 0
        if (targetIndex > 0) {
            listState.animateScrollToItem(targetIndex - 1)
        }
    }

    fun copyText(text: String, toastMessage: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Apurbo", text))
        viewModel.showMessage(toastMessage)
    }

    fun shareText(text: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share via"))
    }

    fun openEmail(email: String) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$email")
            putExtra(Intent.EXTRA_SUBJECT, "Apurbo AI App Feedback")
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            viewModel.showMessage(context.getString(R.string.no_email_app))
        }
    }

    fun launchPhotoPicker() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screen_transition"
    ) { screen ->
        when (screen) {
            AppScreen.SETTINGS -> {
                SettingsScreen(
                    preferences = preferences,
                    tabCount = tabs.size,
                    messageCount = totalMessageCount,
                    onBack = viewModel::navigateBackToChat,
                    onThemeModeChange = viewModel::setThemeMode,
                    onAccentThemeChange = viewModel::setAccentTheme,
                    onAiModeChange = viewModel::setAiResponseMode,
                    onShowTimestampsChange = viewModel::setShowTimestamps,
                    onRequestClearHistory = { showClearHistoryDialog = true },
                    onEmailDeveloper = ::openEmail,
                    onCopyEmail = { email -> copyText(email, context.getString(R.string.email_copied)) }
                )
            }

            AppScreen.CHAT -> {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ChatHistoryDrawerContent(
                            tabs = tabs,
                            activeTabId = activeTabId,
                            onSelectTab = { id ->
                                viewModel.selectTab(id)
                                scope.launch { drawerState.close() }
                            },
                            onNewTab = {
                                viewModel.createNewTab()
                                scope.launch { drawerState.close() }
                            },
                            onRenameTab = { tab -> renameTargetTab = tab },
                            onTogglePinTab = { tab -> viewModel.togglePinTab(tab.id, tab.isPinned) },
                            onDeleteTab = { tab -> viewModel.deleteTab(tab.id) },
                            onOpenSettings = {
                                scope.launch { drawerState.close() }
                                viewModel.navigateToSettings()
                            }
                        )
                    }
                ) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            ComposerBar(
                                text = composerText,
                                pendingAttachments = pendingAttachments,
                                isGenerating = generationState !is GenerationState.Idle,
                                onTextChange = viewModel::updateComposerText,
                                onPickPhotos = ::launchPhotoPicker,
                                onRemoveAttachment = viewModel::removePendingPhoto,
                                onPreviewImage = { previewImagePath = it },
                                onSend = viewModel::sendMessage,
                                onStop = { viewModel.stopGeneration(savePartial = true) }
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            palette.glowPrimary.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
                                            Color.Transparent,
                                            Color.Transparent
                                        )
                                    )
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                ApurboTopBar(
                                    isDark = palette.isDark,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onToggleTheme = { viewModel.toggleQuickDarkLight(palette.isDark) },
                                    onOpenSettings = viewModel::navigateToSettings
                                )

                                BrowserTabStrip(
                                    tabs = tabs,
                                    activeTabId = activeTabId,
                                    onSelectTab = viewModel::selectTab,
                                    onCloseTab = viewModel::deleteTab,
                                    onNewTab = { viewModel.createNewTab() }
                                )

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                    thickness = 0.75.dp
                                )

                                if (messages.isEmpty() && !isGeneratingForActiveTab) {
                                    EmptyTabHero(
                                        onPromptSelected = viewModel::sendQuickPrompt,
                                        onFillPrompt = viewModel::updateComposerText,
                                        onPickPhoto = ::launchPhotoPicker,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .widthIn(max = 760.dp)
                                                .fillMaxSize(),
                                            contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(messages, key = { it.id }) { msg ->
                                                if (msg.role == "user") {
                                                    UserMessageBubble(
                                                        message = msg,
                                                        showTimestamp = preferences.showTimestamps,
                                                        onPreviewImage = { previewImagePath = it }
                                                    )
                                                } else {
                                                    ApurboMessageItem(
                                                        message = msg,
                                                        showTimestamp = preferences.showTimestamps,
                                                        isSpeaking = speakingMessageId == msg.id,
                                                        onCopy = { copyText(it, context.getString(R.string.copied_to_clipboard)) },
                                                        onCopyCode = { copyText(it, context.getString(R.string.code_copied)) },
                                                        onShare = ::shareText,
                                                        onReadAloud = { viewModel.toggleReadAloud(msg.id, msg.content) },
                                                        onRegenerate = { viewModel.regenerateFromErrorOrReply(msg) }
                                                    )
                                                }
                                            }

                                            if (isGeneratingForActiveTab) {
                                                item(key = "streaming_apurbo") {
                                                    StreamingApurboItem(
                                                        streamingText = streamingTextForActiveTab,
                                                        onCopyCode = { copyText(it, context.getString(R.string.code_copied)) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewImagePath?.let { path ->
        FullScreenImageDialog(
            imagePath = path,
            onDismiss = { previewImagePath = null }
        )
    }

    renameTargetTab?.let { tab ->
        RenameTabDialog(
            currentTitle = tab.title,
            onDismiss = { renameTargetTab = null },
            onSave = { newTitle ->
                viewModel.renameTab(tab.id, newTitle)
                renameTargetTab = null
            }
        )
    }

    if (showClearHistoryDialog) {
        ClearHistoryConfirmDialog(
            onDismiss = { showClearHistoryDialog = false },
            onConfirm = {
                showClearHistoryDialog = false
                viewModel.clearAllChats()
            }
        )
    }
}
