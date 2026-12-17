package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object NotificationHelper {
    const val CHANNEL_MESSAGES = "together_messages"
    const val CHANNEL_CALLS = "together_calls"
    const val CHANNEL_SECURITY = "together_security"
    const val CHANNEL_SCREEN_SHARE = "together_screen_share"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(CHANNEL_MESSAGES, "Messages & Invites", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_CALLS, "Voice & Video Calls", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_SECURITY, "Security Alerts", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_SCREEN_SHARE, "Dual Screen Sharing", NotificationManager.IMPORTANCE_LOW)
        )
        mgr.createNotificationChannels(channels)
    }

    fun showLocalNotification(
        context: Context,
        channelId: String,
        id: Int,
        title: String,
        body: String,
        hidePreview: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannels(context)
        val displayBody = if (hidePreview) "New activity on TOGETHER (preview hidden)" else body
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(displayBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
