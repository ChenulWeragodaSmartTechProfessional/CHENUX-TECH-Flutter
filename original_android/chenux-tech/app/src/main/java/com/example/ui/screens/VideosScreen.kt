package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.core.LocalAppStrings
import com.example.data.BookmarkItem
import com.example.data.CuratedContent
import com.example.data.VideoItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.chenuxChipColors
import com.example.ui.theme.LocalChenuxColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideosScreen(
    videos: List<VideoItem>,
    bookmarks: List<BookmarkItem>,
    initialVideo: VideoItem? = null,
    onBack: () -> Unit,
    onToggleBookmark: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val semantic = LocalChenuxColors.current
    var showShortsOnly by remember { mutableStateOf(false) }
    var playingVideo by remember { mutableStateOf(initialVideo) }

    val longFormVideos = remember(videos) {
        videos.filter { !it.shortVideo }
            .sortedWith(compareByDescending<VideoItem> { it.featuredVideo }.thenBy { it.sortOrder })
    }
    val shortsVideos = remember(videos) {
        videos.filter { it.shortVideo }.sortedBy { it.sortOrder }
    }
    val activeList = if (showShortsOnly) shortsVideos else longFormVideos

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("videos_screen"),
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
                Text(
                    strings.videosTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Official CHENUX TECH YouTube Channel Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderAccent = Color(0xFFE53935).copy(alpha = 0.65f),
                padding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "CHENUX TECH",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            CuratedContent.YOUTUBE_HANDLE,
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.accentText
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Official channel • Videos & Shorts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(CuratedContent.YOUTUBE_SUBSCRIBE_URL))
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD32F2F),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Subscriptions, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Subscribe")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CuratedContent.YOUTUBE_VIDEOS_URL)))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Videos Page", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CuratedContent.YOUTUBE_SHORTS_URL)))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Shorts Page", maxLines = 1)
                    }
                }
            }
        }

        // Embedded YouTube Player (when allowEmbed == true) or Watch on YouTube fallback
        if (playingVideo != null) {
            val video = playingVideo!!
            val safeId = video.youtubeId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            val watchUrl = "https://www.youtube.com/watch?v=$safeId"
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderAccent = semantic.accentGlow.copy(alpha = 0.7f),
                    padding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            video.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { playingVideo = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close player")
                        }
                    }
                    if (video.allowEmbed && safeId.isNotBlank()) {
                        val safeEmbedUrl = "https://www.youtube-nocookie.com/embed/$safeId?rel=0"
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = false
                                    webViewClient = WebViewClient()
                                    loadUrl(safeEmbedUrl)
                                }
                            },
                            update = { it.loadUrl(safeEmbedUrl) }
                        )
                        Spacer(Modifier.height(8.dp))
                    } else {
                        Text(
                            "Embedding is disabled for this video. Watch it directly on YouTube below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Button(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl)))
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD32F2F),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Watch on YouTube")
                    }
                }
            }
        }

        // Toggle Videos / Shorts
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !showShortsOnly,
                    onClick = { showShortsOnly = false },
                    label = { Text("Long-Form (${longFormVideos.size})") },
                    colors = chenuxChipColors()
                )
                FilterChip(
                    selected = showShortsOnly,
                    onClick = { showShortsOnly = true },
                    label = { Text("Shorts (${shortsVideos.size})") },
                    colors = chenuxChipColors()
                )
            }
        }

        if (activeList.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (showShortsOnly) "No Shorts added yet" else "No featured videos added yet",
                    message = "Admin can paste verified @chenuxtech YouTube video URLs inside Admin Console → Videos to feature up to three long-form videos here.",
                    icon = Icons.Rounded.PlayCircle,
                    actionLabel = if (showShortsOnly) "Open @chenuxtech Shorts" else "Open @chenuxtech Videos",
                    onAction = {
                        val url = if (showShortsOnly) CuratedContent.YOUTUBE_SHORTS_URL else CuratedContent.YOUTUBE_VIDEOS_URL
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                )
            }
        } else {
            items(activeList, key = { it.id }) { video ->
                val saved = bookmarks.any { it.targetId == video.id && it.targetType == "video" }
                val safeId = video.youtubeId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                val watchUrl = "https://www.youtube.com/watch?v=$safeId"
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderAccent = if (video.featuredVideo && !video.shortVideo) semantic.accentGlow.copy(alpha = 0.5f) else null,
                    onClick = { playingVideo = video },
                    padding = 12.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0A1D3D)),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = "https://img.youtube.com/vi/$safeId/hqdefault.jpg",
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.68f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        if (video.featuredVideo && !video.shortVideo) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    "FEATURED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF7BF2FF),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (video.durationLabel.isNotBlank()) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    video.durationLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        video.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val meta = listOf(video.category, video.viewsLabel).filter { it.isNotBlank() }.joinToString(" • ")
                        Text(
                            meta.ifBlank { CuratedContent.YOUTUBE_HANDLE },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            IconButton(onClick = { onToggleBookmark(video) }) {
                                Icon(
                                    if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (saved) semantic.accentText else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${video.title}\n$watchUrl")
                                }
                                context.startActivity(Intent.createChooser(send, "Share video"))
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share video")
                            }
                        }
                    }
                }
            }
        }
    }
}
