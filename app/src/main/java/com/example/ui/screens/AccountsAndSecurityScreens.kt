package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.crypto.CryptoEngine
import com.example.crypto.TotpManager
import com.example.data.model.PrivateAccount
import com.example.data.model.TogetherSettings
import com.example.data.model.UserDevice
import com.example.data.model.UserProfile
import com.example.security.BiometricLockHelper
import com.example.ui.theme.TealAccent
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyAccountScreen(
    myProfile: UserProfile?,
    privateAccount: PrivateAccount?,
    devices: List<UserDevice>,
    currentDeviceName: String,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenSecurity: () -> Unit,
    onRevokeDevice: (String) -> Unit,
    onRevokeAllOtherDevices: () -> Unit,
    onRotateKeys: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: suspend () -> Result<Unit>,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete TOGETHER Account?") },
            text = {
                Text("This removes your profile, @username reservation, private vault, and Firebase Auth credentials permanently.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            onDeleteAccount().onFailure {
                                onShowMessage(it.localizedMessage ?: "Re-authenticate with Google before deleting your account.")
                            }
                        }
                    }
                ) { Text("Delete Permanently") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("account_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("My Account & Devices") }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TogetherAvatar(
                            avatarUrl = myProfile?.avatarUrl.orEmpty(),
                            displayName = myProfile?.displayName ?: "TOGETHER",
                            size = 64.dp,
                            showOnlineBadge = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(myProfile?.displayName ?: "User", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("@${myProfile?.username ?: "username"}", color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = myProfile?.statusText.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onEditProfile, modifier = Modifier.testTag("edit_profile_button")) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Profile")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Google Email: ${privateAccount?.email?.ifBlank { "Linked via Phone" } ?: "Loading..."}", style = MaterialTheme.typography.bodySmall)
                    Text("Linked Phone: ${privateAccount?.phoneE164?.ifBlank { "Not linked" } ?: "Not linked"}", style = MaterialTheme.typography.bodySmall)
                    Text("Country: ${myProfile?.country?.ifBlank { "Global" } ?: "Global"}", style = MaterialTheme.typography.bodySmall)
                    Text("2FA Status: ${if (privateAccount?.twoFactorEnabled == true) "Enabled (Google Authenticator)" else "Disabled"}", style = MaterialTheme.typography.bodySmall, color = TealAccent)
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenSecurity,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Security, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Security & 2FA")
                    }
                    OutlinedButton(
                        onClick = {
                            val exportObj = JSONObject().apply {
                                put("userId", myProfile?.userId.orEmpty())
                                put("username", myProfile?.username.orEmpty())
                                put("displayName", myProfile?.displayName.orEmpty())
                                put("country", myProfile?.country.orEmpty())
                                put("email", privateAccount?.email.orEmpty())
                                put("phone", privateAccount?.phoneE164.orEmpty())
                                put("twoFactorEnabled", privateAccount?.twoFactorEnabled ?: false)
                            }.toString(2)
                            clipboard.setText(AnnotatedString(exportObj))
                            onShowMessage("Account profile JSON exported to clipboard.")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export Info")
                    }
                }
            }

            item {
                SectionHeader("Active Sessions & Linked Devices", "Review or remotely revoke sessions")
            }

            items(devices.filter { !it.revoked }, key = { it.id }) { dev ->
                val isCurrent = dev.deviceName == currentDeviceName
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = TealAccent)
                            Column {
                                Text(
                                    text = dev.deviceName + if (isCurrent) " (This Device)" else "",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text("${dev.platform} • Active ${formatDateTimeShort(dev.lastActiveAt?.toDate()?.time)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (!isCurrent) {
                            TextButton(onClick = { onRevokeDevice(dev.id) }) {
                                Text("Revoke")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onRevokeAllOtherDevices,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Devices, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Log Out All Other Devices")
                }
            }

            item {
                OutlinedButton(
                    onClick = onRotateKeys,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Rotate E2EE Signed PreKey")
                }
            }

            item {
                GradientButton(
                    text = "Sign Out of This Device",
                    testTagName = "account_sign_out_button",
                    onClick = onSignOut
                )
            }

            item {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_button")
                ) {
                    Icon(Icons.Default.DeleteForever, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete Account")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterScreen(
    currentUserId: String,
    myProfile: UserProfile?,
    privateAccount: PrivateAccount?,
    settings: TogetherSettings,
    onBack: () -> Unit,
    onOpenTwoFactorSetup: () -> Unit,
    onSetSecurityPin: suspend (String) -> Result<Unit>,
    onToggleBiometricAppLock: (Boolean) -> Unit,
    onRotateKeys: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pinInput by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }

    val myIdentityPub = remember(currentUserId) {
        CryptoEngine.getLocalIdentityPublicKeyBase64(context, currentUserId)
    }
    val selfFingerprint = remember(myIdentityPub) {
        CryptoEngine.computeSafetyNumber(currentUserId, myIdentityPub, currentUserId, myIdentityPub)
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Configure Security PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Set a 4–8 digit PIN to protect locked chats and the Hidden Vault.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("New PIN (leave empty to clear)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showPinDialog = false
                    scope.launch {
                        onSetSecurityPin(pinInput)
                        pinInput = ""
                    }
                }) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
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
                title = { Text("Security & Encryption") }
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
                GlassCard(onClick = onOpenTwoFactorSetup, modifier = Modifier.testTag("open_two_factor_setup_card")) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = TealAccent, modifier = Modifier.size(32.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Google Authenticator (TOTP 2FA)", fontWeight = FontWeight.Bold)
                            Text(
                                if (privateAccount?.twoFactorEnabled == true) "Active • 6-digit TOTP + 8 backup codes"
                                else "Protect your account with QR-based 2FA",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(if (privateAccount?.twoFactorEnabled == true) "Manage" else "Enable", color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            item {
                GlassCard(onClick = { showPinDialog = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Security PIN Lock", fontWeight = FontWeight.Bold)
                            Text(
                                if (privateAccount?.securityPinHash?.isNotBlank() == true) "PIN Configured • Protects Locked & Hidden Chats"
                                else "Tap to configure a 4–8 digit PIN",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = TealAccent)
                            Column {
                                Text("Biometric App & Chat Lock", fontWeight = FontWeight.Bold)
                                Text(
                                    if (BiometricLockHelper.canAuthenticate(context)) "Use fingerprint/face unlock"
                                    else "Hardware biometric unavailable — PIN fallback ready",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.biometricAppLock,
                            onCheckedChange = { onToggleBiometricAppLock(it) }
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = TealAccent)
                            Text("Your E2EE Identity Fingerprint", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            selfFingerprint,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "ECDH P-256 + HKDF-SHA256 + AES-256-GCM keys wrapped inside Android Keystore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onRotateKeys, modifier = Modifier.fillMaxWidth()) {
                            Text("Rotate Signed PreKey Now")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TwoFactorSetupScreen(
    myProfile: UserProfile?,
    privateAccount: PrivateAccount?,
    onBack: () -> Unit,
    onEnableTwoFactor: suspend (String, List<String>) -> Result<Unit>,
    onDisableTwoFactor: suspend () -> Result<Unit>,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var pendingSecret by remember { mutableStateOf(TotpManager.generateSecretBase32()) }
    var backupCodes by remember { mutableStateOf(TotpManager.generateBackupCodes()) }
    var verificationInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val otpUri = remember(pendingSecret, myProfile) {
        TotpManager.buildOtpAuthUri(
            accountLabel = myProfile?.username ?: privateAccount?.email ?: "user",
            secretBase32 = pendingSecret
        )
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
                title = { Text("Two-Step Verification (2FA)") }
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (privateAccount?.twoFactorEnabled == true) {
                item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Google Authenticator 2FA is Active", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TealAccent)
                            Text("Your account requires a 6-digit TOTP or backup recovery code on new sign-ins.", style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = {
                                    scope.launch { onDisableTwoFactor() }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Disable 2FA")
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(
                        modifier = Modifier.widthIn(max = 520.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("1. Scan QR in Google Authenticator", fontWeight = FontWeight.Bold)
                        QrCodeImage(content = otpUri, size = 210.dp, contentDesc = "Google Authenticator QR Code")

                        GlassCard {
                            Text("Manual Setup Key (Base32)", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(pendingSecret, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(pendingSecret))
                                    onShowMessage("Setup secret copied.")
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Base32 Secret")
                                }
                            }
                        }

                        GlassCard {
                            Text("2. Save 8 One-Time Backup Recovery Codes", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                backupCodes.joinToString("   "),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(backupCodes.joinToString("\n")))
                                    onShowMessage("Backup codes copied to clipboard.")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.ContentCopy, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Copy All 8 Backup Codes")
                            }
                        }

                        GlassCard {
                            Text("3. Verify 6-Digit Code to Activate", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = verificationInput,
                                onValueChange = {
                                    if (it.length <= 6 && it.all(Char::isDigit)) {
                                        verificationInput = it
                                        errorText = null
                                    }
                                },
                                label = { Text("Enter 6-digit code from Authenticator") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_totp_verify_input")
                            )
                            if (errorText != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(Modifier.height(10.dp))
                            GradientButton(
                                text = "Verify & Enable 2FA",
                                enabled = verificationInput.length == 6,
                                testTagName = "activate_two_factor_button",
                                onClick = {
                                    if (TotpManager.verifyCode(pendingSecret, verificationInput)) {
                                        scope.launch {
                                            onEnableTwoFactor(pendingSecret, backupCodes)
                                        }
                                    } else {
                                        errorText = "Code mismatch. Ensure you scanned the QR code above and device clock is synced."
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
