package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PulseNotificationPrefs(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val permissionGranted: Boolean = false,
    val enabled: Boolean = false,
    val breakingNews: Boolean = true,
    val dailyDigest: Boolean = true,
    val aiUpdates: Boolean = true,
    val productLaunches: Boolean = true,
    val eventReminders: Boolean = true,
    val preferredCategories: List<String> = PulseCatalog.categories,
    val preferredLanguage: String = "en",
    val frequency: String = "realtime", // realtime, every_4h, daily, important_only
    val quietHoursEnabled: Boolean = true,
    val quietHoursStart: Long = 22L,
    val quietHoursEnd: Long = 7L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PulseDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fcmToken: String = "",
    val platform: String = "android",
    val notificationsEnabled: Boolean = false,
    val preferredLanguage: String = "en",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PulseStory(
    @DocumentId val id: String = "",
    val title: String = "",
    val summaryEn: String = "",
    val summarySi: String = "",
    val sourceName: String = "",
    val sourceUrl: String = "",
    val imageUrl: String = "",
    val category: String = "Software",
    val storyType: String = "news", // news, release, event, discovery
    val breaking: Boolean = false,
    val status: String = "pending", // pending, approved, rejected
    val publishedDateLabel: String = "",
    val eventDateLabel: String = "",
    val dedupeHash: String = "",
    val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PulseSource(
    @DocumentId val id: String = "",
    val name: String = "",
    val feedUrl: String = "",
    val category: String = "Software",
    val enabled: Boolean = true,
    val official: Boolean = true,
    val lastFetchStatus: String = "idle", // idle, ok, error
    val consecutiveFailures: Long = 0L,
    val lastFetchedLabel: String = "Never",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PulseDigest(
    @DocumentId val id: String = "",
    val dateLabel: String = "",
    val headlineEn: String = "",
    val headlineSi: String = "",
    val summaryEn: String = "",
    val summarySi: String = "",
    val topStoryIds: List<String> = emptyList(),
    val productReleaseIds: List<String> = emptyList(),
    val upcomingEventIds: List<String> = emptyList(),
    val aiUpdateIds: List<String> = emptyList(),
    val discoveryIds: List<String> = emptyList(),
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PulseScheduledNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "Artificial Intelligence",
    val notificationType: String = "announcement", // breaking, digest, event, announcement
    val targetLanguage: String = "all", // all, en, si
    val storyId: String = "",
    val status: String = "scheduled", // scheduled, sent, cancelled, failed
    val scheduledForLabel: String = "",
    val scheduledForEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PulseConfig(
    @DocumentId val id: String = "global",
    val autoCollectEnabled: Boolean = true,
    val collectIntervalHours: Long = 3L,
    val autoApproveStories: Boolean = false,
    val maxNotificationsPerDay: Long = 6L,
    val enabledCategories: List<String> = PulseCatalog.categories,
    val digestHourUtc: Long = 2L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PulseStats(
    @DocumentId val id: String = "global",
    val pendingStories: Long = 0L,
    val approvedStories: Long = 0L,
    val rejectedStories: Long = 0L,
    val activeSources: Long = 0L,
    val disabledSources: Long = 0L,
    val notificationsSent: Long = 0L,
    val scheduledNotifications: Long = 0L,
    val subscribersCount: Long = 0L,
    val lastCollectedLabel: String = "Not yet run",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OfficialFeedSourceTemplate(
    val id: String,
    val name: String,
    val feedUrl: String,
    val category: String
)

object PulseCatalog {
    val categories: List<String> = listOf(
        "Artificial Intelligence",
        "Smartphones",
        "Computers and Hardware",
        "Space and Astronomy",
        "Gaming",
        "Software",
        "Cybersecurity",
        "Web Development",
        "Scientific Discoveries",
        "International Technology Events",
        "Developer Tools"
    )

    val frequencyOptions: List<Pair<String, String>> = listOf(
        "realtime" to "Real-time",
        "every_4h" to "Every 4 hours",
        "daily" to "Daily digest",
        "important_only" to "Important only"
    )

    /**
     * Verified official HTTPS RSS/Atom feeds only. No mock stories, events, or statistics.
     */
    val officialSources: List<OfficialFeedSourceTemplate> = listOf(
        OfficialFeedSourceTemplate("src_google", "Google Blog", "https://blog.google/rss/", "Software"),
        OfficialFeedSourceTemplate("src_microsoft", "Microsoft Blog", "https://blogs.microsoft.com/feed/", "Software"),
        OfficialFeedSourceTemplate("src_apple", "Apple Newsroom", "https://www.apple.com/newsroom/rss-feed.rss", "Smartphones"),
        OfficialFeedSourceTemplate("src_samsung", "Samsung Newsroom", "https://news.samsung.com/global/feed", "Smartphones"),
        OfficialFeedSourceTemplate("src_openai", "OpenAI News", "https://openai.com/news/rss.xml", "Artificial Intelligence"),
        OfficialFeedSourceTemplate("src_nasa", "NASA News", "https://www.nasa.gov/feed/", "Space and Astronomy"),
        OfficialFeedSourceTemplate("src_esa", "ESA Top News", "https://www.esa.int/rssfeed/TopNews", "Space and Astronomy"),
        OfficialFeedSourceTemplate("src_nvidia", "NVIDIA Blog", "https://blogs.nvidia.com/feed/", "Computers and Hardware"),
        OfficialFeedSourceTemplate("src_github", "GitHub Blog", "https://github.blog/feed/", "Developer Tools"),
        OfficialFeedSourceTemplate("src_android", "Android Developers", "https://android-developers.googleblog.com/atom.xml", "Developer Tools"),
        OfficialFeedSourceTemplate("src_mozilla", "Mozilla Blog", "https://blog.mozilla.org/feed/", "Web Development")
    )
}
