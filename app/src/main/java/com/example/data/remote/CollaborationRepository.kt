package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.DualSession
import com.example.data.model.WatchChatMessage
import com.example.data.model.WatchRoom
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

class CollaborationRepository(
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
            ?: throw IllegalStateException("User must be signed in before accessing collaboration rooms.")

    // --- TOGETHER WATCH ---
    fun observeWatchRooms(userId: String): Flow<List<WatchRoom>> = flow {
        emitAll(
            db.collection("watch_rooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    fun observeWatchRoom(roomId: String): Flow<WatchRoom?> = flow {
        emitAll(
            db.collection("watch_rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(WatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
        )
    }

    fun observeWatchChat(roomId: String, currentUserId: String): Flow<List<WatchChatMessage>> = flow {
        emitAll(
            db.collection("watch_rooms").document(roomId).collection("chat")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WatchChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
        )
    }

    suspend fun createWatchRoom(title: String, videoUrl: String, invitedUids: List<String>): Result<String> {
        return try {
            val uid = requireUserId()
            val members = (invitedUids + uid).distinct().take(50)
            val ref = db.collection("watch_rooms").document()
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
            db.collection("watch_rooms").document(roomId).update(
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
            db.collection("watch_rooms").document(roomId).update(
                mapOf(
                    "hostUid" to newHostUid,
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

    suspend fun sendWatchChatMessage(room: WatchRoom, senderName: String, text: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("watch_rooms").document(room.id).collection("chat").document().set(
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
        emitAll(
            db.collection("dual_sessions")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DualSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
        )
    }

    fun observeDualSession(sessionId: String): Flow<DualSession?> = flow {
        emitAll(
            db.collection("dual_sessions").document(sessionId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(DualSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
        )
    }

    suspend fun createDualSession(title: String, guestUid: String?): Result<String> {
        return try {
            val uid = requireUserId()
            val members = listOfNotNull(uid, guestUid?.takeIf { it.isNotBlank() }).distinct().take(10)
            val ref = db.collection("dual_sessions").document()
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
            db.collection("dual_sessions").document(session.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "dual_sessions/${session.id}")
            Result.failure(e)
        }
    }
}
