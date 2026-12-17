package com.example.ui.viewmodel

import android.content.Context
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AntiDeleteCacheEntity
import com.example.data.local.LocalDraftEntity
import com.example.data.local.ScheduledMessageEntity
import com.example.data.local.TogetherRoomDb
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.TogetherSettings
import com.example.data.model.UserProfile
import com.example.data.remote.AiRepository
import com.example.data.remote.AiTurn
import com.example.data.remote.ChatRepository
import com.example.data.remote.DecryptedChatMessage
import com.example.data.remote.UserRepository
import com.example.service.AudioRecorderPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(
    private val appContext: Context,
    val currentUserId: String,
    val conversationId: String
) : ViewModel() {

    private val chatRepo = ChatRepository(appContext)
    private val userRepo = UserRepository(appContext)
    private val aiRepo = AiRepository()
    private val localDb = TogetherRoomDb.getInstance(appContext)
    val audioEngine = AudioRecorderPlayer(appContext)

    val conversationState: StateFlow<Conversation?> = chatRepo.observeConversation(conversationId)
        .catch { e -> if (e is CancellationException) throw e else emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val messagesState: StateFlow<List<DecryptedChatMessage>> =
        chatRepo.observeMessages(conversationId, currentUserId)
            .map { list ->
                list.filter { it.expiresAtMs == 0L || it.expiresAtMs > System.currentTimeMillis() }
                    .map { msg -> chatRepo.decryptMessage(appContext, currentUserId, msg) }
            }
            .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val antiDeleteCacheState: StateFlow<List<AntiDeleteCacheEntity>> =
        localDb.localDao().observeAntiDeleteForConversation(conversationId)
            .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _peerProfile = MutableStateFlow<UserProfile?>(null)
    val peerProfile: StateFlow<UserProfile?> = _peerProfile.asStateFlow()

    private val _draftText = MutableStateFlow("")
    val draftText: StateFlow<String> = _draftText.asStateFlow()

    private val _replyTarget = MutableStateFlow<DecryptedChatMessage?>(null)
    val replyTarget: StateFlow<DecryptedChatMessage?> = _replyTarget.asStateFlow()

    private val _editingMessage = MutableStateFlow<DecryptedChatMessage?>(null)
    val editingMessage: StateFlow<DecryptedChatMessage?> = _editingMessage.asStateFlow()

    private val _aiStreamingPreview = MutableStateFlow<String?>(null)
    val aiStreamingPreview: StateFlow<String?> = _aiStreamingPreview.asStateFlow()

    private val _isSendingToAi = MutableStateFlow(false)
    val isSendingToAi: StateFlow<Boolean> = _isSendingToAi.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _explicitAiContext = MutableStateFlow<String?>(null)
    val explicitAiContext: StateFlow<String?> = _explicitAiContext.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // In-memory reset cursor when user taps "New AI Session" inside conversation
    private val _aiContextCutoffMs = MutableStateFlow(0L)

    init {
        viewModelScope.launch {
            val savedDraft = localDb.localDao().getDraft(conversationId)
            if (savedDraft != null && savedDraft.draftText.isNotBlank()) {
                _draftText.value = savedDraft.draftText
            }
        }
        viewModelScope.launch {
            conversationState.collect { conv ->
                if (conv != null && conv.type == "direct") {
                    val peerUid = conv.memberUids.firstOrNull { it != currentUserId }
                    if (peerUid != null && _peerProfile.value?.userId != peerUid) {
                        _peerProfile.value = userRepo.getUserProfile(peerUid)
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun onDraftChanged(text: String, settings: TogetherSettings) {
        _draftText.value = text
        viewModelScope.launch {
            if (text.isBlank()) {
                localDb.localDao().deleteDraft(conversationId)
            } else {
                localDb.localDao().saveDraft(LocalDraftEntity(conversationId, text, System.currentTimeMillis()))
            }
            val conv = conversationState.value ?: return@launch
            chatRepo.updateTypingOrRecordingIndicator(
                conversation = conv,
                isTyping = text.isNotBlank(),
                isRecording = _isRecordingVoice.value,
                allowTypingBroadcast = settings.showTypingIndicators,
                allowRecordingBroadcast = settings.showRecordingIndicators
            )
        }
    }

    fun setReplyTarget(msg: DecryptedChatMessage?) {
        _replyTarget.value = msg
        _editingMessage.value = null
    }

    fun startEditing(msg: DecryptedChatMessage) {
        _editingMessage.value = msg
        _replyTarget.value = null
        _draftText.value = msg.displayText
    }

    fun cancelEditing() {
        _editingMessage.value = null
        _draftText.value = ""
    }

    fun attachMessageToAiContext(msg: DecryptedChatMessage) {
        _explicitAiContext.value = "${msg.raw.senderName}: ${msg.displayText}"
        _statusBanner.value = "Selected message attached as explicit AI context."
    }

    fun clearExplicitAiContext() {
        _explicitAiContext.value = null
    }

    fun startNewAiSession() {
        _aiContextCutoffMs.value = System.currentTimeMillis()
        _explicitAiContext.value = null
        _statusBanner.value = "Started a fresh private AI session for this conversation."
    }

    /**
     * Button 1: Send to Person (Real E2EE delivery to conversation members only).
     */
    fun sendToPerson(
        senderName: String,
        settings: TogetherSettings,
        overrideText: String? = null,
        messageType: String = "text",
        attachmentBytes: ByteArray? = null,
        attachmentMeta: String = ""
    ) {
        val conv = conversationState.value ?: return
        val text = (overrideText ?: _draftText.value).trim()
        if (text.isEmpty() && attachmentBytes == null) return

        val editing = _editingMessage.value
        val reply = _replyTarget.value
        if (overrideText == null) {
            _draftText.value = ""
        }
        _replyTarget.value = null
        _editingMessage.value = null

        viewModelScope.launch {
            localDb.localDao().deleteDraft(conversationId)
            chatRepo.updateTypingOrRecordingIndicator(
                conversation = conv,
                isTyping = false,
                isRecording = false,
                allowTypingBroadcast = settings.showTypingIndicators,
                allowRecordingBroadcast = settings.showRecordingIndicators
            )
            val res = if (editing != null) {
                chatRepo.editHumanMessage(appContext, conv, editing.raw, text)
            } else {
                chatRepo.sendHumanMessage(
                    context = appContext,
                    conversation = conv,
                    senderName = senderName,
                    plaintext = text,
                    messageType = messageType,
                    attachmentBytes = attachmentBytes,
                    attachmentMeta = attachmentMeta,
                    replyToId = reply?.raw?.id.orEmpty(),
                    replyPreview = reply?.displayText.orEmpty(),
                    antiDeleteEnabled = settings.antiDeleteMessages
                )
            }
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to deliver message."
            }
        }
    }

    /**
     * Button 2: Send to AI ✨ (Calls Firebase AI Logic Gemini; inserts private prompt + AI response into the SAME chat).
     * Never silently inspects human messages unless explicitly attached via [explicitAiContext] or action chip.
     */
    fun sendToAi(
        senderName: String,
        overridePrompt: String? = null,
        explicitSnippetOverride: String? = null
    ) {
        val conv = conversationState.value ?: return
        val prompt = (overridePrompt ?: _draftText.value).trim()
        if (prompt.isEmpty()) return

        if (overridePrompt == null) {
            _draftText.value = ""
        }
        val snippet = explicitSnippetOverride ?: _explicitAiContext.value
        _explicitAiContext.value = null

        viewModelScope.launch {
            localDb.localDao().deleteDraft(conversationId)
            _isSendingToAi.value = true
            _aiStreamingPreview.value = "Thinking..."

            // Save user's AI prompt inside the same chat (private to sender)
            chatRepo.saveAiMessageInConversation(
                conversation = conv,
                senderName = senderName,
                isPrompt = true,
                text = prompt,
                sharedWithMembers = false
            )

            // Build history ONLY from prior AI turns after the session reset cutoff
            val cutoff = _aiContextCutoffMs.value
            val priorAiTurns = messagesState.value
                .filter {
                    (it.raw.senderType == "ai_prompt" || it.raw.senderType == "ai_response") &&
                        (it.raw.createdAt?.toDate()?.time ?: Long.MAX_VALUE) >= cutoff
                }
                .map { AiTurn(isUserPrompt = it.raw.senderType == "ai_prompt", text = it.displayText) }

            var finalResponse = ""
            var streamError: String? = null
            aiRepo.streamConversationAiReply(
                historyTurns = priorAiTurns,
                promptText = prompt,
                explicitContextSnippet = snippet
            ).collect { result ->
                result.onSuccess { partial ->
                    finalResponse = partial
                    _aiStreamingPreview.value = partial
                }.onFailure { err ->
                    streamError = err.localizedMessage ?: "Gemini AI call failed."
                }
            }

            _aiStreamingPreview.value = null
            _isSendingToAi.value = false

            val textToPersist = if (finalResponse.isNotBlank()) {
                finalResponse
            } else {
                "AI could not complete the request: ${streamError ?: "Unknown error"}"
            }
            chatRepo.saveAiMessageInConversation(
                conversation = conv,
                senderName = "TOGETHER AI ✨",
                isPrompt = false,
                text = textToPersist,
                sharedWithMembers = false
            )
        }
    }

    fun shareAiBubbleWithConversation(messageId: String) {
        val conv = conversationState.value ?: return
        viewModelScope.launch {
            val res = chatRepo.shareAiMessageWithConversation(conv, messageId)
            _statusBanner.value = res.fold(
                { "AI response shared with conversation members." },
                { it.localizedMessage ?: "Failed to share AI response." }
            )
        }
    }

    fun scheduleMessage(plaintext: String, delayMinutes: Long) {
        val conv = conversationState.value ?: return
        if (plaintext.isBlank()) return
        viewModelScope.launch {
            val targetMs = System.currentTimeMillis() + (delayMinutes * 60_000L)
            localDb.localDao().insertScheduled(
                ScheduledMessageEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = conv.id,
                    conversationTitle = conv.title,
                    plaintext = plaintext.trim(),
                    scheduledForMs = targetMs
                )
            )
            _draftText.value = ""
            localDb.localDao().deleteDraft(conversationId)
            _statusBanner.value = "Message scheduled for $delayMinutes minute(s) from now."
        }
    }

    fun startVoiceRecording(settings: TogetherSettings) {
        val started = audioEngine.startRecording()
        if (started) {
            _isRecordingVoice.value = true
            viewModelScope.launch {
                val conv = conversationState.value ?: return@launch
                chatRepo.updateTypingOrRecordingIndicator(
                    conversation = conv,
                    isTyping = false,
                    isRecording = true,
                    allowTypingBroadcast = settings.showTypingIndicators,
                    allowRecordingBroadcast = settings.showRecordingIndicators
                )
            }
        } else {
            _statusBanner.value = "Could not access microphone for recording."
        }
    }

    fun stopAndSendVoiceRecording(senderName: String, settings: TogetherSettings) {
        _isRecordingVoice.value = false
        val conv = conversationState.value ?: return
        val result = audioEngine.stopRecordingAndGetBytes()
        viewModelScope.launch {
            chatRepo.updateTypingOrRecordingIndicator(
                conversation = conv,
                isTyping = false,
                isRecording = false,
                allowTypingBroadcast = settings.showTypingIndicators,
                allowRecordingBroadcast = settings.showRecordingIndicators
            )
        }
        if (result == null) {
            _statusBanner.value = "Voice recording was too short."
            return
        }
        val (bytes, durationMs) = result
        val sec = (durationMs / 1000L).coerceAtLeast(1L)
        sendToPerson(
            senderName = senderName,
            settings = settings,
            overrideText = "Voice message (${sec}s)",
            messageType = "voice",
            attachmentBytes = bytes.take(240_000).toByteArray(),
            attachmentMeta = "{\"durationSec\":$sec}"
        )
    }

    fun cancelVoiceRecording(settings: TogetherSettings) {
        _isRecordingVoice.value = false
        audioEngine.cancelRecording()
        viewModelScope.launch {
            val conv = conversationState.value ?: return@launch
            chatRepo.updateTypingOrRecordingIndicator(
                conversation = conv,
                isTyping = false,
                isRecording = false,
                allowTypingBroadcast = settings.showTypingIndicators,
                allowRecordingBroadcast = settings.showRecordingIndicators
            )
        }
    }

    fun playOrStopVoice(msg: ChatMessage) {
        if (_playingMessageId.value == msg.id) {
            audioEngine.stopPlayback()
            _playingMessageId.value = null
            return
        }
        val bytes = chatRepo.decryptAttachmentBytes(appContext, currentUserId, msg.attachmentCiphertext)
        if (bytes == null) {
            _statusBanner.value = "Unable to decrypt voice attachment."
            return
        }
        _playingMessageId.value = msg.id
        audioEngine.playBytes(bytes, _playbackSpeed.value) {
            _playingMessageId.value = null
        }
    }

    fun cyclePlaybackSpeed() {
        _playbackSpeed.value = when (_playbackSpeed.value) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
    }

    fun decryptAttachment(msg: ChatMessage): ByteArray? =
        chatRepo.decryptAttachmentBytes(appContext, currentUserId, msg.attachmentCiphertext)

    fun toggleReaction(msg: ChatMessage, emoji: String) {
        viewModelScope.launch { chatRepo.toggleReaction(conversationId, msg, emoji) }
    }

    fun togglePin(msg: ChatMessage) {
        viewModelScope.launch { chatRepo.togglePinMessage(conversationId, msg.id, !msg.pinned) }
    }

    fun toggleStar(msg: ChatMessage) {
        viewModelScope.launch { chatRepo.toggleStarMessage(conversationId, msg) }
    }

    fun deleteForEveryone(msg: ChatMessage) {
        viewModelScope.launch { chatRepo.deleteMessageForEveryone(conversationId, msg.id) }
    }

    fun forwardMessageToConversation(targetConv: Conversation, senderName: String, dec: DecryptedChatMessage, settings: TogetherSettings) {
        viewModelScope.launch {
            chatRepo.sendHumanMessage(
                context = appContext,
                conversation = targetConv,
                senderName = senderName,
                plaintext = "[Forwarded] ${dec.displayText}",
                antiDeleteEnabled = settings.antiDeleteMessages
            )
            _statusBanner.value = "Forwarded to ${targetConv.title}."
        }
    }

    fun markMessagesVisibleRead(settings: TogetherSettings) {
        val rawMsgs = messagesState.value.map { it.raw }
        if (rawMsgs.isEmpty()) return
        viewModelScope.launch {
            if (settings.antiDeleteMessages) {
                for (dec in messagesState.value) {
                    if (!dec.raw.deletedForEveryone && dec.raw.senderType == "human") {
                        runCatching {
                            localDb.localDao().cacheDecryptedMessage(
                                AntiDeleteCacheEntity(
                                    messageId = dec.raw.id,
                                    conversationId = conversationId,
                                    senderName = dec.raw.senderName,
                                    plaintext = dec.displayText,
                                    originalTimestampMs = dec.raw.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }
                }
            }
            if (settings.showDeliveredIndicators || settings.showBlueTicks) {
                chatRepo.markMessagesDeliveredAndRead(
                    conversationId = conversationId,
                    messages = rawMsgs,
                    sendReadReceipt = settings.showBlueTicks
                )
            }
        }
    }

    fun setDisappearingTimer(seconds: Long) {
        viewModelScope.launch {
            chatRepo.updateDisappearingTimer(conversationId, seconds)
            _statusBanner.value = if (seconds == 0L) "Disappearing messages turned off." else "Disappearing timer set."
        }
    }

    fun updateGroup(title: String, desc: String, announcement: String, memberUids: List<String>, adminUids: List<String>) {
        viewModelScope.launch {
            chatRepo.updateGroupDetails(conversationId, title, desc, announcement, memberUids, adminUids)
            _statusBanner.value = "Group details updated."
        }
    }

    suspend fun exportEncryptedBackup(passphrase: String, allConversations: List<Conversation>): Result<String> {
        val currentMap = mapOf(conversationId to messagesState.value)
        return chatRepo.exportEncryptedBackup(appContext, passphrase, allConversations, currentMap)
    }

    override fun onCleared() {
        audioEngine.stopPlayback()
        audioEngine.cancelRecording()
        super.onCleared()
    }

    companion object {
        fun factory(context: Context, userId: String, conversationId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ChatViewModel(context.applicationContext, userId, conversationId)
                }
            }
    }
}
