package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PulseNotificationManager
import com.example.core.unwrapFirestoreMessage
import com.example.data.ChenuxAiRepository
import com.example.data.PulseConfig
import com.example.data.PulseDigest
import com.example.data.PulseFreeRssSyncer
import com.example.data.PulseNotificationPrefs
import com.example.data.PulseRepository
import com.example.data.PulseScheduledNotification
import com.example.data.PulseSource
import com.example.data.PulseStats
import com.example.data.PulseStory
import com.example.data.CuratedContent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "PulseViewModel"

class PulseViewModel(
    private val repository: PulseRepository,
    private val appContext: Context,
    private val aiRepository: ChenuxAiRepository = ChenuxAiRepository()
) : ViewModel() {

    private val currentUser = Firebase.auth.currentUser
    val userId: String = currentUser?.uid.orEmpty()
    val isAdminUser: Boolean = currentUser?.email == CuratedContent.ADMIN_EMAIL && currentUser.isEmailVerified

    private val _banner = MutableStateFlow<String?>(null)
    val banner: StateFlow<String?> = _banner.asStateFlow()

    fun clearBanner() {
        _banner.value = null
    }

    private val _fcmTokenStatus = MutableStateFlow("Not synced")
    val fcmTokenStatus: StateFlow<String> = _fcmTokenStatus.asStateFlow()

    private val _liveDigestText = MutableStateFlow<String?>(null)
    val liveDigestText: StateFlow<String?> = _liveDigestText.asStateFlow()

    private val _isSummarizing = MutableStateFlow(false)
    val isSummarizing: StateFlow<Boolean> = _isSummarizing.asStateFlow()

    private val _isSyncingFeeds = MutableStateFlow(false)
    val isSyncingFeeds: StateFlow<Boolean> = _isSyncingFeeds.asStateFlow()

    private val _syncProgressText = MutableStateFlow<String?>(null)
    val syncProgressText: StateFlow<String?> = _syncProgressText.asStateFlow()

    private val _optimisticPrefs = MutableStateFlow(
        PulseNotificationManager.loadLocalPreferences(appContext, userId)
    )
    val preferences: StateFlow<PulseNotificationPrefs> = _optimisticPrefs.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observePreferences()
                .catch { e -> handleStreamError(e, "pulse_prefs") }
                .collect { loaded ->
                    if (loaded != null) {
                        val hasPerm = PulseNotificationManager.hasNotificationPermission(appContext)
                        val synced = loaded.copy(
                            permissionGranted = hasPerm,
                            enabled = loaded.enabled && hasPerm
                        )
                        PulseNotificationManager.mirrorPreferencesLocally(appContext, synced)
                        _optimisticPrefs.value = synced
                    }
                }
        }
    }

    val stories: StateFlow<List<PulseStory>> = repository.observeStories(isAdminView = isAdminUser)
        .catch { e -> handleStreamError(e, "pulse_stories"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sources: StateFlow<List<PulseSource>> = repository.observeSources(isAdminView = isAdminUser)
        .catch { e -> handleStreamError(e, "pulse_sources"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val digests: StateFlow<List<PulseDigest>> = repository.observeDigests(isAdminView = isAdminUser)
        .catch { e -> handleStreamError(e, "pulse_digests"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pulseConfig: StateFlow<PulseConfig> = repository.observePulseConfig()
        .catch { e -> handleStreamError(e, "pulse_config"); emit(null) }
        .map { it ?: PulseConfig() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PulseConfig())

    val pulseStats: StateFlow<PulseStats> = if (isAdminUser) {
        repository.observePulseStats()
            .catch { e -> handleStreamError(e, "pulse_stats"); emit(null) }
            .map { it ?: PulseStats() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PulseStats())
    } else MutableStateFlow(PulseStats())

    val scheduledNotifications: StateFlow<List<PulseScheduledNotification>> = if (isAdminUser) {
        repository.observeScheduledNotifications()
            .catch { e -> handleStreamError(e, "pulse_scheduled"); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else MutableStateFlow(emptyList())

    private fun handleStreamError(error: Throwable, tag: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.e(TAG, "Stream error on $tag: ${error.unwrapFirestoreMessage("Unknown error")}", fsError ?: error)
    }

    fun savePreferences(updated: PulseNotificationPrefs, silent: Boolean = false) {
        viewModelScope.launch {
            val hasPerm = PulseNotificationManager.hasNotificationPermission(appContext)
            val safe = updated.copy(
                userId = userId,
                permissionGranted = hasPerm,
                enabled = updated.enabled && hasPerm
            )
            _optimisticPrefs.value = safe
            PulseNotificationManager.mirrorPreferencesLocally(appContext, safe)
            val res = repository.savePreferences(safe)
            if (res.isSuccess) {
                PulseNotificationManager.syncTopicSubscriptions(appContext, safe)
                if (safe.enabled && hasPerm) {
                    val token = PulseNotificationManager.fetchFcmTokenOrNull()
                    if (token != null) {
                        val tr = repository.saveFcmDeviceToken(token, true, safe.preferredLanguage)
                        _fcmTokenStatus.value = if (tr.isSuccess) "Active & synced" else "Sync pending"
                    } else {
                        _fcmTokenStatus.value = "FCM setup required in Firebase Console"
                    }
                } else {
                    _fcmTokenStatus.value = if (hasPerm) "Paused by user" else "Permission required"
                }
                if (!silent) _banner.value = "Pulse notification preferences saved"
            } else {
                _banner.value = res.exceptionOrNull()?.unwrapFirestoreMessage("Could not save preferences")
            }
        }
    }

    fun refreshFcmToken() {
        viewModelScope.launch {
            val hasPerm = PulseNotificationManager.hasNotificationPermission(appContext)
            if (!hasPerm) {
                _fcmTokenStatus.value = "Permission required"
                _banner.value = "Grant notification permission before registering for push alerts."
                return@launch
            }
            val token = PulseNotificationManager.fetchFcmTokenOrNull()
            if (token != null) {
                val lang = preferences.value.preferredLanguage
                val res = repository.saveFcmDeviceToken(token, preferences.value.enabled, lang)
                _fcmTokenStatus.value = if (res.isSuccess) "Active & synced" else "Sync failed"
                _banner.value = if (res.isSuccess) "FCM device token registered" else res.exceptionOrNull()?.message
            } else {
                _fcmTokenStatus.value = "FCM setup required in Firebase Console"
                _banner.value = "FCM token unavailable until Cloud Messaging is enabled in Firebase Console."
            }
        }
    }

    /**
     * Generates an on-demand bilingual brief strictly summarizing real approved Firestore stories.
     * Never fabricates news, dates, or events when the approved story list is empty.
     */
    fun generateBriefFromRealStories(languageCode: String) {
        val approved = stories.value.filter { it.status == "approved" }.take(8)
        if (approved.isEmpty()) {
            _liveDigestText.value = null
            _banner.value = "No verified stories are available yet to summarize."
            return
        }
        viewModelScope.launch {
            _isSummarizing.value = true
            try {
                val contextText = approved.joinToString("\n") { s ->
                    "- [${s.category}] ${s.title} (${s.sourceName}): ${s.summaryEn.ifBlank { s.summarySi }}"
                }
                val prompt = if (languageCode == "si") {
                    "Summarize ONLY the verified technology stories below in concise natural Sinhala (සිංහල) bullet points. Do NOT invent any new facts, dates, or stories:\n\n$contextText"
                } else {
                    "Summarize ONLY the verified technology stories below in concise bullet points covering Top Stories, AI, Launches, and Science. Do NOT invent any new facts, dates, or stories:\n\n$contextText"
                }
                val (reply, _) = aiRepository.streamReply(emptyList(), prompt) { partial, _ ->
                    _liveDigestText.value = partial
                }
                _liveDigestText.value = reply
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Pulse brief failed", e)
                _banner.value = e.localizedMessage ?: "Could not generate brief."
            } finally {
                _isSummarizing.value = false
            }
        }
    }

    // --- Admin Controls ---
    fun adminModerateStory(storyId: String, status: String, breaking: Boolean? = null) {
        viewModelScope.launch {
            val res = repository.moderateStory(storyId, status, breaking)
            _banner.value = if (res.isSuccess) "Story marked $status" else res.exceptionOrNull()?.message
        }
    }

    fun adminDeleteStory(storyId: String) {
        viewModelScope.launch {
            val res = repository.deleteStory(storyId)
            _banner.value = if (res.isSuccess) "Story deleted" else res.exceptionOrNull()?.message
        }
    }

    fun adminSeedOfficialSources() {
        viewModelScope.launch {
            val res = repository.seedOfficialSources()
            _banner.value = if (res.isSuccess) {
                val added = res.getOrNull() ?: 0
                if (added > 0) "Added $added official HTTPS RSS sources!" else "All 11 official sources are already configured."
            } else {
                res.exceptionOrNull()?.message ?: "Could not seed sources"
            }
        }
    }

    fun adminAddSource(name: String, feedUrl: String, category: String) {
        viewModelScope.launch {
            val res = repository.saveSource(null, name, feedUrl, category, enabled = true, official = false)
            _banner.value = if (res.isSuccess) "Source saved!" else res.exceptionOrNull()?.message
        }
    }

    fun adminToggleSource(sourceId: String, enabled: Boolean, resetFailures: Boolean = false) {
        viewModelScope.launch {
            val res = repository.toggleSourceEnabled(sourceId, enabled, resetFailures)
            _banner.value = if (res.isSuccess) {
                if (enabled) "Source enabled" else "Source disabled"
            } else res.exceptionOrNull()?.message
        }
    }

    fun adminScheduleNotification(
        title: String,
        message: String,
        category: String,
        type: String,
        targetLanguage: String,
        storyId: String,
        scheduledForLabel: String,
        scheduledForEpochMs: Long
    ) {
        viewModelScope.launch {
            val res = repository.schedulePulseNotification(
                title, message, category, type, targetLanguage, storyId, scheduledForLabel, scheduledForEpochMs
            )
            _banner.value = if (res.isSuccess) "Notification queued (free GitHub Actions or local preview)!" else res.exceptionOrNull()?.message
        }
    }

    fun adminCancelScheduledNotification(notifId: String) {
        viewModelScope.launch {
            val res = repository.cancelScheduledNotification(notifId)
            _banner.value = if (res.isSuccess) "Notification cancelled" else res.exceptionOrNull()?.message
        }
    }

    fun adminSavePulseConfig(config: PulseConfig) {
        viewModelScope.launch {
            val res = repository.savePulseConfig(config)
            _banner.value = if (res.isSuccess) "Pulse configuration saved!" else res.exceptionOrNull()?.message
        }
    }

    fun adminSendLocalPreviewNotification(title: String, message: String, type: String) {
        val sent = PulseNotificationManager.showPulseNotification(
            context = appContext,
            title = title.trim().ifBlank { "CHENUX TECH Pulse" },
            body = message.trim(),
            notifType = type,
            storyId = "",
            dedupeId = "preview_${System.currentTimeMillis()}"
        )
        _banner.value = if (sent) {
            "Preview notification shown on this device!"
        } else {
            "Enable notification permission & Pulse alerts in Preferences first."
        }
    }

    /**
     * 100% Free-Plan (Firebase Spark) official RSS/Atom syncer running on demand inside the app.
     * Seeds the 11 verified sources automatically if none exist yet, deduplicates via SHA-256,
     * optionally enriches the newest items with Sinhala summaries via Firebase AI Logic, and
     * updates real Firestore stats with zero Cloud Functions / Blaze billing required.
     */
    fun adminSyncOfficialFeedsNow() {
        if (!isAdminUser || _isSyncingFeeds.value) return
        viewModelScope.launch {
            _isSyncingFeeds.value = true
            _syncProgressText.value = "Preparing official sources..."
            try {
                if (sources.value.isEmpty()) {
                    repository.seedOfficialSources()
                }
                val activeSources = sources.value.filter { it.enabled }.ifEmpty {
                    com.example.data.PulseCatalog.officialSources.map {
                        PulseSource(
                            id = it.id,
                            name = it.name,
                            feedUrl = it.feedUrl,
                            category = it.category,
                            enabled = true,
                            official = true
                        )
                    }
                }

                val cfg = pulseConfig.value
                val enabledCats = cfg.enabledCategories.ifEmpty { com.example.data.PulseCatalog.categories }.toSet()
                val targetStatus = if (cfg.autoApproveStories) "approved" else "pending"
                val runLabel = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date()) + " UTC"

                var added = 0
                var skipped = 0
                var failed = 0
                var aiEnriched = 0

                activeSources.forEachIndexed { idx, src ->
                    _syncProgressText.value = "Syncing ${idx + 1}/${activeSources.size}: ${src.name}..."
                    try {
                        val entries = PulseFreeRssSyncer.fetchFeedEntries(src.feedUrl)
                        for (entry in entries) {
                            val cat = PulseFreeRssSyncer.refineCategory(src.category, entry.title, entry.excerpt)
                            if (cat !in enabledCats) {
                                skipped++
                                continue
                            }
                            val (storyType, breaking) = PulseFreeRssSyncer.classifyStoryTypeAndBreaking(entry.title, entry.excerpt)
                            var summaryEn = entry.excerpt.take(360)
                            var summarySi = ""

                            // Gently enrich up to 3 new items per sync run using Firebase AI Logic (free setup).
                            if (aiEnriched < 3) {
                                try {
                                    val prompt = "Write two concise original sentences summarizing ONLY this verified tech item (no invented facts). Return strictly two lines:\nEN: <english summary>\nSI: <sinhala summary>\n\nSource: ${src.name}\nTitle: ${entry.title}\nExcerpt: ${entry.excerpt.take(400)}"
                                    val (reply, _) = aiRepository.streamReply(emptyList(), prompt) { _, _ -> }
                                    val enLine = Regex("^EN:\\s*(.+)$", RegexOption.MULTILINE).find(reply)?.groupValues?.get(1)?.trim()
                                    val siLine = Regex("^SI:\\s*(.+)$", RegexOption.MULTILINE).find(reply)?.groupValues?.get(1)?.trim()
                                    if (!enLine.isNullOrBlank()) summaryEn = enLine.take(900)
                                    if (!siLine.isNullOrBlank()) summarySi = siLine.take(1200)
                                    aiEnriched++
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Log.w(TAG, "AI summary skipped for ${entry.title}: ${e.message}")
                                }
                            }

                            val insertRes = repository.saveStoryIfAbsent(
                                title = entry.title,
                                summaryEn = summaryEn,
                                summarySi = summarySi,
                                sourceName = src.name,
                                sourceUrl = entry.sourceUrl,
                                imageUrl = entry.imageUrl,
                                category = cat,
                                storyType = storyType,
                                breaking = breaking,
                                status = targetStatus,
                                publishedDateLabel = entry.publishedDateLabel,
                                publishedEpochMs = entry.publishedEpochMs
                            )
                            if (insertRes.getOrNull() == true) {
                                added++
                            } else {
                                skipped++
                            }
                        }
                        repository.updateSourceFetchState(src.id, ok = true, previousFailures = src.consecutiveFailures, label = runLabel)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failed++
                        Log.w(TAG, "Free sync failed for ${src.name}: ${e.message}")
                        repository.updateSourceFetchState(src.id, ok = false, previousFailures = src.consecutiveFailures, label = "Error ($runLabel)")
                    }
                }

                repository.recomputeAndSaveStats(runLabel)
                _banner.value = "Sync complete: $added new, $skipped skipped, $failed failed."
                if (added > 0 && targetStatus == "approved") {
                    PulseNotificationManager.notifyNewestMatchingStory(appContext, preferences.value, stories.value)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Feed sync failed", e)
                _banner.value = e.localizedMessage ?: "Feed sync failed."
            } finally {
                _isSyncingFeeds.value = false
                _syncProgressText.value = null
            }
        }
    }

    /**
     * Generates and publishes a real Daily Tech Digest directly to Firestore strictly from
     * verified approved stories. Never fabricates stories, dates, or events.
     */
    fun adminGenerateDailyDigestNow() {
        if (!isAdminUser || _isSummarizing.value) return
        val approved = stories.value.filter { it.status == "approved" }.take(12)
        if (approved.isEmpty()) {
            _banner.value = "Approve at least one verified Pulse story before generating a digest."
            return
        }
        viewModelScope.launch {
            _isSummarizing.value = true
            try {
                val dateLabel = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date())

                val topIds = approved.take(5).map { it.id }
                val releaseIds = approved.filter { it.storyType == "release" }.map { it.id }
                val eventIds = approved.filter { it.storyType == "event" }.map { it.id }
                val aiIds = approved.filter { it.category == "Artificial Intelligence" }.map { it.id }
                val discoveryIds = approved.filter { it.storyType == "discovery" }.map { it.id }

                val fallbackSummary = approved.take(5).mapIndexed { i, s ->
                    "${i + 1}. **${s.title}** (${s.sourceName})"
                }.joinToString("\n")

                var headlineEn = "Daily Tech Digest — $dateLabel"
                var headlineSi = "දෛනික තාක්ෂණ සාරාංශය — $dateLabel"
                var summaryEn = fallbackSummary
                var summarySi = ""

                try {
                    val contextList = approved.take(8).joinToString("\n") { s ->
                        "- [${s.category}] ${s.title} (${s.sourceName}): ${s.summaryEn.ifBlank { s.title }}"
                    }
                    val prompt = "Create a concise bilingual daily digest using ONLY the verified stories below (never invent news, dates, or events). Format strictly with sections:\nHEADLINE_EN: ...\nHEADLINE_SI: ...\nSUMMARY_EN:\n<bullet points>\nSUMMARY_SI:\n<sinhala bullet points>\n\n$contextList"
                    val (reply, _) = aiRepository.streamReply(emptyList(), prompt) { _, _ -> }
                    Regex("^HEADLINE_EN:\\s*(.+)$", RegexOption.MULTILINE).find(reply)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank()) headlineEn = it }
                    Regex("^HEADLINE_SI:\\s*(.+)$", RegexOption.MULTILINE).find(reply)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank()) headlineSi = it }
                    val enBlock = Regex("SUMMARY_EN:\\s*([\\s\\S]*?)(?=SUMMARY_SI:|$)").find(reply)?.groupValues?.get(1)?.trim()
                    val siBlock = Regex("SUMMARY_SI:\\s*([\\s\\S]*)$").find(reply)?.groupValues?.get(1)?.trim()
                    if (!enBlock.isNullOrBlank()) summaryEn = enBlock
                    if (!siBlock.isNullOrBlank()) summarySi = siBlock
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Digest AI synthesis fell back to story list: ${e.message}")
                }

                val res = repository.saveDigest(
                    dateLabel = dateLabel,
                    headlineEn = headlineEn,
                    headlineSi = headlineSi,
                    summaryEn = summaryEn,
                    summarySi = summarySi,
                    topStoryIds = topIds,
                    productReleaseIds = releaseIds,
                    upcomingEventIds = eventIds,
                    aiUpdateIds = aiIds,
                    discoveryIds = discoveryIds
                )
                _banner.value = if (res.isSuccess) {
                    "Daily Digest published for $dateLabel!"
                } else {
                    res.exceptionOrNull()?.message ?: "Could not publish digest."
                }
            } finally {
                _isSummarizing.value = false
            }
        }
    }
}
