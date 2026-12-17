package com.example.ui.screens

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.CallSession
import com.example.data.model.UserProfile
import com.example.data.remote.CallRepository
import com.example.data.remote.WebRtcCallEngine
import com.example.data.remote.findActivity
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsHistoryScreen(
    calls: List<CallSession>,
    discoverableUsers: List<UserProfile>,
    currentUserId: String,
    onStartCall: (List<String>, String) -> Unit,
    onOpenCallSession: (String) -> Unit,
    bottomBar: @Composable () -> Unit
) {
    var showNewCallDialog by remember { mutableStateOf(false) }
    val peers = remember(discoverableUsers, currentUserId) {
        discoverableUsers.filter { it.userId != currentUserId }
    }

    if (showNewCallDialog) {
        AlertDialog(
            onDismissRequest = { showNewCallDialog = false },
            title = { Text("Start Encrypted Call") },
            text = {
                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(peers, key = { it.userId }) { u ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.displayName, fontWeight = FontWeight.SemiBold)
                                Text("@${u.username}", style = MaterialTheme.typography.labelSmall)
                            }
                            Row {
                                IconButton(onClick = {
                                    showNewCallDialog = false
                                    onStartCall(listOf(u.userId, currentUserId), "voice")
                                }) {
                                    Icon(Icons.Default.Call, contentDescription = "Voice call ${u.displayName}", tint = TealAccent)
                                }
                                IconButton(onClick = {
                                    showNewCallDialog = false
                                    onStartCall(listOf(u.userId, currentUserId), "video")
                                }) {
                                    Icon(Icons.Default.Videocam, contentDescription = "Video call ${u.displayName}", tint = VioletPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNewCallDialog = false }) { Text("Close") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Encrypted Calls") },
                actions = {
                    TextButton(
                        onClick = { showNewCallDialog = true },
                        modifier = Modifier.testTag("start_new_call_btn")
                    ) { Text("+ New Call") }
                }
            )
        },
        bottomBar = bottomBar
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Lock, null, tint = TealAccent)
                        Column {
                            Text("DTLS-SRTP Encrypted Calling", fontWeight = FontWeight.Bold)
                            Text("WebRTC voice & video calls with live mute, speakerphone, camera flip & Picture-in-Picture.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (calls.isEmpty()) {
                item {
                    GlassCard {
                        Text("No calls yet. Tap '+ New Call' or start a voice/video call inside any chat.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                items(calls, key = { it.id }) { c ->
                    GlassCard(onClick = { if (c.status == "ringing" || c.status == "connected") onOpenCallSession(c.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(
                                    if (c.callType == "video") Icons.Default.Videocam else Icons.Default.Call,
                                    contentDescription = c.callType,
                                    tint = TealAccent
                                )
                                Column {
                                    Text("${c.callerName} (${c.callType.uppercase()})", fontWeight = FontWeight.Bold)
                                    Text("Status: ${c.status} • ${c.durationSec}s • ${formatDateTimeShort(c.createdAt?.toDate()?.time)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (c.status == "ringing" || c.status == "connected") {
                                Text("Rejoin", color = TealAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    callId: String,
    currentUserId: String,
    callRepo: CallRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val callSession by callRepo.observeCall(callId).collectAsState(initial = null)
    val candidates by callRepo.observeIceCandidates(callId, currentUserId).collectAsState(initial = emptyList())

    val rtcEngine = remember { WebRtcCallEngine(context) }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var hasCallPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCallPermissions = grants[Manifest.permission.RECORD_AUDIO] == true
        hasCameraPerm = grants[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(Unit) {
        if (!hasCallPermissions || !hasCameraPerm) {
            permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
        }
        rtcEngine.initialize()
    }

    LaunchedEffect(callSession?.status) {
        val sess = callSession ?: return@LaunchedEffect
        if (sess.status == "connected" || sess.status == "ringing") {
            if (sess.callerUid == currentUserId && sess.offerSdp.isBlank()) {
                rtcEngine.startPeerConnection(
                    onLocalSdpReady = { sdp ->
                        scope.launch { callRepo.updateCallStatus(callId, "ringing", offerSdp = sdp) }
                    },
                    onIceCandidate = { cand ->
                        scope.launch {
                            callRepo.pushIceCandidate(callId, sess.participantUids, cand.sdpMid, cand.sdpMLineIndex, cand.sdp)
                        }
                    },
                    onConnectionChange = {}
                )
            } else if (sess.callerUid != currentUserId && sess.offerSdp.isNotBlank() && sess.answerSdp.isBlank()) {
                rtcEngine.applyRemoteOfferAndCreateAnswer(sess.offerSdp) { answer ->
                    scope.launch { callRepo.updateCallStatus(callId, "connected", answerSdp = answer) }
                }
            } else if (sess.callerUid == currentUserId && sess.answerSdp.isNotBlank()) {
                rtcEngine.applyRemoteAnswer(sess.answerSdp)
                if (sess.status != "connected") {
                    callRepo.updateCallStatus(callId, "connected")
                }
            }
        }
    }

    LaunchedEffect(candidates.size) {
        candidates.filter { it.senderUid != currentUserId }.forEach { c ->
            rtcEngine.addRemoteIceCandidate(c.sdpMid, c.sdpMLineIndex.toInt(), c.candidate)
        }
    }

    LaunchedEffect(callSession?.status) {
        while (callSession?.status == "connected" || callSession?.status == "ringing") {
            delay(1000L)
            elapsedSec++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            rtcEngine.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070A16), VioletPrimary.copy(alpha = 0.25f), Color(0xFF05181C))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Surface(color = Color.White.copy(alpha = 0.12f), shape = RoundedCornerShape(16.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, null, tint = TealAccent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("DTLS-SRTP Encrypted", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    IconButton(onClick = {
                        context.findActivity()?.enterPictureInPictureMode(
                            PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(9, 16))
                                .build()
                        )
                    }) {
                        Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (callSession?.callType == "video" && hasCameraPerm) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).also { previewView ->
                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                    cameraProviderFuture.addListener({
                                        runCatching {
                                            val provider = cameraProviderFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.setSurfaceProvider(previewView.surfaceProvider)
                                            }
                                            val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                                            else CameraSelector.DEFAULT_BACK_CAMERA
                                            provider.unbindAll()
                                            provider.bindToLifecycle(lifecycleOwner, selector, preview)
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                }
                            },
                            update = { previewView ->
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                cameraProviderFuture.addListener({
                                    runCatching {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                                        else CameraSelector.DEFAULT_BACK_CAMERA
                                        provider.unbindAll()
                                        provider.bindToLifecycle(lifecycleOwner, selector, preview)
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    TogetherAvatar(avatarUrl = "", displayName = callSession?.callerName ?: "Call", size = 104.dp, showOnlineBadge = true)
                }

                Text(
                    text = callSession?.callerName ?: "TOGETHER Call",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${callSession?.status?.uppercase() ?: "CONNECTING"} • ${elapsedSec / 60}:${"%02d".format(elapsedSec % 60)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TealAccent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = {
                        isMuted = !isMuted
                        rtcEngine.setMuted(isMuted)
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (isMuted) ErrorRose else Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(if (isMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = "Toggle Mute", tint = Color.White)
                }
                FilledIconButton(
                    onClick = {
                        isSpeaker = !isSpeaker
                        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = isSpeaker
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (isSpeaker) TealAccent else Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Default.VolumeUp, contentDescription = "Toggle Speakerphone", tint = Color.White)
                }
                if (callSession?.callType == "video") {
                    FilledIconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(Icons.Default.Cameraswitch, contentDescription = "Flip Camera", tint = Color.White)
                    }
                }
                FilledIconButton(
                    onClick = {
                        scope.launch {
                            callRepo.updateCallStatus(callId, "ended", durationSec = elapsedSec.toLong())
                            rtcEngine.release()
                            onBack()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = ErrorRose),
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("end_call_button")
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
                }
            }
        }
    }
}
