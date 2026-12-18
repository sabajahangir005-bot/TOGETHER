package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.crypto.CryptoEngine
import com.example.data.local.AntiDeleteCacheEntity
import com.example.data.local.LocalVaultStore
import com.example.data.local.TogetherRoomDb
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DecryptedChatMessage(
    val raw: ChatMessage,
    val displayText: String,
    val isE2eeVerified: Boolean
)

class ChatRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
            } else null
        }.getOrNull(),
        auth = runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
        }.getOrNull(),
        appContext = context.applicationContext
    )

    private fun isFirestoreActive(): Boolean = db != null && auth?.currentUser != null

    private fun requireUserId(): String =
        AuthRepository.currentUserId(appContext)
            ?: auth?.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with your mobile number before accessing chats.")

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val ctx = appContext
        if (!isFirestoreActive() && ctx != null) {
            emitAll(LocalVaultStore.observeConversations(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        val path = "conversations"
        emitAll(
            firestore.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (ctx != null) emitAll(LocalVaultStore.observeConversations(ctx, userId))
                    else throw error
                }
        )
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        val ctx = appContext
        if (!isFirestoreActive() && ctx != null) {
            emitAll(LocalVaultStore.observeConversation(ctx, conversationId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("conversations").document(conversationId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (ctx != null) emitAll(LocalVaultStore.observeConversation(ctx, conversationId))
                    else throw error
                }
        )
    }

    fun observeMessages(conversationId: String, currentUserId: String): Flow<List<ChatMessage>> = flow {
        val ctx = appContext
        if (!isFirestoreActive() && ctx != null) {
            emitAll(LocalVaultStore.observeMessages(ctx, conversationId, currentUserId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("conversations").document(conversationId)
                .collection("messages")
                .whereArrayContains("visibleToUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    if (ctx != null) emitAll(LocalVaultStore.observeMessages(ctx, conversationId, currentUserId))
                    else throw error
                }
        )
    }

    fun decryptMessage(context: Context, userId: String, msg: ChatMessage): DecryptedChatMessage {
        if (msg.deletedForEveryone) {
            return DecryptedChatMessage(msg, "This message was deleted", isE2eeVerified = false)
        }
        if (msg.senderType == "ai_prompt" || msg.senderType == "ai_response" || msg.senderType == "system") {
            return DecryptedChatMessage(msg, msg.aiPlaintext, isE2eeVerified = false)
        }
        if (msg.ciphertext.isBlank() || msg.iv.isBlank() || msg.ephemeralPublicKey.isBlank()) {
            return DecryptedChatMessage(msg, msg.aiPlaintext.ifBlank { "[Encrypted message]" }, isE2eeVerified = false)
        }
        val bytes = CryptoEngine.decryptForUser(
            context = context,
            userId = userId,
            ciphertextBase64 = msg.ciphertext,
            ivBase64 = msg.iv,
            ephemeralPublicKeyBase64 = msg.ephemeralPublicKey,
            wrappedKeyByUid = msg.wrappedKeyByUid,
            ratchetCounter = msg.ratchetCounter
        )
        return if (bytes != null) {
            DecryptedChatMessage(msg, String(bytes, Charsets.UTF_8), isE2eeVerified = true)
        } else {
            DecryptedChatMessage(msg, "[Encrypted with peer key — verify safety number]", isE2eeVerified = false)
        }
    }

    suspend fun getOrCreateDirectConversation(
        myUid: String,
        peerUid: String,
        peerDisplayName: String
    ): Result<String> {
        return try {
            val uid = requireUserId()
            check(uid == myUid)
            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                val convId = LocalVaultStore.getOrCreateDirectConversation(ctx, myUid, peerUid, peerDisplayName)
                return Result.success(convId)
            }
            val ordered = listOf(myUid, peerUid).sorted()
            val convId = "dm_${ordered[0]}_${ordered[1]}".take(120)
            val docRef = db!!.collection("conversations").document(convId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "type" to "direct",
                        "title" to peerDisplayName.ifBlank { "Direct Chat" }.take(120),
                        "description" to "End-to-end encrypted 1-to-1 conversation",
                        "memberUids" to ordered.distinct(),
                        "adminUids" to ordered.distinct(),
                        "createdBy" to myUid,
                        "lastMessagePreview" to "E2EE session initialized",
                        "lastSenderUid" to myUid,
                        "disappearingSeconds" to 0L,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        title: String,
        description: String,
        memberUids: List<String>
    ): Result<String> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                val convId = LocalVaultStore.createGroupConversation(ctx, uid, title, description, memberUids)
                return Result.success(convId)
            }
            val members = (memberUids + uid).distinct().take(50)
            val docRef = db!!.collection("conversations").document()
            docRef.set(
                mapOf(
                    "type" to "group",
                    "title" to title.trim().ifEmpty { "New Group" }.take(120),
                    "description" to description.trim().take(500),
                    "announcement" to "",
                    "memberUids" to members,
                    "adminUids" to listOf(uid),
                    "createdBy" to uid,
                    "lastMessagePreview" to "Group created",
                    "lastSenderUid" to uid,
                    "disappearingSeconds" to 0L,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun sendHumanMessage(
        context: Context,
        conversation: Conversation,
        senderName: String,
        plaintext: String,
        messageType: String = "text",
        attachmentBytes: ByteArray? = null,
        attachmentMeta: String = "",
        replyToId: String = "",
        replyPreview: String = "",
        antiDeleteEnabled: Boolean = true
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val members = conversation.memberUids.ifEmpty { listOf(uid) }
            val recipientKeys = mutableMapOf<String, String>()
            recipientKeys[uid] = CryptoEngine.getLocalIdentityPublicKeyBase64(context, uid)

            for (memberId in members) {
                if (memberId == uid) continue
                val pub = if (isFirestoreActive()) {
                    db!!.collection("users").document(memberId).get().await().getString("identityKeyPublic").orEmpty()
                } else {
                    LocalVaultStore.getProfile(context, memberId)?.identityKeyPublic.orEmpty()
                }
                if (pub.isNotBlank()) {
                    recipientKeys[memberId] = pub
                }
            }

            val counter = CryptoEngine.nextRatchetCounter(context, conversation.id)
            val envelope = CryptoEngine.encryptForRecipients(
                plaintext = plaintext.toByteArray(Charsets.UTF_8),
                recipientPublicKeysByUid = recipientKeys,
                ratchetCounter = counter
            )

            var attachmentCipherB64 = ""
            if (attachmentBytes != null && attachmentBytes.isNotEmpty()) {
                require(attachmentBytes.size <= 260_000) { "Attachment too large for encrypted inline delivery (max 250KB)." }
                val attEnvelope = CryptoEngine.encryptForRecipients(
                    plaintext = attachmentBytes,
                    recipientPublicKeysByUid = recipientKeys,
                    ratchetCounter = counter
                )
                val attJson = JSONObject().apply {
                    put("c", attEnvelope.ciphertextBase64)
                    put("iv", attEnvelope.ivBase64)
                    put("epk", attEnvelope.ephemeralPublicKeyBase64)
                    put("rc", attEnvelope.ratchetCounter)
                    put("wk", JSONObject(attEnvelope.wrappedKeyByUid))
                }.toString()
                attachmentCipherB64 = attJson
            }

            val expiresAtMs = if (conversation.disappearingSeconds > 0) {
                System.currentTimeMillis() + (conversation.disappearingSeconds * 1000L)
            } else 0L

            val summaryPreview = when (messageType) {
                "voice" -> "🔒 Encrypted voice message"
                "image" -> "🔒 Encrypted photo"
                "document" -> "🔒 Encrypted document"
                "location" -> "📍 Shared encrypted location"
                "contact" -> "👤 Shared encrypted contact"
                else -> "🔒 Encrypted message"
            }

            val msgId: String
            if (!isFirestoreActive()) {
                msgId = "msg_" + UUID.randomUUID().toString().take(16)
                val now = Timestamp.now()
                LocalVaultStore.upsertMessage(
                    context = context,
                    convId = conversation.id,
                    message = ChatMessage(
                        id = msgId,
                        conversationId = conversation.id,
                        senderUid = uid,
                        senderName = senderName.take(80),
                        senderType = "human",
                        messageType = messageType,
                        memberUids = members,
                        visibleToUids = members,
                        ciphertext = envelope.ciphertextBase64,
                        iv = envelope.ivBase64,
                        ephemeralPublicKey = envelope.ephemeralPublicKeyBase64,
                        ratchetCounter = envelope.ratchetCounter,
                        wrappedKeyByUid = envelope.wrappedKeyByUid,
                        attachmentCiphertext = attachmentCipherB64,
                        attachmentMeta = attachmentMeta.take(1024),
                        replyToId = replyToId,
                        replyPreview = replyPreview.take(200),
                        deliveryStatus = "sent",
                        expiresAtMs = expiresAtMs,
                        createdAt = now,
                        updatedAt = now
                    ),
                    summaryPreview = summaryPreview
                )
            } else {
                val msgRef = db!!.collection("conversations").document(conversation.id).collection("messages").document()
                val payload = mutableMapOf<String, Any>(
                    "conversationId" to conversation.id,
                    "senderUid" to uid,
                    "senderName" to senderName.take(80),
                    "senderType" to "human",
                    "messageType" to messageType,
                    "memberUids" to members,
                    "visibleToUids" to members,
                    "ciphertext" to envelope.ciphertextBase64,
                    "iv" to envelope.ivBase64,
                    "ephemeralPublicKey" to envelope.ephemeralPublicKeyBase64,
                    "ratchetCounter" to envelope.ratchetCounter,
                    "wrappedKeyByUid" to envelope.wrappedKeyByUid,
                    "deliveryStatus" to "sent",
                    "pinned" to false,
                    "edited" to false,
                    "deletedForEveryone" to false,
                    "expiresAtMs" to expiresAtMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (attachmentCipherB64.isNotBlank()) payload["attachmentCiphertext"] = attachmentCipherB64
                if (attachmentMeta.isNotBlank()) payload["attachmentMeta"] = attachmentMeta.take(1024)
                if (replyToId.isNotBlank()) payload["replyToId"] = replyToId
                if (replyPreview.isNotBlank()) payload["replyPreview"] = replyPreview.take(200)

                msgRef.set(payload).await()
                msgId = msgRef.id
                db.collection("conversations").document(conversation.id).update(
                    mapOf(
                        "lastMessagePreview" to summaryPreview,
                        "lastSenderUid" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (antiDeleteEnabled) {
                TogetherRoomDb.getInstance(context).localDao().cacheDecryptedMessage(
                    AntiDeleteCacheEntity(
                        messageId = msgId,
                        conversationId = conversation.id,
                        senderName = senderName,
                        plaintext = plaintext,
                        originalTimestampMs = System.currentTimeMillis()
                    )
                )
            }

            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/${conversation.id}/messages")
            Result.failure(e)
        }
    }

    fun decryptAttachmentBytes(context: Context, userId: String, attachmentCipherJson: String): ByteArray? {
        if (attachmentCipherJson.isBlank()) return null
        return try {
            val obj = JSONObject(attachmentCipherJson)
            val c = obj.getString("c")
            val iv = obj.getString("iv")
            val epk = obj.getString("epk")
            val rc = obj.getLong("rc")
            val wkObj = obj.getJSONObject("wk")
            val wk = mutableMapOf<String, String>()
            wkObj.keys().forEach { k -> wk[k] = wkObj.getString(k) }
            CryptoEngine.decryptForUser(context, userId, c, iv, epk, wk, rc)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveAiMessageInConversation(
        conversation: Conversation,
        senderName: String,
        isPrompt: Boolean,
        text: String,
        sharedWithMembers: Boolean = false
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val members = conversation.memberUids.ifEmpty { listOf(uid) }
            val visibleTo = if (sharedWithMembers) members else listOf(uid)
            val type = if (isPrompt) "ai_prompt" else "ai_response"
            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                val id = "ai_" + UUID.randomUUID().toString().take(16)
                val now = Timestamp.now()
                LocalVaultStore.upsertMessage(
                    context = ctx,
                    convId = conversation.id,
                    message = ChatMessage(
                        id = id,
                        conversationId = conversation.id,
                        senderUid = uid,
                        senderName = if (isPrompt) senderName.take(80) else "TOGETHER AI ✨",
                        senderType = type,
                        messageType = type,
                        memberUids = members,
                        visibleToUids = visibleTo,
                        aiPlaintext = text.take(64000),
                        deliveryStatus = "read",
                        createdAt = now,
                        updatedAt = now
                    )
                )
                return Result.success(id)
            }
            val msgRef = db!!.collection("conversations").document(conversation.id).collection("messages").document()
            msgRef.set(
                mapOf(
                    "conversationId" to conversation.id,
                    "senderUid" to uid,
                    "senderName" to if (isPrompt) senderName.take(80) else "TOGETHER AI ✨",
                    "senderType" to type,
                    "messageType" to type,
                    "memberUids" to members,
                    "visibleToUids" to visibleTo,
                    "aiPlaintext" to text.take(64000),
                    "deliveryStatus" to "read",
                    "pinned" to false,
                    "edited" to false,
                    "deletedForEveryone" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/${conversation.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun shareAiMessageWithConversation(conversation: Conversation, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateMessage(ctx, conversation.id, messageId) {
                        it.copy(visibleToUids = conversation.memberUids)
                    }
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversation.id)
                .collection("messages").document(messageId)
                .update(mapOf("visibleToUids" to conversation.memberUids, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun editHumanMessage(
        context: Context,
        conversation: Conversation,
        message: ChatMessage,
        newPlaintext: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val recipientKeys = mutableMapOf<String, String>()
            recipientKeys[uid] = CryptoEngine.getLocalIdentityPublicKeyBase64(context, uid)
            for (memberId in conversation.memberUids) {
                if (memberId == uid) continue
                val pub = if (isFirestoreActive()) {
                    db!!.collection("users").document(memberId).get().await().getString("identityKeyPublic").orEmpty()
                } else {
                    LocalVaultStore.getProfile(context, memberId)?.identityKeyPublic.orEmpty()
                }
                if (pub.isNotBlank()) recipientKeys[memberId] = pub
            }
            val envelope = CryptoEngine.encryptForRecipients(
                plaintext = newPlaintext.toByteArray(Charsets.UTF_8),
                recipientPublicKeysByUid = recipientKeys,
                ratchetCounter = message.ratchetCounter
            )
            if (!isFirestoreActive()) {
                LocalVaultStore.updateMessage(context, conversation.id, message.id) {
                    it.copy(
                        ciphertext = envelope.ciphertextBase64,
                        iv = envelope.ivBase64,
                        wrappedKeyByUid = envelope.wrappedKeyByUid,
                        edited = true,
                        updatedAt = Timestamp.now()
                    )
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversation.id)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "ciphertext" to envelope.ciphertextBase64,
                        "iv" to envelope.ivBase64,
                        "wrappedKeyByUid" to envelope.wrappedKeyByUid,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(conversationId: String, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateMessage(ctx, conversationId, messageId) {
                        it.copy(deletedForEveryone = true, ciphertext = "", aiPlaintext = "")
                    }
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deletedForEveryone" to true,
                        "ciphertext" to "",
                        "aiPlaintext" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun togglePinMessage(conversationId: String, messageId: String, pinned: Boolean): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateMessage(ctx, conversationId, messageId) { it.copy(pinned = pinned) }
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(conversationId: String, message: ChatMessage): Result<Unit> {
        return try {
            val uid = requireUserId()
            val next = if (uid in message.starredByUids) message.starredByUids - uid else message.starredByUids + uid
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateMessage(ctx, conversationId, message.id) { it.copy(starredByUids = next) }
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update(mapOf("starredByUids" to next, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val next = message.reactions.toMutableMap()
            if (next[uid] == emoji) next.remove(uid) else next[uid] = emoji
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateMessage(ctx, conversationId, message.id) { it.copy(reactions = next) }
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update(mapOf("reactions" to next, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun markMessagesDeliveredAndRead(
        conversationId: String,
        messages: List<ChatMessage>,
        sendReadReceipt: Boolean
    ) {
        if (!isFirestoreActive()) return
        val uid = auth?.currentUser?.uid ?: return
        for (msg in messages) {
            if (msg.senderUid != uid && msg.senderType == "human") {
                val alreadyRead = uid in msg.readByUids
                val targetStatus = if (sendReadReceipt) "read" else "delivered"
                if (msg.deliveryStatus != targetStatus || (sendReadReceipt && !alreadyRead)) {
                    val nextReadBy = if (sendReadReceipt) (msg.readByUids + uid).distinct() else msg.readByUids
                    runCatching {
                        db!!.collection("conversations").document(conversationId)
                            .collection("messages").document(msg.id)
                            .update(
                                mapOf(
                                    "deliveryStatus" to targetStatus,
                                    "readByUids" to nextReadBy,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                }
            }
        }
    }

    suspend fun updateTypingOrRecordingIndicator(
        conversation: Conversation,
        isTyping: Boolean,
        isRecording: Boolean,
        allowTypingBroadcast: Boolean,
        allowRecordingBroadcast: Boolean
    ) {
        if (!isFirestoreActive()) return
        val uid = auth?.currentUser?.uid ?: return
        val nextTyping = if (isTyping && allowTypingBroadcast) (conversation.typingUids + uid).distinct()
        else conversation.typingUids - uid
        val nextRec = if (isRecording && allowRecordingBroadcast) (conversation.recordingUids + uid).distinct()
        else conversation.recordingUids - uid
        if (nextTyping != conversation.typingUids || nextRec != conversation.recordingUids) {
            runCatching {
                db!!.collection("conversations").document(conversation.id).update(
                    mapOf(
                        "typingUids" to nextTyping,
                        "recordingUids" to nextRec,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun updateDisappearingTimer(conversationId: String, seconds: Long): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateConversation(ctx, conversationId) { it.copy(disappearingSeconds = seconds) }
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversationId)
                .update(mapOf("disappearingSeconds" to seconds, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupDetails(
        conversationId: String,
        title: String,
        description: String,
        announcement: String,
        memberUids: List<String>,
        adminUids: List<String>
    ): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateConversation(ctx, conversationId) {
                        it.copy(
                            title = title.trim().take(120),
                            description = description.trim().take(500),
                            announcement = announcement.trim().take(500),
                            memberUids = memberUids.distinct().take(50),
                            adminUids = adminUids.distinct().take(20)
                        )
                    }
                }
                return Result.success(Unit)
            }
            db!!.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "title" to title.trim().take(120),
                        "description" to description.trim().take(500),
                        "announcement" to announcement.trim().take(500),
                        "memberUids" to memberUids.distinct().take(50),
                        "adminUids" to adminUids.distinct().take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun exportEncryptedBackup(
        context: Context,
        passphrase: String,
        conversations: List<Conversation>,
        messagesByConv: Map<String, List<DecryptedChatMessage>>
    ): Result<String> {
        return try {
            require(passphrase.length >= 6) { "Backup passphrase must be at least 6 characters." }
            val root = JSONObject()
            val convArr = JSONArray()
            for (conv in conversations) {
                val obj = JSONObject()
                obj.put("id", conv.id)
                obj.put("title", conv.title)
                obj.put("type", conv.type)
                val msgsArr = JSONArray()
                messagesByConv[conv.id].orEmpty().forEach { dec ->
                    msgsArr.put(
                        JSONObject().apply {
                            put("sender", dec.raw.senderName)
                            put("type", dec.raw.messageType)
                            put("text", dec.displayText)
                            put("ts", dec.raw.createdAt?.toDate()?.time ?: 0L)
                        }
                    )
                }
                obj.put("messages", msgsArr)
                convArr.put(obj)
            }
            root.put("version", 1)
            root.put("exportedAt", System.currentTimeMillis())
            root.put("conversations", convArr)
            val encrypted = CryptoEngine.encryptBackupWithPassphrase(root.toString(), passphrase)
            Result.success(encrypted)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
