package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.unwrapFirestoreMessage
import com.example.data.AppConfig
import com.example.data.AppNotification
import com.example.data.Article
import com.example.data.BookmarkItem
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.ChenuxAiRepository
import com.example.data.ChenuxRepository
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.CuratedContent
import com.example.data.UserProfile
import com.example.data.VideoItem
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChenuxViewModel"

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Thinking : AiStreamState
    data class Streaming(val partialText: String, val modelLabel: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChenuxViewModel(
    private val repository: ChenuxRepository,
    private val aiRepository: ChenuxAiRepository = ChenuxAiRepository()
) : ViewModel() {

    private val currentUser = Firebase.auth.currentUser
    val userId: String = currentUser?.uid.orEmpty()
    val userEmail: String = currentUser?.email.orEmpty()
    val isAdminUser: Boolean = currentUser?.email == CuratedContent.ADMIN_EMAIL && currentUser.isEmailVerified

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun clearBanner() {
        _statusBanner.value = null
    }

    val darkTheme: StateFlow<Boolean> = repository.localDarkTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val languageCode: StateFlow<String> = repository.localLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "en")

    val notificationsEnabled: StateFlow<Boolean> = repository.localNotifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile()
        .catch { e -> handleStreamError(e, "profile"); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val bookmarks: StateFlow<List<BookmarkItem>> = repository.observeBookmarks()
        .catch { e -> handleStreamError(e, "bookmarks"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val remoteArticles: StateFlow<List<Article>> = repository.observeArticles(isAdminView = isAdminUser)
        .catch { e -> handleStreamError(e, "articles"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val remoteVideos: StateFlow<List<VideoItem>> = repository.observeVideos(isAdminView = isAdminUser)
        .catch { e -> handleStreamError(e, "videos"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val remoteCompetitions: StateFlow<List<Competition>> = repository.observeCompetitions(isAdminView = isAdminUser)
        .catch { e -> handleStreamError(e, "competitions"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<AppNotification>> = repository.observeNotifications()
        .catch { e -> handleStreamError(e, "notifications"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val appConfig: StateFlow<AppConfig> = repository.observeAppConfig()
        .catch { e -> handleStreamError(e, "app_config"); emit(null) }
        .flatMapLatest { cfg -> flowOf(cfg ?: AppConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppConfig())

    val myCompetitionEntries: StateFlow<List<CompetitionEntry>> = repository.observeMyCompetitionEntries()
        .catch { e -> handleStreamError(e, "my_entries"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val leaderboardEntries: StateFlow<List<CompetitionEntry>> = repository.observeLeaderboardEntries()
        .catch { e -> handleStreamError(e, "leaderboard"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminEntries: StateFlow<List<CompetitionEntry>> = if (isAdminUser) {
        repository.observeAllEntriesForAdmin()
            .catch { e -> handleStreamError(e, "admin_entries"); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else MutableStateFlow(emptyList())

    val adminUsers: StateFlow<List<UserProfile>> = if (isAdminUser) {
        repository.observeAllUsersForAdmin()
            .catch { e -> handleStreamError(e, "admin_users"); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else MutableStateFlow(emptyList())

    // --- AI Chat State ---
    val chatThreads: StateFlow<List<ChatThread>> = repository.observeChats()
        .catch { e -> handleStreamError(e, "chats"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessage>> = _activeChatId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(id)
                .catch { e -> handleStreamError(e, "messages"); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    init {
        viewModelScope.launch {
            if (userId.isNotBlank()) {
                repository.ensureUserProfile(
                    displayName = currentUser?.displayName ?: "CHENUX Explorer",
                    photoUrl = currentUser?.photoUrl?.toString()
                )
            }
        }
    }

    private fun handleStreamError(error: Throwable, tag: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.e(TAG, "Stream error on $tag: ${error.unwrapFirestoreMessage("Unknown error")}", firestoreError ?: error)
    }

    // --- Actions ---
    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateUserPreferences(darkTheme = enabled)
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            repository.updateUserPreferences(preferredLanguage = code)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateUserPreferences(notificationsEnabled = enabled)
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            val res = repository.updateUserPreferences(displayName = name)
            _statusBanner.value = if (res.isSuccess) "Profile updated" else res.exceptionOrNull()?.message ?: "Update failed"
        }
    }

    fun toggleBookmark(targetId: String, targetType: String, title: String, subtitle: String) {
        viewModelScope.launch {
            val exists = bookmarks.value.any { it.targetId == targetId && it.targetType == targetType }
            val res = repository.toggleBookmark(targetId, targetType, title, subtitle, exists)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.unwrapFirestoreMessage("Bookmark update failed")
            } else {
                _statusBanner.value = if (exists) "Removed from bookmarks" else "Saved to bookmarks"
            }
        }
    }

    // --- CHENUX AI Actions ---
    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
        _aiStreamState.value = AiStreamState.Idle
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            repository.deleteChatThread(chatId)
            if (_activeChatId.value == chatId) _activeChatId.value = null
        }
    }

    fun sendAiMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _aiStreamState.value is AiStreamState.Thinking || _aiStreamState.value is AiStreamState.Streaming) return

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Thinking
            val currentLang = languageCode.value
            val config = appConfig.value
            val existingHistory = activeMessages.value

            val chatId = _activeChatId.value ?: run {
                val created = repository.createChatThread(prompt.take(40), currentLang)
                val newId = created.getOrNull()
                if (newId == null) {
                    _aiStreamState.value = AiStreamState.Error("Failed to create chat thread.")
                    return@launch
                }
                _activeChatId.value = newId
                newId
            }

            repository.saveChatMessage(chatId, "user", prompt, "")

            if (!config.aiEnabled) {
                val localReply = CuratedContent.localCuratedAiReply(prompt, currentLang)
                repository.saveChatMessage(chatId, "model", localReply, "Curated Guide")
                _aiStreamState.value = AiStreamState.Idle
                return@launch
            }

            try {
                val (replyText, modelUsed) = aiRepository.streamReply(
                    historyMessages = existingHistory,
                    userPrompt = prompt,
                    onChunk = { partial, modelLabel ->
                        _aiStreamState.value = AiStreamState.Streaming(partial, modelLabel)
                    }
                )
                repository.saveChatMessage(chatId, "model", replyText, modelUsed)
                _aiStreamState.value = AiStreamState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                _aiStreamState.value = AiStreamState.Error("CHENUX AI timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _aiStreamState.value = AiStreamState.Error(e.localizedMessage ?: "CHENUX AI failed to respond.")
            }
        }
    }

    // --- Competition Actions ---
    fun registerForCompetition(comp: Competition) {
        viewModelScope.launch {
            val name = userProfile.value?.displayName ?: currentUser?.displayName ?: "CHENUX Member"
            val res = repository.upsertCompetitionEntry(
                competitionId = comp.id,
                roundNumber = comp.roundNumber.toInt(),
                displayName = name,
                score = 0,
                timeTakenSeconds = 0,
                addLeaveEvent = false
            )
            _statusBanner.value = if (res.isSuccess) "Registered for Round ${comp.roundNumber}!" else res.exceptionOrNull()?.message
        }
    }

    fun submitCompetitionResult(comp: Competition, score: Int, timeTakenSeconds: Int) {
        viewModelScope.launch {
            val name = userProfile.value?.displayName ?: currentUser?.displayName ?: "CHENUX Member"
            val res = repository.upsertCompetitionEntry(
                competitionId = comp.id,
                roundNumber = comp.roundNumber.toInt(),
                displayName = name,
                score = score,
                timeTakenSeconds = timeTakenSeconds,
                addLeaveEvent = false
            )
            if (res.isSuccess) {
                val totalCompScore = myCompetitionEntries.value.sumOf {
                    if (it.competitionId == comp.id) maxOf(it.score.toInt(), score) else it.score.toInt()
                }
                repository.syncUserProgressSummary(0, totalCompScore)
                _statusBanner.value = "Round ${comp.roundNumber} submitted! Score: $score pts"
            } else {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "Could not submit score"
            }
        }
    }

    fun recordCompetitionLeaveEvent(comp: Competition) {
        viewModelScope.launch {
            val name = userProfile.value?.displayName ?: currentUser?.displayName ?: "CHENUX Member"
            repository.upsertCompetitionEntry(
                competitionId = comp.id,
                roundNumber = comp.roundNumber.toInt(),
                displayName = name,
                score = 0,
                timeTakenSeconds = 0,
                addLeaveEvent = true
            )
        }
    }

    // --- Admin Actions ---
    fun adminPublishArticle(title: String, summary: String, content: String, category: String, featured: Boolean) {
        viewModelScope.launch {
            val res = repository.publishArticle(title, summary, content, category, featured)
            _statusBanner.value = if (res.isSuccess) "Article published!" else res.exceptionOrNull()?.message
        }
    }

    fun adminPublishVideo(
        title: String,
        youtubeUrlOrId: String,
        category: String,
        shortVideo: Boolean,
        duration: String,
        featuredVideo: Boolean,
        sortOrder: Int,
        allowEmbed: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.publishVideo(title, youtubeUrlOrId, category, shortVideo, duration, featuredVideo, sortOrder, allowEmbed)
            _statusBanner.value = if (res.isSuccess) "Video saved!" else res.exceptionOrNull()?.message
        }
    }

    fun adminUpdateVideo(
        videoId: String,
        title: String,
        youtubeUrlOrId: String,
        category: String,
        shortVideo: Boolean,
        duration: String,
        featuredVideo: Boolean,
        sortOrder: Int,
        allowEmbed: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.updateVideo(videoId, title, youtubeUrlOrId, category, shortVideo, duration, featuredVideo, sortOrder, allowEmbed)
            _statusBanner.value = if (res.isSuccess) "Video updated!" else res.exceptionOrNull()?.message
        }
    }

    fun adminSwapVideoOrder(first: VideoItem, second: VideoItem) {
        viewModelScope.launch {
            val firstOrder = if (first.sortOrder == second.sortOrder) 0 else second.sortOrder.toInt()
            val secondOrder = if (first.sortOrder == second.sortOrder) 1 else first.sortOrder.toInt()
            val r1 = repository.updateVideoOrder(first.id, firstOrder)
            val r2 = repository.updateVideoOrder(second.id, secondOrder)
            _statusBanner.value = if (r1.isSuccess && r2.isSuccess) "Video order updated!" else "Could not reorder videos"
        }
    }

    fun adminDeleteVideo(videoId: String) {
        viewModelScope.launch {
            val res = repository.deleteVideo(videoId)
            _statusBanner.value = if (res.isSuccess) "Video removed" else res.exceptionOrNull()?.message
        }
    }

    fun adminCreateCompetition(title: String, description: String, prize: String, roundNumber: Int, durationSeconds: Int) {
        viewModelScope.launch {
            val res = repository.createCompetition(title, description, prize, roundNumber, durationSeconds)
            _statusBanner.value = if (res.isSuccess) "Competition created!" else res.exceptionOrNull()?.message
        }
    }

    fun adminReviewEntry(entryId: String, status: String) {
        viewModelScope.launch {
            val res = repository.reviewCompetitionEntry(entryId, status)
            _statusBanner.value = if (res.isSuccess) "Entry marked $status" else res.exceptionOrNull()?.message
        }
    }

    fun adminAnnounceWinner(competitionId: String, winnerName: String) {
        viewModelScope.launch {
            val res = repository.announceCompetitionWinner(competitionId, winnerName)
            _statusBanner.value = if (res.isSuccess) "Winner announced!" else res.exceptionOrNull()?.message
        }
    }

    fun adminUpdateConfig(
        aiEnabled: Boolean,
        aiModel: String,
        dailyAiLimit: Int,
        competitionsEnabled: Boolean,
        demoBannerVisible: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.updateAppConfig(aiEnabled, aiModel, dailyAiLimit, competitionsEnabled, demoBannerVisible)
            _statusBanner.value = if (res.isSuccess) "App configuration updated!" else res.exceptionOrNull()?.message
        }
    }

    fun adminBroadcastNotification(title: String, message: String) {
        viewModelScope.launch {
            val res = repository.broadcastNotification(title, message)
            _statusBanner.value = if (res.isSuccess) "Announcement sent!" else res.exceptionOrNull()?.message
        }
    }
}
