package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto.CryptoEngine
import com.example.data.model.BubbleStylePreset
import com.example.data.model.ChatWallpaperPreset
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.PrivateAccount
import com.example.data.model.TogetherSettings
import com.example.data.model.UserProfile
import com.example.data.remote.DecryptedChatMessage
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletPrimary
import com.example.ui.viewmodel.ChatViewModel
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    currentUserId: String,
    myProfile: UserProfile?,
    privateAccount: PrivateAccount?,
    conversationId: String,
    allConversations: List<Conversation>,
    contacts: List<ContactEntry>,
    settings: TogetherSettings,
    onBack: () -> Unit,
    onStartCall: (List<String>, String) -> Unit,
    onToggleChatLock: (String, Boolean) -> Unit,
    onToggleChatHidden: (String, Boolean) -> Unit,
    onOpenGroupManage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val chatVm: ChatViewModel = viewModel(
        key = "chat_${currentUserId}_$conversationId",
        factory = ChatViewModel.factory(context, currentUserId, conversationId)
    )

    val conversation by chatVm.conversationState.collectAsState()
    val messages by chatVm.messagesState.collectAsState()
    val antiDeleteCache by chatVm.antiDeleteCacheState.collectAsState()
    val peerProfile by chatVm.peerProfile.collectAsState()
    val draftText by chatVm.draftText.collectAsState()
    val replyTarget by chatVm.replyTarget.collectAsState()
    val editingMessage by chatVm.editingMessage.collectAsState()
    val aiStreamingPreview by chatVm.aiStreamingPreview.collectAsState()
    val isSendingToAi by chatVm.isSendingToAi.collectAsState()
    val isRecordingVoice by chatVm.isRecordingVoice.collectAsState()
    val playingMessageId by chatVm.playingMessageId.collectAsState()
    val playbackSpeed by chatVm.playbackSpeed.collectAsState()
    val explicitAiContext by chatVm.explicitAiContext.collectAsState()
    val statusBanner by chatVm.statusBanner.collectAsState()

    var showMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var messageSearchQuery by remember { mutableStateOf("") }
    var showAttachments by remember { mutableStateOf(false) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showBackupExportDialog by remember { mutableStateOf(false) }
    var selectedMessageActions by remember { mutableStateOf<DecryptedChatMessage?>(null) }
    var forwardTargetMessage by remember { mutableStateOf<DecryptedChatMessage?>(null) }
    var showShareContactDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val senderName = myProfile?.displayName?.ifBlank { "Me" } ?: "Me"
    val antiDeleteMap = remember(antiDeleteCache) { antiDeleteCache.associateBy { it.messageId } }
    val isLocked = conversationId in privateAccount?.lockedChatIds.orEmpty()
    val isHidden = conversationId in privateAccount?.hiddenChatIds.orEmpty()

    val filteredMessages = remember(messages, messageSearchQuery) {
        if (messageSearchQuery.isBlank()) messages
        else messages.filter {
            it.displayText.contains(messageSearchQuery, ignoreCase = true) ||
                it.raw.senderName.contains(messageSearchQuery, ignoreCase = true)
        }
    }

    LaunchedEffect(messages.size) {
        chatVm.markMessagesVisibleRead(settings)
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    // Photo Picker launcher (zero storage permissions)
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream)
                    if (raw != null) {
                        val scale = minOf(1f, 720f / maxOf(raw.width, raw.height))
                        val w = (raw.width * scale).toInt().coerceAtLeast(1)
                        val h = (raw.height * scale).toInt().coerceAtLeast(1)
                        val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
                        chatVm.sendToPerson(
                            senderName = senderName,
                            settings = settings,
                            overrideText = "Encrypted Photo",
                            messageType = "image",
                            attachmentBytes = out.toByteArray(),
                            attachmentMeta = "{\"w\":$w,\"h\":$h}"
                        )
                    }
                }
            }
        }
    }

    // SAF Document picker
    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                var fileName = "Document"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) {
                        fileName = cursor.getString(idx) ?: "Document"
                    }
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    if (bytes.size > 240_000) {
                        chatVm.sendToPerson(
                            senderName = senderName,
                            settings = settings,
                            overrideText = "Document: $fileName (${bytes.size / 1024} KB)",
                            messageType = "document",
                            attachmentBytes = null,
                            attachmentMeta = "{\"name\":\"$fileName\",\"size\":${bytes.size}}"
                        )
                    } else {
                        chatVm.sendToPerson(
                            senderName = senderName,
                            settings = settings,
                            overrideText = "Encrypted Document: $fileName",
                            messageType = "document",
                            attachmentBytes = bytes,
                            attachmentMeta = "{\"name\":\"$fileName\",\"size\":${bytes.size}}"
                        )
                    }
                }
            }
        }
    }

    // Record Audio permission launcher
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) chatVm.startVoiceRecording(settings)
    }

    // Location permission launcher
    @SuppressLint("MissingPermission")
    fun fetchAndSendLocation() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                chatVm.sendToPerson(
                    senderName = senderName,
                    settings = settings,
                    overrideText = "Shared GPS Location: ${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)}",
                    messageType = "location",
                    attachmentMeta = "{\"lat\":${loc.latitude},\"lng\":${loc.longitude}}"
                )
            } else {
                chatVm.sendToPerson(
                    senderName = senderName,
                    settings = settings,
                    overrideText = "Location sharing active (GPS fix pending — try outdoors)",
                    messageType = "location"
                )
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchAndSendLocation()
    }

    val wallpaperBrush = remember(settings.chatWallpaper) {
        when (settings.chatWallpaper) {
            ChatWallpaperPreset.MIDNIGHT_AURORA -> Brush.verticalGradient(listOf(Color(0xFF070A16), Color(0xFF131336), Color(0xFF0A1D24)))
            ChatWallpaperPreset.OBSIDIAN_GRID -> Brush.verticalGradient(listOf(Color(0xFF09090B), Color(0xFF18181B)))
            ChatWallpaperPreset.TEAL_COSMOS -> Brush.verticalGradient(listOf(Color(0xFF042F2E), Color(0xFF070A16)))
            ChatWallpaperPreset.MINIMAL_SLATE -> Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))
            ChatWallpaperPreset.ROYAL_VELVET -> Brush.verticalGradient(listOf(Color(0xFF1E103C), Color(0xFF070A16)))
        }
    }

    val chatTitle = when {
        conversation?.type == "group" -> conversation?.title ?: "Group Chat"
        peerProfile != null -> peerProfile!!.displayName
        else -> conversation?.title ?: "Encrypted Chat"
    }

    val typingOrRecordingStatus = remember(conversation, peerProfile, settings) {
        val conv = conversation
        val otherTyping = conv?.typingUids?.any { it != currentUserId } == true
        val otherRec = conv?.recordingUids?.any { it != currentUserId } == true
        when {
            otherRec -> "recording voice..."
            otherTyping -> "typing..."
            conv?.type == "group" -> "${conv.memberUids.size} members • E2EE"
            peerProfile?.showOnline == true && peerProfile?.onlineStatus == "online" -> "online • E2EE"
            peerProfile?.showLastSeen == true -> "last seen ${formatDateTimeShort(peerProfile?.lastSeen?.toDate()?.time)}"
            else -> "End-to-End Encrypted"
        }
    }

    // Dialogs
    if (showSafetyDialog) {
        val myPub = CryptoEngine.getLocalIdentityPublicKeyBase64(context, currentUserId)
        val peerPub = peerProfile?.identityKeyPublic ?: myPub
        val safetyNum = remember(myPub, peerPub) {
            CryptoEngine.computeSafetyNumber(
                currentUserId,
                myPub,
                peerProfile?.userId ?: currentUserId,
                peerPub
            )
        }
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = TealAccent) },
            title = { Text("E2EE Safety Number Verification") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QrCodeImage(content = "TOGETHER-SAFETY:$safetyNum", size = 180.dp)
                    Text(
                        safetyNum,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Verify this 60-digit number matches on your peer's device to confirm zero MITM tampering.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showSafetyDialog = false }) { Text("Close") } }
        )
    }

    if (showScheduleDialog) {
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Encrypted Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Message: \"${draftText.ifBlank { "Type your message first in the composer" }}\"", style = MaterialTheme.typography.bodySmall)
                    listOf(1L to "In 1 minute", 15L to "In 15 minutes", 60L to "In 1 hour", 1440L to "Tomorrow (24h)").forEach { (mins, label) ->
                        OutlinedButton(
                            onClick = {
                                chatVm.scheduleMessage(draftText, mins)
                                showScheduleDialog = false
                            },
                            enabled = draftText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDisappearingDialog) {
        AlertDialog(
            onDismissRequest = { showDisappearingDialog = false },
            title = { Text("Disappearing Messages Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        0L to "Off",
                        300L to "5 Minutes",
                        3600L to "1 Hour",
                        86400L to "24 Hours",
                        604800L to "7 Days"
                    ).forEach { (sec, label) ->
                        OutlinedButton(
                            onClick = {
                                chatVm.setDisappearingTimer(sec)
                                showDisappearingDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDisappearingDialog = false }) { Text("Close") } }
        )
    }

    if (showBackupExportDialog) {
        var pass by remember { mutableStateOf("") }
        var exportedPayload by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showBackupExportDialog = false },
            title = { Text("AES-256 Encrypted Chat Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Backup Passphrase (min 6 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (exportedPayload != null) {
                        Text(
                            "Encrypted PBKDF2 + AES-256-GCM Backup Ready (${exportedPayload!!.length} chars). Copied to clipboard.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TealAccent
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            chatVm.exportEncryptedBackup(pass, allConversations).onSuccess { enc ->
                                exportedPayload = enc
                                clipboard.setText(AnnotatedString(enc))
                            }
                        }
                    },
                    enabled = pass.length >= 6
                ) { Text("Encrypt & Copy") }
            },
            dismissButton = { TextButton(onClick = { showBackupExportDialog = false }) { Text("Close") } }
        )
    }

    if (showShareContactDialog) {
        AlertDialog(
            onDismissRequest = { showShareContactDialog = false },
            title = { Text("Share Contact Card") },
            text = {
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(contacts, key = { it.contactUid }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    chatVm.sendToPerson(
                                        senderName = senderName,
                                        settings = settings,
                                        overrideText = "Contact Card: ${c.displayName} (@${c.username})",
                                        messageType = "contact",
                                        attachmentMeta = "{\"uid\":\"${c.contactUid}\",\"username\":\"${c.username}\"}"
                                    )
                                    showShareContactDialog = false
                                }
                                .padding(10.dp)
                        ) {
                            Text("${c.displayName} (@${c.username})")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showShareContactDialog = false }) { Text("Cancel") } }
        )
    }

    if (forwardTargetMessage != null) {
        val targetMsg = forwardTargetMessage!!
        AlertDialog(
            onDismissRequest = { forwardTargetMessage = null },
            title = { Text("Forward Message To...") },
            text = {
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(allConversations, key = { it.id }) { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    chatVm.forwardMessageToConversation(conv, senderName, targetMsg, settings)
                                    forwardTargetMessage = null
                                }
                                .padding(10.dp)
                        ) {
                            Text(conv.title.ifBlank { "Direct Chat" })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { forwardTargetMessage = null }) { Text("Cancel") } }
        )
    }

    if (selectedMessageActions != null) {
        val target = selectedMessageActions!!
        val isMine = target.raw.senderUid == currentUserId && target.raw.senderType == "human"
        AlertDialog(
            onDismissRequest = { selectedMessageActions = null },
            title = { Text("Message Actions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("❤️", "👍", "😂", "🔥", "🎉", "🙏").forEach { emoji ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        chatVm.toggleReaction(target.raw, emoji)
                                        selectedMessageActions = null
                                    }
                            ) {
                                Text(emoji, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                    OutlinedButton(onClick = { chatVm.setReplyTarget(target); selectedMessageActions = null }, modifier = Modifier.fillMaxWidth()) { Text("Reply") }
                    OutlinedButton(onClick = { forwardTargetMessage = target; selectedMessageActions = null }, modifier = Modifier.fillMaxWidth()) { Text("Forward") }
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(target.displayText)); selectedMessageActions = null }, modifier = Modifier.fillMaxWidth()) { Text("Copy Text") }
                    OutlinedButton(onClick = { chatVm.togglePin(target.raw); selectedMessageActions = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (target.raw.pinned) "Unpin Message" else "Pin Message")
                    }
                    OutlinedButton(onClick = { chatVm.toggleStar(target.raw); selectedMessageActions = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (currentUserId in target.raw.starredByUids) "Unstar Message" else "Star Message")
                    }
                    OutlinedButton(
                        onClick = {
                            chatVm.attachMessageToAiContext(target)
                            selectedMessageActions = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Ask AI About This Message ✨") }
                    if (isMine && target.raw.messageType == "text") {
                        OutlinedButton(onClick = { chatVm.startEditing(target); selectedMessageActions = null }, modifier = Modifier.fillMaxWidth()) { Text("Edit Message") }
                    }
                    if (target.raw.senderUid == currentUserId) {
                        OutlinedButton(onClick = { chatVm.deleteForEveryone(target.raw); selectedMessageActions = null }, modifier = Modifier.fillMaxWidth()) { Text("Delete for Everyone") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedMessageActions = null }) { Text("Close") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TogetherAvatar(
                            avatarUrl = peerProfile?.avatarUrl.orEmpty(),
                            displayName = chatTitle,
                            size = 38.dp
                        )
                        Column {
                            Text(chatTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(typingOrRecordingStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val members = conversation?.memberUids ?: listOf(currentUserId)
                            onStartCall(members, "voice")
                        },
                        modifier = Modifier.testTag("chat_voice_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Encrypted Voice Call")
                    }
                    IconButton(
                        onClick = {
                            val members = conversation?.memberUids ?: listOf(currentUserId)
                            onStartCall(members, "video")
                        },
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = "Encrypted Video Call")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.testTag("chat_more_menu")) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Chat Options")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Search Messages") },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                onClick = { showMenu = false; showSearchBar = !showSearchBar }
                            )
                            DropdownMenuItem(
                                text = { Text("Verify Safety Number") },
                                leadingIcon = { Icon(Icons.Default.VerifiedUser, null) },
                                onClick = { showMenu = false; showSafetyDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Summarize Explicitly Shared Context ✨") },
                                leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                                onClick = {
                                    showMenu = false
                                    val lastHuman = messages.filter { it.raw.senderType == "human" }.takeLast(6)
                                        .joinToString("\n") { "${it.raw.senderName}: ${it.displayText}" }
                                    chatVm.sendToAi(
                                        senderName = senderName,
                                        overridePrompt = "Summarize the key points and action items from these shared messages.",
                                        explicitSnippetOverride = lastHuman.ifBlank { "No recent human messages available." }
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New AI Session in Chat") },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                onClick = { showMenu = false; chatVm.startNewAiSession() }
                            )
                            DropdownMenuItem(
                                text = { Text("Disappearing Messages") },
                                leadingIcon = { Icon(Icons.Default.Schedule, null) },
                                onClick = { showMenu = false; showDisappearingDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isLocked) "Unlock Chat" else "Lock Chat") },
                                leadingIcon = { Icon(Icons.Default.Lock, null) },
                                onClick = { showMenu = false; onToggleChatLock(conversationId, !isLocked) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isHidden) "Unhide Chat" else "Hide Chat in Vault") },
                                onClick = { showMenu = false; onToggleChatHidden(conversationId, !isHidden) }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Encrypted Backup") },
                                onClick = { showMenu = false; showBackupExportDialog = true }
                            )
                            if (conversation?.type == "group") {
                                DropdownMenuItem(
                                    text = { Text("Group Info & Admins") },
                                    onClick = { showMenu = false; onOpenGroupManage(conversationId) }
                                )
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
                .background(wallpaperBrush)
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (showSearchBar) {
                OutlinedTextField(
                    value = messageSearchQuery,
                    onValueChange = { messageSearchQuery = it },
                    placeholder = { Text("Search messages in this chat...") },
                    trailingIcon = {
                        IconButton(onClick = { showSearchBar = false; messageSearchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Close search")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                )
            }

            if (statusBanner != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { chatVm.clearBanner() }
                ) {
                    Text(
                        text = statusBanner!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            val pinnedMessages = remember(messages) { messages.filter { it.raw.pinned } }
            if (pinnedMessages.isNotEmpty()) {
                val latestPinned = pinnedMessages.last()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = TealAccent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pinned (${pinnedMessages.size}): ${latestPinned.displayText}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Messages Stream (human E2EE + private AI turns in exact chronological sequence)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredMessages, key = { it.raw.id }) { dec ->
                    val raw = dec.raw
                    val isAiTurn = raw.senderType == "ai_prompt" || raw.senderType == "ai_response"
                    val isMine = raw.senderUid == currentUserId
                    val isSharedAi = isAiTurn && raw.visibleToUids.size > 1
                    val recoveredAntiDelete = if (raw.deletedForEveryone && settings.antiDeleteMessages) {
                        antiDeleteMap[raw.id]
                    } else null

                    val bubbleShape: Shape = when (settings.bubbleStyle) {
                        BubbleStylePreset.ROUNDED_MODERN -> RoundedCornerShape(18.dp)
                        BubbleStylePreset.CHAMFERED_TECH -> CutCornerShape(12.dp)
                        BubbleStylePreset.PILL_SOFT -> RoundedCornerShape(24.dp)
                        BubbleStylePreset.CLASSIC_TAIL -> RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMine) 18.dp else 4.dp,
                            bottomEnd = if (isMine) 4.dp else 18.dp
                        )
                    }

                    val bubbleColor = when {
                        raw.senderType == "ai_response" -> Color(0xFF1A1440)
                        raw.senderType == "ai_prompt" -> Color(0xFF281957)
                        isMine -> Color(settings.outgoingBubbleColor.hex)
                        else -> Color(settings.incomingBubbleColor.hex)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine && raw.senderType != "ai_response") Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(bubbleShape)
                                .background(bubbleColor)
                                .then(
                                    if (isAiTurn) Modifier.border(
                                        1.dp,
                                        Brush.linearGradient(listOf(VioletPrimary, TealAccent)),
                                        bubbleShape
                                    ) else Modifier
                                )
                                .combinedClickable(
                                    onClick = { selectedMessageActions = dec },
                                    onLongClick = { selectedMessageActions = dec }
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            if (isAiTurn) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = "AI message",
                                        tint = TealAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (raw.senderType == "ai_prompt") "AI Prompt (Inside Chat)" else "TOGETHER AI ✨",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TealAccent
                                    )
                                    Text(
                                        text = if (isSharedAi) "• Shared" else "• Private",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                            } else if (conversation?.type == "group" && !isMine) {
                                Text(
                                    text = raw.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TealAccent
                                )
                            }

                            if (raw.replyPreview.isNotBlank()) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 5.dp)
                                ) {
                                    Text(
                                        text = "↩ ${raw.replyPreview}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }

                            // Inline Image attachment
                            if (raw.messageType == "image" && raw.attachmentCiphertext.isNotBlank() && !raw.deletedForEveryone) {
                                val imgBytes = remember(raw.id) { chatVm.decryptAttachment(raw) }
                                val bmp = remember(imgBytes) {
                                    imgBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Encrypted shared photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .padding(bottom = 6.dp)
                                    )
                                }
                            }

                            // Voice Message waveform player
                            if (raw.messageType == "voice" && !raw.deletedForEveryone) {
                                val isPlaying = playingMessageId == raw.id
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(onClick = { chatVm.playOrStopVoice(raw) }) {
                                        Icon(
                                            if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlaying) "Stop voice note" else "Play voice note",
                                            tint = Color.White
                                        )
                                    }
                                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = TealAccent)
                                    TextButton(onClick = { chatVm.cyclePlaybackSpeed() }) {
                                        Text("${playbackSpeed}x", color = Color.White)
                                    }
                                }
                            }

                            Text(
                                text = recoveredAntiDelete?.let {
                                    "${it.plaintext}\n(Recovered via Anti-Delete Cache)"
                                } ?: dec.displayText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )

                            if (raw.senderType == "ai_response" && !isSharedAi) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(
                                        onClick = { chatVm.shareAiBubbleWithConversation(raw.id) },
                                        label = { Text("Share with Chat") },
                                        leadingIcon = { Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp)) }
                                    )
                                }
                            }

                            if (raw.reactions.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    raw.reactions.values.distinct().forEach { emoji ->
                                        val count = raw.reactions.values.count { it == emoji }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.Black.copy(alpha = 0.3f)
                                        ) {
                                            Text(
                                                "$emoji $count",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (currentUserId in raw.starredByUids) {
                                    Icon(Icons.Default.Star, contentDescription = "Starred", tint = Color(0xFFFBBF24), modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (raw.edited) {
                                    Text("edited ", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                                }
                                Text(
                                    formatTimeShort(raw.createdAt?.toDate()?.time),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                                if (isMine && raw.senderType == "human") {
                                    Spacer(Modifier.width(4.dp))
                                    val peerRead = raw.readByUids.any { it != currentUserId }
                                    when {
                                        peerRead && settings.showBlueTicks -> Icon(
                                            Icons.Default.DoneAll,
                                            contentDescription = "Read",
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        settings.showDeliveredIndicators -> Icon(
                                            Icons.Default.DoneAll,
                                            contentDescription = "Delivered",
                                            tint = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        else -> Icon(
                                            Icons.Default.Done,
                                            contentDescription = "Sent",
                                            tint = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (aiStreamingPreview != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF1A1440))
                                .border(1.dp, Brush.linearGradient(listOf(VioletPrimary, TealAccent)), RoundedCornerShape(18.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Text("TOGETHER AI ✨ (Streaming...)", style = MaterialTheme.typography.labelSmall, color = TealAccent)
                                Spacer(Modifier.height(4.dp))
                                Text(aiStreamingPreview!!, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            // Explicit AI Context Pill / Reply / Edit banner
            if (explicitAiContext != null) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "AI Context Attached: ${explicitAiContext!!.take(60)}...",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { chatVm.clearExplicitAiContext() }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear AI context")
                        }
                    }
                }
            }
            if (replyTarget != null || editingMessage != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (editingMessage != null) "Editing: ${editingMessage!!.displayText}"
                            else "Replying to ${replyTarget!!.raw.senderName}: ${replyTarget!!.displayText}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            chatVm.setReplyTarget(null)
                            if (editingMessage != null) chatVm.cancelEditing()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel reply or edit")
                        }
                    }
                }
            }

            if (showAttachments) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    FlowRow(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                showAttachments = false
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            label = { Text("Photo") },
                            leadingIcon = { Icon(Icons.Default.Image, null) }
                        )
                        AssistChip(
                            onClick = {
                                showAttachments = false
                                docPicker.launch(arrayOf("*/*"))
                            },
                            label = { Text("Document/PDF") },
                            leadingIcon = { Icon(Icons.Default.Description, null) }
                        )
                        AssistChip(
                            onClick = {
                                showAttachments = false
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (granted) fetchAndSendLocation()
                                else locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            },
                            label = { Text("Location") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, null) }
                        )
                        AssistChip(
                            onClick = {
                                showAttachments = false
                                showShareContactDialog = true
                            },
                            label = { Text("Contact") },
                            leadingIcon = { Icon(Icons.Default.PersonAdd, null) }
                        )
                        AssistChip(
                            onClick = {
                                showAttachments = false
                                showScheduleDialog = true
                            },
                            label = { Text("Schedule") },
                            leadingIcon = { Icon(Icons.Default.Schedule, null) }
                        )
                    }
                }
            }

            if (showEmojiBar) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("😀", "💜", "🔥", "🎉", "🚀", "🤝", "✨", "🔒").forEach { em ->
                            Text(
                                em,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        chatVm.onDraftChanged(draftText + em, settings)
                                    }
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }

            // DUAL INDEPENDENT SEND COMPOSER BAR
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    if (isRecordingVoice) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("● Recording encrypted voice note...", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { chatVm.cancelVoiceRecording(settings) }) { Text("Cancel") }
                                TextButton(onClick = { chatVm.stopAndSendVoiceRecording(senderName, settings) }) { Text("Send Voice") }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { showAttachments = !showAttachments },
                                modifier = Modifier.testTag("chat_attach_button")
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = "Attach media, document, location or contact")
                            }
                            IconButton(onClick = { showEmojiBar = !showEmojiBar }) {
                                Icon(Icons.Default.EmojiEmotions, contentDescription = "Emojis & stickers")
                            }
                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { chatVm.onDraftChanged(it, settings) },
                                placeholder = { Text("Message or ask AI...") },
                                maxLines = 4,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input")
                            )
                            IconButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) chatVm.startVoiceRecording(settings)
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier.testTag("chat_voice_record_button")
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "Record encrypted voice note")
                            }
                            // BUTTON 1: Send to Person (E2EE)
                            FilledIconButton(
                                onClick = { chatVm.sendToPerson(senderName, settings) },
                                enabled = draftText.isNotBlank(),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = TealAccent),
                                modifier = Modifier.testTag("send_to_person_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send encrypted message to person",
                                    tint = Color.White
                                )
                            }
                            // BUTTON 2: Send to AI ✨ (Gemini inside SAME conversation)
                            FilledIconButton(
                                onClick = { chatVm.sendToAi(senderName) },
                                enabled = draftText.isNotBlank() && !isSendingToAi,
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = VioletPrimary),
                                modifier = Modifier.testTag("send_to_ai_button")
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = "Send privately to TOGETHER AI",
                                    tint = Color.White
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = TealAccent, modifier = Modifier.size(12.dp))
                                Text("Teal = Send to Person (E2EE)", style = MaterialTheme.typography.labelSmall, color = TealAccent)
                            }
                            Text("Purple ✨ = Ask AI Privately", style = MaterialTheme.typography.labelSmall, color = VioletPrimary)
                        }
                    }
                }
            }
        }
    }
}
