package com.example.ui.viewmodel

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto.CryptoEngine
import com.example.crypto.TotpManager
import com.example.data.local.ScheduledMessageEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.TogetherRoomDb
import com.example.data.model.CallSession
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.DualSession
import com.example.data.model.NotificationItem
import com.example.data.model.PrivateAccount
import com.example.data.model.SupportMessage
import com.example.data.model.SupportTicket
import com.example.data.model.TogetherSettings
import com.example.data.model.UserDevice
import com.example.data.model.UserProfile
import com.example.data.model.WatchChatMessage
import com.example.data.model.WatchRoom
import com.example.data.model.Whiteboard
import com.example.data.model.WhiteboardStroke
import com.example.data.remote.AiRepository
import com.example.data.remote.CallRepository
import com.example.data.remote.ChatRepository
import com.example.data.remote.CollaborationRepository
import com.example.data.remote.SupportRepository
import com.example.data.remote.UserRepository
import com.example.data.remote.WhiteboardRepository
import com.example.service.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class MainAppViewModel(
    private val appContext: Context,
    val currentUserId: String
) : ViewModel() {

    val userRepo = UserRepository(appContext)
    val chatRepo = ChatRepository(appContext)
    val callRepo = CallRepository(appContext)
    val collabRepo = CollaborationRepository(appContext)
    val whiteboardRepo = WhiteboardRepository(appContext)
    val supportRepo = SupportRepository(appContext)
    val aiRepo = AiRepository()
    private val settingsStore = SettingsDataStore(appContext)
    private val localDb = TogetherRoomDb.getInstance(appContext)

    val settingsState: StateFlow<TogetherSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TogetherSettings())

    val onboardingCompleted: StateFlow<Boolean> = settingsStore.onboardingCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val myProfileState: StateFlow<UiState<UserProfile?>> = userRepo.observeMyProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { e ->
            if (e is CancellationException) throw e
            emit(UiState.Error(e.localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val privateAccountState: StateFlow<UiState<PrivateAccount?>> = userRepo.observePrivateAccount(currentUserId)
        .map<PrivateAccount?, UiState<PrivateAccount?>> { UiState.Success(it) }
        .catch { e ->
            if (e is CancellationException) throw e
            emit(UiState.Error(e.localizedMessage ?: "Failed to load account vault"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val devicesState: StateFlow<List<UserDevice>> = userRepo.observeDevices(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contactsState: StateFlow<List<ContactEntry>> = userRepo.observeContacts(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notificationsState: StateFlow<List<NotificationItem>> = userRepo.observeNotifications(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val discoverableUsersState: StateFlow<List<UserProfile>> = userRepo.observeDiscoverableUsers()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversationsState: StateFlow<List<Conversation>> = chatRepo.observeConversations(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callsState: StateFlow<List<CallSession>> = callRepo.observeCalls(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchRoomsState: StateFlow<List<WatchRoom>> = collabRepo.observeWatchRooms(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dualSessionsState: StateFlow<List<DualSession>> = collabRepo.observeDualSessions(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val whiteboardsState: StateFlow<List<Whiteboard>> = whiteboardRepo.observeWhiteboards(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ticketsState: StateFlow<List<SupportTicket>> = supportRepo.observeMyTickets(currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingScheduledState: StateFlow<List<ScheduledMessageEntity>> = localDb.localDao().observePendingScheduled()
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _twoFactorVerifiedForSession = MutableStateFlow(false)
    val twoFactorVerifiedForSession: StateFlow<Boolean> = _twoFactorVerifiedForSession.asStateFlow()

    private val _appLockUnlocked = MutableStateFlow(false)
    val appLockUnlocked: StateFlow<Boolean> = _appLockUnlocked.asStateFlow()

    private val _unlockedChatIds = MutableStateFlow<Set<String>>(emptySet())
    val unlockedChatIds: StateFlow<Set<String>> = _unlockedChatIds.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _cachedMessageCount = MutableStateFlow(0)
    val cachedMessageCount: StateFlow<Int> = _cachedMessageCount.asStateFlow()

    val currentDeviceName: String = "${Build.MANUFACTURER} ${Build.MODEL}".take(120)

    init {
        NotificationHelper.ensureChannels(appContext)
        refreshCachedCount()
        startScheduledMessageWorker()
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun markAppUnlocked() {
        _appLockUnlocked.value = true
    }

    fun markChatUnlocked(conversationId: String) {
        _unlockedChatIds.value = _unlockedChatIds.value + conversationId
    }

    fun markOnboardingDone() {
        viewModelScope.launch {
            settingsStore.setOnboardingCompleted(true)
        }
    }

    fun updateSettings(transform: (TogetherSettings) -> TogetherSettings) {
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
            val updated = settingsStore.settingsFlow.firstOrNull() ?: return@launch
            userRepo.syncPrivacySettingsToProfile(updated)
        }
    }

    fun refreshCachedCount() {
        viewModelScope.launch {
            _cachedMessageCount.value = runCatching { localDb.localDao().cachedMessageCount() }.getOrDefault(0)
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            runCatching { localDb.localDao().clearAntiDeleteCache() }
            refreshCachedCount()
            postMessage("Local encrypted cache cleared.")
        }
    }

    private fun startScheduledMessageWorker() {
        viewModelScope.launch {
            while (isActive) {
                runCatching {
                    val now = System.currentTimeMillis()
                    val due = localDb.localDao().getDueScheduled(now)
                    if (due.isNotEmpty()) {
                        val convs = conversationsState.value
                        val sender = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Me"
                        for (item in due) {
                            val conv = convs.firstOrNull { it.id == item.conversationId }
                            if (conv != null) {
                                chatRepo.sendHumanMessage(
                                    context = appContext,
                                    conversation = conv,
                                    senderName = sender,
                                    plaintext = item.plaintext,
                                    antiDeleteEnabled = settingsState.value.antiDeleteMessages
                                )
                            }
                            localDb.localDao().markScheduledDispatched(item.id)
                        }
                    }
                }
                delay(15_000L)
            }
        }
    }

    fun deleteScheduledMessage(id: String) {
        viewModelScope.launch {
            localDb.localDao().deleteScheduled(id)
            postMessage("Scheduled message cancelled.")
        }
    }

    suspend fun saveProfile(
        displayName: String,
        username: String,
        phoneE164: String,
        bio: String,
        country: String,
        statusText: String,
        avatarBase64OrUrl: String,
        oldUsername: String?
    ): Result<Unit> {
        val res = userRepo.saveCompleteProfile(
            context = appContext,
            displayName = displayName,
            rawUsername = username,
            phoneE164 = phoneE164,
            bio = bio,
            country = country,
            statusText = statusText,
            avatarBase64OrUrl = avatarBase64OrUrl,
            oldUsername = oldUsername
        )
        if (res.isSuccess) {
            postMessage("Profile saved and E2EE keys published.")
        }
        return res
    }

    suspend fun checkUsernameAvailable(username: String): Boolean =
        userRepo.isUsernameAvailable(username, currentUserId)

    fun verifyTwoFactorCode(inputCode: String, account: PrivateAccount): Boolean {
        val trimmed = inputCode.trim()
        // Check 6-digit TOTP against unwrapped secret
        if (account.totpSecretWrapped.isNotBlank()) {
            val secret = runCatching {
                String(CryptoEngine.unwrapWithMasterKey(account.totpSecretWrapped), Charsets.UTF_8)
            }.getOrNull()
            if (!secret.isNullOrBlank() && TotpManager.verifyCode(secret, trimmed)) {
                _twoFactorVerifiedForSession.value = true
                return true
            }
        }
        // Check one-time backup recovery codes
        val normalizedHash = CryptoEngine.sha256Hex(trimmed.uppercase())
        if (normalizedHash in account.backupCodeHashes) {
            _twoFactorVerifiedForSession.value = true
            return true
        }
        return false
    }

    suspend fun enableTwoFactor(secretBase32: String, backupCodes: List<String>): Result<Unit> {
        val res = userRepo.enableTwoFactor(secretBase32, backupCodes)
        if (res.isSuccess) {
            _twoFactorVerifiedForSession.value = true
            postMessage("Two-Step Verification enabled.")
        }
        return res
    }

    suspend fun disableTwoFactor(): Result<Unit> {
        val res = userRepo.disableTwoFactor()
        if (res.isSuccess) {
            postMessage("Two-Step Verification disabled.")
        }
        return res
    }

    suspend fun setSecurityPin(pin: String): Result<Unit> {
        val res = userRepo.setSecurityPin(pin)
        if (res.isSuccess) {
            postMessage(if (pin.isBlank()) "Security PIN cleared." else "Security PIN updated.")
        }
        return res
    }

    fun verifyPinAgainstAccount(pin: String, account: PrivateAccount?): Boolean {
        val hash = account?.securityPinHash.orEmpty()
        if (hash.isBlank()) return false
        return CryptoEngine.sha256Hex("TOGETHER_PIN:$currentUserId:${pin.trim()}") == hash
    }

    fun toggleChatLock(conversationId: String, locked: Boolean) {
        viewModelScope.launch {
            userRepo.toggleChatLock(conversationId, locked)
            if (!locked) _unlockedChatIds.value = _unlockedChatIds.value + conversationId
            postMessage(if (locked) "Chat locked behind PIN/Biometric." else "Chat unlocked.")
        }
    }

    fun toggleChatHidden(conversationId: String, hidden: Boolean) {
        viewModelScope.launch {
            userRepo.toggleChatHidden(conversationId, hidden)
            postMessage(if (hidden) "Chat moved to Hidden Vault." else "Chat restored to main list.")
        }
    }

    fun rotateKeys() {
        viewModelScope.launch {
            val res = userRepo.rotateKeys(appContext)
            postMessage(res.fold({ "Signed prekey rotated cleanly." }, { it.localizedMessage ?: "Key rotation failed" }))
        }
    }

    fun revokeDevice(deviceId: String) {
        viewModelScope.launch {
            val res = userRepo.revokeDevice(deviceId)
            postMessage(res.fold({ "Device session revoked." }, { it.localizedMessage ?: "Revoke failed" }))
        }
    }

    fun revokeAllOtherDevices() {
        viewModelScope.launch {
            val res = userRepo.revokeAllOtherDevices(currentDeviceName)
            postMessage(res.fold({ "All other device sessions revoked." }, { it.localizedMessage ?: "Failed" }))
        }
    }

    suspend fun searchGlobalUser(query: String): UserProfile? = userRepo.findUserByUsernameOrPhone(query)

    fun sendFriendRequest(target: UserProfile) {
        viewModelScope.launch {
            val mine = (myProfileState.value as? UiState.Success)?.data ?: return@launch
            val res = userRepo.sendFriendRequest(target, mine)
            postMessage(res.fold({ "Friend request sent to @${target.username}." }, { it.localizedMessage ?: "Failed" }))
        }
    }

    fun acceptFriendRequest(contactUid: String) {
        viewModelScope.launch {
            val res = userRepo.acceptFriendRequest(contactUid)
            postMessage(res.fold({ "Friend request accepted." }, { it.localizedMessage ?: "Failed" }))
        }
    }

    fun addDirectContact(target: UserProfile) {
        viewModelScope.launch {
            val res = userRepo.addDirectContact(target)
            postMessage(res.fold({ "Added ${target.displayName} to contacts." }, { it.localizedMessage ?: "Failed" }))
        }
    }

    fun blockUser(targetUid: String) {
        viewModelScope.launch {
            val res = userRepo.blockUser(targetUid)
            postMessage(res.fold({ "User blocked." }, { it.localizedMessage ?: "Failed to block" }))
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            val res = userRepo.unblockUser(targetUid)
            postMessage(res.fold({ "User unblocked." }, { it.localizedMessage ?: "Failed to unblock" }))
        }
    }

    fun removeContact(contactUid: String) {
        viewModelScope.launch {
            userRepo.removeContact(contactUid)
            postMessage("Contact removed.")
        }
    }

    fun updateContactCustomizations(contactUid: String, muted: Boolean, sound: String, bubbleColor: String) {
        viewModelScope.launch {
            userRepo.updateContactCustomizations(contactUid, muted, sound, bubbleColor)
            postMessage("Per-contact settings saved.")
        }
    }

    suspend fun openDirectChat(peerUid: String, peerDisplayName: String): Result<String> =
        chatRepo.getOrCreateDirectConversation(currentUserId, peerUid, peerDisplayName)

    suspend fun createGroupChat(title: String, description: String, memberUids: List<String>): Result<String> =
        chatRepo.createGroupConversation(title, description, memberUids)

    fun markNotificationRead(id: String) {
        viewModelScope.launch { userRepo.markNotificationRead(id) }
    }

    suspend fun startVoiceOrVideoCall(participantUids: List<String>, callType: String): Result<String> {
        val callerName = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "TOGETHER User"
        return callRepo.startCall(callerName, participantUids, callType)
    }

    // Watch Rooms
    fun observeWatchRoom(roomId: String): Flow<WatchRoom?> = collabRepo.observeWatchRoom(roomId)
        .catch { e -> if (e is CancellationException) throw e else emit(null) }

    fun observeWatchChat(roomId: String): Flow<List<WatchChatMessage>> = collabRepo.observeWatchChat(roomId, currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }

    suspend fun createWatchRoom(title: String, videoUrl: String, invitedUids: List<String>): Result<String> =
        collabRepo.createWatchRoom(title, videoUrl, invitedUids)

    fun syncWatchPlayback(roomId: String, playing: Boolean, positionMs: Long) {
        viewModelScope.launch { collabRepo.syncWatchPlayback(roomId, playing, positionMs) }
    }

    fun transferWatchHost(roomId: String, newHostUid: String) {
        viewModelScope.launch {
            collabRepo.transferWatchHost(roomId, newHostUid)
            postMessage("Watch room host transferred.")
        }
    }

    fun sendWatchChat(room: WatchRoom, text: String) {
        viewModelScope.launch {
            val name = (myProfileState.value as? UiState.Success)?.data?.displayName ?: "Member"
            collabRepo.sendWatchChatMessage(room, name, text)
        }
    }

    // Dual Screen
    fun observeDualSession(sessionId: String): Flow<DualSession?> = collabRepo.observeDualSession(sessionId)
        .catch { e -> if (e is CancellationException) throw e else emit(null) }

    suspend fun createDualSession(title: String, guestUid: String?): Result<String> =
        collabRepo.createDualSession(title, guestUid)

    fun updateDualScreen(session: DualSession, sharing: Boolean, frameBase64: String? = null, voiceActive: Boolean? = null, status: String? = null) {
        viewModelScope.launch { collabRepo.updateDualScreenState(session, sharing, frameBase64, voiceActive, status) }
    }

    // Whiteboards
    fun observeStrokes(boardId: String): Flow<List<WhiteboardStroke>> = whiteboardRepo.observeStrokes(boardId, currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }

    suspend fun createWhiteboard(title: String, invitedUids: List<String>): Result<String> =
        whiteboardRepo.createWhiteboard(title, invitedUids)

    fun addStroke(board: Whiteboard, tool: String, colorHex: String, width: Double, pointsJson: String, text: String = "") {
        viewModelScope.launch { whiteboardRepo.addStroke(board, tool, colorHex, width, pointsJson, text) }
    }

    fun setStrokeUndone(boardId: String, strokeId: String, undone: Boolean) {
        viewModelScope.launch { whiteboardRepo.setStrokeUndone(boardId, strokeId, undone) }
    }

    fun clearWhiteboard(boardId: String, strokes: List<WhiteboardStroke>) {
        viewModelScope.launch { whiteboardRepo.clearBoard(boardId, strokes) }
    }

    // Support
    fun observeTicketMessages(ticketId: String): Flow<List<SupportMessage>> = supportRepo.observeTicketMessages(ticketId, currentUserId)
        .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }

    suspend fun submitSupportTicket(category: String, subject: String, description: String, reportedUserId: String = ""): Result<SupportTicket> {
        val res = supportRepo.submitTicket(category, subject, description, reportedUserId)
        if (res.isSuccess) {
            val ticket = res.getOrThrow()
            postMessage("Support ticket ${ticket.ticketNumber} submitted.")
        }
        return res
    }

    fun sendSupportMessageAndGetAiReply(ticketId: String, userMessage: String) {
        viewModelScope.launch {
            supportRepo.postSupportMessage(ticketId, "user", userMessage)
            val reply = aiRepo.generateQuickAssistantText(
                prompt = "User support inquiry on TOGETHER:\n$userMessage",
                isSupport = true
            )
            val text = reply.getOrElse {
                "Our support team has logged your update. Error note: ${it.localizedMessage}"
            }
            supportRepo.postSupportMessage(ticketId, "ai_support", text)
        }
    }

    fun resolveTicket(ticketId: String) {
        viewModelScope.launch {
            supportRepo.markTicketResolved(ticketId)
            postMessage("Ticket marked resolved.")
        }
    }

    suspend fun deleteAccount(): Result<Unit> = userRepo.deleteAccountData()

    companion object {
        fun factory(context: Context, userId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainAppViewModel(context.applicationContext, userId)
            }
        }
    }
}
