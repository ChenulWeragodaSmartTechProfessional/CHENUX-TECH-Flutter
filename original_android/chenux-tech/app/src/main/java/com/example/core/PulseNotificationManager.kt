package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PulseNotificationPrefs
import com.example.data.PulseStory
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val TAG = "PulseNotifMgr"
private const val PREFS_NAME = "pulse_notification_guard"
private const val KEY_SEEN_IDS = "seen_notif_ids"
private const val KEY_TODAY_DATE = "today_date"
private const val KEY_TODAY_COUNT = "today_count"
private const val KEY_ENABLED = "local_enabled"
private const val KEY_QUIET_ENABLED = "quiet_enabled"
private const val KEY_QUIET_START = "quiet_start"
private const val KEY_QUIET_END = "quiet_end"
private const val KEY_FREQUENCY = "frequency"
private const val KEY_BREAKING = "breaking_enabled"
private const val KEY_DIGEST = "digest_enabled"
private const val KEY_AI = "ai_enabled"
private const val KEY_LAUNCHES = "launches_enabled"
private const val KEY_EVENTS = "events_enabled"
private const val KEY_LANG = "preferred_language"
private const val KEY_CATEGORIES = "preferred_categories"
private const val KEY_HAS_LOCAL_PREFS = "has_local_prefs"
private const val KEY_SUBSCRIBED_TOPICS = "subscribed_topics"

object PulseNotificationManager {
    const val CHANNEL_BREAKING = "pulse_breaking"
    const val CHANNEL_DIGEST = "pulse_digest"
    const val CHANNEL_EVENTS = "pulse_events"
    const val CHANNEL_UPDATES = "pulse_updates"

    const val EXTRA_PULSE_STORY_ID = "pulse_story_id"
    const val EXTRA_OPEN_PULSE = "open_pulse"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(
                CHANNEL_BREAKING,
                "Breaking Tech News",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Major verified technology breakthroughs and critical security alerts."
            },
            NotificationChannel(
                CHANNEL_DIGEST,
                "Daily Tech Digest",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Once-a-day summary of verified technology news, AI, and discoveries."
            },
            NotificationChannel(
                CHANNEL_EVENTS,
                "Event & Release Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders for upcoming international tech events and product launches."
            },
            NotificationChannel(
                CHANNEL_UPDATES,
                "CHENUX TECH Pulse Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General curated updates matching your selected Pulse categories."
            }
        )
        mgr.createNotificationChannels(channels)
    }

    fun mirrorPreferencesLocally(context: Context, prefs: PulseNotificationPrefs) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putBoolean(KEY_HAS_LOCAL_PREFS, true)
            .putBoolean(KEY_ENABLED, prefs.enabled && prefs.permissionGranted)
            .putBoolean(KEY_QUIET_ENABLED, prefs.quietHoursEnabled)
            .putInt(KEY_QUIET_START, prefs.quietHoursStart.toInt().coerceIn(0, 23))
            .putInt(KEY_QUIET_END, prefs.quietHoursEnd.toInt().coerceIn(0, 23))
            .putString(KEY_FREQUENCY, prefs.frequency)
            .putBoolean(KEY_BREAKING, prefs.breakingNews)
            .putBoolean(KEY_DIGEST, prefs.dailyDigest)
            .putBoolean(KEY_AI, prefs.aiUpdates)
            .putBoolean(KEY_LAUNCHES, prefs.productLaunches)
            .putBoolean(KEY_EVENTS, prefs.eventReminders)
            .putString(KEY_LANG, if (prefs.preferredLanguage == "si") "si" else "en")
            .putStringSet(KEY_CATEGORIES, prefs.preferredCategories.toSet())
            .commit()
    }

    fun loadLocalPreferences(context: Context, userId: String): PulseNotificationPrefs {
        val appCtx = context.applicationContext
        val sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasPerm = hasNotificationPermission(appCtx)
        if (!sp.getBoolean(KEY_HAS_LOCAL_PREFS, false)) {
            return PulseNotificationPrefs(
                userId = userId,
                permissionGranted = hasPerm,
                enabled = false
            )
        }
        val savedCats = sp.getStringSet(KEY_CATEGORIES, null)?.toList()
        return PulseNotificationPrefs(
            userId = userId,
            permissionGranted = hasPerm,
            enabled = sp.getBoolean(KEY_ENABLED, false) && hasPerm,
            breakingNews = sp.getBoolean(KEY_BREAKING, true),
            dailyDigest = sp.getBoolean(KEY_DIGEST, true),
            aiUpdates = sp.getBoolean(KEY_AI, true),
            productLaunches = sp.getBoolean(KEY_LAUNCHES, true),
            eventReminders = sp.getBoolean(KEY_EVENTS, true),
            preferredCategories = if (savedCats.isNullOrEmpty()) com.example.data.PulseCatalog.categories else savedCats,
            preferredLanguage = sp.getString(KEY_LANG, "en") ?: "en",
            frequency = sp.getString(KEY_FREQUENCY, "realtime") ?: "realtime",
            quietHoursEnabled = sp.getBoolean(KEY_QUIET_ENABLED, true),
            quietHoursStart = sp.getInt(KEY_QUIET_START, 22).toLong(),
            quietHoursEnd = sp.getInt(KEY_QUIET_END, 7).toLong()
        )
    }

    fun isInsideQuietHours(enabled: Boolean, startHour: Int, endHour: Int, nowHour: Int): Boolean {
        if (!enabled) return false
        return if (startHour == endHour) {
            false
        } else if (startHour < endHour) {
            nowHour in startHour until endHour
        } else {
            nowHour >= startHour || nowHour < endHour
        }
    }

    /**
     * Checks local opt-in, permission, quiet hours, notification type toggle, duplicate ID,
     * and daily frequency cap before displaying a notification on device.
     */
    fun shouldDisplayNotification(
        context: Context,
        dedupeId: String,
        notificationType: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!sp.getBoolean(KEY_ENABLED, false)) return false

        val typeAllowed = when (notificationType.lowercase()) {
            "breaking" -> sp.getBoolean(KEY_BREAKING, true)
            "digest" -> sp.getBoolean(KEY_DIGEST, true)
            "ai" -> sp.getBoolean(KEY_AI, true)
            "release", "launch" -> sp.getBoolean(KEY_LAUNCHES, true)
            "event" -> sp.getBoolean(KEY_EVENTS, true)
            else -> true
        }
        if (!typeAllowed) return false

        val freq = sp.getString(KEY_FREQUENCY, "realtime") ?: "realtime"
        if (freq == "important_only" && notificationType.lowercase() != "breaking" && notificationType.lowercase() != "event") {
            return false
        }

        val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val quietEnabled = sp.getBoolean(KEY_QUIET_ENABLED, false)
        val quietStart = sp.getInt(KEY_QUIET_START, 22)
        val quietEnd = sp.getInt(KEY_QUIET_END, 7)
        if (isInsideQuietHours(quietEnabled, quietStart, quietEnd, nowHour)) {
            return false
        }

        val seen = sp.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (dedupeId.isNotBlank() && dedupeId in seen) {
            return false
        }

        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val storedDate = sp.getString(KEY_TODAY_DATE, "")
        val todayCount = if (storedDate == todayKey) sp.getInt(KEY_TODAY_COUNT, 0) else 0
        val maxPerDay = when (freq) {
            "daily" -> 1
            "every_4h" -> 6
            "important_only" -> 3
            else -> 12
        }
        if (todayCount >= maxPerDay) {
            return false
        }

        if (dedupeId.isNotBlank()) {
            seen.add(dedupeId)
            val trimmed = seen.toList().takeLast(200).toSet()
            sp.edit()
                .putStringSet(KEY_SEEN_IDS, trimmed)
                .putString(KEY_TODAY_DATE, todayKey)
                .putInt(KEY_TODAY_COUNT, todayCount + 1)
                .apply()
        } else {
            sp.edit()
                .putString(KEY_TODAY_DATE, todayKey)
                .putInt(KEY_TODAY_COUNT, todayCount + 1)
                .apply()
        }
        return true
    }

    fun categoryToTopic(category: String): String {
        val slug = category.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return "pulse_cat_$slug"
    }

    suspend fun fetchFcmTokenOrNull(): String? = try {
        FirebaseMessaging.getInstance().token.await()
    } catch (e: Exception) {
        Log.w(TAG, "FCM token unavailable (verify FCM setup in Firebase Console): ${e.message}")
        null
    }

    suspend fun syncTopicSubscriptions(context: Context, prefs: PulseNotificationPrefs) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previous = sp.getStringSet(KEY_SUBSCRIBED_TOPICS, emptySet())?.toSet() ?: emptySet()
        val desired = mutableSetOf<String>()

        if (prefs.enabled && prefs.permissionGranted && hasNotificationPermission(context)) {
            if (prefs.breakingNews) desired.add("pulse_breaking")
            if (prefs.dailyDigest) desired.add("pulse_digest")
            if (prefs.aiUpdates) desired.add("pulse_ai")
            if (prefs.productLaunches) desired.add("pulse_launches")
            if (prefs.eventReminders) desired.add("pulse_events")
            desired.add("pulse_lang_${if (prefs.preferredLanguage == "si") "si" else "en"}")
            prefs.preferredCategories.forEach { cat ->
                desired.add(categoryToTopic(cat))
            }
        }

        val fm = FirebaseMessaging.getInstance()
        try {
            (previous - desired).forEach { topic ->
                fm.unsubscribeFromTopic(topic).await()
            }
            (desired - previous).forEach { topic ->
                fm.subscribeToTopic(topic).await()
            }
            sp.edit().putStringSet(KEY_SUBSCRIBED_TOPICS, desired).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Topic sync deferred: ${e.message}")
        }
    }

    /**
     * Displays a real Android Pulse notification (shared by both free on-device sync/checks and FCM).
     * Always enforces OS permission, opt-in toggle, quiet hours, dedupe ID, and daily frequency cap.
     */
    fun showPulseNotification(
        context: Context,
        title: String,
        body: String,
        notifType: String,
        storyId: String,
        dedupeId: String
    ): Boolean {
        val appCtx = context.applicationContext
        ensureChannels(appCtx)
        if (title.isBlank() && body.isBlank()) return false
        if (!shouldDisplayNotification(appCtx, dedupeId, notifType)) {
            Log.d(TAG, "Suppressed notification ($dedupeId) due to permission, quiet hours, dedupe, or cap")
            return false
        }

        val channelId = when (notifType.lowercase(Locale.US)) {
            "breaking" -> CHANNEL_BREAKING
            "digest" -> CHANNEL_DIGEST
            "event" -> CHANNEL_EVENTS
            else -> CHANNEL_UPDATES
        }

        val tapIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PULSE, true)
            if (storyId.isNotBlank()) {
                putExtra(EXTRA_PULSE_STORY_ID, storyId)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            dedupeId.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appCtx, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "CHENUX TECH Pulse" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (notifType.equals("breaking", true)) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val mgr = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(dedupeId.hashCode(), notification)
        return true
    }

    /**
     * Free Spark-plan notification check when new approved stories are loaded on-device.
     * Fires at most one alert for the newest matching unseen story.
     */
    fun notifyNewestMatchingStory(
        context: Context,
        prefs: PulseNotificationPrefs,
        approvedStories: List<PulseStory>
    ): Boolean {
        if (!prefs.enabled || !prefs.permissionGranted || !hasNotificationPermission(context)) {
            return false
        }
        val candidate = approvedStories
            .asSequence()
            .filter { it.status == "approved" }
            .filter { it.category in prefs.preferredCategories || prefs.preferredCategories.isEmpty() }
            .filter { story ->
                when {
                    story.breaking -> prefs.breakingNews
                    story.storyType == "event" -> prefs.eventReminders
                    story.storyType == "release" -> prefs.productLaunches
                    story.category == "Artificial Intelligence" -> prefs.aiUpdates
                    else -> true
                }
            }
            .firstOrNull() ?: return false

        val type = when {
            candidate.breaking -> "breaking"
            candidate.storyType == "event" -> "event"
            candidate.storyType == "release" -> "release"
            else -> "update"
        }
        val summary = if (prefs.preferredLanguage == "si" && candidate.summarySi.isNotBlank()) {
            candidate.summarySi
        } else {
            candidate.summaryEn.ifBlank { candidate.title }
        }
        return showPulseNotification(
            context = context,
            title = "${candidate.sourceName}: ${candidate.title}".take(120),
            body = summary.take(220),
            notifType = type,
            storyId = candidate.id,
            dedupeId = "story_${candidate.id}"
        )
    }
}
