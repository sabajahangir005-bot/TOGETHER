package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.LocalVaultStore
import com.example.data.model.CallSession
import com.example.data.model.IceCandidateDoc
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
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription

private const val TAG = "CallRepository"

class CallRepository(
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
            ?: throw IllegalStateException("Please sign in with your mobile number before accessing calls.")

    fun observeCalls(userId: String): Flow<List<CallSession>> = flow {
        val ctx = appContext
        if (!isFirestoreActive() && ctx != null) {
            emitAll(LocalVaultStore.observeCalls(ctx, userId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("calls")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (ctx != null) emitAll(LocalVaultStore.observeCalls(ctx, userId)) else throw error
                }
        )
    }

    fun observeCall(callId: String): Flow<CallSession?> = flow {
        val ctx = appContext
        if (!isFirestoreActive() && ctx != null) {
            emitAll(LocalVaultStore.observeCall(ctx, callId))
            return@flow
        }
        val firestore = db ?: return@flow
        emitAll(
            firestore.collection("calls").document(callId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (ctx != null) emitAll(LocalVaultStore.observeCall(ctx, callId)) else throw error
                }
        )
    }

    fun observeIceCandidates(callId: String, currentUserId: String): Flow<List<IceCandidateDoc>> = flow {
        if (!isFirestoreActive()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db!!.collection("calls").document(callId).collection("candidates")
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snap -> snap.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun startCall(
        callerName: String,
        participantUids: List<String>,
        callType: String,
        offerSdp: String = ""
    ): Result<String> {
        return try {
            val uid = requireUserId()
            if (!isFirestoreActive()) {
                val ctx = appContext ?: return Result.failure(IllegalStateException("Context missing"))
                val id = LocalVaultStore.startCall(ctx, uid, callerName, participantUids, callType, offerSdp)
                return Result.success(id)
            }
            val participants = (participantUids + uid).distinct().take(16)
            val ref = db!!.collection("calls").document()
            ref.set(
                mapOf(
                    "callerUid" to uid,
                    "callerName" to callerName.take(80),
                    "participantUids" to participants,
                    "callType" to callType,
                    "status" to "ringing",
                    "offerSdp" to offerSdp.take(32000),
                    "durationSec" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls")
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: String,
        answerSdp: String? = null,
        offerSdp: String? = null,
        durationSec: Long? = null
    ): Result<Unit> {
        return try {
            requireUserId()
            if (!isFirestoreActive()) {
                appContext?.let { ctx ->
                    LocalVaultStore.updateCall(ctx, callId, status, answerSdp, offerSdp, durationSec)
                }
                return Result.success(Unit)
            }
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (answerSdp != null) updates["answerSdp"] = answerSdp.take(32000)
            if (offerSdp != null) updates["offerSdp"] = offerSdp.take(32000)
            if (durationSec != null) updates["durationSec"] = durationSec
            db!!.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun pushIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ) {
        if (!isFirestoreActive()) return
        val uid = auth?.currentUser?.uid ?: return
        runCatching {
            db!!.collection("calls").document(callId).collection("candidates").document()
                .set(
                    mapOf(
                        "senderUid" to uid,
                        "participantUids" to participantUids,
                        "sdpMid" to sdpMid.take(64),
                        "sdpMLineIndex" to sdpMLineIndex.toLong(),
                        "candidate" to candidate.take(4096),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }
}

/**
 * Lightweight Stream-WebRTC DTLS-SRTP PeerConnection wrapper for voice & video calls.
 */
class WebRtcCallEngine(context: Context) {
    private val appContext = context.applicationContext
    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    fun initialize() {
        if (factory != null) return
        try {
            eglBase = EglBase.create()
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val encoderFactory = DefaultVideoEncoderFactory(eglBase!!.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase!!.eglBaseContext)
            factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
        } catch (e: Exception) {
            Log.w(TAG, "WebRTC native init unavailable on this ABI/test env: ${e.message}")
        }
    }

    fun startPeerConnection(
        onLocalSdpReady: (String) -> Unit,
        onIceCandidate: (IceCandidate) -> Unit,
        onConnectionChange: (PeerConnection.IceConnectionState) -> Unit
    ) {
        val pcFactory = factory ?: return
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
        )
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        peerConnection = pcFactory.createPeerConnection(
            config,
            object : PeerConnection.Observer {
                override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    state?.let(onConnectionChange)
                }
                override fun onIceConnectionReceivingChange(p0: Boolean) {}
                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidate(candidate: IceCandidate?) {
                    candidate?.let(onIceCandidate)
                }
                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
                override fun onAddStream(p0: MediaStream?) {}
                override fun onRemoveStream(p0: MediaStream?) {}
                override fun onDataChannel(p0: DataChannel?) {}
                override fun onRenegotiationNeeded() {}
                override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {}
            }
        )

        audioSource = pcFactory.createAudioSource(MediaConstraints())
        localAudioTrack = pcFactory.createAudioTrack("TOGETHER_AUDIO_0", audioSource)
        localAudioTrack?.setEnabled(true)
        peerConnection?.addTrack(localAudioTrack)

        peerConnection?.createOffer(
            object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (sdp != null) {
                        peerConnection?.setLocalDescription(simpleSdpObserver(), sdp)
                        onLocalSdpReady(sdp.description)
                    }
                }
                override fun onSetSuccess() {}
                override fun onCreateFailure(err: String?) { Log.w(TAG, "Offer err: $err") }
                override fun onSetFailure(err: String?) {}
            },
            MediaConstraints()
        )
    }

    fun applyRemoteAnswer(sdp: String) {
        val pc = peerConnection ?: return
        if (sdp.isBlank()) return
        pc.setRemoteDescription(simpleSdpObserver(), SessionDescription(SessionDescription.Type.ANSWER, sdp))
    }

    fun applyRemoteOfferAndCreateAnswer(offerSdp: String, onAnswerReady: (String) -> Unit) {
        val pc = peerConnection ?: return
        if (offerSdp.isBlank()) return
        pc.setRemoteDescription(
            object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onSetSuccess() {
                    pc.createAnswer(
                        object : SdpObserver {
                            override fun onCreateSuccess(answer: SessionDescription?) {
                                if (answer != null) {
                                    pc.setLocalDescription(simpleSdpObserver(), answer)
                                    onAnswerReady(answer.description)
                                }
                            }
                            override fun onSetSuccess() {}
                            override fun onCreateFailure(p0: String?) {}
                            override fun onSetFailure(p0: String?) {}
                        },
                        MediaConstraints()
                    )
                }
                override fun onCreateFailure(p0: String?) {}
                override fun onSetFailure(p0: String?) {}
            },
            SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        )
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        peerConnection?.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex, candidate))
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun release() {
        runCatching { peerConnection?.close() }
        runCatching { localAudioTrack?.dispose() }
        runCatching { audioSource?.dispose() }
        runCatching { factory?.dispose() }
        runCatching { eglBase?.release() }
        peerConnection = null
        localAudioTrack = null
        audioSource = null
        factory = null
        eglBase = null
    }

    private fun simpleSdpObserver() = object : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(p0: String?) {}
        override fun onSetFailure(p0: String?) {}
    }
}
