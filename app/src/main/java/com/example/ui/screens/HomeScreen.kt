package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Conversation
import com.example.data.model.NotificationItem
import com.example.data.model.PrivateAccount
import com.example.data.model.TogetherSettings
import com.example.data.model.UserProfile
import com.example.security.BiometricLockHelper
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletPrimary
import kotlinx.coroutines.launch

enum class TopMenuDestination {
    MY_ACCOUNT,
    MY_PROFILE,
    CONTACTS,
    NEW_CHAT,
    GROUPS,
    CALLS,
    NOTIFICATIONS,
    SAVED_MESSAGES,
    PRIVACY,
    SECURITY,
    SETTINGS,
    SUPPORT,
    ABOUT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeChatsScreen(
    myProfile: UserProfile?,
    privateAccount: PrivateAccount?,
    conversations: List<Conversation>,
    discoverableUsers: List<UserProfile>,
    notifications: List<NotificationItem>,
    settings: TogetherSettings,
    unlockedChatIds: Set<String>,
    onUnlockChat: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onOpenConversation: (String) -> Unit,
    onOpenDirectWithUser: suspend (UserProfile) -> Result<String>,
    onCreateGroup: suspend (String, String, List<String>) -> Result<String>,
    onMenuDestination: (TopMenuDestination) -> Unit,
    onOpenQuickCollab: () -> Unit,
    onShowMessage: (String) -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showTopMenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showHiddenVault by remember { mutableStateOf(false) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var pendingLockedConvId by remember { mutableStateOf<String?>(null) }
    var pendingHiddenVaultUnlock by remember { mutableStateOf(false) }

    val unreadNotifications = remember(notifications) { notifications.count { !it.read } }
    val hiddenIds = privateAccount?.hiddenChatIds.orEmpty().toSet()
    val lockedIds = privateAccount?.lockedChatIds.orEmpty().toSet()
    val blockedIds = privateAccount?.blockedUserIds.orEmpty().toSet()

    val visibleConversations = remember(conversations, searchQuery, showHiddenVault, hiddenIds, blockedIds) {
        conversations.filter { conv ->
            val peerBlocked = conv.type == "direct" && conv.memberUids.any { it in blockedIds }
            if (peerBlocked) return@filter false
            val isHidden = conv.id in hiddenIds
            val hiddenMatch = if (showHiddenVault) isHidden else !isHidden
            val queryMatch = searchQuery.isBlank() ||
                conv.title.contains(searchQuery, ignoreCase = true) ||
                conv.lastMessagePreview.contains(searchQuery, ignoreCase = true)
            hiddenMatch && queryMatch
        }
    }

    if (pendingLockedConvId != null || pendingHiddenVaultUnlock) {
        PinEntryDialog(
            title = if (pendingHiddenVaultUnlock) "Unlock Hidden Chats Vault" else "Locked Chat",
            subtitle = "Enter your Security PIN to unlock access.",
            onDismiss = {
                pendingLockedConvId = null
                pendingHiddenVaultUnlock = false
            },
            onSubmitPin = { entered ->
                if (onVerifyPin(entered)) {
                    if (pendingHiddenVaultUnlock) {
                        showHiddenVault = true
                        pendingHiddenVaultUnlock = false
                    } else {
                        val cid = pendingLockedConvId!!
                        onUnlockChat(cid)
                        pendingLockedConvId = null
                        onOpenConversation(cid)
                    }
                } else {
                    onShowMessage("Incorrect Security PIN.")
                }
            }
        )
    }

    if (showNewChatDialog) {
        NewChatPickerDialog(
            myUid = myProfile?.userId.orEmpty(),
            users = discoverableUsers.filter { it.userId != myProfile?.userId && it.userId !in blockedIds },
            onDismiss = { showNewChatDialog = false },
            onStartSelfNotes = {
                showNewChatDialog = false
                if (myProfile != null) {
                    scope.launch {
                        onOpenDirectWithUser(myProfile).onSuccess(onOpenConversation)
                            .onFailure { onShowMessage(it.localizedMessage ?: "Failed") }
                    }
                }
            },
            onSelectUser = { user ->
                showNewChatDialog = false
                scope.launch {
                    onOpenDirectWithUser(user).onSuccess(onOpenConversation)
                        .onFailure { onShowMessage(it.localizedMessage ?: "Could not start chat") }
                }
            }
        )
    }

    if (showNewGroupDialog) {
        NewGroupDialog(
            users = discoverableUsers.filter { it.userId != myProfile?.userId && it.userId !in blockedIds },
            onDismiss = { showNewGroupDialog = false },
            onCreate = { title, desc, uids ->
                showNewGroupDialog = false
                scope.launch {
                    onCreateGroup(title, desc, uids).onSuccess(onOpenConversation)
                        .onFailure { onShowMessage(it.localizedMessage ?: "Could not create group") }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    Box {
                        IconButton(
                            onClick = { showTopMenu = true },
                            modifier = Modifier.testTag("top_navigation_menu_button")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Open TOGETHER Navigation Menu")
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false },
                            modifier = Modifier.width(260.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("My Account") },
                                leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.MY_ACCOUNT) },
                                modifier = Modifier.testTag("menu_my_account")
                            )
                            DropdownMenuItem(
                                text = { Text("My Profile") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.MY_PROFILE) },
                                modifier = Modifier.testTag("menu_my_profile")
                            )
                            DropdownMenuItem(
                                text = { Text("Contacts") },
                                leadingIcon = { Icon(Icons.Default.Contacts, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.CONTACTS) },
                                modifier = Modifier.testTag("menu_contacts")
                            )
                            DropdownMenuItem(
                                text = { Text("New Chat") },
                                leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null) },
                                onClick = { showTopMenu = false; showNewChatDialog = true },
                                modifier = Modifier.testTag("menu_new_chat")
                            )
                            DropdownMenuItem(
                                text = { Text("Groups") },
                                leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.GROUPS) },
                                modifier = Modifier.testTag("menu_groups")
                            )
                            DropdownMenuItem(
                                text = { Text("Calls") },
                                leadingIcon = { Icon(Icons.Default.Call, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.CALLS) },
                                modifier = Modifier.testTag("menu_calls")
                            )
                            DropdownMenuItem(
                                text = { Text("Notifications ($unreadNotifications)") },
                                leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.NOTIFICATIONS) },
                                modifier = Modifier.testTag("menu_notifications")
                            )
                            DropdownMenuItem(
                                text = { Text("Saved Messages") },
                                leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.SAVED_MESSAGES) },
                                modifier = Modifier.testTag("menu_saved_messages")
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Privacy") },
                                leadingIcon = { Icon(Icons.Default.PrivacyTip, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.PRIVACY) },
                                modifier = Modifier.testTag("menu_privacy")
                            )
                            DropdownMenuItem(
                                text = { Text("Security") },
                                leadingIcon = { Icon(Icons.Default.Security, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.SECURITY) },
                                modifier = Modifier.testTag("menu_security")
                            )
                            DropdownMenuItem(
                                text = { Text("Application Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.SETTINGS) },
                                modifier = Modifier.testTag("menu_settings")
                            )
                            DropdownMenuItem(
                                text = { Text("Customer Support") },
                                leadingIcon = { Icon(Icons.Default.SupportAgent, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.SUPPORT) },
                                modifier = Modifier.testTag("menu_support")
                            )
                            DropdownMenuItem(
                                text = { Text("About TOGETHER") },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = { showTopMenu = false; onMenuDestination(TopMenuDestination.ABOUT) },
                                modifier = Modifier.testTag("menu_about")
                            )
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TogetherAvatar(
                            avatarUrl = myProfile?.avatarUrl.orEmpty(),
                            displayName = myProfile?.displayName ?: "TOGETHER",
                            size = 36.dp,
                            showOnlineBadge = settings.showOnlineStatus
                        )
                        Column {
                            Text(
                                "TOGETHER",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (showHiddenVault) "Hidden Vault (${hiddenIds.size})"
                                else "@${myProfile?.username ?: "presence"} • E2EE Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                actions = {
                    if (hiddenIds.isNotEmpty() || showHiddenVault) {
                        IconButton(
                            onClick = {
                                if (showHiddenVault) {
                                    showHiddenVault = false
                                } else if (settings.biometricAppLock && BiometricLockHelper.canAuthenticate(context)) {
                                    BiometricLockHelper.promptUnlock(
                                        context = context,
                                        title = "Unlock Hidden Chats",
                                        subtitle = "Verify biometrics to open Hidden Vault",
                                        onSuccess = { showHiddenVault = true },
                                        onError = { pendingHiddenVaultUnlock = true }
                                    )
                                } else if (privateAccount?.securityPinHash?.isNotBlank() == true) {
                                    pendingHiddenVaultUnlock = true
                                } else {
                                    showHiddenVault = true
                                }
                            },
                            modifier = Modifier.testTag("toggle_hidden_vault_button")
                        ) {
                            Icon(
                                if (showHiddenVault) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Hidden Chats Vault"
                            )
                        }
                    }
                    IconButton(
                        onClick = { onMenuDestination(TopMenuDestination.NOTIFICATIONS) },
                        modifier = Modifier.testTag("header_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge { Text(unreadNotifications.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                        }
                    }
                    IconButton(
                        onClick = { showNewGroupDialog = true },
                        modifier = Modifier.testTag("header_new_group_button")
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = "Create New Group")
                    }
                }
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("new_chat_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Start New Chat")
            }
        }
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search encrypted chats...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search chats") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_chat_search_input")
                )
            }

            item {
                GlassCard(
                    onClick = onOpenQuickCollab
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(VioletPrimary, TealAccent))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Hub, contentDescription = null, tint = Color.White)
                            }
                            Column {
                                Text("Live Presence Rooms", fontWeight = FontWeight.Bold)
                                Text(
                                    "Together Watch • Dual Screen Mode • Live Whiteboard",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text("Open", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (visibleConversations.isEmpty()) {
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(42.dp)
                            )
                            Text(
                                text = if (showHiddenVault) "No hidden chats" else "No conversations yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap + to message someone worldwide with E2EE or try the Dual-Send Gemini AI assistant inside any chat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(visibleConversations, key = { it.id }) { conv ->
                    val isLocked = conv.id in lockedIds && conv.id !in unlockedChatIds
                    val peerUid = conv.memberUids.firstOrNull { it != myProfile?.userId }
                    val peer = discoverableUsers.firstOrNull { it.userId == peerUid }
                    val title = if (conv.type == "direct") {
                        peer?.displayName ?: conv.title.ifBlank { "Saved Notes" }
                    } else conv.title

                    GlassCard(
                        modifier = Modifier.testTag("conversation_card_${conv.id}"),
                        onClick = {
                            if (isLocked) {
                                if (settings.biometricAppLock && BiometricLockHelper.canAuthenticate(context)) {
                                    BiometricLockHelper.promptUnlock(
                                        context = context,
                                        title = "Unlock $title",
                                        subtitle = "Authenticate to view encrypted messages",
                                        onSuccess = {
                                            onUnlockChat(conv.id)
                                            onOpenConversation(conv.id)
                                        },
                                        onError = {
                                            if (privateAccount?.securityPinHash?.isNotBlank() == true) {
                                                pendingLockedConvId = conv.id
                                            } else {
                                                onShowMessage(it)
                                            }
                                        }
                                    )
                                } else if (privateAccount?.securityPinHash?.isNotBlank() == true) {
                                    pendingLockedConvId = conv.id
                                } else {
                                    onUnlockChat(conv.id)
                                    onOpenConversation(conv.id)
                                }
                            } else {
                                onOpenConversation(conv.id)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TogetherAvatar(
                                avatarUrl = peer?.avatarUrl.orEmpty(),
                                displayName = title,
                                size = 50.dp,
                                showOnlineBadge = peer?.showOnline == true && peer.onlineStatus == "online"
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isLocked) {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = "Chat Locked",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatTimeShort(conv.lastMessageAt?.toDate()?.time),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = if (isLocked) "🔒 Locked conversation — tap to unlock"
                                    else conv.lastMessagePreview.ifBlank { "E2EE conversation ready" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewChatPickerDialog(
    myUid: String,
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onStartSelfNotes: () -> Unit,
    onSelectUser: (UserProfile) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(users, filter) {
        val q = filter.trim().lowercase()
        if (q.isEmpty()) users
        else users.filter {
            it.displayName.lowercase().contains(q) || it.username.lowercase().contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Encrypted Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Filter by name or @username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onStartSelfNotes)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null)
                        Column {
                            Text("Personal Encrypted Vault (Self-Chat)", fontWeight = FontWeight.Bold)
                            Text("Store encrypted notes & chat privately with TOGETHER AI", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(filtered, key = { it.userId }) { u ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectUser(u) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TogetherAvatar(u.avatarUrl, u.displayName, size = 40.dp)
                            Column {
                                Text(u.displayName, fontWeight = FontWeight.SemiBold)
                                Text("@${u.username} • ${u.country}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun NewGroupDialog(
    users: List<UserProfile>,
    onDismiss: () -> Unit,
    onCreate: (String, String, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Encrypted Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Group Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Select Members (${selectedUids.size}):", style = MaterialTheme.typography.labelMedium)
                LazyColumn(modifier = Modifier.height(180.dp)) {
                    items(users, key = { it.userId }) { u ->
                        val checked = u.userId in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    selectedUids = if (checked) selectedUids - u.userId else selectedUids + u.userId
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedUids = if (checked) selectedUids - u.userId else selectedUids + u.userId
                                }
                            )
                            Text("${u.displayName} (@${u.username})")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(title, description, selectedUids.toList()) },
                enabled = title.trim().isNotEmpty()
            ) {
                Text("Create Group")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
