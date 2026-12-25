package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.chenuxChipColors
import com.example.ui.theme.LocalChenuxColors

@Composable
fun CompetitionsScreen(
    competitions: List<Competition>,
    myEntries: List<CompetitionEntry>,
    leaderboardEntries: List<CompetitionEntry>,
    onBack: () -> Unit,
    onRegister: (Competition) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSubmitResult: (Competition, score: Int, timeTakenSeconds: Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onRecordLeaveEvent: (Competition) -> Unit
) {
    val strings = LocalAppStrings.current
    val semantic = LocalChenuxColors.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=Rounds, 1=Leaderboard, 2=History

    val combinedScore = myEntries
        .filter { it.reviewStatus != "disqualified" }
        .sumOf { it.score.toInt() }
    val roundsCompleted = myEntries.count { it.score > 0L }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("competitions_screen"),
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
                    strings.competitionsTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Combined 3-Round Championship Summary (Always uses real user data only)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0A2454), Color(0xFF073647))))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFFFFCA68), modifier = Modifier.size(26.dp))
                        Text("CHENUX 3-Round Championship", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Text(
                        "Combined score across Rounds 1, 2 & 3 decides the winner. Tie-breaker: fastest total completion time with clean integrity review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE2EEFF)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column {
                            Text(
                                if (myEntries.isEmpty()) "—" else "$combinedScore pts",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFF6CF3FF),
                                fontWeight = FontWeight.Bold
                            )
                            Text("Your Combined Score", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD0E1FA))
                        }
                        Column {
                            Text(
                                "$roundsCompleted / 3",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFFFCA68),
                                fontWeight = FontWeight.Bold
                            )
                            Text("Rounds Scored", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD0E1FA))
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Rounds (${competitions.size})") },
                    colors = chenuxChipColors()
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Leaderboard") },
                    colors = chenuxChipColors()
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    label = { Text("My History") },
                    colors = chenuxChipColors()
                )
            }
        }

        when (activeTab) {
            0 -> {
                if (competitions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No competitions published yet",
                            message = "Official competition rounds created by the administrator will appear here with real registration and scoring.",
                            icon = Icons.Rounded.EmojiEvents
                        )
                    }
                } else {
                    items(competitions, key = { it.id }) { comp ->
                        val myEntry = myEntries.firstOrNull { it.competitionId == comp.id }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderAccent = when (myEntry?.reviewStatus) {
                                "flagged" -> semantic.warningText
                                "disqualified" -> semantic.errorText
                                "approved" -> semantic.successText
                                else -> if (comp.status == "live") semantic.accentGlow.copy(alpha = 0.55f) else null
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "ROUND ${comp.roundNumber} • ${comp.status.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (comp.status == "live") semantic.accentText else semantic.warningText
                                )
                                Text(
                                    "${comp.durationSeconds}s timed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(comp.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(comp.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Text("Prize: ${comp.prize}", style = MaterialTheme.typography.labelLarge, color = semantic.warningText)
                            if (comp.winnerName.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Winner Announced: ${comp.winnerName}", style = MaterialTheme.typography.labelLarge, color = semantic.successText)
                            }
                            if (myEntry != null) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Registered • Score: ${myEntry.score} pts • Status: ${myEntry.reviewStatus.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (myEntry.reviewStatus) {
                                            "flagged" -> semantic.warningText
                                            "disqualified" -> semantic.errorText
                                            else -> semantic.successText
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Spacer(Modifier.height(12.dp))
                                NeonGradientButton(
                                    text = "Register Now",
                                    onClick = { onRegister(comp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "register_comp_${comp.id}"
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                val grouped = leaderboardEntries.groupBy { it.userId }.map { (_, entries) ->
                    val name = entries.firstOrNull()?.displayName ?: "Competitor"
                    val total = entries.sumOf { it.score.toInt() }
                    val time = entries.sumOf { it.timeTakenSeconds.toInt() }
                    Triple(name, total, time)
                }.sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenBy { it.third })

                if (grouped.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Leaderboard is empty",
                            message = "Once verified participants complete official competition rounds, live rankings will appear here.",
                            icon = Icons.Rounded.Leaderboard
                        )
                    }
                } else {
                    items(grouped.mapIndexed { i, v -> i + 1 to v }) { (rank, row) ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("#$rank", style = MaterialTheme.typography.titleLarge, color = if (rank == 1) semantic.warningText else semantic.accentText)
                                    Column {
                                        Text(row.first, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        Text("Time: ${row.third}s • Verified Clean", style = MaterialTheme.typography.labelSmall, color = semantic.successText)
                                    }
                                }
                                Text("${row.second} pts", style = MaterialTheme.typography.titleMedium, color = semantic.accentText, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            2 -> {
                if (myEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No competition history yet",
                            message = "When you register for and complete an official competition round, your results will appear here."
                        )
                    }
                } else {
                    items(myEntries, key = { it.id }) { entry ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                            Text(
                                "Round ${entry.roundNumber} • ${entry.reviewStatus.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.reviewStatus == "flagged") semantic.warningText else semantic.accentText
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Score: ${entry.score} pts  |  Time: ${entry.timeTakenSeconds}s  |  Leave events: ${entry.leaveEventsCount}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
