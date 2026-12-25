package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val preferredLanguage: String = "en",
    val darkTheme: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val totalScore: Long = 0L,
    val completedLessonsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetId: String = "",
    val targetType: String = "article",
    val title: String = "",
    val subtitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val language: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderRole: String = "user",
    val text: String = "",
    val modelLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArticleReference(
    val label: String = "",
    val url: String = ""
)

@Keep
@IgnoreExtraProperties
data class Article(
    @DocumentId val id: String = "",
    val title: String = "",
    val summary: String = "",
    val content: String = "",
    val category: String = "Technology",
    val authorName: String = "CHENUX TECH",
    val readTimeMinutes: Long = 5L,
    val featured: Boolean = false,
    val published: Boolean = true,
    val coverResId: Int? = null,
    val publishedDateLabel: String = "",
    val keyTakeaways: List<String> = emptyList(),
    val references: List<ArticleReference> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val youtubeId: String = "",
    val category: String = "Tutorials",
    val shortVideo: Boolean = false,
    val durationLabel: String = "",
    val viewsLabel: String = "",
    val published: Boolean = true,
    val featuredVideo: Boolean = false,
    val sortOrder: Long = 0L,
    val allowEmbed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Competition(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val prize: String = "",
    val roundNumber: Long = 1L,
    val durationSeconds: Long = 180L,
    val startsAtLabel: String = "",
    val status: String = "upcoming",
    val winnerName: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompetitionEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val competitionId: String = "",
    val roundNumber: Long = 1L,
    val score: Long = 0L,
    val timeTakenSeconds: Long = 0L,
    val leaveEventsCount: Long = 0L,
    val reviewStatus: String = "clean",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "",
    val aiEnabled: Boolean = true,
    val aiModel: String = "gemini-4-hydrogen",
    val dailyAiLimit: Long = 50L,
    val competitionsEnabled: Boolean = true,
    val demoBannerVisible: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
