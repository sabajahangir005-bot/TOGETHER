package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.R
import com.example.crypto.CryptoEngine
import com.example.data.model.ContactEntry
import com.example.data.model.NotificationItem
import com.example.data.model.PrivateAccount
import com.example.data.model.TogetherSettings
import com.example.data.model.UserDevice
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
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

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeMyProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePrivateAccount(userId: String): Flow<PrivateAccount?> = flow {
        val path = "users/$userId/private/account"
        emitAll(
            db.collection("users").document(userId)
                .collection("private").document("account")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDevices(userId: String): Flow<List<UserDevice>> = flow {
        val path = "users/$userId/devices"
        emitAll(
            db.collection("users").document(userId).collection("devices")
                .snapshots()
                .map { snap -> snap.toObjects(UserDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeContacts(userId: String): Flow<List<ContactEntry>> = flow {
        val path = "users/$userId/contacts"
        emitAll(
            db.collection("users").document(userId).collection("contacts")
                .snapshots()
                .map { snap -> snap.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDiscoverableUsers(): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getUserProfile(uid: String): UserProfile? {
        return try {
            db.collection("users").document(uid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            null
        }
    }

    suspend fun isUsernameAvailable(rawUsername: String, myUid: String): Boolean {
        val clean = rawUsername.trim().lowercase().removePrefix("@")
        if (clean.length < 3 || clean.length > 32 || !clean.matches(Regex("^[a-z0-9_\\.]+$"))) {
            return false
        }
        return try {
            val snap = db.collection("usernames").document(clean).get().await()
            !snap.exists() || snap.getString("userId") == myUid
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun findUserByUsernameOrPhone(query: String): UserProfile? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        return try {
            if (trimmed.startsWith("+") || trimmed.count { it.isDigit() } >= 7) {
                val normalizedPhone = "+" + trimmed.filter { it.isDigit() }
                val phoneHash = CryptoEngine.sha256Hex(normalizedPhone)
                val snap = db.collection("phone_directory").document(phoneHash).get().await()
                val uid = snap.getString("userId") ?: return null
                getUserProfile(uid)
            } else {
                val uname = trimmed.lowercase().removePrefix("@")
                val snap = db.collection("usernames").document(uname).get().await()
                val uid = snap.getString("userId") ?: return null
                getUserProfile(uid)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$trimmed")
            null
        }
    }

    suspend fun saveCompleteProfile(
        context: Context,
        displayName: String,
        rawUsername: String,
        phoneE164: String,
        bio: String,
        country: String,
        statusText: String,
        avatarBase64OrUrl: String,
        oldUsername: String? = null
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanUser = rawUsername.trim().lowercase().removePrefix("@")
        if (cleanUser.length < 3 || cleanUser.length > 32 || !cleanUser.matches(Regex("^[a-z0-9_\\.]+$"))) {
            return Result.failure(IllegalArgumentException("Username must be 3–32 characters (a-z, 0-9, _, .)."))
        }
        if (displayName.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name is required."))
        }

        return try {
            val available = isUsernameAvailable(cleanUser, uid)
            if (!available) {
                return Result.failure(IllegalStateException("@$cleanUser is already claimed by another user."))
            }

            val keys = CryptoEngine.ensureLocalIdentityKeys(context, uid)
            val normalizedPhone = if (phoneE164.isNotBlank()) "+" + phoneE164.filter { it.isDigit() } else ""
            val phoneHash = if (normalizedPhone.length >= 7) CryptoEngine.sha256Hex(normalizedPhone) else ""

            val userRef = db.collection("users").document(uid)
            val existingUserSnap = userRef.get().await()

            if (!existingUserSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "username" to cleanUser,
                    "displayName" to displayName.trim().take(80),
                    "bio" to bio.trim().take(300),
                    "country" to country.trim().take(80),
                    "statusText" to statusText.trim().ifEmpty { "Available on TOGETHER" }.take(140),
                    "avatarUrl" to avatarBase64OrUrl.take(350000),
                    "phoneHash" to phoneHash,
                    "identityKeyPublic" to keys.identityPublicBase64,
                    "signedPreKeyPublic" to keys.signedPreKeyPublicBase64,
                    "preKeySignature" to keys.preKeySignatureBase64,
                    "discoverable" to true,
                    "onlineStatus" to "online",
                    "showOnline" to true,
                    "showLastSeen" to true,
                    "readReceiptsEnabled" to true,
                    "typingIndicatorsEnabled" to true,
                    "profilePhotoVisibility" to "everyone",
                    "aboutVisibility" to "everyone",
                    "groupInvitePolicy" to "everyone",
                    "profileCompleted" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
            } else {
                userRef.update(
                    mapOf(
                        "username" to cleanUser,
                        "displayName" to displayName.trim().take(80),
                        "bio" to bio.trim().take(300),
                        "country" to country.trim().take(80),
                        "statusText" to statusText.trim().ifEmpty { "Available on TOGETHER" }.take(140),
                        "avatarUrl" to avatarBase64OrUrl.take(350000),
                        "phoneHash" to phoneHash,
                        "identityKeyPublic" to keys.identityPublicBase64,
                        "signedPreKeyPublic" to keys.signedPreKeyPublicBase64,
                        "preKeySignature" to keys.preKeySignatureBase64,
                        "profileCompleted" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Update username index
            if (!oldUsername.isNullOrBlank() && oldUsername != cleanUser) {
                runCatching { db.collection("usernames").document(oldUsername).delete().await() }
            }
            val unameRef = db.collection("usernames").document(cleanUser)
            val unameSnap = unameRef.get().await()
            if (!unameSnap.exists()) {
                unameRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to cleanUser,
                        "displayName" to displayName.trim().take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                unameRef.update(
                    mapOf(
                        "displayName" to displayName.trim().take(80),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Update hashed phone directory index (privacy-preserving)
            if (phoneHash.isNotBlank()) {
                val phoneRef = db.collection("phone_directory").document(phoneHash)
                val phoneSnap = phoneRef.get().await()
                if (!phoneSnap.exists()) {
                    phoneRef.set(
                        mapOf(
                            "userId" to uid,
                            "username" to cleanUser,
                            "displayName" to displayName.trim().take(80),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (phoneSnap.getString("userId") == uid) {
                    phoneRef.update(
                        mapOf(
                            "username" to cleanUser,
                            "displayName" to displayName.trim().take(80),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Ensure private account doc exists
            val privateRef = db.collection("users").document(uid).collection("private").document("account")
            val privateSnap = privateRef.get().await()
            val email = auth.currentUser?.email.orEmpty()
            if (!privateSnap.exists()) {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email,
                        "phoneE164" to normalizedPhone,
                        "twoFactorEnabled" to false,
                        "biometricLockEnabled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                privateRef.update(
                    mapOf(
                        "email" to email,
                        "phoneE164" to normalizedPhone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Register current device session
            registerCurrentDevice(context, uid, keys.signedPreKeyPublicBase64)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun registerCurrentDevice(context: Context, userId: String, publicPreKey: String) {
        val deviceId = ("dev_" + CryptoEngine.sha256Hex("${Build.MODEL}_${Build.MANUFACTURER}_$userId").take(24))
        val deviceRef = db.collection("users").document(userId).collection("devices").document(deviceId)
        try {
            val snap = deviceRef.get().await()
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".take(120)
            if (!snap.exists()) {
                deviceRef.set(
                    mapOf(
                        "userId" to userId,
                        "deviceName" to deviceName,
                        "platform" to "Android ${Build.VERSION.RELEASE}",
                        "revoked" to false,
                        "publicPreKey" to publicPreKey,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                deviceRef.update(
                    mapOf(
                        "deviceName" to deviceName,
                        "revoked" to false,
                        "publicPreKey" to publicPreKey,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, deviceRef.path)
        }
    }

    suspend fun revokeDevice(deviceId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("devices").document(deviceId)
            ref.update(
                mapOf(
                    "revoked" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/devices/$deviceId")
            Result.failure(e)
        }
    }

    suspend fun revokeAllOtherDevices(currentDeviceName: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val snap = db.collection("users").document(uid).collection("devices").get().await()
            for (doc in snap.documents) {
                if (doc.getString("deviceName") != currentDeviceName) {
                    doc.reference.update(
                        mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/devices")
            Result.failure(e)
        }
    }

    suspend fun enableTwoFactor(secretBase32: String, backupCodes: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val wrappedSecret = CryptoEngine.wrapWithMasterKey(secretBase32.toByteArray(Charsets.UTF_8))
            val hashes = backupCodes.map { CryptoEngine.sha256Hex(it) }
            val ref = db.collection("users").document(uid).collection("private").document("account")
            ref.update(
                mapOf(
                    "twoFactorEnabled" to true,
                    "totpSecretWrapped" to wrappedSecret,
                    "backupCodeHashes" to hashes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushSecurityNotification(uid, "Two-Step Verification Enabled", "Google Authenticator TOTP 2FA is now active on your account.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/account")
            Result.failure(e)
        }
    }

    suspend fun disableTwoFactor(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("private").document("account")
            ref.update(
                mapOf(
                    "twoFactorEnabled" to false,
                    "totpSecretWrapped" to "",
                    "backupCodeHashes" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushSecurityNotification(uid, "Two-Step Verification Disabled", "2FA was disabled from your Security Settings.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/account")
            Result.failure(e)
        }
    }

    suspend fun setSecurityPin(pin: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val pinHash = if (pin.isBlank()) "" else CryptoEngine.sha256Hex("TOGETHER_PIN:$uid:$pin")
            db.collection("users").document(uid).collection("private").document("account")
                .update(
                    mapOf(
                        "securityPinHash" to pinHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/account")
            Result.failure(e)
        }
    }

    suspend fun toggleChatLock(conversationId: String, locked: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("private").document("account")
            val snap = ref.get().await()
            val current = (snap.get("lockedChatIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val next = if (locked) (current + conversationId).distinct() else current - conversationId
            ref.update(mapOf("lockedChatIds" to next, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/account")
            Result.failure(e)
        }
    }

    suspend fun toggleChatHidden(conversationId: String, hidden: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("private").document("account")
            val snap = ref.get().await()
            val current = (snap.get("hiddenChatIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val next = if (hidden) (current + conversationId).distinct() else current - conversationId
            ref.update(mapOf("hiddenChatIds" to next, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/account")
            Result.failure(e)
        }
    }

    suspend fun syncPrivacySettingsToProfile(settings: TogetherSettings): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "discoverable" to settings.discoverableBySearch,
                    "showOnline" to settings.showOnlineStatus,
                    "showLastSeen" to settings.showLastSeen,
                    "readReceiptsEnabled" to settings.showBlueTicks,
                    "typingIndicatorsEnabled" to settings.showTypingIndicators,
                    "profilePhotoVisibility" to settings.profilePhotoVisibility.wireValue,
                    "aboutVisibility" to settings.aboutVisibility.wireValue,
                    "groupInvitePolicy" to settings.groupInvitePolicy.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/privacy")
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(targetUser: UserProfile, myProfile: UserProfile): Result<Unit> {
        return try {
            val uid = requireUserId()
            val now = FieldValue.serverTimestamp()
            db.collection("users").document(uid).collection("contacts").document(targetUser.userId)
                .set(
                    mapOf(
                        "ownerUid" to uid,
                        "contactUid" to targetUser.userId,
                        "displayName" to targetUser.displayName,
                        "username" to targetUser.username,
                        "status" to "pending_sent",
                        "muted" to false,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()

            db.collection("users").document(targetUser.userId).collection("contacts").document(uid)
                .set(
                    mapOf(
                        "ownerUid" to targetUser.userId,
                        "contactUid" to uid,
                        "displayName" to myProfile.displayName,
                        "username" to myProfile.username,
                        "status" to "pending_received",
                        "muted" to false,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()

            pushNotificationToUser(
                recipientUid = targetUser.userId,
                type = "friend_request",
                title = "New Friend Request",
                bodyPreview = "${myProfile.displayName} (@${myProfile.username}) wants to connect on TOGETHER.",
                referenceId = uid
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "contacts")
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(contactUid: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("contacts").document(contactUid)
                .update(mapOf("status" to "accepted", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "contacts/$contactUid")
            Result.failure(e)
        }
    }

    suspend fun addDirectContact(targetUser: UserProfile): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("contacts").document(targetUser.userId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "ownerUid" to uid,
                        "contactUid" to targetUser.userId,
                        "displayName" to targetUser.displayName,
                        "username" to targetUser.username,
                        "status" to "accepted",
                        "muted" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(mapOf("status" to "accepted", "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "contacts/${targetUser.userId}")
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val privateRef = db.collection("users").document(uid).collection("private").document("account")
            val snap = privateRef.get().await()
            val blocked = (snap.get("blockedUserIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            privateRef.update(
                mapOf(
                    "blockedUserIds" to (blocked + targetUid).distinct(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val contactRef = db.collection("users").document(uid).collection("contacts").document(targetUid)
            if (contactRef.get().await().exists()) {
                contactRef.update(mapOf("status" to "blocked", "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/account")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val privateRef = db.collection("users").document(uid).collection("private").document("account")
            val snap = privateRef.get().await()
            val blocked = (snap.get("blockedUserIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            privateRef.update(
                mapOf(
                    "blockedUserIds" to (blocked - targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/account")
            Result.failure(e)
        }
    }

    suspend fun removeContact(contactUid: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("contacts").document(contactUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "contacts/$contactUid")
            Result.failure(e)
        }
    }

    suspend fun updateContactCustomizations(contactUid: String, muted: Boolean, sound: String, bubbleColor: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("contacts").document(contactUid)
                .update(
                    mapOf(
                        "muted" to muted,
                        "customSound" to sound,
                        "customBubbleColor" to bubbleColor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "contacts/$contactUid")
            Result.failure(e)
        }
    }

    suspend fun pushNotificationToUser(
        recipientUid: String,
        type: String,
        title: String,
        bodyPreview: String,
        referenceId: String = ""
    ) {
        val senderUid = auth.currentUser?.uid ?: return
        val ref = db.collection("users").document(recipientUid).collection("notifications").document()
        try {
            ref.set(
                mapOf(
                    "recipientUid" to recipientUid,
                    "senderUid" to senderUid,
                    "type" to type,
                    "title" to title.take(120),
                    "bodyPreview" to bodyPreview.take(300),
                    "referenceId" to referenceId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
        }
    }

    suspend fun pushSecurityNotification(uid: String, title: String, body: String) {
        pushNotificationToUser(uid, "security_alert", title, body, uid)
    }

    suspend fun markNotificationRead(notificationId: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val profile = getUserProfile(uid)
            if (profile != null && profile.username.isNotBlank()) {
                runCatching { db.collection("usernames").document(profile.username).delete().await() }
            }
            if (profile != null && profile.phoneHash.isNotBlank()) {
                runCatching { db.collection("phone_directory").document(profile.phoneHash).delete().await() }
            }
            runCatching { db.collection("users").document(uid).collection("private").document("account").delete().await() }
            db.collection("users").document(uid).delete().await()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users")
            Result.failure(e)
        }
    }

    suspend fun rotateKeys(context: Context): Result<Unit> {
        return try {
            val uid = requireUserId()
            val bundle = CryptoEngine.rotateSignedPreKey(context, uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "signedPreKeyPublic" to bundle.signedPreKeyPublicBase64,
                    "preKeySignature" to bundle.preKeySignatureBase64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushSecurityNotification(uid, "Encryption Keys Rotated", "Your E2EE signed prekey was rotated cleanly.")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/keys")
            Result.failure(e)
        }
    }
}
