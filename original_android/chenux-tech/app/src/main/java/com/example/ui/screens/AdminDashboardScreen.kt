package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppConfig
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.CuratedContent
import com.example.data.PulseConfig
import com.example.data.PulseScheduledNotification
import com.example.data.PulseSource
import com.example.data.PulseStats
import com.example.data.PulseStory
import com.example.data.UserProfile
import com.example.data.VideoItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.chenuxChipColors
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.theme.LocalChenuxColors

@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    appConfig: AppConfig,
    videos: List<VideoItem>,
    competitions: List<Competition>,
    allEntries: List<CompetitionEntry>,
    allUsers: List<UserProfile>,
    pulseStories: List<PulseStory> = emptyList(),
    pulseSources: List<PulseSource> = emptyList(),
    pulseScheduled: List<PulseScheduledNotification> = emptyList(),
    pulseConfig: PulseConfig = PulseConfig(),
    pulseStats: PulseStats = PulseStats(),
    isSyncingPulseFeeds: Boolean = false,
    pulseSyncProgressText: String? = null,
    isPulseSummarizing: Boolean = false,
    onBack: () -> Unit,
    onPublishArticle: (title: String, summary: String, content: String, category: String, featured: Boolean) -> Unit,
    onPublishVideo: (title: String, youtubeUrlOrId: String, category: String, shortVideo: Boolean, duration: String, featuredVideo: Boolean, sortOrder: Int, allowEmbed: Boolean) -> Unit,
    onUpdateVideo: (videoId: String, title: String, youtubeUrlOrId: String, category: String, shortVideo: Boolean, duration: String, featuredVideo: Boolean, sortOrder: Int, allowEmbed: Boolean) -> Unit,
    onSwapVideoOrder: (VideoItem, VideoItem) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onCreateCompetition: (title: String, desc: String, prize: String, round: Int, durationSec: Int) -> Unit,
    onReviewEntry: (entryId: String, status: String) -> Unit,
    onAnnounceWinner: (compId: String, winnerName: String) -> Unit,
    onUpdateConfig: (aiEnabled: Boolean, aiModel: String, dailyLimit: Int, competitionsEnabled: Boolean, demoBanner: Boolean) -> Unit,
    onBroadcastNotification: (title: String, message: String) -> Unit,
    onSyncPulseFeedsNow: () -> Unit = {},
    onGeneratePulseDigestNow: () -> Unit = {},
    onSendPulsePreviewNotification: (title: String, msg: String, type: String) -> Unit = { _, _, _ -> },
    onModeratePulseStory: (storyId: String, status: String, breaking: Boolean?) -> Unit = { _, _, _ -> },
    onDeletePulseStory: (String) -> Unit = {},
    onSeedPulseSources: () -> Unit = {},
    onAddPulseSource: (name: String, feedUrl: String, category: String) -> Unit = { _, _, _ -> },
    onTogglePulseSource: (sourceId: String, enabled: Boolean, resetFailures: Boolean) -> Unit = { _, _, _ -> },
    onSchedulePulseNotification: (String, String, String, String, String, String, String, Long) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onCancelPulseNotification: (String) -> Unit = {},
    onSavePulseConfig: (PulseConfig) -> Unit = {}
) {
    val semantic = LocalChenuxColors.current
    if (!isAdmin) {
        GlassCard(modifier = Modifier.fillMaxWidth().padding(24.dp), borderAccent = semantic.errorText) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = semantic.errorText)
            Spacer(Modifier.height(8.dp))
            Text("Access Denied", style = MaterialTheme.typography.headlineMedium, color = semantic.errorText)
            Text("Only verified CHENUX TECH administrators can open this dashboard.", color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onBack) { Text("Return") }
        }
        return
    }

    var tab by remember { mutableIntStateOf(0) } // 0=Videos, 1=Publish, 2=Review, 3=Config, 4=Users, 5=Pulse
    var pulseSubTab by remember { mutableIntStateOf(0) }

    // Publish Article fields
    var artTitle by remember { mutableStateOf("") }
    var artSummary by remember { mutableStateOf("") }
    var artContent by remember { mutableStateOf("") }
    var artCategory by remember { mutableStateOf("AI") }
    var artFeatured by remember { mutableStateOf(false) }

    // Video Manager fields (supports adding, editing/replacing, and reordering)
    var editingVideoId by remember { mutableStateOf<String?>(null) }
    var vidTitle by remember { mutableStateOf("") }
    var vidUrl by remember { mutableStateOf("") }
    var vidCategory by remember { mutableStateOf("Tutorials") }
    var vidDuration by remember { mutableStateOf("") }
    var vidShort by remember { mutableStateOf(false) }
    var vidFeatured by remember { mutableStateOf(true) }
    var vidAllowEmbed by remember { mutableStateOf(true) }
    var vidOrder by remember { mutableStateOf("0") }
    var vidError by remember { mutableStateOf<String?>(null) }

    // Quick 3-URL featured importer fields
    var slot1Url by remember { mutableStateOf("") }
    var slot1Title by remember { mutableStateOf("") }
    var slot2Url by remember { mutableStateOf("") }
    var slot2Title by remember { mutableStateOf("") }
    var slot3Url by remember { mutableStateOf("") }
    var slot3Title by remember { mutableStateOf("") }

    // Competition fields
    var compTitle by remember { mutableStateOf("") }
    var compPrize by remember { mutableStateOf("") }
    var compRound by remember { mutableStateOf("1") }
    var winnerInput by remember { mutableStateOf("") }

    // Notification fields
    var notifTitle by remember { mutableStateOf("") }
    var notifBody by remember { mutableStateOf("") }

    // Config fields
    var aiEnabled by remember(appConfig.aiEnabled) { mutableStateOf(appConfig.aiEnabled) }
    var aiModel by remember(appConfig.aiModel) { mutableStateOf(appConfig.aiModel) }
    var dailyLimit by remember(appConfig.dailyAiLimit) { mutableStateOf(appConfig.dailyAiLimit.toString()) }
    var compsEnabled by remember(appConfig.competitionsEnabled) { mutableStateOf(appConfig.competitionsEnabled) }

    val sortedVideos = remember(videos) {
        videos.sortedWith(compareByDescending<VideoItem> { it.featuredVideo }.thenBy { it.sortOrder })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text("Admin Console", style = MaterialTheme.typography.headlineLarge, color = semantic.warningText)
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(tab == 5, { tab = 5 }, label = { Text("Pulse (${pulseStories.count { it.status == "pending" }})") }, colors = chenuxChipColors()) }
                item { FilterChip(tab == 0, { tab = 0 }, label = { Text("Videos (${videos.size})") }, colors = chenuxChipColors()) }
                item { FilterChip(tab == 1, { tab = 1 }, label = { Text("Articles & Comp") }, colors = chenuxChipColors()) }
                item { FilterChip(tab == 2, { tab = 2 }, label = { Text("Review (${allEntries.count { it.reviewStatus == "flagged" }})") }, colors = chenuxChipColors()) }
                item { FilterChip(tab == 3, { tab = 3 }, label = { Text("AI & Flags") }, colors = chenuxChipColors()) }
                item { FilterChip(tab == 4, { tab = 4 }, label = { Text("Users (${allUsers.size})") }, colors = chenuxChipColors()) }
            }
        }

        when (tab) {
            5 -> adminPulseSection(
                subTab = pulseSubTab,
                onSelectSubTab = { pulseSubTab = it },
                stories = pulseStories,
                sources = pulseSources,
                scheduledNotifications = pulseScheduled,
                pulseConfig = pulseConfig,
                pulseStats = pulseStats,
                isSyncingFeeds = isSyncingPulseFeeds,
                syncProgressText = pulseSyncProgressText,
                isSummarizing = isPulseSummarizing,
                onSyncFeedsNow = onSyncPulseFeedsNow,
                onGenerateDigestNow = onGeneratePulseDigestNow,
                onSendPreviewNotification = onSendPulsePreviewNotification,
                onModerateStory = onModeratePulseStory,
                onDeleteStory = onDeletePulseStory,
                onSeedOfficialSources = onSeedPulseSources,
                onAddSource = onAddPulseSource,
                onToggleSource = onTogglePulseSource,
                onScheduleNotification = onSchedulePulseNotification,
                onCancelNotification = onCancelPulseNotification,
                onSaveConfig = onSavePulseConfig
            )
            0 -> {
                // Quick 3-Slot Featured Long-Form YouTube URL Importer
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = semantic.accentGlow.copy(alpha = 0.55f)) {
                        Text("Feature 3 Long-Form @chenuxtech Videos", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Paste up to three real long-form YouTube URLs from ${CuratedContent.YOUTUBE_HANDLE}. Shorts URLs are automatically separated. No fake videos are ever generated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(slot1Title, { slot1Title = it }, label = { Text("Featured #1 Title") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(slot1Url, { slot1Url = it }, label = { Text("Featured #1 YouTube URL") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(slot2Title, { slot2Title = it }, label = { Text("Featured #2 Title") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(slot2Url, { slot2Url = it }, label = { Text("Featured #2 YouTube URL") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(slot3Title, { slot3Title = it }, label = { Text("Featured #3 Title") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(slot3Url, { slot3Url = it }, label = { Text("Featured #3 YouTube URL") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        NeonGradientButton(
                            text = "Save Featured URLs",
                            onClick = {
                                val slots = listOf(
                                    Triple(slot1Title, slot1Url, 0),
                                    Triple(slot2Title, slot2Url, 1),
                                    Triple(slot3Title, slot3Url, 2)
                                )
                                var savedCount = 0
                                val invalidSlots = mutableListOf<Int>()
                                slots.forEach { (title, url, order) ->
                                    if (url.isNotBlank()) {
                                        val validId = CuratedContent.extractYoutubeVideoId(url)
                                        if (validId == null || CuratedContent.isShortsUrl(url)) {
                                            invalidSlots.add(order + 1)
                                        } else {
                                            onPublishVideo(
                                                title.ifBlank { "CHENUX TECH Featured #${order + 1}" },
                                                url,
                                                "Tutorials",
                                                false,
                                                "",
                                                true,
                                                order,
                                                true
                                            )
                                            savedCount++
                                        }
                                    }
                                }
                                vidError = when {
                                    invalidSlots.isNotEmpty() -> "Slot(s) ${invalidSlots.joinToString()} must be valid long-form YouTube watch URLs (not Shorts)."
                                    savedCount == 0 -> "Paste at least one valid YouTube URL."
                                    else -> {
                                        slot1Title = ""; slot1Url = ""
                                        slot2Title = ""; slot2Url = ""
                                        slot3Title = ""; slot3Url = ""
                                        null
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (vidError != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(vidError!!, style = MaterialTheme.typography.bodySmall, color = semantic.errorText)
                        }
                    }
                }

                // Single Video Add / Replace Form
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (editingVideoId != null) "Replace / Edit Video" else "Add Single Video or Short",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(vidTitle, { vidTitle = it }, label = { Text("Video Title") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(vidUrl, { vidUrl = it }, label = { Text("YouTube URL or 11-char ID") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(vidCategory, { vidCategory = it }, label = { Text("Category") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.weight(1f))
                            OutlinedTextField(vidDuration, { vidDuration = it }, label = { Text("Duration") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.weight(0.7f))
                            OutlinedTextField(vidOrder, { vidOrder = it.filter(Char::isDigit).take(3) }, label = { Text("Order") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.weight(0.5f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Featured Long-Form Video", color = MaterialTheme.colorScheme.onSurface)
                            Switch(vidFeatured, { vidFeatured = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Mark as YouTube Short", color = MaterialTheme.colorScheme.onSurface)
                            Switch(vidShort, { vidShort = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Allow Embedded Player", color = MaterialTheme.colorScheme.onSurface)
                            Switch(vidAllowEmbed, { vidAllowEmbed = it })
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val valid = CuratedContent.extractYoutubeVideoId(vidUrl)
                                    if (vidTitle.isBlank() || valid == null) {
                                        vidError = "Enter both a title and a valid YouTube video URL / 11-char ID."
                                    } else {
                                        val ord = vidOrder.toIntOrNull() ?: sortedVideos.size
                                        if (editingVideoId != null) {
                                            onUpdateVideo(editingVideoId!!, vidTitle, vidUrl, vidCategory, vidShort, vidDuration, vidFeatured, ord, vidAllowEmbed)
                                        } else {
                                            onPublishVideo(vidTitle, vidUrl, vidCategory, vidShort, vidDuration, vidFeatured, ord, vidAllowEmbed)
                                        }
                                        editingVideoId = null
                                        vidTitle = ""; vidUrl = ""; vidDuration = ""; vidError = null
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text(if (editingVideoId != null) "Update Video" else "Save Video") }
                            if (editingVideoId != null) {
                                OutlinedButton(
                                    onClick = {
                                        editingVideoId = null
                                        vidTitle = ""; vidUrl = ""; vidDuration = ""
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Cancel") }
                            }
                        }
                    }
                }

                // Saved Videos List with Reorder / Replace / Delete
                if (sortedVideos.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No saved videos yet",
                            message = "Videos you save above will appear here so you can reorder, replace, or delete them anytime."
                        )
                    }
                } else {
                    itemsIndexed(sortedVideos, key = { _, v -> v.id }) { idx, video ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AsyncImage(
                                    model = "https://img.youtube.com/vi/${video.youtubeId}/hqdefault.jpg",
                                    contentDescription = video.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 88.dp, height = 56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(video.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        buildString {
                                            append(if (video.shortVideo) "SHORT" else if (video.featuredVideo) "FEATURED #${idx + 1}" else "VIDEO")
                                            append(" • ")
                                            append(video.youtubeId)
                                            if (!video.allowEmbed) append(" • External only")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.accentText
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(
                                    onClick = { if (idx > 0) onSwapVideoOrder(video, sortedVideos[idx - 1]) },
                                    enabled = idx > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                                }
                                IconButton(
                                    onClick = { if (idx < sortedVideos.lastIndex) onSwapVideoOrder(video, sortedVideos[idx + 1]) },
                                    enabled = idx < sortedVideos.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                                }
                                IconButton(onClick = {
                                    editingVideoId = video.id
                                    vidTitle = video.title
                                    vidUrl = "https://www.youtube.com/watch?v=${video.youtubeId}"
                                    vidCategory = video.category
                                    vidDuration = video.durationLabel
                                    vidShort = video.shortVideo
                                    vidFeatured = video.featuredVideo
                                    vidAllowEmbed = video.allowEmbed
                                    vidOrder = video.sortOrder.toString()
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Replace or edit")
                                }
                                IconButton(onClick = { onDeleteVideo(video.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete video", tint = semantic.errorText)
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Publish Article", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(artTitle, { artTitle = it }, label = { Text("Title") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(artSummary, { artSummary = it }, label = { Text("Summary") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(artContent, { artContent = it }, label = { Text("Full Content") }, minLines = 3, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(artCategory, { artCategory = it }, label = { Text("Category (AI, Software, Space...)") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Featured Story", color = MaterialTheme.colorScheme.onSurface)
                            Switch(artFeatured, { artFeatured = it })
                        }
                        NeonGradientButton("Publish Article", {
                            if (artTitle.isNotBlank() && artSummary.isNotBlank() && artContent.isNotBlank()) {
                                onPublishArticle(artTitle, artSummary, artContent, artCategory, artFeatured)
                                artTitle = ""; artSummary = ""; artContent = ""
                            }
                        }, modifier = Modifier.fillMaxWidth())
                    }
                }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Create Competition & Send Announcement", style = MaterialTheme.typography.titleMedium, color = semantic.warningText)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(compTitle, { compTitle = it }, label = { Text("Competition Title") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(compPrize, { compPrize = it }, label = { Text("Prize") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(compRound, { compRound = it.filter(Char::isDigit).take(1) }, label = { Text("Round (1-3)") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (compTitle.isNotBlank() && compPrize.isNotBlank()) {
                                onCreateCompetition(compTitle, "Official CHENUX TECH timed challenge", compPrize, compRound.toIntOrNull() ?: 1, 120)
                                compTitle = ""; compPrize = ""
                            }
                        }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Create Competition") }
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(notifTitle, { notifTitle = it }, label = { Text("Announcement Title") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(notifBody, { notifBody = it }, label = { Text("Announcement Message") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (notifTitle.isNotBlank() && notifBody.isNotBlank()) {
                                onBroadcastNotification(notifTitle, notifBody)
                                notifTitle = ""; notifBody = ""
                            }
                        }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Broadcast Announcement") }
                    }
                }
            }
            2 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Announce Winner", style = MaterialTheme.typography.titleMedium, color = semantic.warningText)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(winnerInput, { winnerInput = it }, label = { Text("Winner Display Name") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        if (competitions.isEmpty()) {
                            Text("No competitions published yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            competitions.take(3).forEach { comp ->
                                OutlinedButton(onClick = {
                                    if (winnerInput.isNotBlank()) {
                                        onAnnounceWinner(comp.id, winnerInput)
                                        winnerInput = ""
                                    }
                                }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text("Set Winner for Round ${comp.roundNumber}")
                                }
                            }
                        }
                    }
                }
                if (allEntries.isEmpty()) {
                    item {
                        EmptyStateCard(title = "No entries to review", message = "Participant competition submissions will appear here.")
                    }
                } else {
                    items(allEntries, key = { it.id }) { entry ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderAccent = when (entry.reviewStatus) {
                                "flagged" -> semantic.warningText
                                "disqualified" -> semantic.errorText
                                else -> semantic.successText
                            },
                            padding = 12.dp
                        ) {
                            Text("${entry.displayName} • Round ${entry.roundNumber}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Score: ${entry.score} • Time: ${entry.timeTakenSeconds}s • Leave Events: ${entry.leaveEventsCount} • ${entry.reviewStatus.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onReviewEntry(entry.id, "approved") },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A7D4A), contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Approve") }
                                Button(
                                    onClick = { onReviewEntry(entry.id, "disqualified") },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Disqualify") }
                            }
                        }
                    }
                }
            }
            3 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("AI Provider & Feature Flags", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Enable Live Gemini AI", color = MaterialTheme.colorScheme.onSurface)
                            Switch(aiEnabled, { aiEnabled = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Enable Competitions", color = MaterialTheme.colorScheme.onSurface)
                            Switch(compsEnabled, { compsEnabled = it })
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(aiModel, { aiModel = it }, label = { Text("Active Model Label") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(dailyLimit, { dailyLimit = it.filter(Char::isDigit).take(4) }, label = { Text("Daily AI Usage Limit") }, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        NeonGradientButton("Save Configuration", {
                            onUpdateConfig(aiEnabled, aiModel, dailyLimit.toIntOrNull() ?: 50, compsEnabled, false)
                        }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            4 -> {
                if (allUsers.isEmpty()) {
                    item { EmptyStateCard(title = "No users loaded", message = "Registered accounts appear here.") }
                } else {
                    items(allUsers, key = { it.id }) { user ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                            Text(user.displayName.ifBlank { "Member" }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Comp Score: ${user.totalScore} • Lang: ${user.preferredLanguage.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
