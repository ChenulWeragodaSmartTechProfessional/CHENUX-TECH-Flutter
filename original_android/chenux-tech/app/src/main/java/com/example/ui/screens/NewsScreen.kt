package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.data.Article
import com.example.data.BookmarkItem
import com.example.data.CuratedContent
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownTextView
import com.example.ui.components.chenuxChipColors
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.theme.LocalChenuxColors
import com.example.ui.theme.SinhalaTypography
import com.example.ui.theme.containsSinhala

@Composable
fun NewsScreen(
    articles: List<Article>,
    bookmarks: List<BookmarkItem>,
    initialArticle: Article? = null,
    onClearInitialArticle: () -> Unit = {},
    onOpenPulse: () -> Unit = {},
    onToggleBookmark: (Article) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val semantic = LocalChenuxColors.current
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var activeArticle by remember { mutableStateOf(initialArticle) }

    LaunchedEffect(initialArticle) {
        if (initialArticle != null) {
            activeArticle = initialArticle
        }
    }

    if (activeArticle != null) {
        val article = activeArticle!!
        val saved = bookmarks.any { it.targetId == article.id && it.targetType == "article" }
        val isSinhala = containsSinhala(article.title) || containsSinhala(article.content)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("article_detail_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        activeArticle = null
                        onClearInitialArticle()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to articles",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row {
                        IconButton(onClick = { onToggleBookmark(article) }) {
                            Icon(
                                if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Bookmark article",
                                tint = if (saved) semantic.accentText else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${article.title}\n\n${article.summary}\n— CHENUX TECH")
                            }
                            context.startActivity(Intent.createChooser(send, "Share article"))
                        }) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = "Share article",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            // Cover Image Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF0048A8), Color(0xFF007691))))
                ) {
                    if (article.coverResId != null) {
                        Image(
                            painter = painterResource(article.coverResId),
                            contentDescription = article.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.86f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = article.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7BF2FF)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = article.title,
                            style = if (isSinhala) SinhalaTypography.articleTitle else MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                }
            }

            // Author & Reading Time Meta
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = article.authorName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "${article.readTimeMinutes} min read",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (article.publishedDateLabel.isNotBlank()) {
                        Text(
                            text = "• ${article.publishedDateLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Intro Summary Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderAccent = semantic.accentGlow.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = article.summary,
                        style = if (containsSinhala(article.summary)) SinhalaTypography.articleSummary else MaterialTheme.typography.titleSmall,
                        color = semantic.accentText
                    )
                }
            }

            // Full Structured Article Body (Sinhala typography + headings + bullets + code)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                    if (isSinhala) {
                        SinhalaArticleBody(content = article.content)
                    } else {
                        MarkdownTextView(markdown = article.content)
                    }
                }
            }

            // Key Takeaways Section
            if (article.keyTakeaways.isNotEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderAccent = semantic.successText.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = if (isSinhala) "ප්‍රධාන කරුණු (Key Takeaways)" else "Key Takeaways",
                            style = if (isSinhala) SinhalaTypography.articleSubheading else MaterialTheme.typography.titleMedium,
                            color = semantic.successText
                        )
                        Spacer(Modifier.height(10.dp))
                        article.keyTakeaways.forEach { point ->
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = semantic.successText,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(18.dp)
                                )
                                Text(
                                    text = point,
                                    style = if (containsSinhala(point)) SinhalaTypography.articleBody else MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Authoritative Reference Links
            if (article.references.isNotEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isSinhala) "මූලාශ්‍ර සහ වැඩිදුර කියවීමට (References)" else "References",
                            style = if (isSinhala) SinhalaTypography.articleSubheading else MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        article.references.forEach { ref ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ref.url)))
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = ref.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = semantic.accentText,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    Icons.Rounded.OpenInNew,
                                    contentDescription = "Open reference",
                                    tint = semantic.accentText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val filtered = remember(articles, selectedCategory, searchQuery) {
        articles.filter { a ->
            (selectedCategory == "All" || a.category.equals(selectedCategory, true)) &&
                (searchQuery.isBlank() ||
                    a.title.contains(searchQuery, true) ||
                    a.summary.contains(searchQuery, true))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("news_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    strings.newsTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "Original CHENUX TECH guides in සිංහල & English",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderAccent = semantic.accentGlow.copy(alpha = 0.5f),
                onClick = onOpenPulse,
                padding = 12.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CHENUX TECH Pulse", style = MaterialTheme.typography.titleSmall, color = semantic.accentText)
                        Text(
                            "Live global tech alerts, daily digest, events & releases",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("Open →", style = MaterialTheme.typography.labelLarge, color = semantic.accentText)
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search AI, Cloud, Quantum, Wi-Fi, Space...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chenuxTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CuratedContent.newsCategories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        colors = chenuxChipColors()
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No articles found",
                    message = "Try another category or clear your search filter."
                )
            }
        } else {
            val featured = filtered.firstOrNull { it.featured }
            if (featured != null) {
                item {
                    ArticleListCard(
                        article = featured,
                        saved = bookmarks.any { it.targetId == featured.id && it.targetType == "article" },
                        featuredBadge = true,
                        onClick = { activeArticle = featured },
                        onToggleBookmark = { onToggleBookmark(featured) }
                    )
                }
            }
            items(filtered.filter { it.id != featured?.id }, key = { it.id }) { article ->
                ArticleListCard(
                    article = article,
                    saved = bookmarks.any { it.targetId == article.id && it.targetType == "article" },
                    featuredBadge = false,
                    onClick = { activeArticle = article },
                    onToggleBookmark = { onToggleBookmark(article) }
                )
            }
        }
    }
}

@Composable
private fun ArticleListCard(
    article: Article,
    saved: Boolean,
    featuredBadge: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val semantic = LocalChenuxColors.current
    val isSinhala = containsSinhala(article.title)
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderAccent = if (featuredBadge) semantic.accentGlow.copy(alpha = 0.65f) else null,
        onClick = onClick,
        padding = 0.dp
    ) {
        if (article.coverResId != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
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
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                            )
                        )
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.74f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (featuredBadge) "FEATURED • ${article.category.uppercase()}" else article.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7BF2FF),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${article.authorName} • ${article.readTimeMinutes} min read",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.accentText
                )
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (saved) semantic.accentText else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = article.title,
                style = if (isSinhala) SinhalaTypography.articleCardTitle else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = if (featuredBadge) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = article.summary,
                style = if (containsSinhala(article.summary)) SinhalaTypography.label else MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SinhalaArticleBody(content: String) {
    val semantic = LocalChenuxColors.current
    val lines = content.lines()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(2.dp))
                line.startsWith("## ") -> {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = line.removePrefix("## "),
                        style = SinhalaTypography.articleSubheading,
                        color = semantic.accentText
                    )
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "•",
                            style = SinhalaTypography.articleBody,
                            color = semantic.accentText,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = line.drop(2).replace("**", "").replace("`", ""),
                            style = SinhalaTypography.articleBody,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                line.matches(Regex("^\\d+\\.\\s+.*")) -> {
                    Text(
                        text = line.replace("**", "").replace("`", ""),
                        style = SinhalaTypography.articleBody,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
                else -> {
                    Text(
                        text = line.replace("**", "").replace("`", ""),
                        style = SinhalaTypography.articleBody,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
