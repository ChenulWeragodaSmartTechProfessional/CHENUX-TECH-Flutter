package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BookmarkItem
import com.example.data.PulseCatalog
import com.example.data.PulseDigest
import com.example.data.PulseSource
import com.example.data.PulseStory
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownTextView
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.NeonPulseLoader
import com.example.ui.components.chenuxChipColors
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.theme.LocalChenuxColors
import com.example.ui.theme.SinhalaTypography
import com.example.ui.theme.containsSinhala

@Composable
fun PulseScreen(
    stories: List<PulseStory>,
    sources: List<PulseSource>,
    digests: List<PulseDigest>,
    bookmarks: List<BookmarkItem>,
    languageCode: String,
    initialStoryId: String? = null,
    liveDigestText: String? = null,
    isSummarizing: Boolean = false,
    onClearInitialStory: () -> Unit = {},
    onBack: () -> Unit,
    onOpenPreferences: () -> Unit,
    onToggleBookmark: (PulseStory) -> Unit,
    onGenerateBrief: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalChenuxColors.current
    val approvedStories = remember(stories) { stories.filter { it.status == "approved" } }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Latest, 1=Breaking, 2=Digest, 3=Events, 4=Releases
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var activeStory by remember { mutableStateOf<PulseStory?>(null) }
    var readInSinhala by remember(languageCode) { mutableStateOf(languageCode == "si") }

    LaunchedEffect(initialStoryId, approvedStories) {
        if (!initialStoryId.isNullOrBlank()) {
            val found = approvedStories.firstOrNull { it.id == initialStoryId }
            if (found != null) {
                activeStory = found
                onClearInitialStory()
            }
        }
    }

    if (activeStory != null) {
        PulseStoryDetailView(
            story = activeStory!!,
            saved = bookmarks.any { it.targetId == activeStory!!.id && it.targetType == "pulse_story" },
            readInSinhala = readInSinhala,
            onToggleLanguage = { readInSinhala = it },
            onBack = { activeStory = null },
            onToggleBookmark = { onToggleBookmark(activeStory!!) }
        )
        return
    }

    val filteredStories = remember(approvedStories, selectedTab, selectedCategory, searchQuery) {
        approvedStories.filter { s ->
            val tabOk = when (selectedTab) {
                1 -> s.breaking
                3 -> s.storyType == "event" || s.category == "International Technology Events"
                4 -> s.storyType == "release"
                else -> true
            }
            val catOk = selectedCategory == "All" || s.category == selectedCategory
            val qOk = searchQuery.isBlank() ||
                s.title.contains(searchQuery, true) ||
                s.summaryEn.contains(searchQuery, true) ||
                s.summarySi.contains(searchQuery, true) ||
                s.sourceName.contains(searchQuery, true)
            tabOk && catOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pulse_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column {
                        Text(
                            "CHENUX TECH Pulse",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Verified global tech updates & daily digest",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.accentText
                        )
                    }
                }
                IconButton(
                    onClick = onOpenPreferences,
                    modifier = Modifier.testTag("pulse_open_prefs_button")
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = "Notification Preferences",
                        tint = semantic.accentText
                    )
                }
            }
        }

        // Primary Pulse Feed Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("Latest", "Breaking", "Daily Digest", "Events", "Releases")
                items(tabs.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(tabs[idx]) },
                        colors = chenuxChipColors()
                    )
                }
            }
        }

        if (selectedTab == 2) {
            item {
                DailyDigestSection(
                    digests = digests,
                    approvedStories = approvedStories,
                    liveDigestText = liveDigestText,
                    isSummarizing = isSummarizing,
                    readInSinhala = readInSinhala,
                    onToggleLanguage = { readInSinhala = it },
                    onGenerateBrief = onGenerateBrief,
                    onOpenStory = { activeStory = it }
                )
            }
        } else {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Pulse stories or official sources...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = chenuxTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == "All",
                            onClick = { selectedCategory = "All" },
                            label = { Text("All (11)") },
                            colors = chenuxChipColors()
                        )
                    }
                    items(PulseCatalog.categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = chenuxChipColors()
                        )
                    }
                }
            }

            if (filteredStories.isEmpty()) {
                item {
                    val emptyMsg = when (selectedTab) {
                        1 -> "No breaking technology alerts have been published yet."
                        3 -> "No verified upcoming international technology events have been published yet."
                        4 -> "No verified product launches or release calendar entries have been collected yet."
                        else -> "No verified Pulse stories have been collected yet. Sync the 11 official HTTPS RSS feeds from Admin Console → Pulse (or set up the free GitHub Actions scheduler)—no fake news is ever shown."
                    }
                    EmptyStateCard(
                        title = "Awaiting Verified Updates",
                        message = emptyMsg,
                        icon = when (selectedTab) {
                            1 -> Icons.Rounded.Bolt
                            3 -> Icons.Rounded.Event
                            4 -> Icons.Rounded.CalendarMonth
                            else -> Icons.Rounded.Public
                        },
                        actionLabel = "Notification Settings",
                        onAction = onOpenPreferences
                    )
                }
            } else {
                items(filteredStories, key = { it.id }) { story ->
                    PulseStoryCard(
                        story = story,
                        saved = bookmarks.any { it.targetId == story.id && it.targetType == "pulse_story" },
                        preferSinhala = readInSinhala,
                        onClick = { activeStory = story },
                        onToggleBookmark = { onToggleBookmark(story) }
                    )
                }
            }
        }

        // Official Verified Feed Sources Footer Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderAccent = semantic.accentGlow.copy(alpha = 0.4f),
                padding = 14.dp
            ) {
                Text(
                    "Official Verified Sources (${if (sources.isEmpty()) PulseCatalog.officialSources.size else sources.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = semantic.accentText
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (sources.isEmpty()) {
                        PulseCatalog.officialSources.joinToString(" • ") { it.name }
                    } else {
                        sources.filter { it.enabled }.joinToString(" • ") { it.name }
                            .ifBlank { "All sources currently paused by admin." }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenPreferences,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Configure Pulse Alerts & Quiet Hours")
                }
            }
        }
    }
}

@Composable
private fun DailyDigestSection(
    digests: List<PulseDigest>,
    approvedStories: List<PulseStory>,
    liveDigestText: String?,
    isSummarizing: Boolean,
    readInSinhala: Boolean,
    onToggleLanguage: (Boolean) -> Unit,
    onGenerateBrief: (String) -> Unit,
    onOpenStory: (PulseStory) -> Unit
) {
    val semantic = LocalChenuxColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!readInSinhala, { onToggleLanguage(false) }, label = { Text("English") }, colors = chenuxChipColors())
            FilterChip(readInSinhala, { onToggleLanguage(true) }, label = { Text("සිංහල") }, colors = chenuxChipColors())
        }

        if (digests.isNotEmpty()) {
            val latest = digests.first()
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderAccent = semantic.accentGlow.copy(alpha = 0.65f)
            ) {
                Text("DAILY DIGEST • ${latest.dateLabel}", style = MaterialTheme.typography.labelSmall, color = semantic.accentText)
                Spacer(Modifier.height(6.dp))
                val headline = if (readInSinhala && latest.headlineSi.isNotBlank()) latest.headlineSi else latest.headlineEn
                Text(
                    headline,
                    style = if (containsSinhala(headline)) SinhalaTypography.articleCardTitle else MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                val summary = if (readInSinhala && latest.summarySi.isNotBlank()) latest.summarySi else latest.summaryEn
                MarkdownTextView(summary)

                val topStories = approvedStories.filter { it.id in latest.topStoryIds }
                if (topStories.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Referenced Verified Stories", style = MaterialTheme.typography.titleSmall, color = semantic.accentText)
                    Spacer(Modifier.height(6.dp))
                    topStories.forEach { st ->
                        Text(
                            text = "• ${st.title} (${st.sourceName})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
        } else {
            EmptyStateCard(
                title = "No Daily Digest Published Yet",
                message = "Publish a daily digest from verified approved stories in Admin Console → Pulse, or run the free GitHub Actions scheduler.",
                icon = Icons.Rounded.AutoAwesome
            )
        }

        if (approvedStories.isNotEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Generate Live Brief from Verified Stories", style = MaterialTheme.typography.titleSmall, color = semantic.accentText)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Uses Gemini via Firebase AI Logic to summarize only the real approved Pulse stories currently synced.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                if (isSummarizing) {
                    NeonPulseLoader("Summarizing verified stories...")
                } else {
                    NeonGradientButton(
                        text = if (readInSinhala) "සිංහල සාරාංශය සාදන්න" else "Generate AI Brief",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { onGenerateBrief(if (readInSinhala) "si" else "en") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!liveDigestText.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    MarkdownTextView(liveDigestText)
                }
            }
        }
    }
}

@Composable
private fun PulseStoryCard(
    story: PulseStory,
    saved: Boolean,
    preferSinhala: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val semantic = LocalChenuxColors.current
    val summary = if (preferSinhala && story.summarySi.isNotBlank()) story.summarySi else story.summaryEn
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderAccent = when {
            story.breaking -> semantic.errorText.copy(alpha = 0.7f)
            story.storyType == "event" -> semantic.warningText.copy(alpha = 0.6f)
            else -> null
        },
        onClick = onClick,
        padding = 0.dp
    ) {
        if (story.imageUrl.startsWith("https://")) {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                AsyncImage(
                    model = story.imageUrl,
                    contentDescription = story.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                )
            }
        }
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (story.breaking) {
                        Surface(color = Color(0xFFB3261E), shape = RoundedCornerShape(6.dp)) {
                            Text("BREAKING", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    } else if (story.storyType == "release") {
                        Icon(Icons.Rounded.NewReleases, contentDescription = null, tint = semantic.accentText, modifier = Modifier.size(16.dp))
                    } else if (story.storyType == "event") {
                        Icon(Icons.Rounded.Event, contentDescription = null, tint = semantic.warningText, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        "${story.sourceName} • ${story.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Bookmark Pulse story",
                        tint = if (saved) semantic.accentText else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                story.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    summary,
                    style = if (containsSinhala(summary)) SinhalaTypography.label else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(story.publishedDateLabel.ifBlank { "Verified" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (story.eventDateLabel.isNotBlank()) {
                    Text("Date: ${story.eventDateLabel}", style = MaterialTheme.typography.labelSmall, color = semantic.warningText)
                }
            }
        }
    }
}

@Composable
private fun PulseStoryDetailView(
    story: PulseStory,
    saved: Boolean,
    readInSinhala: Boolean,
    onToggleLanguage: (Boolean) -> Unit,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalChenuxColors.current
    val summary = if (readInSinhala && story.summarySi.isNotBlank()) story.summarySi else story.summaryEn

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pulse_story_detail"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Row {
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (saved) semantic.accentText else MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "${story.title}\n\n$summary\n\nSource (${story.sourceName}): ${story.sourceUrl}")
                        }
                        context.startActivity(Intent.createChooser(send, "Share Pulse story"))
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }

        if (story.imageUrl.startsWith("https://")) {
            item {
                AsyncImage(
                    model = story.imageUrl,
                    contentDescription = story.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${story.sourceName} • ${story.category.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.accentText
                )
                Text(
                    story.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (story.publishedDateLabel.isNotBlank()) {
                    Text(
                        "Published: ${story.publishedDateLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (story.eventDateLabel.isNotBlank()) {
                    Text(
                        "Scheduled Event / Release: ${story.eventDateLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.warningText
                    )
                }
            }
        }

        if (story.summarySi.isNotBlank()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!readInSinhala, { onToggleLanguage(false) }, label = { Text("English") }, colors = chenuxChipColors())
                    FilterChip(readInSinhala, { onToggleLanguage(true) }, label = { Text("සිංහල") }, colors = chenuxChipColors())
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                Text(
                    "Original CHENUX Summary",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.accentText
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    summary.ifBlank { "Open the official source article below for full verified details." },
                    style = if (containsSinhala(summary)) SinhalaTypography.articleBody else MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (story.sourceUrl.startsWith("https://")) {
            item {
                NeonGradientButton(
                    text = "Read Full Story at ${story.sourceName}",
                    icon = Icons.Rounded.OpenInNew,
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(story.sourceUrl)))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
