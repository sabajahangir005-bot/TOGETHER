package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.LocalVaultStore
import com.example.data.model.DualSession
import com.example.data.model.WatchChatMessage
import com.example.data.model.WatchRoom
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CollaborationRepository(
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
            ?: throw IllegalStateException("Please sign in with your mobile number before accessing collaboration rooms.")

    // --- TOGETHER WATCH ---
    fun observeWatchRooms(userId: String): Flow<List<WatchRoom>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeWatchRooms(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("watch_rooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "watch_rooms")
                    emit(emptyList())
                }
        )
    }

    fun observeWatchRoom(roomId: String): Flow<WatchRoom?> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeWatchRoom(ctx, roomId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("watch_rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(WatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.GET, "watch_rooms/$roomId")
                    emit(null)
                }
        )
    }

    fun observeWatchChat(roomId: String, currentUserId: String): Flow<List<WatchChatMessage>> = flow {
        if (!isFirestoreActive()) {
            emitAll(LocalVaultStore.observeWatchChat(roomId, currentUserId))
            return@flow
        }
        emitAll(
            db!!.collection("watch_rooms").document(roomId).collection("chat")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WatchChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "watch_rooms/$roomId/chat")
                    emit(emptyList())
                }
        )
    }

    suspend fun createWatchRoom(title: String, videoUrl: String, invitedUids: List<String>): Result<String> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                return Result.success(LocalVaultStore.createWatchRoom(ctx, uid, title, videoUrl, invitedUids))
            }
            val members = (invitedUids + uid).distinct().take(50)
            val ref = db!!.collection("watch_rooms").document()
            ref.set(
                mapOf(
                    "hostUid" to uid,
                    "title" to title.trim().ifEmpty { "Together Watch Party" }.take(120),
                    "videoUrl" to videoUrl.trim().take(1024),
                    "memberUids" to members,
                    "playing" to true,
                    "positionMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "watch_rooms")
            Result.failure(e)
        }
    }

    suspend fun syncWatchPlayback(roomId: String, playing: Boolean, positionMs: Long): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateWatchRoom(ctx, roomId) {
                        it.copy(playing = playing, positionMs = positionMs.coerceAtLeast(0L))
                    }
                }
                return Result.success(Unit)
            }
            db!!.collection("watch_rooms").document(roomId).update(
                mapOf(
                    "playing" to playing,
                    "positionMs" to positionMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "watch_rooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun transferWatchHost(roomId: String, newHostUid: String): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateWatchRoom(ctx, roomId) { it.copy(hostUid = newHostUid) }
                }
                return Result.success(Unit)
            }
            db!!.collection("watch_rooms").document(roomId).update(
                mapOf("hostUid" to newHostUid, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "watch_rooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun sendWatchChatMessage(room: WatchRoom, senderName: String, text: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                LocalVaultStore.addWatchChatMessage(room, uid, senderName, text)
                return Result.success(Unit)
            }
            db!!.collection("watch_rooms").document(room.id).collection("chat").document().set(
                mapOf(
                    "senderUid" to uid,
                    "senderName" to senderName.take(80),
                    "memberUids" to room.memberUids,
                    "text" to text.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "watch_rooms/${room.id}/chat")
            Result.failure(e)
        }
    }

    // --- DUAL SCREEN MODE ---
    fun observeDualSessions(userId: String): Flow<List<DualSession>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeDualSessions(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("dual_sessions")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DualSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "dual_sessions")
                    emit(emptyList())
                }
        )
    }

    fun observeDualSession(sessionId: String): Flow<DualSession?> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeDualSession(ctx, sessionId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("dual_sessions").document(sessionId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(DualSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.GET, "dual_sessions/$sessionId")
                    emit(null)
                }
        )
    }

    suspend fun createDualSession(title: String, guestUid: String?): Result<String> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                return Result.success(LocalVaultStore.createDualSession(ctx, uid, title, guestUid))
            }
            val members = listOfNotNull(uid, guestUid?.takeIf { it.isNotBlank() }).distinct().take(10)
            val ref = db!!.collection("dual_sessions").document()
            val payload = mutableMapOf<String, Any>(
                "hostUid" to uid,
                "memberUids" to members,
                "title" to title.trim().ifEmpty { "Dual Screen Session" }.take(120),
                "status" to "active",
                "hostSharing" to false,
                "guestSharing" to false,
                "voiceActive" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!guestUid.isNullOrBlank()) payload["guestUid"] = guestUid
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "dual_sessions")
            Result.failure(e)
        }
    }

    suspend fun updateDualScreenState(
        session: DualSession,
        sharing: Boolean,
        frameBase64: String? = null,
        voiceActive: Boolean? = null,
        status: String? = null
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val isHost = uid == session.hostUid
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateDualSession(ctx, session.id) { cur ->
                        val updatedFrame = if (isHost) {
                            cur.copy(
                                hostSharing = sharing,
                                hostFrameBase64 = frameBase64?.take(390000) ?: cur.hostFrameBase64
                            )
                        } else {
                            cur.copy(
                                guestUid = uid,
                                guestSharing = sharing,
                                guestFrameBase64 = frameBase64?.take(390000) ?: cur.guestFrameBase64
                            )
                        }
                        updatedFrame.copy(
                            voiceActive = voiceActive ?: updatedFrame.voiceActive,
                            status = status ?: updatedFrame.status
                        )
                    }
                }
                return Result.success(Unit)
            }
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (isHost) {
                updates["hostSharing"] = sharing
                if (frameBase64 != null) updates["hostFrameBase64"] = frameBase64.take(390000)
            } else {
                updates["guestUid"] = uid
                updates["guestSharing"] = sharing
                if (frameBase64 != null) updates["guestFrameBase64"] = frameBase64.take(390000)
            }
            if (voiceActive != null) updates["voiceActive"] = voiceActive
            if (status != null) updates["status"] = status
            db!!.collection("dual_sessions").document(session.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "dual_sessions/${session.id}")
            Result.failure(e)
        }
    }
}
