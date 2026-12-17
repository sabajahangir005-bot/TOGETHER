package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.SupportMessage
import com.example.data.model.SupportTicket
import com.example.data.model.Whiteboard
import com.example.data.model.WhiteboardStroke
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class WhiteboardRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun observeWhiteboards(userId: String): Flow<List<Whiteboard>> = flow {
        emitAll(
            db.collection("whiteboards")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Whiteboard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
        )
    }

    fun observeStrokes(boardId: String, userId: String): Flow<List<WhiteboardStroke>> = flow {
        emitAll(
            db.collection("whiteboards").document(boardId).collection("strokes")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WhiteboardStroke::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
        )
    }

    suspend fun createWhiteboard(title: String, invitedUids: List<String>): Result<String> {
        return try {
            val uid = requireUserId()
            val members = (invitedUids + uid).distinct().take(30)
            val ref = db.collection("whiteboards").document()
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
            val ref = db.collection("whiteboards").document(board.id).collection("strokes").document()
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
            db.collection("whiteboards").document(boardId)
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
            for (s in strokes) {
                runCatching {
                    db.collection("whiteboards").document(boardId)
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
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun observeMyTickets(userId: String): Flow<List<SupportTicket>> = flow {
        emitAll(
            db.collection("support_tickets")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
        )
    }

    fun observeTicketMessages(ticketId: String, userId: String): Flow<List<SupportMessage>> = flow {
        emitAll(
            db.collection("support_tickets").document(ticketId).collection("messages")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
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

            val ticketNum = "TGR-${10000 + Random.nextInt(89999)}"
            val ref = db.collection("support_tickets").document()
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

            // Initial user message in thread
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
            db.collection("support_tickets").document(ticketId).collection("messages").document().set(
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
            db.collection("support_tickets").document(ticketId).update(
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
