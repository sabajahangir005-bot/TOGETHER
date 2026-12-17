package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ScheduledMessageEntity
import com.example.data.model.BubbleColorPreset
import com.example.data.model.BubbleStylePreset
import com.example.data.model.ChatWallpaperPreset
import com.example.data.model.PrivacyVisibility
import com.example.data.model.TogetherSettings
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.TealAccent
import com.example.ui.theme.ThemeMode

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvancedPrivacyAndCustomizationScreen(
    settings: TogetherSettings,
    scheduledMessages: List<ScheduledMessageEntity>,
    onBack: () -> Unit,
    onUpdateSettings: ((TogetherSettings) -> TogetherSettings) -> Unit,
    onDeleteScheduled: (String) -> Unit
) {
    var autoReplyDraft by remember(settings.autoReplyText) { mutableStateOf(settings.autoReplyText) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("privacy_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Advanced Privacy & Controls") }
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
                SectionHeader("Read Receipts & Presence", "Independently control every visibility signal")
                GlassCard {
                    SettingsToggleRow(
                        title = "Show Blue Ticks (Read Receipts)",
                        subtitle = "Send read confirmations to message senders in 1-to-1 chats.",
                        checked = settings.showBlueTicks,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showBlueTicks = v) } }
                    )
                    SettingsToggleRow(
                        title = "Show Delivered Indicators",
                        subtitle = "Confirm device delivery receipts when opening chats.",
                        checked = settings.showDeliveredIndicators,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showDeliveredIndicators = v) } }
                    )
                    SettingsToggleRow(
                        title = "Show Online Status",
                        subtitle = "Display live online dot to contacts.",
                        checked = settings.showOnlineStatus,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showOnlineStatus = v) } }
                    )
                    SettingsToggleRow(
                        title = "Show Last Seen",
                        subtitle = "Display timestamp of your last presence.",
                        checked = settings.showLastSeen,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showLastSeen = v) } }
                    )
                    SettingsToggleRow(
                        title = "Typing Indicators",
                        subtitle = "Broadcast when you are composing a message.",
                        checked = settings.showTypingIndicators,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showTypingIndicators = v) } }
                    )
                    SettingsToggleRow(
                        title = "Voice Recording Indicators",
                        subtitle = "Broadcast when you are recording a voice note.",
                        checked = settings.showRecordingIndicators,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showRecordingIndicators = v) } }
                    )
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = TealAccent)
                        Column {
                            Text("Group Read Receipt Limitations", fontWeight = FontWeight.Bold)
                            Text(
                                "In multi-member group conversations and active collaboration rooms (Together Watch / Dual Screen), delivery & read acknowledgments may still reflect aggregate participation or shared state even when 1-to-1 blue ticks are disabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader("Visibility & Device Protection")
                GlassCard {
                    Text("Profile Photo Visibility", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrivacyVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = settings.profilePhotoVisibility == vis,
                                onClick = { onUpdateSettings { it.copy(profilePhotoVisibility = vis) } },
                                label = { Text(vis.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("About & Bio Visibility", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrivacyVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = settings.aboutVisibility == vis,
                                onClick = { onUpdateSettings { it.copy(aboutVisibility = vis) } },
                                label = { Text(vis.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Who Can Add Me to Groups", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrivacyVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = settings.groupInvitePolicy == vis,
                                onClick = { onUpdateSettings { it.copy(groupInvitePolicy = vis) } },
                                label = { Text(vis.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingsToggleRow(
                        title = "Screenshot Protection (FLAG_SECURE)",
                        subtitle = "Blocks screenshots & screen-recorders on Android windows (Note: disable temporarily when broadcasting in Dual Screen Mode).",
                        checked = settings.screenshotProtection,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(screenshotProtection = v) } }
                    )
                    SettingsToggleRow(
                        title = "Hide Notification Previews",
                        subtitle = "Mask sender message text on lock screen notifications.",
                        checked = settings.hideNotificationPreviews,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hideNotificationPreviews = v) } }
                    )
                    SettingsToggleRow(
                        title = "Discoverable by Global @username / Phone",
                        subtitle = "Allow others to find you in Global Search.",
                        checked = settings.discoverableBySearch,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(discoverableBySearch = v) } }
                    )
                }
            }

            item {
                SectionHeader("WhatsApp Plus-Inspired Power Controls", "Custom themes, anti-delete cache, auto-reply & bubble styles")
                GlassCard {
                    SettingsToggleRow(
                        title = "Anti-Delete Local Cache",
                        subtitle = "Preserve locally decrypted copies if a sender later deletes a message.",
                        checked = settings.antiDeleteMessages,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(antiDeleteMessages = v) } }
                    )
                    SettingsToggleRow(
                        title = "Auto-Reply Assistant",
                        subtitle = "Send automated away greeting when enabled.",
                        checked = settings.autoReplyEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoReplyEnabled = v) } }
                    )
                    OutlinedTextField(
                        value = autoReplyDraft,
                        onValueChange = { autoReplyDraft = it },
                        label = { Text("Auto-Reply Message") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onUpdateSettings { it.copy(autoReplyText = autoReplyDraft) } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Auto-Reply Text") }
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Palette, null, tint = TealAccent)
                            Text("Custom Chat Themes, Bubbles & Wallpapers", fontWeight = FontWeight.Bold)
                        }
                        Text("Chat Wallpaper", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChatWallpaperPreset.entries.forEach { wp ->
                                FilterChip(
                                    selected = settings.chatWallpaper == wp,
                                    onClick = { onUpdateSettings { it.copy(chatWallpaper = wp) } },
                                    label = { Text(wp.label) }
                                )
                            }
                        }
                        Text("Message Bubble Style", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BubbleStylePreset.entries.forEach { bs ->
                                FilterChip(
                                    selected = settings.bubbleStyle == bs,
                                    onClick = { onUpdateSettings { it.copy(bubbleStyle = bs) } },
                                    label = { Text(bs.label) }
                                )
                            }
                        }
                        Text("Outgoing Bubble Color", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BubbleColorPreset.entries.forEach { col ->
                                FilterChip(
                                    selected = settings.outgoingBubbleColor == col,
                                    onClick = { onUpdateSettings { it.copy(outgoingBubbleColor = col) } },
                                    label = { Text(col.label) }
                                )
                            }
                        }
                    }
                }
            }

            if (scheduledMessages.isNotEmpty()) {
                item {
                    SectionHeader("Scheduled Messages Queue (${scheduledMessages.size})")
                }
                items(scheduledMessages, key = { it.id }) { sched ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sched.conversationTitle, fontWeight = FontWeight.Bold)
                                Text(sched.plaintext, style = MaterialTheme.typography.bodySmall)
                                Text("Scheduled: ${formatDateTimeShort(sched.scheduledForMs)}", style = MaterialTheme.typography.labelSmall, color = TealAccent)
                            }
                            IconButton(onClick = { onDeleteScheduled(sched.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Cancel scheduled message")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FullApplicationSettingsScreen(
    settings: TogetherSettings,
    cachedAntiDeleteCount: Int,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSecurity: () -> Unit,
    onUpdateSettings: ((TogetherSettings) -> TogetherSettings) -> Unit,
    onClearCache: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Application Settings") }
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
                SectionHeader("A–C. Account, Privacy & Security")
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenAccount, modifier = Modifier.fillMaxWidth()) {
                            Text("A. Account Settings (Profile, Devices, Export, Delete)")
                        }
                        OutlinedButton(onClick = onOpenPrivacy, modifier = Modifier.fillMaxWidth()) {
                            Text("B. Privacy & Read Receipt Controls")
                        }
                        OutlinedButton(onClick = onOpenSecurity, modifier = Modifier.fillMaxWidth()) {
                            Text("C. Security Settings (2FA, PIN, Biometrics, Keys)")
                        }
                    }
                }
            }

            item {
                SectionHeader("D. Chat & AI Settings")
                GlassCard {
                    SettingsToggleRow(
                        title = "Enter Key Sends Message",
                        subtitle = "Submit encrypted human message on keyboard Enter.",
                        checked = settings.enterToSend,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(enterToSend = v) } }
                    )
                    SettingsToggleRow(
                        title = "Auto-Play Voice Notes",
                        subtitle = "Play consecutive encrypted voice messages seamlessly.",
                        checked = settings.autoPlayVoiceMessages,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoPlayVoiceMessages = v) } }
                    )
                    SettingsToggleRow(
                        title = "AI Context Summarization",
                        subtitle = "Enable one-tap explicit context summarization in chat menu.",
                        checked = settings.aiDefaultSummarize,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(aiDefaultSummarize = v) } }
                    )
                }
            }

            item {
                SectionHeader("E. Notification Settings")
                GlassCard {
                    SettingsToggleRow("Private Chat Notifications", "Alerts for 1-to-1 encrypted messages", settings.privateMessageNotifications) { v ->
                        onUpdateSettings { it.copy(privateMessageNotifications = v) }
                    }
                    SettingsToggleRow("Group Chat Notifications", "Alerts for group messages", settings.groupNotifications) { v ->
                        onUpdateSettings { it.copy(groupNotifications = v) }
                    }
                    SettingsToggleRow("Voice Call Alerts", "Incoming audio call rings", settings.voiceCallNotifications) { v ->
                        onUpdateSettings { it.copy(voiceCallNotifications = v) }
                    }
                    SettingsToggleRow("Video Call Alerts", "Incoming video call rings", settings.videoCallNotifications) { v ->
                        onUpdateSettings { it.copy(videoCallNotifications = v) }
                    }
                    SettingsToggleRow("AI Response Alerts", "Notify when Gemini completes long replies", settings.aiResponseNotifications) { v ->
                        onUpdateSettings { it.copy(aiResponseNotifications = v) }
                    }
                    SettingsToggleRow("Vibration", "Haptic vibration on notifications", settings.vibrationEnabled) { v ->
                        onUpdateSettings { it.copy(vibrationEnabled = v) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Custom Sound Tone", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Aurora Chime", "Teal Pulse", "Crystal Bell", "Silent").forEach { tone ->
                            FilterChip(
                                selected = settings.notificationSound == tone,
                                onClick = { onUpdateSettings { it.copy(notificationSound = tone) } },
                                label = { Text(tone) }
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader("F. Appearance & Typography")
                GlassCard {
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Gradient Accent Palette", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentPreset.entries.forEach { acc ->
                            FilterChip(
                                selected = settings.accentPreset == acc,
                                onClick = { onUpdateSettings { it.copy(accentPreset = acc) } },
                                label = { Text(acc.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Font Family", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFontOption.entries.forEach { f ->
                            FilterChip(
                                selected = settings.fontOption == f,
                                onClick = { onUpdateSettings { it.copy(fontOption = f) } },
                                label = { Text(f.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Text Size Scale: ${"%.2fx".format(settings.fontScale)}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.fontScale,
                        onValueChange = { s -> onUpdateSettings { it.copy(fontScale = s) } },
                        valueRange = 0.85f..1.35f
                    )
                }
            }

            item {
                SectionHeader("G. Storage & Data Usage")
                GlassCard {
                    SettingsToggleRow("Auto-Download on Wi-Fi", "Prefetch media over Wi-Fi", settings.autoDownloadWifi) { v ->
                        onUpdateSettings { it.copy(autoDownloadWifi = v) }
                    }
                    SettingsToggleRow("Auto-Download on Mobile Data", "Prefetch media over cellular", settings.autoDownloadMobileData) { v ->
                        onUpdateSettings { it.copy(autoDownloadMobileData = v) }
                    }
                    SettingsToggleRow("Data Saver Mode", "Lower call & screen-share bandwidth", settings.dataSaverMode) { v ->
                        onUpdateSettings { it.copy(dataSaverMode = v) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Anti-Delete Cached Messages: $cachedAntiDeleteCount", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear Local Encrypted Cache")
                    }
                }
            }

            item {
                SectionHeader("H. Language & Accessibility")
                GlassCard {
                    Text("Platform Language", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("English (Global)", "Español", "Français", "Deutsch", "العربية", "日本語").forEach { lang ->
                            FilterChip(
                                selected = settings.languageCode == lang,
                                onClick = { onUpdateSettings { it.copy(languageCode = lang) } },
                                label = { Text(lang) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingsToggleRow("Reduced Animations", "Minimize motion effects", settings.reducedAnimations) { v ->
                        onUpdateSettings { it.copy(reducedAnimations = v) }
                    }
                    SettingsToggleRow("High Contrast Labels", "Increase contrast for badges & text", settings.highContrastLabels) { v ->
                        onUpdateSettings { it.copy(highContrastLabels = v) }
                    }
                }
            }
        }
    }
}
