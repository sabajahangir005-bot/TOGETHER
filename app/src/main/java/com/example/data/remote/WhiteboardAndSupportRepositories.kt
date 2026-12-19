package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.LocalVaultStore
import com.example.data.model.SupportMessage
import com.example.data.model.SupportTicket
import com.example.data.model.Whiteboard
import com.example.data.model.WhiteboardStroke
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
import kotlin.random.Random

class WhiteboardRepository(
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
            ?: throw IllegalStateException("Please sign in with your mobile number.")

    fun observeWhiteboards(userId: String): Flow<List<Whiteboard>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeWhiteboards(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("whiteboards")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Whiteboard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "whiteboards")
                    emit(emptyList())
                }
        )
    }

    fun observeStrokes(boardId: String, userId: String): Flow<List<WhiteboardStroke>> = flow {
        if (!isFirestoreActive()) {
            emitAll(LocalVaultStore.observeStrokes(boardId, userId))
            return@flow
        }
        emitAll(
            db!!.collection("whiteboards").document(boardId).collection("strokes")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WhiteboardStroke::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "whiteboards/$boardId/strokes")
                    emit(emptyList())
                }
        )
    }

    suspend fun createWhiteboard(title: String, invitedUids: List<String>): Result<String> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                return Result.success(LocalVaultStore.createWhiteboard(ctx, uid, title, invitedUids))
            }
            val members = (invitedUids + uid).distinct().take(30)
            val ref = db!!.collection("whiteboards").document()
            ref.set(
                mapOf(
                    "ownerUid" to uid,
                    "title" to title.trim().ifEmpty { "Live Whiteboard" }.take(120),
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "whiteboards")
            Result.failure(e)
        }
    }

    suspend fun addStroke(
        board: Whiteboard,
        tool: String,
        colorHex: String,
        strokeWidth: Double,
        pointsJson: String,
        text: String = ""
    ): Result<String> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                return Result.success(LocalVaultStore.addStroke(board, uid, tool, colorHex, strokeWidth, pointsJson, text))
            }
            val ref = db!!.collection("whiteboards").document(board.id).collection("strokes").document()
            val payload = mutableMapOf<String, Any>(
                "authorUid" to uid,
                "memberUids" to board.memberUids,
                "tool" to tool,
                "colorHex" to colorHex,
                "strokeWidth" to strokeWidth.coerceIn(1.0, 64.0),
                "pointsJson" to pointsJson.take(32000),
                "undone" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (text.isNotBlank()) payload["text"] = text.take(500)
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "whiteboards/${board.id}/strokes")
            Result.failure(e)
        }
    }

    suspend fun setStrokeUndone(boardId: String, strokeId: String, undone: Boolean): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                LocalVaultStore.setStrokeUndone(boardId, strokeId, undone)
                return Result.success(Unit)
            }
            db!!.collection("whiteboards").document(boardId)
                .collection("strokes").document(strokeId)
                .update(mapOf("undone" to undone)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "strokes/$strokeId")
            Result.failure(e)
        }
    }

    suspend fun clearBoard(boardId: String, strokes: List<WhiteboardStroke>): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                LocalVaultStore.clearBoard(boardId)
                return Result.success(Unit)
            }
            for (s in strokes) {
                runCatching {
                    db!!.collection("whiteboards").document(boardId)
                        .collection("strokes").document(s.id).delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class SupportRepository(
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
            ?: throw IllegalStateException("Please sign in with your mobile number.")

    fun observeMyTickets(userId: String): Flow<List<SupportTicket>> = flow {
        val ctx = appContext
        if (!isFirestoreActive()) {
            if (ctx != null) emitAll(LocalVaultStore.observeTickets(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("support_tickets")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "support_tickets")
                    emit(emptyList())
                }
        )
    }

    fun observeTicketMessages(ticketId: String, userId: String): Flow<List<SupportMessage>> = flow {
        if (!isFirestoreActive()) {
            emitAll(LocalVaultStore.observeTicketMessages(ticketId, userId))
            return@flow
        }
        emitAll(
            db!!.collection("support_tickets").document(ticketId).collection("messages")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, "support_tickets/$ticketId/messages")
                    emit(emptyList())
                }
        )
    }

    suspend fun submitTicket(
        category: String,
        subject: String,
        description: String,
        reportedUserId: String = ""
    ): Result<SupportTicket> {
        return try {
            val uid = requireUserId()
            val cleanSubj = subject.trim().take(160)
            val cleanDesc = description.trim().take(4000)
            require(cleanSubj.length >= 3) { "Subject must be at least 3 characters." }
            require(cleanDesc.length >= 5) { "Description must be at least 5 characters." }

            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                return Result.success(LocalVaultStore.submitTicket(ctx, uid, category, cleanSubj, cleanDesc, reportedUserId))
            }

            val ticketNum = "TGR-${10000 + Random.nextInt(89999)}"
            val ref = db!!.collection("support_tickets").document()
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "ticketNumber" to ticketNum,
                "category" to category,
                "subject" to cleanSubj,
                "description" to cleanDesc,
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reportedUserId.isNotBlank()) payload["reportedUserId"] = reportedUserId.take(128)
            ref.set(payload).await()

            ref.collection("messages").document().set(
                mapOf(
                    "userId" to uid,
                    "senderRole" to "user",
                    "text" to "[$ticketNum] $cleanSubj\n\n$cleanDesc",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                SupportTicket(
                    id = ref.id,
                    userId = uid,
                    ticketNumber = ticketNum,
                    category = category,
                    subject = cleanSubj,
                    description = cleanDesc,
                    reportedUserId = reportedUserId,
                    status = "open"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "support_tickets")
            Result.failure(e)
        }
    }

    suspend fun postSupportMessage(ticketId: String, senderRole: String, text: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                LocalVaultStore.postSupportMessage(ticketId, uid, senderRole, text)
                return Result.success(Unit)
            }
            db!!.collection("support_tickets").document(ticketId).collection("messages").document().set(
                mapOf(
                    "userId" to uid,
                    "senderRole" to senderRole,
                    "text" to text.trim().take(8000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "support_tickets/$ticketId/messages")
            Result.failure(e)
        }
    }

    suspend fun markTicketResolved(ticketId: String): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { LocalVaultStore.resolveTicket(it, ticketId) }
                return Result.success(Unit)
            }
            db!!.collection("support_tickets").document(ticketId).update(
                mapOf("status" to "resolved", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "support_tickets/$ticketId")
            Result.failure(e)
        }
    }
}
