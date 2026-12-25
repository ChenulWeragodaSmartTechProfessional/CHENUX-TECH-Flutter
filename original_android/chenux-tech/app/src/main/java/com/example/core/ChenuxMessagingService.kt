package com.example.core

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PulseRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "ChenuxFCM"

class ChenuxMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "Received refreshed FCM token")
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (!PulseNotificationManager.hasNotificationPermission(applicationContext)) return
        serviceScope.launch {
            try {
                val repo = PulseRepository(applicationContext)
                repo.saveFcmDeviceToken(token = token, notificationsEnabled = true, preferredLanguage = "en")
            } catch (e: Exception) {
                Log.w(TAG, "Failed saving refreshed FCM token for $uid: ${e.message}")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val title = message.notification?.title ?: data["title"].orEmpty()
        val body = message.notification?.body ?: data["body"].orEmpty()
        val notifType = data["notification_type"] ?: data["type"] ?: "update"
        val storyId = data["pulse_story_id"] ?: data["storyId"].orEmpty()
        val dedupeId = data["notif_id"] ?: data["notificationId"]
            ?: storyId.ifBlank { "${title}_${body}".hashCode().toString() }

        PulseNotificationManager.showPulseNotification(
            context = applicationContext,
            title = title,
            body = body,
            notifType = notifType,
            storyId = storyId,
            dedupeId = dedupeId
        )
    }
}
