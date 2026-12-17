package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BubbleColorPreset
import com.example.data.model.BubbleStylePreset
import com.example.data.model.ChatWallpaperPreset
import com.example.data.model.PrivacyVisibility
import com.example.data.model.TogetherSettings
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "together_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SHOW_BLUE_TICKS = booleanPreferencesKey("show_blue_ticks")
        val SHOW_DELIVERED = booleanPreferencesKey("show_delivered")
        val SHOW_LAST_SEEN = booleanPreferencesKey("show_last_seen")
        val SHOW_ONLINE = booleanPreferencesKey("show_online")
        val SHOW_TYPING = booleanPreferencesKey("show_typing")
        val SHOW_RECORDING = booleanPreferencesKey("show_recording")
        val DISCOVERABLE = booleanPreferencesKey("discoverable")
        val PHOTO_VISIBILITY = stringPreferencesKey("photo_visibility")
        val ABOUT_VISIBILITY = stringPreferencesKey("about_visibility")
        val GROUP_POLICY = stringPreferencesKey("group_policy")
        val HIDE_PREVIEWS = booleanPreferencesKey("hide_previews")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val PRIVACY_ALERTS = booleanPreferencesKey("privacy_alerts")
        val DISAPPEARING_SEC = longPreferencesKey("disappearing_sec")

        val ANTI_DELETE_MSG = booleanPreferencesKey("anti_delete_msg")
        val ANTI_DELETE_STATUS = booleanPreferencesKey("anti_delete_status")
        val AUTO_REPLY_ENABLED = booleanPreferencesKey("auto_reply_enabled")
        val AUTO_REPLY_TEXT = stringPreferencesKey("auto_reply_text")
        val CHAT_WALLPAPER = stringPreferencesKey("chat_wallpaper")
        val BUBBLE_STYLE = stringPreferencesKey("bubble_style")
        val OUTGOING_COLOR = stringPreferencesKey("outgoing_color")
        val INCOMING_COLOR = stringPreferencesKey("incoming_color")

        val BIOMETRIC_APP_LOCK = booleanPreferencesKey("biometric_app_lock")
        val SECURITY_ALERTS = booleanPreferencesKey("security_alerts")

        val ENTER_TO_SEND = booleanPreferencesKey("enter_to_send")
        val AUTO_PLAY_VOICE = booleanPreferencesKey("auto_play_voice")
        val AI_BANNER_ACK = booleanPreferencesKey("ai_banner_ack")
        val AI_DEFAULT_SUMMARIZE = booleanPreferencesKey("ai_default_summarize")

        val NOTIF_PRIVATE = booleanPreferencesKey("notif_private")
        val NOTIF_GROUP = booleanPreferencesKey("notif_group")
        val NOTIF_VOICE_CALL = booleanPreferencesKey("notif_voice_call")
        val NOTIF_VIDEO_CALL = booleanPreferencesKey("notif_video_call")
        val NOTIF_AI = booleanPreferencesKey("notif_ai")
        val VIBRATION = booleanPreferencesKey("vibration")
        val NOTIF_SOUND = stringPreferencesKey("notif_sound")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val FONT_OPTION = stringPreferencesKey("font_option")
        val FONT_SCALE = floatPreferencesKey("font_scale")

        val AUTO_DOWNLOAD_WIFI = booleanPreferencesKey("auto_download_wifi")
        val AUTO_DOWNLOAD_MOBILE = booleanPreferencesKey("auto_download_mobile")
        val DATA_SAVER = booleanPreferencesKey("data_saver")

        val LANGUAGE = stringPreferencesKey("language")
        val REDUCED_ANIMATIONS = booleanPreferencesKey("reduced_animations")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
    }

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = done }
    }

    val settingsFlow: Flow<TogetherSettings> = context.dataStore.data.map { p ->
        TogetherSettings(
            showBlueTicks = p[Keys.SHOW_BLUE_TICKS] ?: true,
            showDeliveredIndicators = p[Keys.SHOW_DELIVERED] ?: true,
            showLastSeen = p[Keys.SHOW_LAST_SEEN] ?: true,
            showOnlineStatus = p[Keys.SHOW_ONLINE] ?: true,
            showTypingIndicators = p[Keys.SHOW_TYPING] ?: true,
            showRecordingIndicators = p[Keys.SHOW_RECORDING] ?: true,
            discoverableBySearch = p[Keys.DISCOVERABLE] ?: true,
            profilePhotoVisibility = PrivacyVisibility.fromWire(p[Keys.PHOTO_VISIBILITY] ?: "everyone"),
            aboutVisibility = PrivacyVisibility.fromWire(p[Keys.ABOUT_VISIBILITY] ?: "everyone"),
            groupInvitePolicy = PrivacyVisibility.fromWire(p[Keys.GROUP_POLICY] ?: "everyone"),
            hideNotificationPreviews = p[Keys.HIDE_PREVIEWS] ?: false,
            screenshotProtection = p[Keys.SCREENSHOT_PROTECTION] ?: false,
            privacyAlerts = p[Keys.PRIVACY_ALERTS] ?: true,
            defaultDisappearingSeconds = p[Keys.DISAPPEARING_SEC] ?: 0L,
            antiDeleteMessages = p[Keys.ANTI_DELETE_MSG] ?: true,
            antiDeleteStatuses = p[Keys.ANTI_DELETE_STATUS] ?: true,
            autoReplyEnabled = p[Keys.AUTO_REPLY_ENABLED] ?: false,
            autoReplyText = p[Keys.AUTO_REPLY_TEXT]
                ?: "Hey! I'm away right now and will reply on TOGETHER shortly.",
            chatWallpaper = enumOrDefault(p[Keys.CHAT_WALLPAPER], ChatWallpaperPreset.MIDNIGHT_AURORA),
            bubbleStyle = enumOrDefault(p[Keys.BUBBLE_STYLE], BubbleStylePreset.ROUNDED_MODERN),
            outgoingBubbleColor = enumOrDefault(p[Keys.OUTGOING_COLOR], BubbleColorPreset.VIOLET),
            incomingBubbleColor = enumOrDefault(p[Keys.INCOMING_COLOR], BubbleColorPreset.SLATE),
            biometricAppLock = p[Keys.BIOMETRIC_APP_LOCK] ?: false,
            securityAlertsEnabled = p[Keys.SECURITY_ALERTS] ?: true,
            enterToSend = p[Keys.ENTER_TO_SEND] ?: false,
            autoPlayVoiceMessages = p[Keys.AUTO_PLAY_VOICE] ?: true,
            aiPrivacyBannerAcknowledged = p[Keys.AI_BANNER_ACK] ?: false,
            aiDefaultSummarize = p[Keys.AI_DEFAULT_SUMMARIZE] ?: true,
            privateMessageNotifications = p[Keys.NOTIF_PRIVATE] ?: true,
            groupNotifications = p[Keys.NOTIF_GROUP] ?: true,
            voiceCallNotifications = p[Keys.NOTIF_VOICE_CALL] ?: true,
            videoCallNotifications = p[Keys.NOTIF_VIDEO_CALL] ?: true,
            aiResponseNotifications = p[Keys.NOTIF_AI] ?: true,
            vibrationEnabled = p[Keys.VIBRATION] ?: true,
            notificationSound = p[Keys.NOTIF_SOUND] ?: "Aurora Chime",
            themeMode = enumOrDefault(p[Keys.THEME_MODE], ThemeMode.DARK),
            accentPreset = enumOrDefault(p[Keys.ACCENT_PRESET], AccentPreset.AURORA_VIOLET),
            fontOption = enumOrDefault(p[Keys.FONT_OPTION], AppFontOption.MODERN_SANS),
            fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
            autoDownloadWifi = p[Keys.AUTO_DOWNLOAD_WIFI] ?: true,
            autoDownloadMobileData = p[Keys.AUTO_DOWNLOAD_MOBILE] ?: false,
            dataSaverMode = p[Keys.DATA_SAVER] ?: false,
            languageCode = p[Keys.LANGUAGE] ?: "English (Global)",
            reducedAnimations = p[Keys.REDUCED_ANIMATIONS] ?: false,
            highContrastLabels = p[Keys.HIGH_CONTRAST] ?: false
        )
    }

    suspend fun updateSettings(transform: (TogetherSettings) -> TogetherSettings) {
        context.dataStore.edit { prefs ->
            val current = TogetherSettings(
                showBlueTicks = prefs[Keys.SHOW_BLUE_TICKS] ?: true,
                showDeliveredIndicators = prefs[Keys.SHOW_DELIVERED] ?: true,
                showLastSeen = prefs[Keys.SHOW_LAST_SEEN] ?: true,
                showOnlineStatus = prefs[Keys.SHOW_ONLINE] ?: true,
                showTypingIndicators = prefs[Keys.SHOW_TYPING] ?: true,
                showRecordingIndicators = prefs[Keys.SHOW_RECORDING] ?: true,
                discoverableBySearch = prefs[Keys.DISCOVERABLE] ?: true,
                profilePhotoVisibility = PrivacyVisibility.fromWire(prefs[Keys.PHOTO_VISIBILITY] ?: "everyone"),
                aboutVisibility = PrivacyVisibility.fromWire(prefs[Keys.ABOUT_VISIBILITY] ?: "everyone"),
                groupInvitePolicy = PrivacyVisibility.fromWire(prefs[Keys.GROUP_POLICY] ?: "everyone"),
                hideNotificationPreviews = prefs[Keys.HIDE_PREVIEWS] ?: false,
                screenshotProtection = prefs[Keys.SCREENSHOT_PROTECTION] ?: false,
                privacyAlerts = prefs[Keys.PRIVACY_ALERTS] ?: true,
                defaultDisappearingSeconds = prefs[Keys.DISAPPEARING_SEC] ?: 0L,
                antiDeleteMessages = prefs[Keys.ANTI_DELETE_MSG] ?: true,
                antiDeleteStatuses = prefs[Keys.ANTI_DELETE_STATUS] ?: true,
                autoReplyEnabled = prefs[Keys.AUTO_REPLY_ENABLED] ?: false,
                autoReplyText = prefs[Keys.AUTO_REPLY_TEXT]
                    ?: "Hey! I'm away right now and will reply on TOGETHER shortly.",
                chatWallpaper = enumOrDefault(prefs[Keys.CHAT_WALLPAPER], ChatWallpaperPreset.MIDNIGHT_AURORA),
                bubbleStyle = enumOrDefault(prefs[Keys.BUBBLE_STYLE], BubbleStylePreset.ROUNDED_MODERN),
                outgoingBubbleColor = enumOrDefault(prefs[Keys.OUTGOING_COLOR], BubbleColorPreset.VIOLET),
                incomingBubbleColor = enumOrDefault(prefs[Keys.INCOMING_COLOR], BubbleColorPreset.SLATE),
                biometricAppLock = prefs[Keys.BIOMETRIC_APP_LOCK] ?: false,
                securityAlertsEnabled = prefs[Keys.SECURITY_ALERTS] ?: true,
                enterToSend = prefs[Keys.ENTER_TO_SEND] ?: false,
                autoPlayVoiceMessages = prefs[Keys.AUTO_PLAY_VOICE] ?: true,
                aiPrivacyBannerAcknowledged = prefs[Keys.AI_BANNER_ACK] ?: false,
                aiDefaultSummarize = prefs[Keys.AI_DEFAULT_SUMMARIZE] ?: true,
                privateMessageNotifications = prefs[Keys.NOTIF_PRIVATE] ?: true,
                groupNotifications = prefs[Keys.NOTIF_GROUP] ?: true,
                voiceCallNotifications = prefs[Keys.NOTIF_VOICE_CALL] ?: true,
                videoCallNotifications = prefs[Keys.NOTIF_VIDEO_CALL] ?: true,
                aiResponseNotifications = prefs[Keys.NOTIF_AI] ?: true,
                vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
                notificationSound = prefs[Keys.NOTIF_SOUND] ?: "Aurora Chime",
                themeMode = enumOrDefault(prefs[Keys.THEME_MODE], ThemeMode.DARK),
                accentPreset = enumOrDefault(prefs[Keys.ACCENT_PRESET], AccentPreset.AURORA_VIOLET),
                fontOption = enumOrDefault(prefs[Keys.FONT_OPTION], AppFontOption.MODERN_SANS),
                fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
                autoDownloadWifi = prefs[Keys.AUTO_DOWNLOAD_WIFI] ?: true,
                autoDownloadMobileData = prefs[Keys.AUTO_DOWNLOAD_MOBILE] ?: false,
                dataSaverMode = prefs[Keys.DATA_SAVER] ?: false,
                languageCode = prefs[Keys.LANGUAGE] ?: "English (Global)",
                reducedAnimations = prefs[Keys.REDUCED_ANIMATIONS] ?: false,
                highContrastLabels = prefs[Keys.HIGH_CONTRAST] ?: false
            )
            val next = transform(current)
            prefs[Keys.SHOW_BLUE_TICKS] = next.showBlueTicks
            prefs[Keys.SHOW_DELIVERED] = next.showDeliveredIndicators
            prefs[Keys.SHOW_LAST_SEEN] = next.showLastSeen
            prefs[Keys.SHOW_ONLINE] = next.showOnlineStatus
            prefs[Keys.SHOW_TYPING] = next.showTypingIndicators
            prefs[Keys.SHOW_RECORDING] = next.showRecordingIndicators
            prefs[Keys.DISCOVERABLE] = next.discoverableBySearch
            prefs[Keys.PHOTO_VISIBILITY] = next.profilePhotoVisibility.wireValue
            prefs[Keys.ABOUT_VISIBILITY] = next.aboutVisibility.wireValue
            prefs[Keys.GROUP_POLICY] = next.groupInvitePolicy.wireValue
            prefs[Keys.HIDE_PREVIEWS] = next.hideNotificationPreviews
            prefs[Keys.SCREENSHOT_PROTECTION] = next.screenshotProtection
            prefs[Keys.PRIVACY_ALERTS] = next.privacyAlerts
            prefs[Keys.DISAPPEARING_SEC] = next.defaultDisappearingSeconds
            prefs[Keys.ANTI_DELETE_MSG] = next.antiDeleteMessages
            prefs[Keys.ANTI_DELETE_STATUS] = next.antiDeleteStatuses
            prefs[Keys.AUTO_REPLY_ENABLED] = next.autoReplyEnabled
            prefs[Keys.AUTO_REPLY_TEXT] = next.autoReplyText
            prefs[Keys.CHAT_WALLPAPER] = next.chatWallpaper.name
            prefs[Keys.BUBBLE_STYLE] = next.bubbleStyle.name
            prefs[Keys.OUTGOING_COLOR] = next.outgoingBubbleColor.name
            prefs[Keys.INCOMING_COLOR] = next.incomingBubbleColor.name
            prefs[Keys.BIOMETRIC_APP_LOCK] = next.biometricAppLock
            prefs[Keys.SECURITY_ALERTS] = next.securityAlertsEnabled
            prefs[Keys.ENTER_TO_SEND] = next.enterToSend
            prefs[Keys.AUTO_PLAY_VOICE] = next.autoPlayVoiceMessages
            prefs[Keys.AI_BANNER_ACK] = next.aiPrivacyBannerAcknowledged
            prefs[Keys.AI_DEFAULT_SUMMARIZE] = next.aiDefaultSummarize
            prefs[Keys.NOTIF_PRIVATE] = next.privateMessageNotifications
            prefs[Keys.NOTIF_GROUP] = next.groupNotifications
            prefs[Keys.NOTIF_VOICE_CALL] = next.voiceCallNotifications
            prefs[Keys.NOTIF_VIDEO_CALL] = next.videoCallNotifications
            prefs[Keys.NOTIF_AI] = next.aiResponseNotifications
            prefs[Keys.VIBRATION] = next.vibrationEnabled
            prefs[Keys.NOTIF_SOUND] = next.notificationSound
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.ACCENT_PRESET] = next.accentPreset.name
            prefs[Keys.FONT_OPTION] = next.fontOption.name
            prefs[Keys.FONT_SCALE] = next.fontScale
            prefs[Keys.AUTO_DOWNLOAD_WIFI] = next.autoDownloadWifi
            prefs[Keys.AUTO_DOWNLOAD_MOBILE] = next.autoDownloadMobileData
            prefs[Keys.DATA_SAVER] = next.dataSaverMode
            prefs[Keys.LANGUAGE] = next.languageCode
            prefs[Keys.REDUCED_ANIMATIONS] = next.reducedAnimations
            prefs[Keys.HIGH_CONTRAST] = next.highContrastLabels
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw == null) return default
        return enumValues<T>().firstOrNull { it.name == raw } ?: default
    }
}
