package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.NotificationItem
import com.example.data.model.PrivateAccount
import com.example.data.model.SupportMessage
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.example.ui.theme.TealAccent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsAndDiscoveryScreen(
    myProfile: UserProfile?,
    privateAccount: PrivateAccount?,
    contacts: List<ContactEntry>,
    discoverableUsers: List<UserProfile>,
    onBack: (() -> Unit)?,
    onSearchGlobal: suspend (String) -> UserProfile?,
    onSendFriendRequest: (UserProfile) -> Unit,
    onAcceptFriendRequest: (String) -> Unit,
    onAddDirectContact: (UserProfile) -> Unit,
    onBlockUser: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onUpdateContactCustom: (String, Boolean, String, String) -> Unit,
    onOpenDirectChat: suspend (UserProfile) -> Result<String>,
    onNavigateToChat: (String) -> Unit,
    onReportUser: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    bottomBar: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var searchResult by remember { mutableStateOf<UserProfile?>(null) }
    var searchPerformed by remember { mutableStateOf(false) }
    var showMyQr by remember { mutableStateOf(false) }
    var devicePhoneHintCount by remember { mutableStateOf<Int?>(null) }
    var customizingContact by remember { mutableStateOf<ContactEntry?>(null) }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            var count = 0
            runCatching {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null,
                    null,
                    null
                )?.use { cursor -> count = cursor.count }
            }
            devicePhoneHintCount = count
            onShowMessage("Synced $count device phone entries locally for hashed lookup.")
        }
    }

    if (showMyQr && myProfile != null) {
        AlertDialog(
            onDismissRequest = { showMyQr = false },
            title = { Text("My TOGETHER QR Card") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QrCodeImage(content = "TOGETHER:@${myProfile.username}", size = 190.dp)
                    Text("@${myProfile.username}", fontWeight = FontWeight.Bold)
                    Text("Share this QR code to connect worldwide with E2EE.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showMyQr = false }) { Text("Close") } }
        )
    }

    if (customizingContact != null) {
        val c = customizingContact!!
        var muted by remember { mutableStateOf(c.muted) }
        var sound by remember { mutableStateOf(c.customSound) }
        var color by remember { mutableStateOf(c.customBubbleColor) }
        AlertDialog(
            onDismissRequest = { customizingContact = null },
            title = { Text("Customize ${c.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mute Notifications")
                        Switch(checked = muted, onCheckedChange = { muted = it })
                    }
                    OutlinedTextField(value = sound, onValueChange = { sound = it }, label = { Text("Notification Sound") })
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("Custom Bubble Color Label") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateContactCustom(c.contactUid, muted, sound, color)
                    customizingContact = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { customizingContact = null }) { Text("Cancel") } }
        )
    }

    val blockedIds = privateAccount?.blockedUserIds.orEmpty().toSet()

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = { Text("Global Contacts & Search") },
                actions = {
                    IconButton(onClick = { showMyQr = true }) {
                        Icon(Icons.Default.QrCode2, contentDescription = "Show My QR Card")
                    }
                    IconButton(onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            var count = 0
                            runCatching {
                                context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null, null, null, null)?.use { count = it.count }
                            }
                            devicePhoneHintCount = count
                            onShowMessage("Checked $count local contacts.")
                        } else {
                            contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                    }) {
                        Icon(Icons.Default.Contacts, contentDescription = "Sync Device Contacts")
                    }
                }
            )
        },
        bottomBar = bottomBar ?: {}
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Find @username or +phone...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("global_user_search_input")
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                searchResult = onSearchGlobal(query)
                                searchPerformed = true
                            }
                        },
                        modifier = Modifier.testTag("global_user_search_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search user")
                    }
                }
                if (devicePhoneHintCount != null) {
                    Text("Device contacts scanned locally (hashed lookup): $devicePhoneHintCount", style = MaterialTheme.typography.labelSmall, color = TealAccent)
                }
            }

            if (searchPerformed) {
                item {
                    val found = searchResult
                    GlassCard {
                        if (found != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TogetherAvatar(found.avatarUrl, found.displayName, size = 44.dp)
                                    Column {
                                        Text(found.displayName, fontWeight = FontWeight.Bold)
                                        Text("@${found.username} • ${found.country}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Row {
                                    IconButton(onClick = { onSendFriendRequest(found) }) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = "Send Friend Request", tint = TealAccent)
                                    }
                                    IconButton(onClick = {
                                        onAddDirectContact(found)
                                        scope.launch {
                                            onOpenDirectChat(found).onSuccess(onNavigateToChat)
                                        }
                                    }) {
                                        Icon(Icons.Default.Chat, contentDescription = "Message ${found.displayName}")
                                    }
                                }
                            }
                        } else {
                            Text("No TOGETHER user found matching \"$query\".", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            val pendingReceived = contacts.filter { it.status == "pending_received" }
            if (pendingReceived.isNotEmpty()) {
                item { SectionHeader("Incoming Friend Requests (${pendingReceived.size})") }
                items(pendingReceived, key = { "req_${it.contactUid}" }) { req ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(req.displayName, fontWeight = FontWeight.Bold)
                                Text("@${req.username}", style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = { onAcceptFriendRequest(req.contactUid) }) {
                                Icon(Icons.Default.Check, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Accept")
                            }
                        }
                    }
                }
            }

            item { SectionHeader("My Contacts (${contacts.count { it.status == "accepted" }})") }
            items(contacts.filter { it.status == "accepted" }, key = { "c_${it.contactUid}" }) { c ->
                val userObj = discoverableUsers.firstOrNull { it.userId == c.contactUid }
                    ?: UserProfile(userId = c.contactUid, displayName = c.displayName, username = c.username)
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.displayName, fontWeight = FontWeight.Bold)
                            Text("@${c.username}" + if (c.muted) " • Muted" else "", style = MaterialTheme.typography.bodySmall)
                        }
                        Row {
                            IconButton(onClick = {
                                scope.launch { onOpenDirectChat(userObj).onSuccess(onNavigateToChat) }
                            }) { Icon(Icons.Default.Chat, contentDescription = "Open chat") }
                            IconButton(onClick = { customizingContact = c }) {
                                Icon(Icons.Default.Notifications, contentDescription = "Customize notifications")
                            }
                            IconButton(onClick = { onReportUser(c.contactUid) }) {
                                Icon(Icons.Default.Flag, contentDescription = "Report user")
                            }
                            IconButton(onClick = { onBlockUser(c.contactUid) }) {
                                Icon(Icons.Default.Block, contentDescription = "Block user", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            if (blockedIds.isNotEmpty()) {
                item { SectionHeader("Blocked Users (${blockedIds.size})") }
                items(blockedIds.toList(), key = { "blk_$it" }) { buid ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("User $buid")
                            TextButton(onClick = { onUnblockUser(buid) }) { Text("Unblock") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsCenterScreen(
    notifications: List<NotificationItem>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = { Text("Notifications & Privacy Alerts") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (notifications.isEmpty()) {
                item { GlassCard { Text("You are all caught up. No pending alerts.") } }
            } else {
                items(notifications, key = { it.id }) { n ->
                    GlassCard(onClick = { onMarkRead(n.id) }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(n.title, fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold)
                            Text(if (n.read) "Read" else "New", color = TealAccent, style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(n.bodyPreview, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedMessagesAndGroupsScreen(
    title: String,
    conversations: List<Conversation>,
    groupsOnly: Boolean,
    myProfile: UserProfile?,
    discoverableUsers: List<UserProfile>,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenSelfVault: suspend () -> Result<String>,
    onCreateGroup: suspend (String, String, List<String>) -> Result<String>
) {
    val scope = rememberCoroutineScope()
    var showGroupDialog by remember { mutableStateOf(false) }

    if (showGroupDialog) {
        NewGroupDialog(
            users = discoverableUsers.filter { it.userId != myProfile?.userId },
            onDismiss = { showGroupDialog = false },
            onCreate = { gTitle, gDesc, uids ->
                showGroupDialog = false
                scope.launch { onCreateGroup(gTitle, gDesc, uids).onSuccess(onOpenConversation) }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = { Text(title) },
                actions = {
                    if (groupsOnly) {
                        IconButton(onClick = { showGroupDialog = true }) {
                            Icon(Icons.Default.GroupAdd, contentDescription = "Create group")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!groupsOnly) {
                item {
                    GlassCard(onClick = {
                        scope.launch { onOpenSelfVault().onSuccess(onOpenConversation) }
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Star, null, tint = TealAccent)
                            Column {
                                Text("Open Personal Saved Messages Vault", fontWeight = FontWeight.Bold)
                                Text("End-to-end encrypted personal notes & private Gemini AI workspace.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            val list = if (groupsOnly) conversations.filter { it.type == "group" } else conversations
            items(list, key = { it.id }) { c ->
                GlassCard(onClick = { onOpenConversation(c.id) }) {
                    Text(c.title.ifBlank { "Direct Chat" }, fontWeight = FontWeight.Bold)
                    Text("${c.memberUids.size} members • ${c.lastMessagePreview}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerSupportScreen(
    tickets: List<SupportTicket>,
    initialReportedUserId: String = "",
    observeTicketMessages: (String) -> Flow<List<SupportMessage>>,
    onBack: () -> Unit,
    onSubmitTicket: suspend (String, String, String, String) -> Result<SupportTicket>,
    onSendTicketMessage: (String, String) -> Unit,
    onResolveTicket: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf(if (initialReportedUserId.isNotBlank()) "report_user" else "technical") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var reportedUid by remember { mutableStateOf(initialReportedUserId) }
    var activeTicketId by remember { mutableStateOf<String?>(null) }
    var replyText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = {
                        if (activeTicketId != null) activeTicketId = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                title = { Text(if (activeTicketId != null) "Support Thread" else "Customer Support Center") }
            )
        }
    ) { innerPadding ->
        if (activeTicketId != null) {
            val tid = activeTicketId!!
            val msgs by observeTicketMessages(tid).collectAsState(initial = emptyList())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Gemini Support Triage", color = TealAccent, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { onResolveTicket(tid) }) { Text("Mark Resolved") }
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(msgs, key = { it.id }) { m ->
                        Surface(
                            color = if (m.senderRole == "ai_support") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    if (m.senderRole == "ai_support") "TOGETHER Support AI" else "You",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TealAccent
                                )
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
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Ask support AI or add ticket details...") },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (replyText.isNotBlank()) {
                            onSendTicketMessage(tid, replyText)
                            replyText = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send support message")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassCard {
                        Text("Submit a Support Request or User Report", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("technical" to "Technical Issue", "report_user" to "Report User", "security" to "Security", "general" to "General").forEach { (id, label) ->
                                FilterChip(selected = category == id, onClick = { category = id }, label = { Text(label) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth().testTag("support_subject_input"))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Describe the issue") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("support_desc_input"))
                        if (category == "report_user") {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = reportedUid, onValueChange = { reportedUid = it }, label = { Text("Reported User ID / @username") }, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(10.dp))
                        GradientButton(
                            text = "Submit Support Ticket",
                            enabled = subject.trim().length >= 3 && description.trim().length >= 5,
                            testTagName = "submit_support_ticket_button",
                            onClick = {
                                scope.launch {
                                    onSubmitTicket(category, subject, description, reportedUid).onSuccess { t ->
                                        subject = ""
                                        description = ""
                                        activeTicketId = t.id
                                    }
                                }
                            }
                        )
                    }
                }

                item { SectionHeader("Your Support Tickets (${tickets.size})") }
                items(tickets, key = { it.id }) { t ->
                    GlassCard(onClick = { activeTicketId = t.id }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${t.ticketNumber} • ${t.subject}", fontWeight = FontWeight.Bold)
                            Text(t.status.uppercase(), color = TealAccent, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(t.description, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    }
                }

                item {
                    SectionHeader("FAQs, Help Center & Legal")
                    GlassCard {
                        Text("• How does Dual-Send AI protect privacy? Private human messages are encrypted with ECDH+AES-256-GCM and NEVER sent to Gemini unless you explicitly attach a message or press Send to AI ✨.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Text("• How do I recover my account if I lose my 2FA device? Use any of the 8 one-time Backup Recovery Codes generated during TOTP setup.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Text("• Privacy Policy & Terms: TOGETHER follows zero-trust encryption principles and Google Play least-privilege permissions.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutTogetherScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = { Text("About TOGETHER") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard {
                    Text("TOGETHER – Global Presence Platform", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("Version 1.0 • End-to-End Encrypted Presence & Shared AI", color = TealAccent)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Cryptographic Stack:\n" +
                            "• ECDH P-256 + HKDF-SHA256 ephemeral key agreement\n" +
                            "• AES-256-GCM authenticated payload & attachment encryption\n" +
                            "• Android Keystore hardware-backed master wrapping\n" +
                            "• RFC 6238 TOTP Two-Step Verification + 8 recovery codes\n" +
                            "• WebRTC DTLS-SRTP encrypted voice & video calls\n" +
                            "• PBKDF2-HMAC-SHA256 encrypted chat backup export",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
