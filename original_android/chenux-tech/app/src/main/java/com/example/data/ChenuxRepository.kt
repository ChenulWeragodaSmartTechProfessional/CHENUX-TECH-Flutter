package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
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

private val Context.chenuxDataStore: DataStore<Preferences> by preferencesDataStore(name = "chenux_prefs")

object PrefKeys {
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
}

class ChenuxRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // Local preferences DataStore for instant startup theme & language
    val localDarkTheme: Flow<Boolean> = appContext.chenuxDataStore.data.map { it[PrefKeys.DARK_THEME] ?: true }
    val localLanguage: Flow<String> = appContext.chenuxDataStore.data.map { it[PrefKeys.LANGUAGE_CODE] ?: "en" }
    val localNotifications: Flow<Boolean> = appContext.chenuxDataStore.data.map { it[PrefKeys.NOTIFICATIONS_ENABLED] ?: true }

    suspend fun saveLocalPrefs(darkTheme: Boolean? = null, language: String? = null, notifications: Boolean? = null) {
        appContext.chenuxDataStore.edit { prefs ->
            darkTheme?.let { prefs[PrefKeys.DARK_THEME] = it }
            language?.let { prefs[PrefKeys.LANGUAGE_CODE] = it }
            notifications?.let { prefs[PrefKeys.NOTIFICATIONS_ENABLED] = it }
        }
    }

    // --- User Profile ---
    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, path, uid) }
        )
    }

    suspend fun ensureUserProfile(displayName: String, photoUrl: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifEmpty { "CHENUX Member" }.take(60)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
                    put("preferredLanguage", "en")
                    put("darkTheme", true)
                    put("notificationsEnabled", true)
                    put("totalScore", 0L)
                    put("completedLessonsCount", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        darkTheme: Boolean? = null,
        preferredLanguage: String? = null,
        notificationsEnabled: Boolean? = null,
        displayName: String? = null
    ): Result<Unit> {
        saveLocalPrefs(darkTheme, preferredLanguage, notificationsEnabled)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docRef = db.collection("users").document(uid)
        return try {
            val updates = buildMap<String, Any> {
                darkTheme?.let { put("darkTheme", it) }
                preferredLanguage?.let { put("preferredLanguage", if (it == "si") "si" else "en") }
                notificationsEnabled?.let { put("notificationsEnabled", it) }
                displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("displayName", it.take(60)) }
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

    suspend fun syncUserProgressSummary(completedCount: Int, totalScore: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "completedLessonsCount" to completedCount.coerceIn(0, 500).toLong(),
                    "totalScore" to totalScore.coerceIn(0, 100000).toLong(),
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

    // --- Bookmarks ---
    fun observeBookmarks(): Flow<List<BookmarkItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { it.toObjects(BookmarkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun toggleBookmark(
        targetId: String,
        targetType: String,
        title: String,
        subtitle: String,
        currentlySaved: Boolean
    ): Result<Unit> {
        val safeDocId = "${targetType}_${targetId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("bookmarks").document(safeDocId)
        return try {
            if (currentlySaved) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "targetId" to targetId.take(120),
                    "targetType" to if (targetType in listOf("article", "lesson", "video")) targetType else "article",
                    "title" to title.trim().ifEmpty { "Saved Item" }.take(180),
                    "subtitle" to subtitle.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- AI Chat History ---
    fun observeChats(): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chats"
        emitAll(
            db.collection("users").document(uid).collection("chats")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chats/$chatId/messages"
        emitAll(
            db.collection("users").document(uid).collection("chats").document(chatId).collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createChatThread(title: String, language: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("chats").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifEmpty { "New CHENUX Chat" }.take(100),
                    "language" to if (language == "si") "si" else "en",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveChatMessage(
        chatId: String,
        senderRole: String,
        text: String,
        modelLabel: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val threadRef = db.collection("users").document(uid).collection("chats").document(chatId)
        val msgRef = threadRef.collection("messages").document()
        return try {
            msgRef.set(
                mapOf(
                    "userId" to uid,
                    "senderRole" to if (senderRole == "model") "model" else "user",
                    "text" to text.trim().ifEmpty { "..." }.take(12000),
                    "modelLabel" to modelLabel.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            threadRef.update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatThread(chatId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("chats").document(chatId)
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

    // --- Public Catalogs (Published filter matches security rules!) ---
    fun observeArticles(isAdminView: Boolean = false): Flow<List<Article>> = flow {
        val uid = requireUserId()
        val query = if (isAdminView) db.collection("articles")
        else db.collection("articles").whereEqualTo("published", true)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Article::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "articles", uid) }
        )
    }

    fun observeVideos(isAdminView: Boolean = false): Flow<List<VideoItem>> = flow {
        val uid = requireUserId()
        val query = if (isAdminView) db.collection("videos")
        else db.collection("videos").whereEqualTo("published", true)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(VideoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<VideoItem> { it.featuredVideo }
                                .thenBy { it.sortOrder }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "videos", uid) }
        )
    }

    fun observeCompetitions(isAdminView: Boolean = false): Flow<List<Competition>> = flow {
        val uid = requireUserId()
        val query = if (isAdminView) db.collection("competitions")
        else db.collection("competitions").whereEqualTo("published", true)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Competition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.roundNumber }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "competitions", uid) }
        )
    }

    fun observeNotifications(): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("notifications").whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, "notifications", uid) }
        )
    }

    fun observeAppConfig(): Flow<AppConfig?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("app_config").document("global").snapshots()
                .map { it.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, "app_config/global", uid) }
        )
    }

    // --- Competitions & Anti-Cheat Entries ---
    fun observeMyCompetitionEntries(): Flow<List<CompetitionEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("competition_entries")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { it.toObjects(CompetitionEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.LIST, "competition_entries", uid) }
        )
    }

    fun observeLeaderboardEntries(): Flow<List<CompetitionEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("competition_entries")
                .whereEqualTo("reviewStatus", "clean")
                .snapshots()
                .map { it.toObjects(CompetitionEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.LIST, "competition_entries", uid) }
        )
    }

    fun observeAllEntriesForAdmin(): Flow<List<CompetitionEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("competition_entries")
                .snapshots()
                .map { it.toObjects(CompetitionEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.LIST, "competition_entries", uid) }
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.LIST, "users", uid) }
        )
    }

    suspend fun upsertCompetitionEntry(
        competitionId: String,
        roundNumber: Int,
        displayName: String,
        score: Int,
        timeTakenSeconds: Int,
        addLeaveEvent: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeCompId = competitionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        val entryId = "${uid}_${safeCompId}".take(128)
        val docRef = db.collection("competition_entries").document(entryId)
        return try {
            val snap = docRef.get().await()
            val safeName = displayName.trim().ifEmpty { "CHENUX Competitor" }.take(60)
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "competitionId" to safeCompId,
                        "roundNumber" to roundNumber.coerceIn(1, 3).toLong(),
                        "score" to score.coerceIn(0, 1000).toLong(),
                        "timeTakenSeconds" to timeTakenSeconds.coerceIn(0, 3600).toLong(),
                        "leaveEventsCount" to 0L,
                        "reviewStatus" to "clean",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (addLeaveEvent) {
                    docRef.update(
                        mapOf(
                            "leaveEventsCount" to 1L,
                            "reviewStatus" to "flagged",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val status = snap.getString("reviewStatus") ?: "clean"
                if (status == "disqualified") {
                    return Result.failure(IllegalStateException("This entry has been disqualified by an administrator."))
                }
                val oldScore = (snap.get("score") as? Number)?.toInt() ?: 0
                val oldTime = (snap.get("timeTakenSeconds") as? Number)?.toInt() ?: 0
                val oldLeaves = (snap.get("leaveEventsCount") as? Number)?.toInt() ?: 0
                val newLeaves = if (addLeaveEvent) (oldLeaves + 1).coerceAtMost(100) else oldLeaves
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    put("score", maxOf(oldScore, score).coerceIn(0, 1000).toLong())
                    put("timeTakenSeconds", if (score >= oldScore && timeTakenSeconds > 0) timeTakenSeconds.coerceIn(0, 3600).toLong() else oldTime.toLong())
                    put("leaveEventsCount", newLeaves.toLong())
                    if (addLeaveEvent && newLeaves > oldLeaves) {
                        put("reviewStatus", "flagged")
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Admin Actions ---
    suspend fun publishArticle(
        title: String,
        summary: String,
        content: String,
        category: String,
        featured: Boolean
    ): Result<Unit> {
        val docRef = db.collection("articles").document()
        return try {
            val safeCategory = if (category in CuratedContent.newsCategories && category != "All") category else "Technology"
            docRef.set(
                mapOf(
                    "title" to title.trim().take(180),
                    "summary" to summary.trim().take(400),
                    "content" to content.trim().take(10000),
                    "category" to safeCategory,
                    "authorName" to "CHENUX Admin",
                    "readTimeMinutes" to 5L,
                    "featured" to featured,
                    "published" to true,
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

    suspend fun publishVideo(
        title: String,
        youtubeUrlOrId: String,
        category: String,
        shortVideo: Boolean,
        durationLabel: String,
        featuredVideo: Boolean = false,
        sortOrder: Int = 0,
        allowEmbed: Boolean = true
    ): Result<Unit> {
        val cleanId = CuratedContent.extractYoutubeVideoId(youtubeUrlOrId)
            ?: return Result.failure(IllegalArgumentException("Please enter a valid YouTube video URL or 11-character video ID."))
        val docRef = db.collection("videos").document()
        return try {
            val isShort = shortVideo || CuratedContent.isShortsUrl(youtubeUrlOrId)
            docRef.set(
                mapOf(
                    "title" to title.trim().ifEmpty { "CHENUX TECH Video" }.take(180),
                    "youtubeId" to cleanId,
                    "category" to category.trim().ifEmpty { "Technology" }.take(50),
                    "shortVideo" to isShort,
                    "durationLabel" to durationLabel.trim().take(20),
                    "viewsLabel" to "",
                    "published" to true,
                    "featuredVideo" to (featuredVideo && !isShort),
                    "sortOrder" to sortOrder.coerceIn(0, 1000).toLong(),
                    "allowEmbed" to allowEmbed,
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

    suspend fun updateVideo(
        videoId: String,
        title: String,
        youtubeUrlOrId: String,
        category: String,
        shortVideo: Boolean,
        durationLabel: String,
        featuredVideo: Boolean,
        sortOrder: Int,
        allowEmbed: Boolean
    ): Result<Unit> {
        val cleanId = CuratedContent.extractYoutubeVideoId(youtubeUrlOrId)
            ?: return Result.failure(IllegalArgumentException("Invalid YouTube video URL or 11-character ID."))
        val docRef = db.collection("videos").document(videoId)
        return try {
            val isShort = shortVideo || CuratedContent.isShortsUrl(youtubeUrlOrId)
            docRef.update(
                mapOf(
                    "title" to title.trim().ifEmpty { "CHENUX TECH Video" }.take(180),
                    "youtubeId" to cleanId,
                    "category" to category.trim().ifEmpty { "Technology" }.take(50),
                    "shortVideo" to isShort,
                    "durationLabel" to durationLabel.trim().take(20),
                    "featuredVideo" to (featuredVideo && !isShort),
                    "sortOrder" to sortOrder.coerceIn(0, 1000).toLong(),
                    "allowEmbed" to allowEmbed,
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

    suspend fun updateVideoOrder(videoId: String, sortOrder: Int): Result<Unit> {
        val docRef = db.collection("videos").document(videoId)
        return try {
            docRef.update(
                mapOf(
                    "sortOrder" to sortOrder.coerceIn(0, 1000).toLong(),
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

    suspend fun deleteVideo(videoId: String): Result<Unit> {
        val docRef = db.collection("videos").document(videoId)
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

    suspend fun createCompetition(
        title: String,
        description: String,
        prize: String,
        roundNumber: Int,
        durationSeconds: Int
    ): Result<Unit> {
        val docRef = db.collection("competitions").document()
        return try {
            docRef.set(
                mapOf(
                    "title" to title.trim().take(150),
                    "description" to description.trim().take(1200),
                    "prize" to prize.trim().take(150),
                    "roundNumber" to roundNumber.coerceIn(1, 3).toLong(),
                    "durationSeconds" to durationSeconds.coerceIn(60, 3600).toLong(),
                    "startsAtLabel" to "Live Now",
                    "status" to "live",
                    "winnerName" to "",
                    "published" to true,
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

    suspend fun reviewCompetitionEntry(entryId: String, newStatus: String): Result<Unit> {
        val docRef = db.collection("competition_entries").document(entryId)
        return try {
            val safeStatus = if (newStatus in listOf("clean", "flagged", "approved", "disqualified")) newStatus else "flagged"
            docRef.update(
                mapOf(
                    "reviewStatus" to safeStatus,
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

    suspend fun announceCompetitionWinner(competitionId: String, winnerName: String): Result<Unit> {
        val docRef = db.collection("competitions").document(competitionId)
        return try {
            docRef.update(
                mapOf(
                    "winnerName" to winnerName.trim().take(80),
                    "status" to "completed",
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

    suspend fun updateAppConfig(
        aiEnabled: Boolean,
        aiModel: String,
        dailyAiLimit: Int,
        competitionsEnabled: Boolean,
        demoBannerVisible: Boolean
    ): Result<Unit> {
        val docRef = db.collection("app_config").document("global")
        return try {
            docRef.set(
                mapOf(
                    "aiEnabled" to aiEnabled,
                    "aiModel" to aiModel.trim().ifEmpty { "gemini-4-hydrogen" }.take(80),
                    "dailyAiLimit" to dailyAiLimit.coerceIn(1, 10000).toLong(),
                    "competitionsEnabled" to competitionsEnabled,
                    "demoBannerVisible" to demoBannerVisible,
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

    suspend fun broadcastNotification(title: String, message: String): Result<Unit> {
        val docRef = db.collection("notifications").document()
        return try {
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(500),
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp()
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

}
