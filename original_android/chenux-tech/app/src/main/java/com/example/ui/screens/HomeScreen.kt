package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalAppStrings
import com.example.data.AppNotification
import com.example.data.Article
import com.example.data.Competition
import com.example.data.CuratedContent
import com.example.data.VideoItem
import com.example.ui.components.BrandMarkBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalChenuxColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SinhalaTypography
import com.example.ui.theme.containsSinhala
import java.util.Calendar

@Composable
fun HomeScreen(
    displayName: String,
    articles: List<Article>,
    videos: List<VideoItem>,
    competitions: List<Competition>,
    notifications: List<AppNotification>,
    pulseApprovedCount: Int = 0,
    onOpenPulse: () -> Unit = {},
    onOpenAi: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenToolById: (String) -> Unit,
    onOpenNews: () -> Unit,
    onOpenArticle: (Article) -> Unit,
    onOpenVideos: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onOpenCompetitions: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val semantic = LocalChenuxColors.current
    var searchQuery by remember { mutableStateOf("") }
    val greeting = remember(strings) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> strings.greetingMorning
            hour < 17 -> strings.greetingAfternoon
            else -> strings.greetingEvening
        }
    }

    val featuredArticles = remember(articles, searchQuery) {
        if (searchQuery.isBlank()) articles.take(3)
        else articles.filter {
            it.title.contains(searchQuery, true) ||
                it.summary.contains(searchQuery, true) ||
                it.category.contains(searchQuery, true)
        }.take(3)
    }

    val featuredVideos = remember(videos) {
        val longForm = videos.filter { !it.shortVideo }
        val explicitlyFeatured = longForm.filter { it.featuredVideo }.take(3)
        if (explicitlyFeatured.isNotEmpty()) explicitlyFeatured else longForm.take(3)
    }

    val filteredCompetitions = remember(competitions, searchQuery) {
        if (searchQuery.isBlank()) competitions.take(2)
        else competitions.filter { it.title.contains(searchQuery, true) }.take(2)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Greeting Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    BrandMarkBadge(size = 42.dp)
                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.accentText
                        )
                        Text(
                            text = displayName.ifBlank { "CHENUX Member" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    onClick = onOpenProfile,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, semantic.accentGlow.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_profile_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "C",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Announcement Banner from Admin if present
        if (notifications.isNotEmpty()) {
            val latest = notifications.first()
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderAccent = semantic.accentGlow.copy(alpha = 0.55f),
                    padding = 14.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = semantic.accentText,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(latest.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                latest.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchPlaceholder, style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chenuxTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input")
            )
        }

        // Featured Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenAi)
            ) {
                Image(
                    painter = painterResource(R.drawable.chenux_banner),
                    contentDescription = "CHENUX TECH Featured Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.84f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.tagline,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Bilingual AI • Sinhala Tech Articles • 13 Live Tools",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD6EFFF)
                        )
                    }
                    Surface(
                        onClick = onOpenAi,
                        shape = CircleShape,
                        color = ElectricBlue,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open AI", tint = Color.White)
                        }
                    }
                }
            }
        }

        // CHENUX TECH Pulse Entry Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_pulse_card"),
                borderAccent = semantic.accentGlow.copy(alpha = 0.65f),
                onClick = onOpenPulse,
                padding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF0052B8), Color(0xFF00839E)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CHENUX TECH Pulse", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
                        Text(
                            if (pulseApprovedCount > 0) "$pulseApprovedCount verified global stories • Daily Digest & Alerts"
                            else "Global verified news feed • 11 official sources • Daily Digest",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open Pulse", tint = semantic.accentText)
                }
            }
        }

        // Quick-Access Feature Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = strings.quickAccess)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile(Icons.Rounded.AutoAwesome, "CHENUX AI", ElectricBlue, onOpenAi, Modifier.weight(1f), "quick_ai_tile")
                    QuickTile(Icons.Rounded.PlayCircle, strings.videosTitle, Color(0xFF4C5FD5), onOpenVideos, Modifier.weight(1f), "quick_videos_tile")
                    QuickTile(Icons.Rounded.EmojiEvents, strings.competitionsTitle, Color(0xFFB45309), onOpenCompetitions, Modifier.weight(1f), "quick_compete_tile")
                    QuickTile(Icons.Rounded.QrCode2, strings.navTools, Color(0xFF007A94), onOpenTools, Modifier.weight(1f), "quick_tools_tile")
                }
            }
        }

        // AI Assistant Shortcut
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderAccent = semantic.accentGlow.copy(alpha = 0.55f),
                onClick = onOpenAi
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF005BD1), Color(0xFF00839E)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.askAiShortcut, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Ask programming, cloud, AI, or hardware questions in Sinhala & English.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                NeonGradientButton(
                    text = "Launch CHENUX AI",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onOpenAi,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "launch_ai_button"
                )
            }
        }

        // Latest 3 Official Sinhala Articles (Featured on Home)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = strings.latestNews, actionLabel = strings.seeAll, onAction = onOpenNews)
                if (featuredArticles.isEmpty()) {
                    EmptyStateCard(
                        title = "No matching articles",
                        message = "Try a different search keyword or browse all published tech articles."
                    )
                } else {
                    featuredArticles.forEach { article ->
                        val isSinhala = containsSinhala(article.title)
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenArticle(article) },
                            padding = 0.dp
                        ) {
                            if (article.coverResId != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(142.dp)
                                ) {
                                    Image(
                                        painter = painterResource(article.coverResId),
                                        contentDescription = article.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                                )
                                            )
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = article.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF7BF2FF),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "${article.readTimeMinutes} min read",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.padding(14.dp)) {
                                if (article.coverResId == null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(article.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = semantic.accentText)
                                        Text("${article.readTimeMinutes} min read", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                                Text(
                                    text = article.title,
                                    style = if (isSinhala) SinhalaTypography.articleCardTitle else MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = article.summary,
                                    style = if (containsSinhala(article.summary)) SinhalaTypography.label else MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Featured Real CHENUX TECH YouTube Videos
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = strings.latestVideos, actionLabel = strings.seeAll, onAction = onOpenVideos)
                if (featuredVideos.isEmpty()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderAccent = Color(0xFFE53935).copy(alpha = 0.55f),
                        padding = 16.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFFE53935).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(28.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("CHENUX TECH (${CuratedContent.YOUTUBE_HANDLE})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "No featured videos have been added yet. Visit our official YouTube channel or add verified video URLs in Admin Console.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeonGradientButton(
                                text = "Open Videos",
                                icon = Icons.Rounded.PlayArrow,
                                onClick = onOpenVideos,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CuratedContent.YOUTUBE_SUBSCRIBE_URL)))
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFD32F2F),
                                modifier = Modifier.height(50.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Subscriptions, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("Subscribe", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(featuredVideos, key = { it.id }) { video ->
                            GlassCard(
                                modifier = Modifier.width(230.dp),
                                onClick = { onOpenVideo(video) },
                                padding = 10.dp
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(118.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF0A1D3D)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = "https://img.youtube.com/vi/${video.youtubeId}/hqdefault.jpg",
                                        contentDescription = video.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.68f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                    if (video.durationLabel.isNotBlank()) {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.78f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                        ) {
                                            Text(
                                                text = video.durationLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(video.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text(video.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Popular Tools
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = strings.popularTools, actionLabel = strings.seeAll, onAction = onOpenTools)
                val topTools = listOf(
                    Triple("qr", "QR Code", Icons.Rounded.QrCode2),
                    Triple("password", "Password", Icons.Rounded.Security),
                    Triple("json", "JSON", Icons.Rounded.Code),
                    Triple("counter", "Word Count", Icons.Rounded.TextFields)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(topTools) { (id, title, icon) ->
                        GlassCard(
                            modifier = Modifier.width(126.dp),
                            onClick = { onOpenToolById(id) },
                            padding = 14.dp
                        ) {
                            Icon(icon, contentDescription = title, tint = semantic.accentText, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Real Competitions Section (Empty state if none published)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = strings.upcomingCompetitions, actionLabel = strings.seeAll, onAction = onOpenCompetitions)
                if (filteredCompetitions.isEmpty()) {
                    EmptyStateCard(
                        title = "No active competitions",
                        message = "When CHENUX TECH announces an official competition round, it will appear here.",
                        icon = Icons.Rounded.EmojiEvents,
                        actionLabel = "Open Competitions",
                        onAction = onOpenCompetitions
                    )
                } else {
                    filteredCompetitions.forEach { comp ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderAccent = semantic.warningText.copy(alpha = 0.55f),
                            onClick = onOpenCompetitions,
                            padding = 14.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ROUND ${comp.roundNumber} • ${comp.status.uppercase()}", style = MaterialTheme.typography.labelSmall, color = semantic.warningText)
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = semantic.warningText, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(comp.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(2.dp))
                            Text("Prize: ${comp.prize}", style = MaterialTheme.typography.bodySmall, color = semantic.accentText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    GlassCard(
        modifier = modifier.testTag(testTag),
        onClick = onClick,
        padding = 10.dp,
        shape = RoundedCornerShape(18.dp),
        borderAccent = accent.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
