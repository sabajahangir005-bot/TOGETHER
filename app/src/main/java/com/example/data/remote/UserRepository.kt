package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.R
import com.example.crypto.CryptoEngine
import com.example.data.local.LocalVaultStore
import com.example.data.model.ContactEntry
import com.example.data.model.NotificationItem
import com.example.data.model.PrivateAccount
import com.example.data.model.TogetherSettings
import com.example.data.model.UserDevice
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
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

    private fun activeUid(): String? =
        auth?.currentUser?.uid ?: AuthRepository.currentUserId(appContext)

    private fun isFirestoreActive(): Boolean = db != null && activeUid() != null

    private fun requireUserId(): String =
        activeUid()
            ?: throw IllegalStateException("Please sign in with your mobile number to continue.")

    /**
     * Automatically provisions or updates the user's cloud profile, username index,
     * hashed phone directory entry, private vault doc, and device key bundle in Firestore
     * immediately after mobile login so two devices can discover and message each other right away.
     */
    suspend fun ensureCloudAccountSynced(context: Context, session: AuthenticatedSession?): Result<Unit> {
        val uid = session?.userId ?: activeUid()
            ?: return Result.failure(IllegalStateException("No active user session."))
        val firestore = db ?: run {
            ConnectionDiagnostics.setCloudStatus("Local Only (Firebase not configured)")
            return Result.success(Unit)
        }
        return try {
            val keys = CryptoEngine.ensureLocalIdentityKeys(context, uid)
            val phoneE164 = session?.phoneE164.orEmpty()
            val countryName = session?.countryName?.ifBlank { "Global" } ?: "Global"
            val localAccount = if (phoneE164.isNotBlank()) {
                LocalVaultStore.ensureMobileAccount(context, uid, phoneE164, countryName)
            } else {
                LocalVaultStore.getProfile(context, uid)
            }

            val normalizedPhone = if (phoneE164.isNotBlank()) "+" + phoneE164.filter(Char::isDigit) else ""
            val phoneHash = if (normalizedPhone.length >= 7) CryptoEngine.sha256Hex(normalizedPhone)
            else localAccount?.phoneHash.orEmpty()
            val suffix = normalizedPhone.filter(Char::isDigit).takeLast(4).ifBlank { uid.takeLast(4) }
            val defaultUsername = localAccount?.username?.ifBlank { "member_${uid.removePrefix("usr_").take(8)}" }
                ?: "member_${uid.removePrefix("usr_").take(8)}"
            val defaultDisplay = localAccount?.displayName?.ifBlank { "TOGETHER $suffix" }
                ?: session?.displayName?.ifBlank { "TOGETHER $suffix" }
                ?: "TOGETHER $suffix"

            val userRef = firestore.collection("users").document(uid)
            val existingUserSnap = userRef.get().await()
            val resolvedUsername: String
            val resolvedDisplay: String

            if (!existingUserSnap.exists()) {
                resolvedUsername = defaultUsername
                resolvedDisplay = defaultDisplay
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to resolvedUsername,
                        "displayName" to resolvedDisplay.take(80),
                        "bio" to (localAccount?.bio ?: "Connected via TOGETHER").take(300),
                        "country" to countryName.take(80),
                        "statusText" to "Available on TOGETHER",
                        "avatarUrl" to (localAccount?.avatarUrl ?: "").take(350000),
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
                ).await()
            } else {
                resolvedUsername = existingUserSnap.getString("username")?.ifBlank { defaultUsername } ?: defaultUsername
                resolvedDisplay = existingUserSnap.getString("displayName")?.ifBlank { defaultDisplay } ?: defaultDisplay
                val updates = mutableMapOf<String, Any>(
                    "identityKeyPublic" to keys.identityPublicBase64,
                    "signedPreKeyPublic" to keys.signedPreKeyPublicBase64,
                    "preKeySignature" to keys.preKeySignatureBase64,
                    "onlineStatus" to "online",
                    "profileCompleted" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (phoneHash.isNotBlank()) updates["phoneHash"] = phoneHash
                userRef.update(updates).await()
            }

            // Ensure username lookup entry
            val unameRef = firestore.collection("usernames").document(resolvedUsername)
            val unameSnap = unameRef.get().await()
            if (!unameSnap.exists()) {
                unameRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to resolvedUsername,
                        "displayName" to resolvedDisplay.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Ensure hashed phone directory entry so peers can search by mobile number
            if (phoneHash.isNotBlank()) {
                val phoneRef = firestore.collection("phone_directory").document(phoneHash)
                val phoneSnap = phoneRef.get().await()
                if (!phoneSnap.exists()) {
                    phoneRef.set(
                        mapOf(
                            "userId" to uid,
                            "username" to resolvedUsername,
                            "displayName" to resolvedDisplay.take(80),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Ensure private account document
            val privateRef = firestore.collection("users").document(uid).collection("private").document("account")
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to (auth?.currentUser?.email ?: ""),
                        "phoneE164" to normalizedPhone,
                        "twoFactorEnabled" to false,
                        "biometricLockEnabled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (normalizedPhone.isNotBlank() && privateSnap.getString("phoneE164").isNullOrBlank()) {
                privateRef.update(
                    mapOf(
                        "phoneE164" to normalizedPhone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            registerCurrentDevice(context, uid, keys.signedPreKeyPublicBase64)
            ConnectionDiagnostics.clearLastError()
            ConnectionDiagnostics.setCloudStatus("Connected to Firestore")
            ConnectionDiagnostics.record("CloudSync", "INFO", "Account @$resolvedUsername synced to Firestore ($uid)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeMyProfile(userId: String): Flow<UserProfile?> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeProfile(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        val path = "users/$userId"
        emitAll(
            firestore.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        ctx?.let { LocalVaultStore.getProfile(it, userId) }
                    } else {
                        ConnectionDiagnostics.setCloudStatus("Connected to Firestore")
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePrivateAccount(userId: String): Flow<PrivateAccount?> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observePrivateAccount(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        val path = "users/$userId/private/account"
        emitAll(
            firestore.collection("users").document(userId)
                .collection("private").document("account")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        PrivateAccount(id = "account", userId = userId)
                    } else {
                        snap.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDevices(userId: String): Flow<List<UserDevice>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeDevices(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("users").document(userId).collection("devices")
                .snapshots()
                .map { snap -> snap.toObjects(UserDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "users/$userId/devices")
                    emit(emptyList())
                }
        )
    }

    fun observeContacts(userId: String): Flow<List<ContactEntry>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeContacts(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("users").document(userId).collection("contacts")
                .snapshots()
                .map { snap -> snap.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "users/$userId/contacts")
                    emit(emptyList())
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeNotifications(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "users/$userId/notifications")
                    emit(emptyList())
                }
        )
    }

    fun observeDiscoverableUsers(): Flow<List<UserProfile>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeDiscoverableUsers(ctx))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("users")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "users?discoverable=true")
                    emit(emptyList())
                }
        )
    }

    suspend fun getUserProfile(uid: String): UserProfile? {
        val ctx = appContext
        if (!isFirestoreActive()) {
            return ctx?.let { LocalVaultStore.getProfile(it, uid) }
        }
        val firestore = db ?: return null
        return try {
            firestore.collection("users").document(uid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            null
        }
    }

    suspend fun isUsernameAvailable(rawUsername: String, myUid: String): Boolean {
        val ctx = appContext
        if (!isFirestoreActive()) {
            return ctx?.let { LocalVaultStore.isUsernameAvailable(it, rawUsername, myUid) } ?: true
        }
        val clean = rawUsername.trim().lowercase().removePrefix("@")
        if (clean.length < 3 || clean.length > 32 || !clean.matches(Regex("^[a-z0-9_\\.]+$"))) {
            return false
        }
        val firestore = db ?: return true
        return try {
            val snap = firestore.collection("usernames").document(clean).get().await()
            !snap.exists() || snap.getString("userId") == myUid
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun findUserByUsernameOrPhone(query: String): UserProfile? {
        val ctx = appContext
        if (!isFirestoreActive()) {
            return ctx?.let { LocalVaultStore.findUserByUsernameOrPhone(it, query) }
        }
        val firestore = db ?: return null
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        return try {
            if (trimmed.startsWith("+") || trimmed.count { it.isDigit() } >= 7) {
                val normalizedPhone = "+" + trimmed.filter { it.isDigit() }
                val phoneHash = CryptoEngine.sha256Hex(normalizedPhone)
                val snap = firestore.collection("phone_directory").document(phoneHash).get().await()
                val uid = snap.getString("userId") ?: return null
                getUserProfile(uid)
            } else {
                val uname = trimmed.lowercase().removePrefix("@")
                val snap = firestore.collection("usernames").document(uname).get().await()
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
        val normalizedPhone = if (phoneE164.isNotBlank()) "+" + phoneE164.filter { it.isDigit() } else ""

        if (!isFirestoreActive()) {
            return LocalVaultStore.saveCompleteProfile(
                context = context,
                uid = uid,
                displayName = displayName,
                cleanUser = cleanUser,
                normalizedPhone = normalizedPhone,
                bio = bio,
                country = country,
                statusText = statusText,
                avatarBase64OrUrl = avatarBase64OrUrl
            )
        }

        val firestore = db!!
        return try {
            val available = isUsernameAvailable(cleanUser, uid)
            if (!available) {
                return Result.failure(IllegalStateException("@$cleanUser is already claimed by another user."))
            }

            val keys = CryptoEngine.ensureLocalIdentityKeys(context, uid)
            val phoneHash = if (normalizedPhone.length >= 7) CryptoEngine.sha256Hex(normalizedPhone) else ""

            val userRef = firestore.collection("users").document(uid)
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

            if (!oldUsername.isNullOrBlank() && oldUsername != cleanUser) {
                runCatching { firestore.collection("usernames").document(oldUsername).delete().await() }
            }
            val unameRef = firestore.collection("usernames").document(cleanUser)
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

            if (phoneHash.isNotBlank()) {
                val phoneRef = firestore.collection("phone_directory").document(phoneHash)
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

            val privateRef = firestore.collection("users").document(uid).collection("private").document("account")
            val privateSnap = privateRef.get().await()
            val email = auth?.currentUser?.email.orEmpty()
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
        if (!isFirestoreActive()) {
            LocalVaultStore.registerDevice(context, userId, publicPreKey)
            return
        }
        val firestore = db ?: return
        val deviceId = ("dev_" + CryptoEngine.sha256Hex("${Build.MODEL}_${Build.MANUFACTURER}_$userId").take(24))
        val deviceRef = firestore.collection("users").document(userId).collection("devices").document(deviceId)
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
            if (!isFirestoreActive()) {
                appContext?.let { LocalVaultStore.revokeDevice(it, uid, deviceId) }
                return Result.success(Unit)
            }
            val ref = db!!.collection("users").document(uid).collection("devices").document(deviceId)
            ref.update(mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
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
            if (!isFirestoreActive()) {
                appContext?.let { LocalVaultStore.revokeAllOtherDevices(it, uid, currentDeviceName) }
                return Result.success(Unit)
            }
            val snap = db!!.collection("users").document(uid).collection("devices").get().await()
            for (doc in snap.documents) {
                if (doc.getString("deviceName") != currentDeviceName) {
                    doc.reference.update(mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updatePrivateAccount(ctx, uid) {
                        it.copy(twoFactorEnabled = true, totpSecretWrapped = wrappedSecret, backupCodeHashes = hashes)
                    }
                    LocalVaultStore.pushNotification(uid, "Two-Step Verification Enabled", "Authenticator TOTP 2FA is now active on your account.")
                }
                return Result.success(Unit)
            }
            val ref = db!!.collection("users").document(uid).collection("private").document("account")
            ref.update(
                mapOf(
                    "twoFactorEnabled" to true,
                    "totpSecretWrapped" to wrappedSecret,
                    "backupCodeHashes" to hashes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushSecurityNotification(uid, "Two-Step Verification Enabled", "Authenticator TOTP 2FA is now active on your account.")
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updatePrivateAccount(ctx, uid) {
                        it.copy(twoFactorEnabled = false, totpSecretWrapped = "", backupCodeHashes = emptyList())
                    }
                    LocalVaultStore.pushNotification(uid, "Two-Step Verification Disabled", "2FA was disabled from your Security Settings.")
                }
                return Result.success(Unit)
            }
            val ref = db!!.collection("users").document(uid).collection("private").document("account")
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updatePrivateAccount(ctx, uid) { it.copy(securityPinHash = pinHash) }
                }
                return Result.success(Unit)
            }
            db!!.collection("users").document(uid).collection("private").document("account")
                .update(mapOf("securityPinHash" to pinHash, "updatedAt" to FieldValue.serverTimestamp())).await()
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updatePrivateAccount(ctx, uid) { acc ->
                        val next = if (locked) (acc.lockedChatIds + conversationId).distinct() else acc.lockedChatIds - conversationId
                        acc.copy(lockedChatIds = next)
                    }
                }
                return Result.success(Unit)
            }
            val ref = db!!.collection("users").document(uid).collection("private").document("account")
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updatePrivateAccount(ctx, uid) { acc ->
                        val next = if (hidden) (acc.hiddenChatIds + conversationId).distinct() else acc.hiddenChatIds - conversationId
                        acc.copy(hiddenChatIds = next)
                    }
                }
                return Result.success(Unit)
            }
            val ref = db!!.collection("users").document(uid).collection("private").document("account")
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
            if (!isFirestoreActive()) {
                appContext?.let { LocalVaultStore.updatePrivacySettings(it, uid, settings) }
                return Result.success(Unit)
            }
            db!!.collection("users").document(uid).update(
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
            if (!isFirestoreActive()) {
                LocalVaultStore.addOrUpdateContact(
                    uid,
                    ContactEntry(
                        id = targetUser.userId,
                        ownerUid = uid,
                        contactUid = targetUser.userId,
                        displayName = targetUser.displayName,
                        username = targetUser.username,
                        status = "accepted"
                    )
                )
                return Result.success(Unit)
            }
            val now = FieldValue.serverTimestamp()
            db!!.collection("users").document(uid).collection("contacts").document(targetUser.userId)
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
            if (!isFirestoreActive()) {
                return Result.success(Unit)
            }
            db!!.collection("users").document(uid).collection("contacts").document(contactUid)
                .update(mapOf("status" to "accepted", "updatedAt" to FieldValue.serverTimestamp())).await()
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
            if (!isFirestoreActive()) {
                LocalVaultStore.addOrUpdateContact(
                    uid,
                    ContactEntry(
                        id = targetUser.userId,
                        ownerUid = uid,
                        contactUid = targetUser.userId,
                        displayName = targetUser.displayName,
                        username = targetUser.username,
                        status = "accepted"
                    )
                )
                return Result.success(Unit)
            }
            val ref = db!!.collection("users").document(uid).collection("contacts").document(targetUser.userId)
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updatePrivateAccount(ctx, uid) {
                        it.copy(blockedUserIds = (it.blockedUserIds + targetUid).distinct())
                    }
                }
                return Result.success(Unit)
            }
            val privateRef = db!!.collection("users").document(uid).collection("private").document("account")
            val snap = privateRef.get().await()
            val blocked = (snap.get("blockedUserIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            privateRef.update(mapOf("blockedUserIds" to (blocked + targetUid).distinct(), "updatedAt" to FieldValue.serverTimestamp())).await()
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updatePrivateAccount(ctx, uid) {
                        it.copy(blockedUserIds = it.blockedUserIds - targetUid)
                    }
                }
                return Result.success(Unit)
            }
            val privateRef = db!!.collection("users").document(uid).collection("private").document("account")
            val snap = privateRef.get().await()
            val blocked = (snap.get("blockedUserIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            privateRef.update(mapOf("blockedUserIds" to (blocked - targetUid), "updatedAt" to FieldValue.serverTimestamp())).await()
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
            if (!isFirestoreActive()) {
                LocalVaultStore.removeContact(uid, contactUid)
                return Result.success(Unit)
            }
            db!!.collection("users").document(uid).collection("contacts").document(contactUid).delete().await()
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
            if (!isFirestoreActive()) {
                LocalVaultStore.updateContactCustom(uid, contactUid, muted, sound, bubbleColor)
                return Result.success(Unit)
            }
            db!!.collection("users").document(uid).collection("contacts").document(contactUid)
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
        if (!isFirestoreActive()) {
            LocalVaultStore.pushNotification(recipientUid, title, bodyPreview, type)
            return
        }
        val senderUid = activeUid() ?: return
        val ref = db!!.collection("users").document(recipientUid).collection("notifications").document()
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
        val uid = AuthRepository.currentUserId(appContext) ?: auth?.currentUser?.uid ?: return
        if (!isFirestoreActive()) {
            LocalVaultStore.markNotificationRead(uid, notificationId)
            return
        }
        try {
            db!!.collection("users").document(uid).collection("notifications").document(notificationId)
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
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.deleteAccount(ctx, uid)
                    AuthRepository.signOut(ctx)
                }
                return Result.success(Unit)
            }
            val firestore = db!!
            val profile = getUserProfile(uid)
            if (profile != null && profile.username.isNotBlank()) {
                runCatching { firestore.collection("usernames").document(profile.username).delete().await() }
            }
            if (profile != null && profile.phoneHash.isNotBlank()) {
                runCatching { firestore.collection("phone_directory").document(profile.phoneHash).delete().await() }
            }
            runCatching { firestore.collection("users").document(uid).collection("private").document("account").delete().await() }
            firestore.collection("users").document(uid).delete().await()
            auth?.currentUser?.delete()?.await()
            appContext?.let { AuthRepository.signOut(it) }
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
            if (!isFirestoreActive()) {
                return LocalVaultStore.updateKeys(context, uid)
            }
            val bundle = CryptoEngine.rotateSignedPreKey(context, uid)
            db!!.collection("users").document(uid).update(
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
