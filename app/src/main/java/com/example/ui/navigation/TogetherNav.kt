package com.example.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.remote.AuthRepository
import com.example.security.BiometricLockHelper
import com.example.ui.screens.AboutTogetherScreen
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AdvancedPrivacyAndCustomizationScreen
import com.example.ui.screens.CallsHistoryScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CollabHubScreen
import com.example.ui.screens.ContactsAndDiscoveryScreen
import com.example.ui.screens.CustomerSupportScreen
import com.example.ui.screens.DualScreenModeScreen
import com.example.ui.screens.FullApplicationSettingsScreen
import com.example.ui.screens.GlassCard
import com.example.ui.screens.GradientButton
import com.example.ui.screens.HomeChatsScreen
import com.example.ui.screens.LiveWhiteboardScreen
import com.example.ui.screens.MyAccountScreen
import com.example.ui.screens.NotificationsCenterScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SavedMessagesAndGroupsScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.TogetherWatchRoomScreen
import com.example.ui.screens.TopMenuDestination
import com.example.ui.screens.TwoFactorSetupScreen
import com.example.ui.screens.TwoFactorVerifyScreen
import com.example.ui.viewmodel.MainAppViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch

object Routes {
    const val CHATS = "chats"
    const val COLLAB = "collab"
    const val CALLS = "calls"
    const val CONTACTS = "contacts"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val PROFILE_EDIT = "profile_edit"
    const val SECURITY = "security"
    const val TWO_FACTOR_SETUP = "two_factor_setup"
    const val PRIVACY = "privacy"
    const val NOTIFICATIONS = "notifications"
    const val SAVED_MESSAGES = "saved_messages"
    const val GROUPS = "groups"
    const val SUPPORT = "support"
    const val ABOUT = "about"
    const val CHAT_DETAIL = "chat/{conversationId}"
    const val GROUP_MANAGE = "group_manage/{conversationId}"
    const val CALL_ACTIVE = "call/{callId}"
    const val WATCH_ROOM = "watch/{roomId}"
    const val DUAL_SCREEN = "dual/{sessionId}"
    const val WHITEBOARD = "whiteboard/{boardId}"
}

@Composable
fun SignedInTogetherShell(
    vm: MainAppViewModel,
    firebaseDisplayName: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val myProfileState by vm.myProfileState.collectAsState()
    val privateAccountState by vm.privateAccountState.collectAsState()
    val devices by vm.devicesState.collectAsState()
    val contacts by vm.contactsState.collectAsState()
    val notifications by vm.notificationsState.collectAsState()
    val discoverableUsers by vm.discoverableUsersState.collectAsState()
    val conversations by vm.conversationsState.collectAsState()
    val calls by vm.callsState.collectAsState()
    val watchRooms by vm.watchRoomsState.collectAsState()
    val dualSessions by vm.dualSessionsState.collectAsState()
    val whiteboards by vm.whiteboardsState.collectAsState()
    val tickets by vm.ticketsState.collectAsState()
    val settings by vm.settingsState.collectAsState()
    val pendingScheduled by vm.pendingScheduledState.collectAsState()
    val twoFactorVerified by vm.twoFactorVerifiedForSession.collectAsState()
    val appLockUnlocked by vm.appLockUnlocked.collectAsState()
    val unlockedChatIds by vm.unlockedChatIds.collectAsState()
    val snackbarText by vm.snackbarMessage.collectAsState()
    val cachedCount by vm.cachedMessageCount.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarText) {
        if (snackbarText != null) {
            snackbarHostState.showSnackbar(snackbarText!!)
            vm.clearSnackbar()
        }
    }

    // Request Android 13+ POST_NOTIFICATIONS once inside authenticated session
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    when {
        myProfileState is UiState.Loading || privateAccountState is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Decrypting TOGETHER Vault...", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return
        }
        myProfileState is UiState.Error -> {
            val err = (myProfileState as UiState.Error).message
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Account Sync Error", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(err, style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onSignOut) { Text("Sign Out & Retry") }
                }
            }
            return
        }
    }

    val myProfile = (myProfileState as? UiState.Success)?.data
    val privateAccount = (privateAccountState as? UiState.Success)?.data

    // Gate 1: Two-Factor Authentication verification when enabled on account
    if (privateAccount?.twoFactorEnabled == true && !twoFactorVerified) {
        TwoFactorVerifyScreen(
            account = privateAccount,
            onVerified = { code -> vm.verifyTwoFactorCode(code, privateAccount) },
            onSignOut = onSignOut
        )
        return
    }

    // Gate 2: Mandatory Profile Creation before accessing the main app
    if (myProfile == null || !myProfile.profileCompleted) {
        ProfileSetupScreen(
            existingProfile = myProfile,
            existingPrivate = privateAccount,
            defaultDisplayName = firebaseDisplayName,
            isEditMode = false,
            onCheckUsername = { vm.checkUsernameAvailable(it) },
            onSaveProfile = { name, uname, phone, bio, country, status, avatar, oldU ->
                vm.saveProfile(name, uname, phone, bio, country, status, avatar, oldU)
            },
            onDone = {}
        )
        return
    }

    // Gate 3: Biometric App Lock if enabled in Security Settings
    if (settings.biometricAppLock && !appLockUnlocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.secondary)
                Text("TOGETHER is Locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Authenticate with biometrics or device credentials to continue.")
                GradientButton(
                    text = "Unlock TOGETHER",
                    testTagName = "unlock_biometric_app_button",
                    onClick = {
                        if (BiometricLockHelper.canAuthenticate(context)) {
                            BiometricLockHelper.promptUnlock(
                                context = context,
                                title = "Unlock TOGETHER",
                                subtitle = "Verify your identity",
                                onSuccess = { vm.markAppUnlocked() },
                                onError = { vm.postMessage(it) }
                            )
                        } else {
                            vm.markAppUnlocked()
                        }
                    }
                )
            }
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var pendingReportUid by remember { mutableStateOf("") }

    val bottomBar: @Composable () -> Unit = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            NavigationBarItem(
                selected = currentRoute == Routes.CHATS,
                onClick = { navController.navigate(Routes.CHATS) { popUpTo(Routes.CHATS) { inclusive = true } } },
                icon = { Icon(Icons.Default.Chat, contentDescription = "Chats") },
                label = { Text("Chats") }
            )
            NavigationBarItem(
                selected = currentRoute == Routes.COLLAB,
                onClick = { navController.navigate(Routes.COLLAB) { popUpTo(Routes.CHATS) } },
                icon = { Icon(Icons.Default.Hub, contentDescription = "Collab") },
                label = { Text("Collab") }
            )
            NavigationBarItem(
                selected = currentRoute == Routes.CALLS,
                onClick = { navController.navigate(Routes.CALLS) { popUpTo(Routes.CHATS) } },
                icon = { Icon(Icons.Default.Call, contentDescription = "Calls") },
                label = { Text("Calls") }
            )
            NavigationBarItem(
                selected = currentRoute == Routes.CONTACTS,
                onClick = { navController.navigate(Routes.CONTACTS) { popUpTo(Routes.CHATS) } },
                icon = { Icon(Icons.Default.Contacts, contentDescription = "Contacts") },
                label = { Text("Contacts") }
            )
            NavigationBarItem(
                selected = currentRoute == Routes.SETTINGS,
                onClick = { navController.navigate(Routes.SETTINGS) { popUpTo(Routes.CHATS) } },
                icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                label = { Text("Settings") }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.CHATS
        ) {
            composable(Routes.CHATS) {
                HomeChatsScreen(
                    myProfile = myProfile,
                    privateAccount = privateAccount,
                    conversations = conversations,
                    discoverableUsers = discoverableUsers,
                    notifications = notifications,
                    settings = settings,
                    unlockedChatIds = unlockedChatIds,
                    onUnlockChat = { vm.markChatUnlocked(it) },
                    onVerifyPin = { vm.verifyPinAgainstAccount(it, privateAccount) },
                    onOpenConversation = { cid -> navController.navigate("chat/$cid") },
                    onOpenDirectWithUser = { user -> vm.openDirectChat(user.userId, user.displayName) },
                    onCreateGroup = { title, desc, uids -> vm.createGroupChat(title, desc, uids) },
                    onMenuDestination = { dest ->
                        when (dest) {
                            TopMenuDestination.MY_ACCOUNT -> navController.navigate(Routes.ACCOUNT)
                            TopMenuDestination.MY_PROFILE -> navController.navigate(Routes.PROFILE_EDIT)
                            TopMenuDestination.CONTACTS -> navController.navigate(Routes.CONTACTS)
                            TopMenuDestination.NEW_CHAT -> Unit
                            TopMenuDestination.GROUPS -> navController.navigate(Routes.GROUPS)
                            TopMenuDestination.CALLS -> navController.navigate(Routes.CALLS)
                            TopMenuDestination.NOTIFICATIONS -> navController.navigate(Routes.NOTIFICATIONS)
                            TopMenuDestination.SAVED_MESSAGES -> navController.navigate(Routes.SAVED_MESSAGES)
                            TopMenuDestination.PRIVACY -> navController.navigate(Routes.PRIVACY)
                            TopMenuDestination.SECURITY -> navController.navigate(Routes.SECURITY)
                            TopMenuDestination.SETTINGS -> navController.navigate(Routes.SETTINGS)
                            TopMenuDestination.SUPPORT -> {
                                pendingReportUid = ""
                                navController.navigate(Routes.SUPPORT)
                            }
                            TopMenuDestination.ABOUT -> navController.navigate(Routes.ABOUT)
                        }
                    },
                    onOpenQuickCollab = { navController.navigate(Routes.COLLAB) },
                    onShowMessage = { vm.postMessage(it) },
                    bottomBar = bottomBar
                )
            }

            composable(Routes.COLLAB) {
                CollabHubScreen(
                    watchRooms = watchRooms,
                    dualSessions = dualSessions,
                    whiteboards = whiteboards,
                    discoverableUsers = discoverableUsers,
                    currentUserId = vm.currentUserId,
                    onCreateWatchRoom = { t, u, m -> vm.createWatchRoom(t, u, m) },
                    onCreateDualSession = { t, g -> vm.createDualSession(t, g) },
                    onCreateWhiteboard = { t, m -> vm.createWhiteboard(t, m) },
                    onOpenWatchRoom = { id -> navController.navigate("watch/$id") },
                    onOpenDualSession = { id -> navController.navigate("dual/$id") },
                    onOpenWhiteboard = { id -> navController.navigate("whiteboard/$id") },
                    onShowMessage = { vm.postMessage(it) },
                    bottomBar = bottomBar
                )
            }

            composable(Routes.CALLS) {
                CallsHistoryScreen(
                    calls = calls,
                    discoverableUsers = discoverableUsers,
                    currentUserId = vm.currentUserId,
                    onStartCall = { members, type ->
                        scope.launch {
                            vm.startVoiceOrVideoCall(members, type).onSuccess { cid ->
                                navController.navigate("call/$cid")
                            }.onFailure { vm.postMessage(it.localizedMessage ?: "Call failed") }
                        }
                    },
                    onOpenCallSession = { cid -> navController.navigate("call/$cid") },
                    bottomBar = bottomBar
                )
            }

            composable(Routes.CONTACTS) {
                ContactsAndDiscoveryScreen(
                    myProfile = myProfile,
                    privateAccount = privateAccount,
                    contacts = contacts,
                    discoverableUsers = discoverableUsers,
                    onBack = null,
                    onSearchGlobal = { vm.searchGlobalUser(it) },
                    onSendFriendRequest = { vm.sendFriendRequest(it) },
                    onAcceptFriendRequest = { vm.acceptFriendRequest(it) },
                    onAddDirectContact = { vm.addDirectContact(it) },
                    onBlockUser = { vm.blockUser(it) },
                    onUnblockUser = { vm.unblockUser(it) },
                    onUpdateContactCustom = { uid, m, s, c -> vm.updateContactCustomizations(uid, m, s, c) },
                    onOpenDirectChat = { u -> vm.openDirectChat(u.userId, u.displayName) },
                    onNavigateToChat = { cid -> navController.navigate("chat/$cid") },
                    onReportUser = { uid ->
                        pendingReportUid = uid
                        navController.navigate(Routes.SUPPORT)
                    },
                    onShowMessage = { vm.postMessage(it) },
                    bottomBar = bottomBar
                )
            }

            composable(Routes.SETTINGS) {
                FullApplicationSettingsScreen(
                    settings = settings,
                    cachedAntiDeleteCount = cachedCount,
                    onBack = { navController.popBackStack() },
                    onOpenAccount = { navController.navigate(Routes.ACCOUNT) },
                    onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                    onOpenSecurity = { navController.navigate(Routes.SECURITY) },
                    onUpdateSettings = { vm.updateSettings(it) },
                    onClearCache = { vm.clearLocalCache() }
                )
            }

            composable(Routes.ACCOUNT) {
                MyAccountScreen(
                    myProfile = myProfile,
                    privateAccount = privateAccount,
                    devices = devices,
                    currentDeviceName = vm.currentDeviceName,
                    onBack = { navController.popBackStack() },
                    onEditProfile = { navController.navigate(Routes.PROFILE_EDIT) },
                    onOpenSecurity = { navController.navigate(Routes.SECURITY) },
                    onRevokeDevice = { vm.revokeDevice(it) },
                    onRevokeAllOtherDevices = { vm.revokeAllOtherDevices() },
                    onRotateKeys = { vm.rotateKeys() },
                    onSignOut = onSignOut,
                    onDeleteAccount = { vm.deleteAccount() },
                    onShowMessage = { vm.postMessage(it) }
                )
            }

            composable(Routes.PROFILE_EDIT) {
                ProfileSetupScreen(
                    existingProfile = myProfile,
                    existingPrivate = privateAccount,
                    defaultDisplayName = myProfile.displayName,
                    isEditMode = true,
                    onCheckUsername = { vm.checkUsernameAvailable(it) },
                    onSaveProfile = { name, uname, phone, bio, country, status, avatar, oldU ->
                        vm.saveProfile(name, uname, phone, bio, country, status, avatar, oldU)
                    },
                    onDone = { navController.popBackStack() }
                )
            }

            composable(Routes.SECURITY) {
                SecurityCenterScreen(
                    currentUserId = vm.currentUserId,
                    myProfile = myProfile,
                    privateAccount = privateAccount,
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onOpenTwoFactorSetup = { navController.navigate(Routes.TWO_FACTOR_SETUP) },
                    onSetSecurityPin = { vm.setSecurityPin(it) },
                    onToggleBiometricAppLock = { en -> vm.updateSettings { it.copy(biometricAppLock = en) } },
                    onRotateKeys = { vm.rotateKeys() },
                    onShowMessage = { vm.postMessage(it) }
                )
            }

            composable(Routes.TWO_FACTOR_SETUP) {
                TwoFactorSetupScreen(
                    myProfile = myProfile,
                    privateAccount = privateAccount,
                    onBack = { navController.popBackStack() },
                    onEnableTwoFactor = { s, codes -> vm.enableTwoFactor(s, codes) },
                    onDisableTwoFactor = { vm.disableTwoFactor() },
                    onShowMessage = { vm.postMessage(it) }
                )
            }

            composable(Routes.PRIVACY) {
                AdvancedPrivacyAndCustomizationScreen(
                    settings = settings,
                    scheduledMessages = pendingScheduled,
                    onBack = { navController.popBackStack() },
                    onUpdateSettings = { vm.updateSettings(it) },
                    onDeleteScheduled = { vm.deleteScheduledMessage(it) }
                )
            }

            composable(Routes.NOTIFICATIONS) {
                NotificationsCenterScreen(
                    notifications = notifications,
                    onBack = { navController.popBackStack() },
                    onMarkRead = { vm.markNotificationRead(it) }
                )
            }

            composable(Routes.SAVED_MESSAGES) {
                SavedMessagesAndGroupsScreen(
                    title = "Saved Messages",
                    conversations = conversations,
                    groupsOnly = false,
                    myProfile = myProfile,
                    discoverableUsers = discoverableUsers,
                    onBack = { navController.popBackStack() },
                    onOpenConversation = { cid -> navController.navigate("chat/$cid") },
                    onOpenSelfVault = { vm.openDirectChat(myProfile.userId, myProfile.displayName) },
                    onCreateGroup = { t, d, m -> vm.createGroupChat(t, d, m) }
                )
            }

            composable(Routes.GROUPS) {
                SavedMessagesAndGroupsScreen(
                    title = "Encrypted Groups",
                    conversations = conversations,
                    groupsOnly = true,
                    myProfile = myProfile,
                    discoverableUsers = discoverableUsers,
                    onBack = { navController.popBackStack() },
                    onOpenConversation = { cid -> navController.navigate("chat/$cid") },
                    onOpenSelfVault = { vm.openDirectChat(myProfile.userId, myProfile.displayName) },
                    onCreateGroup = { t, d, m -> vm.createGroupChat(t, d, m) }
                )
            }

            composable(Routes.SUPPORT) {
                CustomerSupportScreen(
                    tickets = tickets,
                    initialReportedUserId = pendingReportUid,
                    observeTicketMessages = { tid -> vm.observeTicketMessages(tid) },
                    onBack = { navController.popBackStack() },
                    onSubmitTicket = { cat, sub, desc, rep -> vm.submitSupportTicket(cat, sub, desc, rep) },
                    onSendTicketMessage = { tid, txt -> vm.sendSupportMessageAndGetAiReply(tid, txt) },
                    onResolveTicket = { vm.resolveTicket(it) }
                )
            }

            composable(Routes.ABOUT) {
                AboutTogetherScreen(onBack = { navController.popBackStack() })
            }

            composable(
                route = Routes.CHAT_DETAIL,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { entry ->
                val cid = entry.arguments?.getString("conversationId").orEmpty()
                ChatScreen(
                    currentUserId = vm.currentUserId,
                    myProfile = myProfile,
                    privateAccount = privateAccount,
                    conversationId = cid,
                    allConversations = conversations,
                    contacts = contacts,
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onStartCall = { members, type ->
                        scope.launch {
                            vm.startVoiceOrVideoCall(members, type).onSuccess { callId ->
                                navController.navigate("call/$callId")
                            }.onFailure { vm.postMessage(it.localizedMessage ?: "Call failed") }
                        }
                    },
                    onToggleChatLock = { id, locked -> vm.toggleChatLock(id, locked) },
                    onToggleChatHidden = { id, hidden -> vm.toggleChatHidden(id, hidden) },
                    onOpenGroupManage = { id -> navController.navigate("group_manage/$id") }
                )
            }

            composable(
                route = Routes.GROUP_MANAGE,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { entry ->
                val cid = entry.arguments?.getString("conversationId").orEmpty()
                val conv = conversations.firstOrNull { it.id == cid }
                GroupManageScreen(
                    conversation = conv,
                    onBack = { navController.popBackStack() },
                    onSaveGroup = { title, desc, ann ->
                        if (conv != null) {
                            scope.launch {
                                vm.chatRepo.updateGroupDetails(conv.id, title, desc, ann, conv.memberUids, conv.adminUids)
                                vm.postMessage("Group info updated.")
                                navController.popBackStack()
                            }
                        }
                    }
                )
            }

            composable(
                route = Routes.CALL_ACTIVE,
                arguments = listOf(navArgument("callId") { type = NavType.StringType })
            ) { entry ->
                val callId = entry.arguments?.getString("callId").orEmpty()
                ActiveCallScreen(
                    callId = callId,
                    currentUserId = vm.currentUserId,
                    callRepo = vm.callRepo,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.WATCH_ROOM,
                arguments = listOf(navArgument("roomId") { type = NavType.StringType })
            ) { entry ->
                val rid = entry.arguments?.getString("roomId").orEmpty()
                TogetherWatchRoomScreen(
                    roomId = rid,
                    currentUserId = vm.currentUserId,
                    roomFlow = vm.observeWatchRoom(rid),
                    chatFlow = vm.observeWatchChat(rid),
                    onBack = { navController.popBackStack() },
                    onSyncPlayback = { id, playing, pos -> vm.syncWatchPlayback(id, playing, pos) },
                    onTransferHost = { id, uid -> vm.transferWatchHost(id, uid) },
                    onSendChat = { r, txt -> vm.sendWatchChat(r, txt) }
                )
            }

            composable(
                route = Routes.DUAL_SCREEN,
                arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
            ) { entry ->
                val sid = entry.arguments?.getString("sessionId").orEmpty()
                DualScreenModeScreen(
                    sessionId = sid,
                    currentUserId = vm.currentUserId,
                    sessionFlow = vm.observeDualSession(sid),
                    onBack = { navController.popBackStack() },
                    onUpdateDual = { s, sh, f, v, st -> vm.updateDualScreen(s, sh, f, v, st) }
                )
            }

            composable(
                route = Routes.WHITEBOARD,
                arguments = listOf(navArgument("boardId") { type = NavType.StringType })
            ) { entry ->
                val bid = entry.arguments?.getString("boardId").orEmpty()
                val board = whiteboards.firstOrNull { it.id == bid }
                LiveWhiteboardScreen(
                    boardId = bid,
                    board = board,
                    strokesFlow = vm.observeStrokes(bid),
                    onBack = { navController.popBackStack() },
                    onAddStroke = { b, tool, col, w, pts, txt -> vm.addStroke(b, tool, col, w, pts, txt) },
                    onUndoStroke = { bId, sId, u -> vm.setStrokeUndone(bId, sId, u) },
                    onClearBoard = { bId, list -> vm.clearWhiteboard(bId, list) },
                    onShowMessage = { vm.postMessage(it) }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupManageScreen(
    conversation: com.example.data.model.Conversation?,
    onBack: () -> Unit,
    onSaveGroup: (String, String, String) -> Unit
) {
    var title by remember(conversation) { mutableStateOf(conversation?.title.orEmpty()) }
    var desc by remember(conversation) { mutableStateOf(conversation?.description.orEmpty()) }
    var announcement by remember(conversation) { mutableStateOf(conversation?.announcement.orEmpty()) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = { Text("Group Info & Announcements") }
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
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Group Title") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Pinned Announcement") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    GradientButton(
                        text = "Save Group Info",
                        testTagName = "save_group_info_button",
                        onClick = { onSaveGroup(title, desc, announcement) }
                    )
                }
            }
            item {
                GlassCard {
                    Text("Members (${conversation?.memberUids?.size ?: 0})", fontWeight = FontWeight.Bold)
                    Text("Admins: ${conversation?.adminUids?.size ?: 0}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
