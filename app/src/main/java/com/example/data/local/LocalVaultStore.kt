package com.example.data.local

import android.content.Context
import android.os.Build
import com.example.crypto.CryptoEngine
import com.example.data.model.CallSession
import com.example.data.model.ChatMessage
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
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Local reactive account & workspace vault used in Development / Mobile-Testing mode
 * (when Firebase Auth / OTP is bypassed) so every app feature—profile, E2EE keys,
 * chats, Gemini AI assistant, calls, collab rooms, whiteboards, security, and support—
 * functions immediately without network stalls or Firestore PERMISSION_DENIED errors.
 */
object LocalVaultStore {
    private const val PREFS_NAME = "together_local_vault_v1"

    private val lock = Any()
    private val profileFlows = ConcurrentHashMap<String, MutableStateFlow<UserProfile?>>()
    private val privateFlows = ConcurrentHashMap<String, MutableStateFlow<PrivateAccount?>>()
    private val deviceFlows = ConcurrentHashMap<String, MutableStateFlow<List<UserDevice>>>()
    private val contactFlows = ConcurrentHashMap<String, MutableStateFlow<List<ContactEntry>>>()
    private val notificationFlows = ConcurrentHashMap<String, MutableStateFlow<List<NotificationItem>>>()
    private val discoverableFlow = MutableStateFlow<List<UserProfile>>(emptyList())
    private val conversationsFlow = MutableStateFlow<List<Conversation>>(emptyList())
    private val messagesFlows = ConcurrentHashMap<String, MutableStateFlow<List<ChatMessage>>>()
    private val callsFlow = MutableStateFlow<List<CallSession>>(emptyList())
    private val watchRoomsFlow = MutableStateFlow<List<WatchRoom>>(emptyList())
    private val watchChatFlows = ConcurrentHashMap<String, MutableStateFlow<List<WatchChatMessage>>>()
    private val dualSessionsFlow = MutableStateFlow<List<DualSession>>(emptyList())
    private val whiteboardsFlow = MutableStateFlow<List<Whiteboard>>(emptyList())
    private val strokesFlows = ConcurrentHashMap<String, MutableStateFlow<List<WhiteboardStroke>>>()
    private val ticketsFlow = MutableStateFlow<List<SupportTicket>>(emptyList())
    private val ticketMessagesFlows = ConcurrentHashMap<String, MutableStateFlow<List<SupportMessage>>>()

    @Volatile
    private var hydrated = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun ensureHydrated(context: Context) {
        if (hydrated) return
        synchronized(lock) {
            if (hydrated) return
            val sp = prefs(context)
            val usersArr = JSONArray(sp.getString("users_json", "[]") ?: "[]")
            val loadedUsers = mutableListOf<UserProfile>()
            for (i in 0 until usersArr.length()) {
                val obj = usersArr.optJSONObject(i) ?: continue
                val p = obj.toUserProfile()
                loadedUsers.add(p)
                profileFlows.getOrPut(p.userId) { MutableStateFlow(p) }.value = p
            }
            discoverableFlow.value = loadedUsers.filter { it.discoverable }

            val privArr = JSONArray(sp.getString("private_accounts_json", "[]") ?: "[]")
            for (i in 0 until privArr.length()) {
                val obj = privArr.optJSONObject(i) ?: continue
                val a = obj.toPrivateAccount()
                privateFlows.getOrPut(a.userId) { MutableStateFlow(a) }.value = a
            }

            val devMapObj = JSONObject(sp.getString("devices_map_json", "{}") ?: "{}")
            devMapObj.keys().forEach { uid ->
                val arr = devMapObj.optJSONArray(uid) ?: JSONArray()
                val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.toUserDevice() }
                deviceFlows.getOrPut(uid) { MutableStateFlow(list) }.value = list
            }

            val convArr = JSONArray(sp.getString("conversations_json", "[]") ?: "[]")
            conversationsFlow.value = (0 until convArr.length()).mapNotNull { convArr.optJSONObject(it)?.toConversation() }

            val msgMapObj = JSONObject(sp.getString("messages_map_json", "{}") ?: "{}")
            msgMapObj.keys().forEach { cid ->
                val arr = msgMapObj.optJSONArray(cid) ?: JSONArray()
                val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.toChatMessage() }
                messagesFlows.getOrPut(cid) { MutableStateFlow(list) }.value = list
            }

            val callsArr = JSONArray(sp.getString("calls_json", "[]") ?: "[]")
            callsFlow.value = (0 until callsArr.length()).mapNotNull { callsArr.optJSONObject(it)?.toCallSession() }

            val watchArr = JSONArray(sp.getString("watch_rooms_json", "[]") ?: "[]")
            watchRoomsFlow.value = (0 until watchArr.length()).mapNotNull { watchArr.optJSONObject(it)?.toWatchRoom() }

            val dualArr = JSONArray(sp.getString("dual_sessions_json", "[]") ?: "[]")
            dualSessionsFlow.value = (0 until dualArr.length()).mapNotNull { dualArr.optJSONObject(it)?.toDualSession() }

            val wbArr = JSONArray(sp.getString("whiteboards_json", "[]") ?: "[]")
            whiteboardsFlow.value = (0 until wbArr.length()).mapNotNull { wbArr.optJSONObject(it)?.toWhiteboard() }

            val tktArr = JSONArray(sp.getString("tickets_json", "[]") ?: "[]")
            ticketsFlow.value = (0 until tktArr.length()).mapNotNull { tktArr.optJSONObject(it)?.toSupportTicket() }

            hydrated = true
        }
    }

    private fun persistUsers(context: Context) {
        val usersArr = JSONArray()
        val allProfiles = profileFlows.values.mapNotNull { it.value }
        allProfiles.forEach { usersArr.put(it.toJson()) }
        discoverableFlow.value = allProfiles.filter { it.discoverable }
        prefs(context).edit().putString("users_json", usersArr.toString()).apply()
    }

    private fun persistPrivateAccounts(context: Context) {
        val arr = JSONArray()
        privateFlows.values.mapNotNull { it.value }.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString("private_accounts_json", arr.toString()).apply()
    }

    private fun persistDevices(context: Context) {
        val obj = JSONObject()
        deviceFlows.forEach { (uid, flow) ->
            val arr = JSONArray()
            flow.value.forEach { arr.put(it.toJson()) }
            obj.put(uid, arr)
        }
        prefs(context).edit().putString("devices_map_json", obj.toString()).apply()
    }

    private fun persistConversations(context: Context) {
        val arr = JSONArray()
        conversationsFlow.value.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString("conversations_json", arr.toString()).apply()
    }

    private fun persistMessages(context: Context) {
        val obj = JSONObject()
        messagesFlows.forEach { (cid, flow) ->
            val arr = JSONArray()
            flow.value.forEach { arr.put(it.toJson()) }
            obj.put(cid, arr)
        }
        prefs(context).edit().putString("messages_map_json", obj.toString()).apply()
    }

    private fun persistCalls(context: Context) {
        val arr = JSONArray()
        callsFlow.value.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString("calls_json", arr.toString()).apply()
    }

    private fun persistWatchRooms(context: Context) {
        val arr = JSONArray()
        watchRoomsFlow.value.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString("watch_rooms_json", arr.toString()).apply()
    }

    private fun persistDualSessions(context: Context) {
        val arr = JSONArray()
        dualSessionsFlow.value.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString("dual_sessions_json", arr.toString()).apply()
    }

    private fun persistWhiteboards(context: Context) {
        val arr = JSONArray()
        whiteboardsFlow.value.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString("whiteboards_json", arr.toString()).apply()
    }

    private fun persistTickets(context: Context) {
        val arr = JSONArray()
        ticketsFlow.value.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString("tickets_json", arr.toString()).apply()
    }

    /**
     * Automatically creates or retrieves the user's account from their mobile number.
     * Ensures profileCompleted = true so login navigates directly to HomeChatsScreen.
     */
    fun ensureMobileAccount(
        context: Context,
        userId: String,
        phoneE164: String,
        countryName: String
    ): UserProfile {
        ensureHydrated(context)
        synchronized(lock) {
            val keys = CryptoEngine.ensureLocalIdentityKeys(context, userId)
            val now = Timestamp.now()
            val phoneHash = CryptoEngine.sha256Hex(phoneE164)
            val suffix = phoneE164.filter(Char::isDigit).takeLast(4).ifBlank { "user" }

            val existingProfile = profileFlows[userId]?.value
            val profile = if (existingProfile != null) {
                existingProfile.copy(
                    country = existingProfile.country.ifBlank { countryName },
                    phoneHash = existingProfile.phoneHash.ifBlank { phoneHash },
                    identityKeyPublic = keys.identityPublicBase64,
                    signedPreKeyPublic = keys.signedPreKeyPublicBase64,
                    preKeySignature = keys.preKeySignatureBase64,
                    profileCompleted = true,
                    lastSeen = now,
                    updatedAt = now
                )
            } else {
                UserProfile(
                    id = userId,
                    userId = userId,
                    username = "member_${userId.removePrefix("usr_").take(8)}",
                    displayName = "TOGETHER $suffix",
                    bio = "Connected via $phoneE164",
                    country = countryName,
                    statusText = "Available on TOGETHER",
                    phoneHash = phoneHash,
                    identityKeyPublic = keys.identityPublicBase64,
                    signedPreKeyPublic = keys.signedPreKeyPublicBase64,
                    preKeySignature = keys.preKeySignatureBase64,
                    discoverable = true,
                    onlineStatus = "online",
                    profileCompleted = true,
                    lastSeen = now,
                    createdAt = now,
                    updatedAt = now
                )
            }
            profileFlows.getOrPut(userId) { MutableStateFlow(profile) }.value = profile
            persistUsers(context)

            val existingPriv = privateFlows[userId]?.value
            val privateAccount = existingPriv?.copy(
                phoneE164 = phoneE164,
                updatedAt = now
            ) ?: PrivateAccount(
                id = "account",
                userId = userId,
                email = "",
                phoneE164 = phoneE164,
                createdAt = now,
                updatedAt = now
            )
            privateFlows.getOrPut(userId) { MutableStateFlow(privateAccount) }.value = privateAccount
            persistPrivateAccounts(context)

            registerDevice(context, userId, keys.signedPreKeyPublicBase64)
            return profile
        }
    }

    fun observeProfile(context: Context, userId: String): Flow<UserProfile?> {
        ensureHydrated(context)
        return profileFlows.getOrPut(userId) { MutableStateFlow(null) }
    }

    fun getProfile(context: Context, userId: String): UserProfile? {
        ensureHydrated(context)
        return profileFlows[userId]?.value
    }

    fun observePrivateAccount(context: Context, userId: String): Flow<PrivateAccount?> {
        ensureHydrated(context)
        return privateFlows.getOrPut(userId) { MutableStateFlow(null) }
    }

    fun observeDevices(context: Context, userId: String): Flow<List<UserDevice>> {
        ensureHydrated(context)
        return deviceFlows.getOrPut(userId) { MutableStateFlow(emptyList()) }
    }

    fun observeContacts(context: Context, userId: String): Flow<List<ContactEntry>> {
        ensureHydrated(context)
        return contactFlows.getOrPut(userId) { MutableStateFlow(emptyList()) }
    }

    fun observeNotifications(context: Context, userId: String): Flow<List<NotificationItem>> {
        ensureHydrated(context)
        return notificationFlows.getOrPut(userId) { MutableStateFlow(emptyList()) }
    }

    fun observeDiscoverableUsers(context: Context): Flow<List<UserProfile>> {
        ensureHydrated(context)
        return discoverableFlow
    }

    fun isUsernameAvailable(context: Context, rawUsername: String, myUid: String): Boolean {
        ensureHydrated(context)
        val clean = rawUsername.trim().lowercase().removePrefix("@")
        if (clean.length < 3 || clean.length > 32 || !clean.matches(Regex("^[a-z0-9_\\.]+$"))) {
            return false
        }
        return profileFlows.values.mapNotNull { it.value }
            .none { it.username == clean && it.userId != myUid }
    }

    fun findUserByUsernameOrPhone(context: Context, query: String): UserProfile? {
        ensureHydrated(context)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        val all = profileFlows.values.mapNotNull { it.value }
        return if (trimmed.startsWith("+") || trimmed.count { it.isDigit() } >= 7) {
            val normalizedPhone = "+" + trimmed.filter { it.isDigit() }
            val hash = CryptoEngine.sha256Hex(normalizedPhone)
            all.firstOrNull { it.phoneHash == hash }
        } else {
            val uname = trimmed.lowercase().removePrefix("@")
            all.firstOrNull { it.username == uname }
        }
    }

    fun saveCompleteProfile(
        context: Context,
        uid: String,
        displayName: String,
        cleanUser: String,
        normalizedPhone: String,
        bio: String,
        country: String,
        statusText: String,
        avatarBase64OrUrl: String
    ): Result<Unit> {
        ensureHydrated(context)
        if (!isUsernameAvailable(context, cleanUser, uid)) {
            return Result.failure(IllegalStateException("@$cleanUser is already claimed by another user."))
        }
        synchronized(lock) {
            val keys = CryptoEngine.ensureLocalIdentityKeys(context, uid)
            val now = Timestamp.now()
            val phoneHash = if (normalizedPhone.length >= 7) CryptoEngine.sha256Hex(normalizedPhone) else ""
            val current = profileFlows[uid]?.value
            val updated = (current ?: UserProfile(id = uid, userId = uid, createdAt = now)).copy(
                id = uid,
                userId = uid,
                username = cleanUser,
                displayName = displayName.trim().take(80),
                bio = bio.trim().take(300),
                country = country.trim().take(80),
                statusText = statusText.trim().ifEmpty { "Available on TOGETHER" }.take(140),
                avatarUrl = avatarBase64OrUrl.take(350000),
                phoneHash = phoneHash.ifBlank { current?.phoneHash.orEmpty() },
                identityKeyPublic = keys.identityPublicBase64,
                signedPreKeyPublic = keys.signedPreKeyPublicBase64,
                preKeySignature = keys.preKeySignatureBase64,
                profileCompleted = true,
                lastSeen = now,
                updatedAt = now
            )
            profileFlows.getOrPut(uid) { MutableStateFlow(updated) }.value = updated
            persistUsers(context)

            val priv = privateFlows[uid]?.value ?: PrivateAccount(id = "account", userId = uid, createdAt = now)
            val nextPriv = priv.copy(
                phoneE164 = normalizedPhone.ifBlank { priv.phoneE164 },
                updatedAt = now
            )
            privateFlows.getOrPut(uid) { MutableStateFlow(nextPriv) }.value = nextPriv
            persistPrivateAccounts(context)
            registerDevice(context, uid, keys.signedPreKeyPublicBase64)
            return Result.success(Unit)
        }
    }

    fun registerDevice(context: Context, userId: String, publicPreKey: String) {
        ensureHydrated(context)
        val deviceId = "dev_" + CryptoEngine.sha256Hex("${Build.MODEL}_${Build.MANUFACTURER}_$userId").take(24)
        val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".take(120)
        val now = Timestamp.now()
        synchronized(lock) {
            val flow = deviceFlows.getOrPut(userId) { MutableStateFlow(emptyList()) }
            val current = flow.value.toMutableList()
            val idx = current.indexOfFirst { it.id == deviceId }
            val dev = UserDevice(
                id = deviceId,
                userId = userId,
                deviceName = deviceName,
                platform = "Android ${Build.VERSION.RELEASE}",
                revoked = false,
                publicPreKey = publicPreKey,
                lastActiveAt = now,
                createdAt = if (idx >= 0) current[idx].createdAt else now,
                updatedAt = now
            )
            if (idx >= 0) current[idx] = dev else current.add(dev)
            flow.value = current
            persistDevices(context)
        }
    }

    fun revokeDevice(context: Context, uid: String, deviceId: String) {
        ensureHydrated(context)
        synchronized(lock) {
            val flow = deviceFlows.getOrPut(uid) { MutableStateFlow(emptyList()) }
            flow.value = flow.value.map { if (it.id == deviceId) it.copy(revoked = true) else it }
            persistDevices(context)
        }
    }

    fun revokeAllOtherDevices(context: Context, uid: String, currentDeviceName: String) {
        ensureHydrated(context)
        synchronized(lock) {
            val flow = deviceFlows.getOrPut(uid) { MutableStateFlow(emptyList()) }
            flow.value = flow.value.map { if (it.deviceName != currentDeviceName) it.copy(revoked = true) else it }
            persistDevices(context)
        }
    }

    fun updatePrivateAccount(context: Context, uid: String, transform: (PrivateAccount) -> PrivateAccount) {
        ensureHydrated(context)
        synchronized(lock) {
            val flow = privateFlows.getOrPut(uid) { MutableStateFlow(PrivateAccount(id = "account", userId = uid)) }
            val current = flow.value ?: PrivateAccount(id = "account", userId = uid)
            flow.value = transform(current).copy(updatedAt = Timestamp.now())
            persistPrivateAccounts(context)
        }
    }

    fun updatePrivacySettings(context: Context, uid: String, settings: TogetherSettings) {
        ensureHydrated(context)
        synchronized(lock) {
            val flow = profileFlows[uid] ?: return
            val cur = flow.value ?: return
            flow.value = cur.copy(
                discoverable = settings.discoverableBySearch,
                showOnline = settings.showOnlineStatus,
                showLastSeen = settings.showLastSeen,
                readReceiptsEnabled = settings.showBlueTicks,
                typingIndicatorsEnabled = settings.showTypingIndicators,
                profilePhotoVisibility = settings.profilePhotoVisibility.wireValue,
                aboutVisibility = settings.aboutVisibility.wireValue,
                groupInvitePolicy = settings.groupInvitePolicy.wireValue,
                updatedAt = Timestamp.now()
            )
            persistUsers(context)
        }
    }

    fun updateKeys(context: Context, uid: String): Result<Unit> {
        ensureHydrated(context)
        synchronized(lock) {
            val bundle = CryptoEngine.rotateSignedPreKey(context, uid)
            val flow = profileFlows[uid]
            val cur = flow?.value
            if (cur != null) {
                flow.value = cur.copy(
                    signedPreKeyPublic = bundle.signedPreKeyPublicBase64,
                    preKeySignature = bundle.preKeySignatureBase64,
                    updatedAt = Timestamp.now()
                )
                persistUsers(context)
            }
            pushNotification(uid, "Encryption Keys Rotated", "Your E2EE signed prekey was rotated cleanly.")
            return Result.success(Unit)
        }
    }

    fun pushNotification(recipientUid: String, title: String, body: String, type: String = "security_alert") {
        val flow = notificationFlows.getOrPut(recipientUid) { MutableStateFlow(emptyList()) }
        val item = NotificationItem(
            id = UUID.randomUUID().toString(),
            recipientUid = recipientUid,
            senderUid = recipientUid,
            type = type,
            title = title,
            bodyPreview = body,
            read = false,
            createdAt = Timestamp.now()
        )
        flow.value = listOf(item) + flow.value
    }

    fun markNotificationRead(uid: String, id: String) {
        val flow = notificationFlows[uid] ?: return
        flow.value = flow.value.map { if (it.id == id) it.copy(read = true) else it }
    }

    fun addOrUpdateContact(uid: String, entry: ContactEntry) {
        val flow = contactFlows.getOrPut(uid) { MutableStateFlow(emptyList()) }
        val next = flow.value.toMutableList()
        val idx = next.indexOfFirst { it.contactUid == entry.contactUid }
        if (idx >= 0) next[idx] = entry else next.add(entry)
        flow.value = next
    }

    fun removeContact(uid: String, contactUid: String) {
        val flow = contactFlows[uid] ?: return
        flow.value = flow.value.filterNot { it.contactUid == contactUid }
    }

    fun updateContactCustom(uid: String, contactUid: String, muted: Boolean, sound: String, bubbleColor: String) {
        val flow = contactFlows[uid] ?: return
        flow.value = flow.value.map {
            if (it.contactUid == contactUid) {
                it.copy(muted = muted, customSound = sound, customBubbleColor = bubbleColor, updatedAt = Timestamp.now())
            } else it
        }
    }

    fun deleteAccount(context: Context, uid: String) {
        ensureHydrated(context)
        synchronized(lock) {
            profileFlows.remove(uid)
            privateFlows.remove(uid)
            deviceFlows.remove(uid)
            contactFlows.remove(uid)
            notificationFlows.remove(uid)
            persistUsers(context)
            persistPrivateAccounts(context)
            persistDevices(context)
        }
    }

    // --- Conversations & Messages ---
    fun observeConversations(context: Context, userId: String): Flow<List<Conversation>> {
        ensureHydrated(context)
        return conversationsFlow.map { list ->
            list.filter { userId in it.memberUids }
                .sortedByDescending { it.lastMessageAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    fun observeConversation(context: Context, conversationId: String): Flow<Conversation?> {
        ensureHydrated(context)
        return conversationsFlow.map { list -> list.firstOrNull { it.id == conversationId } }
    }

    fun observeMessages(context: Context, conversationId: String, currentUserId: String): Flow<List<ChatMessage>> {
        ensureHydrated(context)
        return messagesFlows.getOrPut(conversationId) { MutableStateFlow(emptyList()) }
            .map { list ->
                list.filter { currentUserId in it.visibleToUids }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
    }

    fun getOrCreateDirectConversation(
        context: Context,
        myUid: String,
        peerUid: String,
        peerDisplayName: String
    ): String {
        ensureHydrated(context)
        val ordered = listOf(myUid, peerUid).sorted()
        val convId = "dm_${ordered[0]}_${ordered[1]}".take(120)
        synchronized(lock) {
            val existing = conversationsFlow.value.firstOrNull { it.id == convId }
            if (existing == null) {
                val now = Timestamp.now()
                val conv = Conversation(
                    id = convId,
                    type = "direct",
                    title = peerDisplayName.ifBlank { "Direct Chat" }.take(120),
                    description = "End-to-end encrypted 1-to-1 conversation",
                    memberUids = ordered.distinct(),
                    adminUids = ordered.distinct(),
                    createdBy = myUid,
                    lastMessagePreview = "E2EE session initialized",
                    lastSenderUid = myUid,
                    lastMessageAt = now,
                    createdAt = now,
                    updatedAt = now
                )
                conversationsFlow.value = listOf(conv) + conversationsFlow.value
                persistConversations(context)
            }
        }
        return convId
    }

    fun createGroupConversation(
        context: Context,
        uid: String,
        title: String,
        description: String,
        memberUids: List<String>
    ): String {
        ensureHydrated(context)
        val convId = "grp_" + UUID.randomUUID().toString().take(16)
        val now = Timestamp.now()
        val members = (memberUids + uid).distinct().take(50)
        val conv = Conversation(
            id = convId,
            type = "group",
            title = title.trim().ifEmpty { "New Group" }.take(120),
            description = description.trim().take(500),
            memberUids = members,
            adminUids = listOf(uid),
            createdBy = uid,
            lastMessagePreview = "Group created",
            lastSenderUid = uid,
            lastMessageAt = now,
            createdAt = now,
            updatedAt = now
        )
        synchronized(lock) {
            conversationsFlow.value = listOf(conv) + conversationsFlow.value
            persistConversations(context)
        }
        return convId
    }

    fun upsertMessage(context: Context, convId: String, message: ChatMessage, summaryPreview: String? = null) {
        ensureHydrated(context)
        synchronized(lock) {
            val flow = messagesFlows.getOrPut(convId) { MutableStateFlow(emptyList()) }
            val next = flow.value.toMutableList()
            val idx = next.indexOfFirst { it.id == message.id }
            if (idx >= 0) next[idx] = message else next.add(message)
            flow.value = next
            persistMessages(context)

            if (summaryPreview != null) {
                conversationsFlow.value = conversationsFlow.value.map {
                    if (it.id == convId) {
                        it.copy(
                            lastMessagePreview = summaryPreview,
                            lastSenderUid = message.senderUid,
                            lastMessageAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    } else it
                }
                persistConversations(context)
            }
        }
    }

    fun updateMessage(context: Context, convId: String, messageId: String, transform: (ChatMessage) -> ChatMessage) {
        ensureHydrated(context)
        synchronized(lock) {
            val flow = messagesFlows[convId] ?: return
            flow.value = flow.value.map { if (it.id == messageId) transform(it) else it }
            persistMessages(context)
        }
    }

    fun updateConversation(context: Context, convId: String, transform: (Conversation) -> Conversation) {
        ensureHydrated(context)
        synchronized(lock) {
            conversationsFlow.value = conversationsFlow.value.map { if (it.id == convId) transform(it) else it }
            persistConversations(context)
        }
    }

    // --- Calls, Collab, Whiteboards, Support ---
    fun observeCalls(context: Context, uid: String): Flow<List<CallSession>> {
        ensureHydrated(context)
        return callsFlow.map { list -> list.filter { uid in it.participantUids } }
    }

    fun observeCall(context: Context, callId: String): Flow<CallSession?> {
        ensureHydrated(context)
        return callsFlow.map { list -> list.firstOrNull { it.id == callId } }
    }

    fun startCall(context: Context, uid: String, callerName: String, participants: List<String>, callType: String, offerSdp: String): String {
        ensureHydrated(context)
        val id = "call_" + UUID.randomUUID().toString().take(12)
        val now = Timestamp.now()
        val session = CallSession(
            id = id,
            callerUid = uid,
            callerName = callerName.take(80),
            participantUids = (participants + uid).distinct().take(16),
            callType = callType,
            status = "ringing",
            offerSdp = offerSdp,
            createdAt = now,
            updatedAt = now
        )
        synchronized(lock) {
            callsFlow.value = listOf(session) + callsFlow.value
            persistCalls(context)
        }
        return id
    }

    fun updateCall(context: Context, callId: String, status: String, answerSdp: String?, offerSdp: String?, durationSec: Long?) {
        ensureHydrated(context)
        synchronized(lock) {
            callsFlow.value = callsFlow.value.map {
                if (it.id == callId) {
                    it.copy(
                        status = status,
                        answerSdp = answerSdp ?: it.answerSdp,
                        offerSdp = offerSdp ?: it.offerSdp,
                        durationSec = durationSec ?: it.durationSec,
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
            persistCalls(context)
        }
    }

    fun observeWatchRooms(context: Context, uid: String): Flow<List<WatchRoom>> {
        ensureHydrated(context)
        return watchRoomsFlow.map { list -> list.filter { uid in it.memberUids } }
    }

    fun observeWatchRoom(context: Context, roomId: String): Flow<WatchRoom?> {
        ensureHydrated(context)
        return watchRoomsFlow.map { list -> list.firstOrNull { it.id == roomId } }
    }

    fun observeWatchChat(roomId: String, uid: String): Flow<List<WatchChatMessage>> =
        watchChatFlows.getOrPut(roomId) { MutableStateFlow(emptyList()) }
            .map { list -> list.filter { uid in it.memberUids } }

    fun createWatchRoom(context: Context, uid: String, title: String, videoUrl: String, invitedUids: List<String>): String {
        ensureHydrated(context)
        val id = "watch_" + UUID.randomUUID().toString().take(12)
        val now = Timestamp.now()
        val room = WatchRoom(
            id = id,
            hostUid = uid,
            title = title.trim().ifEmpty { "Together Watch Party" }.take(120),
            videoUrl = videoUrl.trim().take(1024),
            memberUids = (invitedUids + uid).distinct().take(50),
            playing = true,
            positionMs = 0L,
            createdAt = now,
            updatedAt = now
        )
        synchronized(lock) {
            watchRoomsFlow.value = listOf(room) + watchRoomsFlow.value
            persistWatchRooms(context)
        }
        return id
    }

    fun updateWatchRoom(context: Context, roomId: String, transform: (WatchRoom) -> WatchRoom) {
        ensureHydrated(context)
        synchronized(lock) {
            watchRoomsFlow.value = watchRoomsFlow.value.map { if (it.id == roomId) transform(it) else it }
            persistWatchRooms(context)
        }
    }

    fun addWatchChatMessage(room: WatchRoom, uid: String, senderName: String, text: String) {
        val flow = watchChatFlows.getOrPut(room.id) { MutableStateFlow(emptyList()) }
        flow.value = flow.value + WatchChatMessage(
            id = UUID.randomUUID().toString(),
            senderUid = uid,
            senderName = senderName.take(80),
            memberUids = room.memberUids,
            text = text.trim().take(1000),
            createdAt = Timestamp.now()
        )
    }

    fun observeDualSessions(context: Context, uid: String): Flow<List<DualSession>> {
        ensureHydrated(context)
        return dualSessionsFlow.map { list -> list.filter { uid in it.memberUids } }
    }

    fun observeDualSession(context: Context, id: String): Flow<DualSession?> {
        ensureHydrated(context)
        return dualSessionsFlow.map { list -> list.firstOrNull { it.id == id } }
    }

    fun createDualSession(context: Context, uid: String, title: String, guestUid: String?): String {
        ensureHydrated(context)
        val id = "dual_" + UUID.randomUUID().toString().take(12)
        val now = Timestamp.now()
        val sess = DualSession(
            id = id,
            hostUid = uid,
            guestUid = guestUid.orEmpty(),
            memberUids = listOfNotNull(uid, guestUid?.takeIf { it.isNotBlank() }).distinct().take(10),
            title = title.trim().ifEmpty { "Dual Screen Session" }.take(120),
            status = "active",
            voiceActive = true,
            createdAt = now,
            updatedAt = now
        )
        synchronized(lock) {
            dualSessionsFlow.value = listOf(sess) + dualSessionsFlow.value
            persistDualSessions(context)
        }
        return id
    }

    fun updateDualSession(context: Context, id: String, transform: (DualSession) -> DualSession) {
        ensureHydrated(context)
        synchronized(lock) {
            dualSessionsFlow.value = dualSessionsFlow.value.map { if (it.id == id) transform(it) else it }
            persistDualSessions(context)
        }
    }

    fun observeWhiteboards(context: Context, uid: String): Flow<List<Whiteboard>> {
        ensureHydrated(context)
        return whiteboardsFlow.map { list -> list.filter { uid in it.memberUids } }
    }

    fun observeStrokes(boardId: String, uid: String): Flow<List<WhiteboardStroke>> =
        strokesFlows.getOrPut(boardId) { MutableStateFlow(emptyList()) }
            .map { list -> list.filter { uid in it.memberUids } }

    fun createWhiteboard(context: Context, uid: String, title: String, invitedUids: List<String>): String {
        ensureHydrated(context)
        val id = "wb_" + UUID.randomUUID().toString().take(12)
        val now = Timestamp.now()
        val wb = Whiteboard(
            id = id,
            ownerUid = uid,
            title = title.trim().ifEmpty { "Live Whiteboard" }.take(120),
            memberUids = (invitedUids + uid).distinct().take(30),
            createdAt = now,
            updatedAt = now
        )
        synchronized(lock) {
            whiteboardsFlow.value = listOf(wb) + whiteboardsFlow.value
            persistWhiteboards(context)
        }
        return id
    }

    fun addStroke(board: Whiteboard, uid: String, tool: String, colorHex: String, width: Double, pointsJson: String, text: String): String {
        val id = UUID.randomUUID().toString()
        val flow = strokesFlows.getOrPut(board.id) { MutableStateFlow(emptyList()) }
        flow.value = flow.value + WhiteboardStroke(
            id = id,
            authorUid = uid,
            memberUids = board.memberUids,
            tool = tool,
            colorHex = colorHex,
            strokeWidth = width.coerceIn(1.0, 64.0),
            pointsJson = pointsJson,
            text = text,
            undone = false,
            createdAt = Timestamp.now()
        )
        return id
    }

    fun setStrokeUndone(boardId: String, strokeId: String, undone: Boolean) {
        val flow = strokesFlows[boardId] ?: return
        flow.value = flow.value.map { if (it.id == strokeId) it.copy(undone = undone) else it }
    }

    fun clearBoard(boardId: String) {
        strokesFlows[boardId]?.value = emptyList()
    }

    fun observeTickets(context: Context, uid: String): Flow<List<SupportTicket>> {
        ensureHydrated(context)
        return ticketsFlow.map { list -> list.filter { it.userId == uid } }
    }

    fun observeTicketMessages(ticketId: String, uid: String): Flow<List<SupportMessage>> =
        ticketMessagesFlows.getOrPut(ticketId) { MutableStateFlow(emptyList()) }
            .map { list -> list.filter { it.userId == uid } }

    fun submitTicket(context: Context, uid: String, category: String, subject: String, description: String, reportedUserId: String): SupportTicket {
        ensureHydrated(context)
        val id = "tkt_" + UUID.randomUUID().toString().take(12)
        val ticketNum = "TGR-${(10000..99999).random()}"
        val now = Timestamp.now()
        val ticket = SupportTicket(
            id = id,
            userId = uid,
            ticketNumber = ticketNum,
            category = category,
            subject = subject.trim().take(160),
            description = description.trim().take(4000),
            reportedUserId = reportedUserId,
            status = "open",
            createdAt = now,
            updatedAt = now
        )
        synchronized(lock) {
            ticketsFlow.value = listOf(ticket) + ticketsFlow.value
            persistTickets(context)
        }
        postSupportMessage(id, uid, "user", "[$ticketNum] ${ticket.subject}\n\n${ticket.description}")
        return ticket
    }

    fun postSupportMessage(ticketId: String, uid: String, senderRole: String, text: String) {
        val flow = ticketMessagesFlows.getOrPut(ticketId) { MutableStateFlow(emptyList()) }
        flow.value = flow.value + SupportMessage(
            id = UUID.randomUUID().toString(),
            userId = uid,
            senderRole = senderRole,
            text = text.trim().take(8000),
            createdAt = Timestamp.now()
        )
    }

    fun resolveTicket(context: Context, ticketId: String) {
        ensureHydrated(context)
        synchronized(lock) {
            ticketsFlow.value = ticketsFlow.value.map {
                if (it.id == ticketId) it.copy(status = "resolved", updatedAt = Timestamp.now()) else it
            }
            persistTickets(context)
        }
    }

    // --- JSON Serialization Helpers ---
    private fun UserProfile.toJson() = JSONObject().apply {
        put("id", id); put("userId", userId); put("username", username); put("displayName", displayName)
        put("bio", bio); put("country", country); put("statusText", statusText); put("avatarUrl", avatarUrl)
        put("phoneHash", phoneHash); put("identityKeyPublic", identityKeyPublic)
        put("signedPreKeyPublic", signedPreKeyPublic); put("preKeySignature", preKeySignature)
        put("discoverable", discoverable); put("onlineStatus", onlineStatus); put("showOnline", showOnline)
        put("showLastSeen", showLastSeen); put("readReceiptsEnabled", readReceiptsEnabled)
        put("typingIndicatorsEnabled", typingIndicatorsEnabled); put("profilePhotoVisibility", profilePhotoVisibility)
        put("aboutVisibility", aboutVisibility); put("groupInvitePolicy", groupInvitePolicy)
        put("profileCompleted", profileCompleted)
    }

    private fun JSONObject.toUserProfile() = UserProfile(
        id = optString("id"),
        userId = optString("userId"),
        username = optString("username"),
        displayName = optString("displayName"),
        bio = optString("bio"),
        country = optString("country"),
        statusText = optString("statusText", "Available on TOGETHER"),
        avatarUrl = optString("avatarUrl"),
        phoneHash = optString("phoneHash"),
        identityKeyPublic = optString("identityKeyPublic"),
        signedPreKeyPublic = optString("signedPreKeyPublic"),
        preKeySignature = optString("preKeySignature"),
        discoverable = optBoolean("discoverable", true),
        onlineStatus = optString("onlineStatus", "online"),
        showOnline = optBoolean("showOnline", true),
        showLastSeen = optBoolean("showLastSeen", true),
        readReceiptsEnabled = optBoolean("readReceiptsEnabled", true),
        typingIndicatorsEnabled = optBoolean("typingIndicatorsEnabled", true),
        profilePhotoVisibility = optString("profilePhotoVisibility", "everyone"),
        aboutVisibility = optString("aboutVisibility", "everyone"),
        groupInvitePolicy = optString("groupInvitePolicy", "everyone"),
        profileCompleted = optBoolean("profileCompleted", true),
        lastSeen = Timestamp.now()
    )

    private fun PrivateAccount.toJson() = JSONObject().apply {
        put("id", id); put("userId", userId); put("email", email); put("phoneE164", phoneE164)
        put("twoFactorEnabled", twoFactorEnabled); put("totpSecretWrapped", totpSecretWrapped)
        put("backupCodeHashes", JSONArray(backupCodeHashes))
        put("securityPinHash", securityPinHash); put("biometricLockEnabled", biometricLockEnabled)
        put("lockedChatIds", JSONArray(lockedChatIds)); put("hiddenChatIds", JSONArray(hiddenChatIds))
        put("blockedUserIds", JSONArray(blockedUserIds))
    }

    private fun JSONObject.toPrivateAccount() = PrivateAccount(
        id = optString("id", "account"),
        userId = optString("userId"),
        email = optString("email"),
        phoneE164 = optString("phoneE164"),
        twoFactorEnabled = optBoolean("twoFactorEnabled", false),
        totpSecretWrapped = optString("totpSecretWrapped"),
        backupCodeHashes = optJSONArray("backupCodeHashes").toStringList(),
        securityPinHash = optString("securityPinHash"),
        biometricLockEnabled = optBoolean("biometricLockEnabled", false),
        lockedChatIds = optJSONArray("lockedChatIds").toStringList(),
        hiddenChatIds = optJSONArray("hiddenChatIds").toStringList(),
        blockedUserIds = optJSONArray("blockedUserIds").toStringList()
    )

    private fun UserDevice.toJson() = JSONObject().apply {
        put("id", id); put("userId", userId); put("deviceName", deviceName)
        put("platform", platform); put("revoked", revoked); put("publicPreKey", publicPreKey)
    }

    private fun JSONObject.toUserDevice() = UserDevice(
        id = optString("id"), userId = optString("userId"), deviceName = optString("deviceName"),
        platform = optString("platform", "Android"), revoked = optBoolean("revoked", false),
        publicPreKey = optString("publicPreKey"), lastActiveAt = Timestamp.now()
    )

    private fun Conversation.toJson() = JSONObject().apply {
        put("id", id); put("type", type); put("title", title); put("description", description)
        put("announcement", announcement); put("memberUids", JSONArray(memberUids))
        put("adminUids", JSONArray(adminUids)); put("createdBy", createdBy)
        put("lastMessagePreview", lastMessagePreview); put("lastSenderUid", lastSenderUid)
        put("disappearingSeconds", disappearingSeconds)
        put("lastMessageMs", lastMessageAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun JSONObject.toConversation(): Conversation {
        val ms = optLong("lastMessageMs", System.currentTimeMillis())
        val ts = Timestamp(ms / 1000L, ((ms % 1000L) * 1_000_000L).toInt())
        return Conversation(
            id = optString("id"), type = optString("type", "direct"), title = optString("title"),
            description = optString("description"), announcement = optString("announcement"),
            memberUids = optJSONArray("memberUids").toStringList(),
            adminUids = optJSONArray("adminUids").toStringList(),
            createdBy = optString("createdBy"), lastMessagePreview = optString("lastMessagePreview"),
            lastSenderUid = optString("lastSenderUid"), disappearingSeconds = optLong("disappearingSeconds", 0L),
            lastMessageAt = ts, createdAt = ts, updatedAt = ts
        )
    }

    private fun ChatMessage.toJson() = JSONObject().apply {
        put("id", id); put("conversationId", conversationId); put("senderUid", senderUid)
        put("senderName", senderName); put("senderType", senderType); put("messageType", messageType)
        put("memberUids", JSONArray(memberUids)); put("visibleToUids", JSONArray(visibleToUids))
        put("ciphertext", ciphertext); put("iv", iv); put("ephemeralPublicKey", ephemeralPublicKey)
        put("ratchetCounter", ratchetCounter); put("wrappedKeyByUid", JSONObject(wrappedKeyByUid))
        put("aiPlaintext", aiPlaintext); put("attachmentCiphertext", attachmentCiphertext)
        put("attachmentMeta", attachmentMeta); put("replyToId", replyToId); put("replyPreview", replyPreview)
        put("deliveryStatus", deliveryStatus); put("readByUids", JSONArray(readByUids))
        put("reactions", JSONObject(reactions)); put("pinned", pinned)
        put("starredByUids", JSONArray(starredByUids)); put("edited", edited)
        put("deletedForEveryone", deletedForEveryone); put("expiresAtMs", expiresAtMs)
        put("createdAtMs", createdAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun JSONObject.toChatMessage(): ChatMessage {
        val ms = optLong("createdAtMs", System.currentTimeMillis())
        val ts = Timestamp(ms / 1000L, ((ms % 1000L) * 1_000_000L).toInt())
        return ChatMessage(
            id = optString("id"), conversationId = optString("conversationId"),
            senderUid = optString("senderUid"), senderName = optString("senderName"),
            senderType = optString("senderType", "human"), messageType = optString("messageType", "text"),
            memberUids = optJSONArray("memberUids").toStringList(),
            visibleToUids = optJSONArray("visibleToUids").toStringList(),
            ciphertext = optString("ciphertext"), iv = optString("iv"),
            ephemeralPublicKey = optString("ephemeralPublicKey"),
            ratchetCounter = optLong("ratchetCounter", 0L),
            wrappedKeyByUid = optJSONObject("wrappedKeyByUid").toStringMap(),
            aiPlaintext = optString("aiPlaintext"),
            attachmentCiphertext = optString("attachmentCiphertext"),
            attachmentMeta = optString("attachmentMeta"),
            replyToId = optString("replyToId"), replyPreview = optString("replyPreview"),
            deliveryStatus = optString("deliveryStatus", "sent"),
            readByUids = optJSONArray("readByUids").toStringList(),
            reactions = optJSONObject("reactions").toStringMap(),
            pinned = optBoolean("pinned", false),
            starredByUids = optJSONArray("starredByUids").toStringList(),
            edited = optBoolean("edited", false),
            deletedForEveryone = optBoolean("deletedForEveryone", false),
            expiresAtMs = optLong("expiresAtMs", 0L),
            createdAt = ts, updatedAt = ts
        )
    }

    private fun CallSession.toJson() = JSONObject().apply {
        put("id", id); put("callerUid", callerUid); put("callerName", callerName)
        put("participantUids", JSONArray(participantUids)); put("callType", callType)
        put("status", status); put("offerSdp", offerSdp); put("answerSdp", answerSdp)
        put("durationSec", durationSec)
    }

    private fun JSONObject.toCallSession() = CallSession(
        id = optString("id"), callerUid = optString("callerUid"), callerName = optString("callerName"),
        participantUids = optJSONArray("participantUids").toStringList(),
        callType = optString("callType", "voice"), status = optString("status", "ringing"),
        offerSdp = optString("offerSdp"), answerSdp = optString("answerSdp"),
        durationSec = optLong("durationSec", 0L), createdAt = Timestamp.now()
    )

    private fun WatchRoom.toJson() = JSONObject().apply {
        put("id", id); put("hostUid", hostUid); put("title", title); put("videoUrl", videoUrl)
        put("memberUids", JSONArray(memberUids)); put("playing", playing); put("positionMs", positionMs)
    }

    private fun JSONObject.toWatchRoom() = WatchRoom(
        id = optString("id"), hostUid = optString("hostUid"), title = optString("title"),
        videoUrl = optString("videoUrl"), memberUids = optJSONArray("memberUids").toStringList(),
        playing = optBoolean("playing", false), positionMs = optLong("positionMs", 0L),
        createdAt = Timestamp.now()
    )

    private fun DualSession.toJson() = JSONObject().apply {
        put("id", id); put("hostUid", hostUid); put("guestUid", guestUid)
        put("memberUids", JSONArray(memberUids)); put("title", title); put("status", status)
        put("hostSharing", hostSharing); put("guestSharing", guestSharing); put("voiceActive", voiceActive)
    }

    private fun JSONObject.toDualSession() = DualSession(
        id = optString("id"), hostUid = optString("hostUid"), guestUid = optString("guestUid"),
        memberUids = optJSONArray("memberUids").toStringList(), title = optString("title"),
        status = optString("status", "active"), hostSharing = optBoolean("hostSharing", false),
        guestSharing = optBoolean("guestSharing", false), voiceActive = optBoolean("voiceActive", true),
        createdAt = Timestamp.now()
    )

    private fun Whiteboard.toJson() = JSONObject().apply {
        put("id", id); put("ownerUid", ownerUid); put("title", title)
        put("memberUids", JSONArray(memberUids))
    }

    private fun JSONObject.toWhiteboard() = Whiteboard(
        id = optString("id"), ownerUid = optString("ownerUid"), title = optString("title"),
        memberUids = optJSONArray("memberUids").toStringList(), createdAt = Timestamp.now()
    )

    private fun SupportTicket.toJson() = JSONObject().apply {
        put("id", id); put("userId", userId); put("ticketNumber", ticketNumber)
        put("category", category); put("subject", subject); put("description", description)
        put("reportedUserId", reportedUserId); put("status", status)
    }

    private fun JSONObject.toSupportTicket() = SupportTicket(
        id = optString("id"), userId = optString("userId"), ticketNumber = optString("ticketNumber"),
        category = optString("category"), subject = optString("subject"), description = optString("description"),
        reportedUserId = optString("reportedUserId"), status = optString("status", "open"),
        createdAt = Timestamp.now()
    )

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotEmpty() } }
    }

    private fun JSONObject?.toStringMap(): Map<String, String> {
        if (this == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        keys().forEach { k -> map[k] = optString(k) }
        return map
    }
}
