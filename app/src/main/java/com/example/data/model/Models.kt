package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val country: String = "",
    val statusText: String = "Available on TOGETHER",
    val avatarUrl: String = "",
    val phoneHash: String = "",
    val identityKeyPublic: String = "",
    val signedPreKeyPublic: String = "",
    val preKeySignature: String = "",
    val discoverable: Boolean = true,
    val onlineStatus: String = "online",
    val showOnline: Boolean = true,
    val showLastSeen: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val typingIndicatorsEnabled: Boolean = true,
    val profilePhotoVisibility: String = "everyone",
    val aboutVisibility: String = "everyone",
    val groupInvitePolicy: String = "everyone",
    val profileCompleted: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val phoneE164: String = "",
    val twoFactorEnabled: Boolean = false,
    val totpSecretWrapped: String = "",
    val backupCodeHashes: List<String> = emptyList(),
    val securityPinHash: String = "",
    val biometricLockEnabled: Boolean = false,
    val lockedChatIds: List<String> = emptyList(),
    val hiddenChatIds: List<String> = emptyList(),
    val blockedUserIds: List<String> = emptyList(),
    val settingsJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val platform: String = "Android",
    val revoked: Boolean = false,
    val publicPreKey: String = "",
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val contactUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val status: String = "accepted",
    val muted: Boolean = false,
    val customSound: String = "default",
    val customBubbleColor: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val senderUid: String = "",
    val type: String = "message",
    val title: String = "",
    val bodyPreview: String = "",
    val referenceId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = "direct",
    val title: String = "",
    val description: String = "",
    val announcement: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val createdBy: String = "",
    val lastMessagePreview: String = "",
    val lastSenderUid: String = "",
    val disappearingSeconds: Long = 0L,
    val typingUids: List<String> = emptyList(),
    val recordingUids: List<String> = emptyList(),
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderType: String = "human", // human | ai_prompt | ai_response | system
    val messageType: String = "text", // text | voice | image | document | location | contact | sticker | ai_prompt | ai_response | system
    val memberUids: List<String> = emptyList(),
    val visibleToUids: List<String> = emptyList(),
    val ciphertext: String = "",
    val iv: String = "",
    val ephemeralPublicKey: String = "",
    val ratchetCounter: Long = 0L,
    val wrappedKeyByUid: Map<String, String> = emptyMap(),
    val aiPlaintext: String = "",
    val attachmentCiphertext: String = "",
    val attachmentMeta: String = "",
    val replyToId: String = "",
    val replyPreview: String = "",
    val deliveryStatus: String = "sent",
    val readByUids: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val pinned: Boolean = false,
    val starredByUids: List<String> = emptyList(),
    val edited: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val scheduledForMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val participantUids: List<String> = emptyList(),
    val callType: String = "voice",
    val status: String = "ringing",
    val offerSdp: String = "",
    val answerSdp: String = "",
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val participantUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val title: String = "",
    val videoUrl: String = "",
    val memberUids: List<String> = emptyList(),
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DualSession(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val guestUid: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val status: String = "waiting",
    val hostSharing: Boolean = false,
    val guestSharing: Boolean = false,
    val hostFrameBase64: String = "",
    val guestFrameBase64: String = "",
    val voiceActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Whiteboard(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val title: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhiteboardStroke(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val tool: String = "pen",
    val colorHex: String = "#14B8A6",
    val strokeWidth: Double = 6.0,
    val pointsJson: String = "[]",
    val text: String = "",
    val undone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticketNumber: String = "",
    val category: String = "general",
    val subject: String = "",
    val description: String = "",
    val reportedUserId: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderRole: String = "user",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
