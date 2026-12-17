package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.DualSession
import com.example.data.model.UserProfile
import com.example.data.model.WatchRoom
import com.example.data.model.Whiteboard
import com.example.data.model.WhiteboardStroke
import com.example.service.ScreenShareBridge
import com.example.service.ScreenShareForegroundService
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletPrimary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private const val DEFAULT_SAMPLE_VIDEO = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollabHubScreen(
    watchRooms: List<WatchRoom>,
    dualSessions: List<DualSession>,
    whiteboards: List<Whiteboard>,
    discoverableUsers: List<UserProfile>,
    currentUserId: String,
    onCreateWatchRoom: suspend (String, String, List<String>) -> Result<String>,
    onCreateDualSession: suspend (String, String?) -> Result<String>,
    onCreateWhiteboard: suspend (String, List<String>) -> Result<String>,
    onOpenWatchRoom: (String) -> Unit,
    onOpenDualSession: (String) -> Unit,
    onOpenWhiteboard: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    var showCreateWatch by remember { mutableStateOf(false) }
    var showCreateDual by remember { mutableStateOf(false) }
    var showCreateBoard by remember { mutableStateOf(false) }

    val peers = remember(discoverableUsers, currentUserId) {
        discoverableUsers.filter { it.userId != currentUserId }
    }

    if (showCreateWatch) {
        var title by remember { mutableStateOf("Movie Night") }
        var videoUrl by remember { mutableStateOf(DEFAULT_SAMPLE_VIDEO) }
        AlertDialog(
            onDismissRequest = { showCreateWatch = false },
            title = { Text("Create Together Watch Room") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Room Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = videoUrl, onValueChange = { videoUrl = it }, label = { Text("HTTPS Video URL") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCreateWatch = false
                    scope.launch {
                        onCreateWatchRoom(title, videoUrl, peers.take(5).map { it.userId })
                            .onSuccess(onOpenWatchRoom)
                            .onFailure { onShowMessage(it.localizedMessage ?: "Failed to create Watch room") }
                    }
                }) { Text("Launch Room") }
            },
            dismissButton = { TextButton(onClick = { showCreateWatch = false }) { Text("Cancel") } }
        )
    }

    if (showCreateDual) {
        var title by remember { mutableStateOf("Dual Screen Co-Browse") }
        var guestUid by remember { mutableStateOf(peers.firstOrNull()?.userId) }
        AlertDialog(
            onDismissRequest = { showCreateDual = false },
            title = { Text("Start Dual Screen Mode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Session Title") }, modifier = Modifier.fillMaxWidth())
                    if (peers.isNotEmpty()) {
                        Text("Invite Peer:", style = MaterialTheme.typography.labelMedium)
                        peers.take(4).forEach { u ->
                            FilterChip(
                                selected = guestUid == u.userId,
                                onClick = { guestUid = u.userId },
                                label = { Text("${u.displayName} (@${u.username})") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCreateDual = false
                    scope.launch {
                        onCreateDualSession(title, guestUid)
                            .onSuccess(onOpenDualSession)
                            .onFailure { onShowMessage(it.localizedMessage ?: "Failed to start Dual Screen") }
                    }
                }) { Text("Start Session") }
            },
            dismissButton = { TextButton(onClick = { showCreateDual = false }) { Text("Cancel") } }
        )
    }

    if (showCreateBoard) {
        var title by remember { mutableStateOf("Design Brainstorm") }
        AlertDialog(
            onDismissRequest = { showCreateBoard = false },
            title = { Text("New Live Whiteboard") },
            text = {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Board Title") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    showCreateBoard = false
                    scope.launch {
                        onCreateWhiteboard(title, peers.take(5).map { it.userId })
                            .onSuccess(onOpenWhiteboard)
                            .onFailure { onShowMessage(it.localizedMessage ?: "Failed") }
                    }
                }) { Text("Open Canvas") }
            },
            dismissButton = { TextButton(onClick = { showCreateBoard = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Collaboration Hub") }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Image(
                    painter = painterResource(id = R.drawable.img_collab_space),
                    contentDescription = "TOGETHER live collaboration space",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { showCreateWatch = true }, modifier = Modifier.weight(1f).testTag("create_watch_room_btn")) {
                        Icon(Icons.Default.OndemandVideo, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Watch")
                    }
                    OutlinedButton(onClick = { showCreateDual = true }, modifier = Modifier.weight(1f).testTag("create_dual_screen_btn")) {
                        Icon(Icons.Default.ScreenShare, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Dual")
                    }
                    OutlinedButton(onClick = { showCreateBoard = true }, modifier = Modifier.weight(1f).testTag("create_whiteboard_btn")) {
                        Icon(Icons.Default.Draw, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Board")
                    }
                }
            }

            item { SectionHeader("Together Watch Rooms (${watchRooms.size})") }
            items(watchRooms, key = { "w_${it.id}" }) { room ->
                GlassCard(onClick = { onOpenWatchRoom(room.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(room.title, fontWeight = FontWeight.Bold)
                            Text("${room.memberUids.size} participants • ${if (room.playing) "Playing" else "Paused"}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Join", color = TealAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item { SectionHeader("Dual Screen Mode Sessions (${dualSessions.size})") }
            items(dualSessions, key = { "d_${it.id}" }) { sess ->
                GlassCard(onClick = { onOpenDualSession(sess.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sess.title, fontWeight = FontWeight.Bold)
                            Text("Host sharing: ${sess.hostSharing} • Guest sharing: ${sess.guestSharing}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Open", color = TealAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item { SectionHeader("Live Whiteboards (${whiteboards.size})") }
            items(whiteboards, key = { "b_${it.id}" }) { board ->
                GlassCard(onClick = { onOpenWhiteboard(board.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(board.title, fontWeight = FontWeight.Bold)
                            Text("${board.memberUids.size} collaborators", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Draw", color = TealAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TogetherWatchRoomScreen(
    roomId: String,
    currentUserId: String,
    roomFlow: Flow<WatchRoom?>,
    chatFlow: Flow<List<com.example.data.model.WatchChatMessage>>,
    onBack: () -> Unit,
    onSyncPlayback: (String, Boolean, Long) -> Unit,
    onTransferHost: (String, String) -> Unit,
    onSendChat: (WatchRoom, String) -> Unit
) {
    val room by roomFlow.collectAsState(initial = null)
    val chatMsgs by chatFlow.collectAsState(initial = emptyList())
    var chatInput by remember { mutableStateOf("") }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(room?.playing, room?.positionMs) {
        val r = room ?: return@LaunchedEffect
        val vv = videoViewRef ?: return@LaunchedEffect
        val drift = kotlin.math.abs(vv.currentPosition - r.positionMs)
        if (drift > 2500L) {
            runCatching { vv.seekTo(r.positionMs.toInt()) }
        }
        if (r.playing && !vv.isPlaying) {
            runCatching { vv.start() }
        } else if (!r.playing && vv.isPlaying) {
            runCatching { vv.pause() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(room?.title ?: "Together Watch") },
                actions = {
                    val r = room
                    if (r != null && r.hostUid == currentUserId && r.memberUids.size > 1) {
                        val nextHost = r.memberUids.firstOrNull { it != currentUserId }
                        if (nextHost != null) {
                            TextButton(onClick = { onTransferHost(r.id, nextHost) }) {
                                Text("Pass Host")
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val url = room?.videoUrl?.ifBlank { DEFAULT_SAMPLE_VIDEO } ?: DEFAULT_SAMPLE_VIDEO
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(url))
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                val target = room
                                if (target != null) {
                                    seekTo(target.positionMs.toInt())
                                    if (target.playing) start()
                                }
                            }
                            videoViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Sync Playback Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val pos = ((videoViewRef?.currentPosition ?: 0) - 10_000).coerceAtLeast(0).toLong()
                    onSyncPlayback(roomId, room?.playing ?: true, pos)
                }) {
                    Icon(Icons.Default.FastRewind, contentDescription = "Rewind 10s")
                }
                IconButton(onClick = {
                    val pos = (videoViewRef?.currentPosition ?: 0).toLong()
                    onSyncPlayback(roomId, !(room?.playing ?: false), pos)
                }) {
                    Icon(
                        if (room?.playing == true) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play or Pause synced playback"
                    )
                }
                IconButton(onClick = {
                    val pos = ((videoViewRef?.currentPosition ?: 0) + 10_000).toLong()
                    onSyncPlayback(roomId, room?.playing ?: true, pos)
                }) {
                    Icon(Icons.Default.FastForward, contentDescription = "Forward 10s")
                }
                Text(
                    "Synced: ${(room?.positionMs ?: 0L) / 1000L}s",
                    style = MaterialTheme.typography.labelMedium,
                    color = TealAccent
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chatMsgs, key = { it.id }) { m ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(m.senderName, style = MaterialTheme.typography.labelSmall, color = TealAccent, fontWeight = FontWeight.Bold)
                            Text(m.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it },
                    placeholder = { Text("Watch room chat...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val r = room ?: return@IconButton
                        if (chatInput.isNotBlank()) {
                            onSendChat(r, chatInput)
                            chatInput = ""
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Watch room message")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DualScreenModeScreen(
    sessionId: String,
    currentUserId: String,
    sessionFlow: Flow<DualSession?>,
    onBack: () -> Unit,
    onUpdateDual: (DualSession, Boolean, String?, Boolean?, String?) -> Unit
) {
    val context = LocalContext.current
    val session by sessionFlow.collectAsState(initial = null)
    val localSharing by ScreenShareBridge.isSharing.collectAsState()
    val localFrame by ScreenShareBridge.latestFrameBase64.collectAsState()

    // Stream captured screen frames to Firestore session in real time
    LaunchedEffect(localFrame, localSharing) {
        val sess = session ?: return@LaunchedEffect
        val frame = localFrame
        if (localSharing && !frame.isNullOrBlank()) {
            onUpdateDual(sess, true, frame, null, "active")
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val intent = Intent(context, ScreenShareForegroundService::class.java).apply {
                putExtra(ScreenShareForegroundService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenShareForegroundService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    fun startLocalScreenShare() {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    fun stopLocalScreenShare() {
        val intent = Intent(context, ScreenShareForegroundService::class.java).apply {
            action = ScreenShareForegroundService.ACTION_STOP
        }
        context.startService(intent)
        session?.let { onUpdateDual(it, false, null, null, null) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = {
                        if (localSharing) stopLocalScreenShare()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(session?.title ?: "Dual Screen Mode") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScreenViewportCard(
                    label = "Host Screen" + if (session?.hostSharing == true) " • LIVE" else "",
                    frameBase64 = session?.hostFrameBase64.orEmpty(),
                    modifier = Modifier.weight(1f)
                )
                ScreenViewportCard(
                    label = "Guest Screen" + if (session?.guestSharing == true) " • LIVE" else "",
                    frameBase64 = session?.guestFrameBase64.orEmpty(),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (localSharing) stopLocalScreenShare() else startLocalScreenShare()
                    },
                    modifier = Modifier.weight(1f).testTag("toggle_screen_share_btn")
                ) {
                    Icon(
                        if (localSharing) Icons.Default.StopScreenShare else Icons.Default.ScreenShare,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (localSharing) "Stop Sharing" else "Share My Screen")
                }
                OutlinedButton(
                    onClick = {
                        session?.let { s -> onUpdateDual(s, localSharing, null, !s.voiceActive, null) }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(if (session?.voiceActive == true) Icons.Default.Mic else Icons.Default.MicOff, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (session?.voiceActive == true) "Voice On" else "Voice Muted")
                }
            }
        }
    }
}

@Composable
private fun ScreenViewportCard(label: String, frameBase64: String, modifier: Modifier = Modifier) {
    val bmp: Bitmap? = remember(frameBase64) {
        if (frameBase64.isBlank()) null
        else runCatching {
            val bytes = Base64.decode(frameBase64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
    GlassCard(modifier = modifier.fillMaxSize()) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = TealAccent)
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Waiting for MediaProjection stream...", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LiveWhiteboardScreen(
    boardId: String,
    board: Whiteboard?,
    strokesFlow: Flow<List<WhiteboardStroke>>,
    onBack: () -> Unit,
    onAddStroke: (Whiteboard, String, String, Double, String, String) -> Unit,
    onUndoStroke: (String, String, Boolean) -> Unit,
    onClearBoard: (String, List<WhiteboardStroke>) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val strokes by strokesFlow.collectAsState(initial = emptyList())

    var selectedTool by remember { mutableStateOf("pen") }
    var selectedColorHex by remember { mutableStateOf("#14B8A6") }
    var strokeWidth by remember { mutableFloatStateOf(7f) }
    val activePoints = remember { mutableStateListOf<Offset>() }

    val exportPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bmp = Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                canvas.drawColor(android.graphics.Color.parseColor("#0A0E1F"))
                val paint = Paint().apply {
                    isAntiAlias = true
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                }
                for (s in strokes.filter { !it.undone }) {
                    paint.color = android.graphics.Color.parseColor(s.colorHex)
                    paint.strokeWidth = s.strokeWidth.toFloat() * 2f
                    val pts = parsePoints(s.pointsJson)
                    for (i in 0 until pts.size - 1) {
                        canvas.drawLine(pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y, paint)
                    }
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bmp.recycle()
                onShowMessage("Whiteboard exported as PNG.")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(board?.title ?: "Live Whiteboard") },
                actions = {
                    IconButton(onClick = {
                        val lastActive = strokes.lastOrNull { !it.undone }
                        if (lastActive != null) onUndoStroke(boardId, lastActive.id, true)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { onClearBoard(boardId, strokes) }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear board")
                    }
                    IconButton(onClick = { exportPngLauncher.launch("together_whiteboard.png") }) {
                        Icon(Icons.Default.Download, contentDescription = "Export PNG")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("pen" to "Pen", "line" to "Line", "rect" to "Box", "circle" to "Circle", "eraser" to "Eraser").forEach { (id, label) ->
                    FilterChip(
                        selected = selectedTool == id,
                        onClick = { selectedTool = id },
                        label = { Text(label) }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("#14B8A6", "#8B5CF6", "#F43F5E", "#F59E0B", "#FFFFFF").forEach { hex ->
                    val col = Color(android.graphics.Color.parseColor(hex))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(
                                width = if (selectedColorHex == hex) 3.dp else 1.dp,
                                color = Color.White,
                                shape = CircleShape
                            )
                            .clickable { selectedColorHex = hex }
                    )
                }
                Slider(
                    value = strokeWidth,
                    onValueChange = { strokeWidth = it },
                    valueRange = 3f..24f,
                    modifier = Modifier.weight(1f)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0A0E1F))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(selectedTool, selectedColorHex, strokeWidth, board) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    activePoints.clear()
                                    activePoints.add(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activePoints.add(change.position)
                                },
                                onDragEnd = {
                                    val b = board
                                    if (b != null && activePoints.size >= 2) {
                                        val effectiveColor = if (selectedTool == "eraser") "#0A0E1F" else selectedColorHex
                                        val arr = JSONArray()
                                        activePoints.forEach { p ->
                                            arr.put(JSONObject().apply {
                                                put("x", p.x.toDouble())
                                                put("y", p.y.toDouble())
                                            })
                                        }
                                        onAddStroke(b, selectedTool, effectiveColor, strokeWidth.toDouble(), arr.toString(), "")
                                    }
                                    activePoints.clear()
                                }
                            )
                        }
                ) {
                    // Saved strokes from Firestore
                    for (s in strokes.filter { !it.undone }) {
                        val pts = parsePoints(s.pointsJson)
                        if (pts.size < 2) continue
                        val c = runCatching { Color(android.graphics.Color.parseColor(s.colorHex)) }.getOrDefault(TealAccent)
                        drawStrokeShape(s.tool, pts, c, s.strokeWidth.toFloat())
                    }
                    // Active stroke
                    if (activePoints.size >= 2) {
                        val c = if (selectedTool == "eraser") Color(0xFF0A0E1F)
                        else Color(android.graphics.Color.parseColor(selectedColorHex))
                        drawStrokeShape(selectedTool, activePoints, c, strokeWidth)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrokeShape(
    tool: String,
    pts: List<Offset>,
    color: Color,
    width: Float
) {
    when (tool) {
        "line" -> drawLine(color = color, start = pts.first(), end = pts.last(), strokeWidth = width)
        "rect" -> {
            val topLeft = Offset(minOf(pts.first().x, pts.last().x), minOf(pts.first().y, pts.last().y))
            val sz = Size(kotlin.math.abs(pts.last().x - pts.first().x), kotlin.math.abs(pts.last().y - pts.first().y))
            drawRect(color = color, topLeft = topLeft, size = sz, style = Stroke(width = width))
        }
        "circle" -> {
            val center = pts.first()
            val radius = (pts.last() - center).getDistance()
            drawCircle(color = color, radius = radius, center = center, style = Stroke(width = width))
        }
        else -> {
            val path = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
            }
            drawPath(path = path, color = color, style = Stroke(width = width))
        }
    }
}

private fun parsePoints(json: String): List<Offset> {
    return runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            Offset(o.getDouble("x").toFloat(), o.getDouble("y").toFloat())
        }
    }.getOrDefault(emptyList())
}
