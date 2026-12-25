package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class PulseRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        appContext = context.applicationContext
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Pulse.")

    // --- User Notification Preferences & FCM Device Token ---
    fun observePreferences(): Flow<PulseNotificationPrefs?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid)
                .collection("notification_prefs").document("settings")
                .snapshots()
                .map { it.toObject(PulseNotificationPrefs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, "users/$uid/notification_prefs/settings", uid) }
        )
    }

    suspend fun savePreferences(prefs: PulseNotificationPrefs): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
            .collection("notification_prefs").document("settings")
        return try {
            val safeCats = prefs.preferredCategories
                .filter { it in PulseCatalog.categories }
                .distinct()
                .take(15)
            val payload = mapOf(
                "userId" to uid,
                "permissionGranted" to prefs.permissionGranted,
                "enabled" to (prefs.enabled && prefs.permissionGranted),
                "breakingNews" to prefs.breakingNews,
                "dailyDigest" to prefs.dailyDigest,
                "aiUpdates" to prefs.aiUpdates,
                "productLaunches" to prefs.productLaunches,
                "eventReminders" to prefs.eventReminders,
                "preferredCategories" to safeCats,
                "preferredLanguage" to if (prefs.preferredLanguage == "si") "si" else "en",
                "frequency" to if (prefs.frequency in listOf("realtime", "every_4h", "daily", "important_only")) prefs.frequency else "realtime",
                "quietHoursEnabled" to prefs.quietHoursEnabled,
                "quietHoursStart" to prefs.quietHoursStart.coerceIn(0L, 23L),
                "quietHoursEnd" to prefs.quietHoursEnd.coerceIn(0L, 23L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveFcmDeviceToken(
        token: String,
        notificationsEnabled: Boolean,
        preferredLanguage: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanToken = token.trim()
        if (cleanToken.length < 10) {
            return Result.failure(IllegalArgumentException("Invalid FCM token"))
        }
        val docRef = db.collection("users").document(uid)
            .collection("devices").document("android_primary")
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "fcmToken" to cleanToken.take(512),
                    "platform" to "android",
                    "notificationsEnabled" to notificationsEnabled,
                    "preferredLanguage" to if (preferredLanguage == "si") "si" else "en",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Pulse Stories, Sources, Digests, Config ---
    fun observeStories(isAdminView: Boolean = false): Flow<List<PulseStory>> = flow {
        val uid = requireUserId()
        val query = if (isAdminView) db.collection("pulse_stories")
        else db.collection("pulse_stories").whereEqualTo("status", "approved")
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PulseStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.publishedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "pulse_stories", uid) }
        )
    }

    fun observeSources(isAdminView: Boolean = false): Flow<List<PulseSource>> = flow {
        val uid = requireUserId()
        val query = if (isAdminView) db.collection("pulse_sources")
        else db.collection("pulse_sources").whereEqualTo("enabled", true)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PulseSource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "pulse_sources", uid) }
        )
    }

    fun observeDigests(isAdminView: Boolean = false): Flow<List<PulseDigest>> = flow {
        val uid = requireUserId()
        val query = if (isAdminView) db.collection("pulse_digests")
        else db.collection("pulse_digests").whereEqualTo("published", true)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PulseDigest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "pulse_digests", uid) }
        )
    }

    fun observePulseConfig(): Flow<PulseConfig?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("pulse_config").document("global").snapshots()
                .map { it.toObject(PulseConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, "pulse_config/global", uid) }
        )
    }

    fun observePulseStats(): Flow<PulseStats?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("pulse_stats").document("global").snapshots()
                .map { it.toObject(PulseStats::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, "pulse_stats/global", uid) }
        )
    }

    fun observeScheduledNotifications(): Flow<List<PulseScheduledNotification>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("pulse_scheduled_notifications").snapshots()
                .map { snap ->
                    snap.toObjects(PulseScheduledNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.scheduledForEpochMs }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "pulse_scheduled_notifications", uid) }
        )
    }

    // --- Admin Actions ---
    suspend fun moderateStory(storyId: String, newStatus: String, breaking: Boolean? = null): Result<Unit> {
        val docRef = db.collection("pulse_stories").document(storyId)
        return try {
            val safeStatus = if (newStatus in listOf("pending", "approved", "rejected")) newStatus else "pending"
            val updates = buildMap<String, Any> {
                put("status", safeStatus)
                breaking?.let { put("breaking", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val docRef = db.collection("pulse_stories").document(storyId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun seedOfficialSources(): Result<Int> {
        return try {
            var count = 0
            PulseCatalog.officialSources.forEach { tpl ->
                val ref = db.collection("pulse_sources").document(tpl.id)
                val snap = ref.get().await()
                if (!snap.exists()) {
                    ref.set(
                        mapOf(
                            "name" to tpl.name,
                            "feedUrl" to tpl.feedUrl,
                            "category" to tpl.category,
                            "enabled" to true,
                            "official" to true,
                            "lastFetchStatus" to "idle",
                            "consecutiveFailures" to 0L,
                            "lastFetchedLabel" to "Ready to sync",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    count++
                }
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pulse_sources")
            Result.failure(e)
        }
    }

    suspend fun saveSource(
        sourceId: String?,
        name: String,
        feedUrl: String,
        category: String,
        enabled: Boolean,
        official: Boolean
    ): Result<Unit> {
        val cleanUrl = feedUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Feed URL must use HTTPS."))
        }
        val safeCat = if (category in PulseCatalog.categories) category else "Software"
        val docRef = if (sourceId.isNullOrBlank()) db.collection("pulse_sources").document()
        else db.collection("pulse_sources").document(sourceId)
        return try {
            val payload = mapOf(
                "name" to name.trim().take(100),
                "feedUrl" to cleanUrl.take(600),
                "category" to safeCat,
                "enabled" to enabled,
                "official" to official,
                "lastFetchStatus" to "idle",
                "consecutiveFailures" to 0L,
                "lastFetchedLabel" to "Updated by admin",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSourceEnabled(sourceId: String, enabled: Boolean, resetFailures: Boolean = false): Result<Unit> {
        val docRef = db.collection("pulse_sources").document(sourceId)
        return try {
            val updates = buildMap<String, Any> {
                put("enabled", enabled)
                if (resetFailures) {
                    put("consecutiveFailures", 0L)
                    put("lastFetchStatus", "idle")
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun schedulePulseNotification(
        title: String,
        message: String,
        category: String,
        notificationType: String,
        targetLanguage: String,
        storyId: String,
        scheduledForLabel: String,
        scheduledForEpochMs: Long
    ): Result<Unit> {
        val docRef = db.collection("pulse_scheduled_notifications").document()
        return try {
            val safeType = if (notificationType in listOf("breaking", "digest", "event", "announcement")) notificationType else "announcement"
            val safeLang = if (targetLanguage in listOf("all", "en", "si")) targetLanguage else "all"
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(500),
                    "category" to category.trim().ifEmpty { "Artificial Intelligence" }.take(60),
                    "notificationType" to safeType,
                    "targetLanguage" to safeLang,
                    "storyId" to storyId.trim().take(120),
                    "status" to "scheduled",
                    "scheduledForLabel" to scheduledForLabel.trim().ifEmpty { "Queued" }.take(80),
                    "scheduledForEpochMs" to scheduledForEpochMs.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelScheduledNotification(notifId: String): Result<Unit> {
        val docRef = db.collection("pulse_scheduled_notifications").document(notifId)
        return try {
            docRef.update(
                mapOf(
                    "status" to "cancelled",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun savePulseConfig(config: PulseConfig): Result<Unit> {
        val docRef = db.collection("pulse_config").document("global")
        return try {
            val safeCats = config.enabledCategories.filter { it in PulseCatalog.categories }.distinct()
            docRef.set(
                mapOf(
                    "autoCollectEnabled" to config.autoCollectEnabled,
                    "collectIntervalHours" to config.collectIntervalHours.coerceIn(1L, 24L),
                    "autoApproveStories" to config.autoApproveStories,
                    "maxNotificationsPerDay" to config.maxNotificationsPerDay.coerceIn(1L, 20L),
                    "enabledCategories" to safeCats,
                    "digestHourUtc" to config.digestHourUtc.coerceIn(0L, 23L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Saves a verified RSS story if its SHA-256 deduplication ID does not already exist.
     * Returns true if inserted, false if skipped as duplicate.
     */
    suspend fun saveStoryIfAbsent(
        title: String,
        summaryEn: String,
        summarySi: String,
        sourceName: String,
        sourceUrl: String,
        imageUrl: String,
        category: String,
        storyType: String,
        breaking: Boolean,
        status: String,
        publishedDateLabel: String,
        publishedEpochMs: Long
    ): Result<Boolean> {
        val cleanUrl = sourceUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Source URL must use HTTPS."))
        }
        val hash = sha256Hex("${cleanUrl.lowercase()}|${title.trim().lowercase()}")
        val docRef = db.collection("pulse_stories").document("ps_${hash.take(24)}")
        return try {
            if (docRef.get().await().exists()) {
                return Result.success(false)
            }
            val safeCat = if (category in PulseCatalog.categories) category else "Software"
            val safeType = if (storyType in listOf("news", "release", "event", "discovery")) storyType else "news"
            val safeStatus = if (status in listOf("pending", "approved", "rejected")) status else "pending"
            val safeImg = if (imageUrl.startsWith("https://")) imageUrl.take(600) else ""
            val pubTs = Timestamp(java.util.Date(publishedEpochMs.coerceAtMost(System.currentTimeMillis())))
            docRef.set(
                mapOf(
                    "title" to title.trim().take(220),
                    "summaryEn" to summaryEn.trim().take(1200),
                    "summarySi" to summarySi.trim().take(1600),
                    "sourceName" to sourceName.trim().take(80),
                    "sourceUrl" to cleanUrl.take(600),
                    "imageUrl" to safeImg,
                    "category" to safeCat,
                    "storyType" to safeType,
                    "breaking" to breaking,
                    "status" to safeStatus,
                    "publishedDateLabel" to publishedDateLabel.take(60),
                    "eventDateLabel" to if (safeType == "event") publishedDateLabel.take(60) else "",
                    "dedupeHash" to hash,
                    "publishedAt" to pubTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSourceFetchState(
        sourceId: String,
        ok: Boolean,
        previousFailures: Long,
        label: String
    ): Result<Unit> {
        val docRef = db.collection("pulse_sources").document(sourceId)
        return try {
            val nextFailures = if (ok) 0L else (previousFailures + 1L).coerceAtMost(1000L)
            val autoDisable = !ok && nextFailures >= 5L
            val updates = buildMap<String, Any> {
                put("lastFetchStatus", if (ok) "ok" else "error")
                put("consecutiveFailures", nextFailures)
                if (autoDisable) put("enabled", false)
                put("lastFetchedLabel", (if (autoDisable) "Auto-disabled ($label)" else label).take(80))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveDigest(
        dateLabel: String,
        headlineEn: String,
        headlineSi: String,
        summaryEn: String,
        summarySi: String,
        topStoryIds: List<String>,
        productReleaseIds: List<String>,
        upcomingEventIds: List<String>,
        aiUpdateIds: List<String>,
        discoveryIds: List<String>
    ): Result<Unit> {
        val docId = "digest_${dateLabel.replace("-", "").take(16)}"
        val docRef = db.collection("pulse_digests").document(docId)
        return try {
            docRef.set(
                mapOf(
                    "dateLabel" to dateLabel.take(40),
                    "headlineEn" to headlineEn.trim().take(200),
                    "headlineSi" to headlineSi.trim().take(240),
                    "summaryEn" to summaryEn.trim().take(3000),
                    "summarySi" to summarySi.trim().take(4000),
                    "topStoryIds" to topStoryIds.take(10),
                    "productReleaseIds" to productReleaseIds.take(20),
                    "upcomingEventIds" to upcomingEventIds.take(20),
                    "aiUpdateIds" to aiUpdateIds.take(20),
                    "discoveryIds" to discoveryIds.take(20),
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recomputeAndSaveStats(lastCollectedLabel: String): Result<Unit> {
        val statsRef = db.collection("pulse_stats").document("global")
        return try {
            val storiesSnap = db.collection("pulse_stories").get().await()
            val sourcesSnap = db.collection("pulse_sources").get().await()
            val schedSnap = db.collection("pulse_scheduled_notifications")
                .whereEqualTo("status", "scheduled").get().await()
            val existing = statsRef.get().await()
            val prevSent = existing.getLong("notificationsSent") ?: 0L
            val prevSubs = existing.getLong("subscribersCount") ?: 0L

            var pending = 0L
            var approved = 0L
            var rejected = 0L
            storiesSnap.documents.forEach { d ->
                when (d.getString("status")) {
                    "approved" -> approved++
                    "rejected" -> rejected++
                    else -> pending++
                }
            }
            var activeSrc = 0L
            var disabledSrc = 0L
            sourcesSnap.documents.forEach { d ->
                if (d.getBoolean("enabled") == true) activeSrc++ else disabledSrc++
            }
            statsRef.set(
                mapOf(
                    "pendingStories" to pending,
                    "approvedStories" to approved,
                    "rejectedStories" to rejected,
                    "activeSources" to activeSrc,
                    "disabledSources" to disabledSrc,
                    "notificationsSent" to prevSent,
                    "scheduledNotifications" to schedSnap.size().toLong(),
                    "subscribersCount" to prevSubs,
                    "lastCollectedLabel" to lastCollectedLabel.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, statsRef.path)
            Result.failure(e)
        }
    }


    private suspend fun logFlowError(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
        throw error
    }

    companion object {
        fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
