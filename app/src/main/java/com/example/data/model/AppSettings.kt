package com.example.data.model

import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.ThemeMode

enum class ChatWallpaperPreset(val label: String) {
    MIDNIGHT_AURORA("Midnight Aurora"),
    OBSIDIAN_GRID("Obsidian Grid"),
    TEAL_COSMOS("Teal Cosmos"),
    MINIMAL_SLATE("Minimal Slate"),
    ROYAL_VELVET("Royal Velvet")
}

enum class BubbleStylePreset(val label: String) {
    ROUNDED_MODERN("Modern Rounded"),
    CHAMFERED_TECH("Futuristic Chamfer"),
    PILL_SOFT("Soft Pill"),
    CLASSIC_TAIL("Classic Tail")
}

enum class BubbleColorPreset(val label: String, val hex: Long) {
    VIOLET("Electric Violet", 0xFF6D28D9),
    TEAL("Luminous Teal", 0xFF0F766E),
    INDIGO("Deep Indigo", 0xFF3730A3),
    SLATE("Obsidian Slate", 0xFF1E293B),
    CRIMSON("Velvet Rose", 0xFF9F1239),
    EMERALD("Emerald", 0xFF065F46)
}

enum class PrivacyVisibility(val label: String, val wireValue: String) {
    EVERYONE("Everyone", "everyone"),
    CONTACTS("My Contacts", "contacts"),
    NOBODY("Nobody", "nobody");

    companion object {
        fun fromWire(value: String): PrivacyVisibility =
            entries.firstOrNull { it.wireValue == value } ?: EVERYONE
    }
}

data class TogetherSettings(
    // B. Privacy & Read Receipt Controls
    val showBlueTicks: Boolean = true,
    val showDeliveredIndicators: Boolean = true,
    val showLastSeen: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val showTypingIndicators: Boolean = true,
    val showRecordingIndicators: Boolean = true,
    val discoverableBySearch: Boolean = true,
    val profilePhotoVisibility: PrivacyVisibility = PrivacyVisibility.EVERYONE,
    val aboutVisibility: PrivacyVisibility = PrivacyVisibility.EVERYONE,
    val groupInvitePolicy: PrivacyVisibility = PrivacyVisibility.EVERYONE,
    val hideNotificationPreviews: Boolean = false,
    val screenshotProtection: Boolean = false,
    val privacyAlerts: Boolean = true,
    val defaultDisappearingSeconds: Long = 0L,

    // WhatsApp Plus-inspired & Advanced Features
    val antiDeleteMessages: Boolean = true,
    val antiDeleteStatuses: Boolean = true,
    val autoReplyEnabled: Boolean = false,
    val autoReplyText: String = "Hey! I'm away right now and will reply on TOGETHER shortly.",
    val chatWallpaper: ChatWallpaperPreset = ChatWallpaperPreset.MIDNIGHT_AURORA,
    val bubbleStyle: BubbleStylePreset = BubbleStylePreset.ROUNDED_MODERN,
    val outgoingBubbleColor: BubbleColorPreset = BubbleColorPreset.VIOLET,
    val incomingBubbleColor: BubbleColorPreset = BubbleColorPreset.SLATE,

    // C. Security Settings
    val biometricAppLock: Boolean = false,
    val securityAlertsEnabled: Boolean = true,

    // D. Chat Settings
    val enterToSend: Boolean = false,
    val autoPlayVoiceMessages: Boolean = true,
    val aiPrivacyBannerAcknowledged: Boolean = false,
    val aiDefaultSummarize: Boolean = true,

    // E. Notification Settings
    val privateMessageNotifications: Boolean = true,
    val groupNotifications: Boolean = true,
    val voiceCallNotifications: Boolean = true,
    val videoCallNotifications: Boolean = true,
    val aiResponseNotifications: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val notificationSound: String = "Aurora Chime",

    // F. Appearance Settings
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.AURORA_VIOLET,
    val fontOption: AppFontOption = AppFontOption.MODERN_SANS,
    val fontScale: Float = 1.0f,

    // G. Storage & Data Settings
    val autoDownloadWifi: Boolean = true,
    val autoDownloadMobileData: Boolean = false,
    val dataSaverMode: Boolean = false,

    // H. Language & Accessibility
    val languageCode: String = "English (Global)",
    val reducedAnimations: Boolean = false,
    val highContrastLabels: Boolean = false
)
