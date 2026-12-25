package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PulseCatalog
import com.example.data.PulseConfig
import com.example.data.PulseScheduledNotification
import com.example.data.PulseSource
import com.example.data.PulseStats
import com.example.data.PulseStory
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.chenuxChipColors
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.theme.LocalChenuxColors

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminPulseSection(
    subTab: Int,
    onSelectSubTab: (Int) -> Unit,
    stories: List<PulseStory>,
    sources: List<PulseSource>,
    scheduledNotifications: List<PulseScheduledNotification>,
    pulseConfig: PulseConfig,
    pulseStats: PulseStats,
    isSyncingFeeds: Boolean = false,
    syncProgressText: String? = null,
    isSummarizing: Boolean = false,
    onSyncFeedsNow: () -> Unit = {},
    onGenerateDigestNow: () -> Unit = {},
    onSendPreviewNotification: (title: String, msg: String, type: String) -> Unit = { _, _, _ -> },
    onModerateStory: (storyId: String, status: String, breaking: Boolean?) -> Unit,
    onDeleteStory: (String) -> Unit,
    onSeedOfficialSources: () -> Unit,
    onAddSource: (name: String, feedUrl: String, category: String) -> Unit,
    onToggleSource: (sourceId: String, enabled: Boolean, resetFailures: Boolean) -> Unit,
    onScheduleNotification: (title: String, msg: String, cat: String, type: String, lang: String, storyId: String, label: String, epochMs: Long) -> Unit,
    onCancelNotification: (String) -> Unit,
    onSaveConfig: (PulseConfig) -> Unit
) {
    item {
        val pendingCount = stories.count { it.status == "pending" }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(subTab == 0, { onSelectSubTab(0) }, label = { Text("Queue ($pendingCount)") }, colors = chenuxChipColors())
            FilterChip(subTab == 1, { onSelectSubTab(1) }, label = { Text("Notify (${scheduledNotifications.count { it.status == "scheduled" }})") }, colors = chenuxChipColors())
            FilterChip(subTab == 2, { onSelectSubTab(2) }, label = { Text("Sources (${sources.size})") }, colors = chenuxChipColors())
            FilterChip(subTab == 3, { onSelectSubTab(3) }, label = { Text("Config & Stats") }, colors = chenuxChipColors())
        }
    }

    when (subTab) {
        0 -> {
            item {
                val semantic = LocalChenuxColors.current
                GlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = semantic.accentGlow.copy(alpha = 0.5f), padding = 14.dp) {
                    Text("Free In-App Pulse Sync (Spark Plan)", style = MaterialTheme.typography.titleSmall, color = semantic.accentText)
                    Spacer(Modifier.height(4.dp))
                    Text("Fetch the 11 verified official HTTPS RSS feeds directly—zero paid Blaze plan required.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    if (isSyncingFeeds) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        Text(syncProgressText ?: "Syncing official feeds...", style = MaterialTheme.typography.labelSmall, color = semantic.accentText)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeonGradientButton(
                                text = "Sync Official Feeds",
                                icon = Icons.Rounded.Sync,
                                onClick = onSyncFeedsNow,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onGenerateDigestNow,
                            enabled = !isSummarizing && stories.any { it.status == "approved" },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (isSummarizing) "Generating Digest..." else "Publish Daily Digest from Approved")
                        }
                    }
                }
            }
            if (stories.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No collected Pulse stories yet",
                        message = "Tap 'Sync Official Feeds' above to fetch verified news from Google, Microsoft, Apple, Samsung, OpenAI, NASA, ESA, NVIDIA, GitHub, Android Developers, and Mozilla for free."
                    )
                }
            } else {
                items(stories, key = { it.id }) { st ->
                    val semantic = LocalChenuxColors.current
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderAccent = when (st.status) {
                            "approved" -> semantic.successText.copy(alpha = 0.5f)
                            "rejected" -> semantic.errorText.copy(alpha = 0.5f)
                            else -> semantic.warningText.copy(alpha = 0.6f)
                        },
                        padding = 12.dp
                    ) {
                        Text(st.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${st.sourceName} • ${st.category} • ${st.status.uppercase()}${if (st.breaking) " • BREAKING" else ""}", style = MaterialTheme.typography.labelSmall, color = semantic.accentText)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { onModerateStory(st.id, "approved", st.breaking) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A7D4A), contentColor = Color.White),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Text(" Approve")
                            }
                            Button(
                                onClick = { onModerateStory(st.id, "rejected", false) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null)
                                Text(" Reject")
                            }
                            IconButton(onClick = { onDeleteStory(st.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = semantic.errorText)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { onModerateStory(st.id, st.status, !st.breaking) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (st.breaking) "Remove Breaking Flag" else "Mark as Breaking")
                        }
                    }
                }
            }
        }
        1 -> {
            item {
                AdminScheduleNotificationCard(
                    onScheduleNotification = onScheduleNotification,
                    onSendPreviewNotification = onSendPreviewNotification
                )
            }
            if (scheduledNotifications.isEmpty()) {
                item {
                    EmptyStateCard(title = "No scheduled notifications", message = "Queue notifications here for free GitHub Actions FCM dispatch, or tap 'Preview on This Device' above to test immediately.")
                }
            } else {
                items(scheduledNotifications, key = { it.id }) { notif ->
                    val semantic = LocalChenuxColors.current
                    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(notif.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${notif.notificationType.uppercase()} • ${notif.targetLanguage.uppercase()} • ${notif.scheduledForLabel} • ${notif.status.uppercase()}", style = MaterialTheme.typography.labelSmall, color = semantic.accentText)
                            }
                            if (notif.status == "scheduled") {
                                IconButton(onClick = { onCancelNotification(notif.id) }) {
                                    Icon(Icons.Rounded.Cancel, contentDescription = "Cancel notification", tint = semantic.errorText)
                                }
                            }
                        }
                    }
                }
            }
        }
        2 -> {
            item {
                AdminAddSourceCard(
                    isSyncingFeeds = isSyncingFeeds,
                    syncProgressText = syncProgressText,
                    onSyncFeedsNow = onSyncFeedsNow,
                    onSeedOfficialSources = onSeedOfficialSources,
                    onAddSource = onAddSource
                )
            }
            if (sources.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No sources configured in Firestore",
                        message = "Tap 'Seed 11 Official Sources' above to populate Google, Microsoft, Apple, Samsung, OpenAI, NASA, ESA, NVIDIA, GitHub, Android Developers, and Mozilla."
                    )
                }
            } else {
                items(sources, key = { it.id }) { src ->
                    val semantic = LocalChenuxColors.current
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderAccent = if (src.consecutiveFailures >= 3) semantic.errorText.copy(alpha = 0.6f) else null,
                        padding = 12.dp
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(src.feedUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${src.category} • ${src.lastFetchStatus.uppercase()} • Fails: ${src.consecutiveFailures}", style = MaterialTheme.typography.labelSmall, color = if (src.consecutiveFailures >= 3) semantic.errorText else semantic.accentText)
                            }
                            Switch(checked = src.enabled, onCheckedChange = { onToggleSource(src.id, it, false) })
                        }
                        if (src.consecutiveFailures > 0) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { onToggleSource(src.id, true, true) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Text(" Reset Failures & Re-enable")
                            }
                        }
                    }
                }
            }
        }
        3 -> {
            item {
                AdminPulseStatsCard(stats = pulseStats, stories = stories, sources = sources)
            }
            item {
                AdminPulseConfigCard(config = pulseConfig, onSaveConfig = onSaveConfig)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminScheduleNotificationCard(
    onScheduleNotification: (String, String, String, String, String, String, String, Long) -> Unit,
    onSendPreviewNotification: (String, String, String) -> Unit
) {
    val semantic = LocalChenuxColors.current
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Artificial Intelligence") }
    var type by remember { mutableStateOf("announcement") }
    var lang by remember { mutableStateOf("all") }
    var delayHours by remember { mutableIntStateOf(0) } // 0 = immediate queue
    var error by remember { mutableStateOf<String?>(null) }

    GlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = semantic.accentGlow.copy(alpha = 0.5f)) {
        Text("Publish or Schedule Push Notification", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(title, { title = it.take(120) }, label = { Text("Notification Title") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(message, { message = it.take(500) }, label = { Text("Message Body") }, minLines = 2, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("breaking", "digest", "event", "announcement").forEach { t ->
                FilterChip(type == t, { type = t }, label = { Text(t.replaceFirstChar(Char::uppercase)) }, colors = chenuxChipColors())
            }
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All", "en" to "EN", "si" to "SI").forEach { (k, lbl) ->
                FilterChip(lang == k, { lang = k }, label = { Text(lbl) }, colors = chenuxChipColors())
            }
            listOf(0 to "Send Next Run", 1 to "+1h", 6 to "+6h", 24 to "+24h").forEach { (h, lbl) ->
                FilterChip(delayHours == h, { delayHours = h }, label = { Text(lbl) }, colors = chenuxChipColors())
            }
        }
        Spacer(Modifier.height(8.dp))
        NeonGradientButton(
            text = if (delayHours == 0) "Queue Immediate Notification" else "Schedule (+${delayHours}h)",
            onClick = {
                if (title.isBlank() || message.isBlank()) {
                    error = "Enter both a title and message."
                } else {
                    val epoch = System.currentTimeMillis() + delayHours * 3600_000L
                    val label = if (delayHours == 0) "Immediate (next dispatch)" else "In ${delayHours}h"
                    onScheduleNotification(title, message, category, type, lang, "", label, epoch)
                    title = ""; message = ""; error = null
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                if (title.isBlank() || message.isBlank()) {
                    error = "Enter both a title and message."
                } else {
                    onSendPreviewNotification(title, message, type)
                    error = null
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Preview on This Device (Free)")
        }
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(error!!, style = MaterialTheme.typography.bodySmall, color = semantic.errorText)
        }
    }
}

@Composable
private fun AdminAddSourceCard(
    isSyncingFeeds: Boolean,
    syncProgressText: String?,
    onSyncFeedsNow: () -> Unit,
    onSeedOfficialSources: () -> Unit,
    onAddSource: (String, String, String) -> Unit
) {
    val semantic = LocalChenuxColors.current
    var name by remember { mutableStateOf("") }
    var feedUrl by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Software") }
    var error by remember { mutableStateOf<String?>(null) }

    GlassCard(modifier = Modifier.fillMaxWidth(), borderAccent = semantic.accentGlow.copy(alpha = 0.5f)) {
        Text("Manage Official RSS Sources (Free Plan)", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
        Spacer(Modifier.height(6.dp))
        if (isSyncingFeeds) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            Text(syncProgressText ?: "Syncing official feeds...", style = MaterialTheme.typography.labelSmall, color = semantic.accentText)
        } else {
            NeonGradientButton(
                text = "Collect Official Feeds Now (Free)",
                icon = Icons.Rounded.Sync,
                onClick = onSyncFeedsNow,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onSeedOfficialSources,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Seed 11 Official Sources")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(name, { name = it }, label = { Text("Custom Source Name") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(feedUrl, { feedUrl = it }, label = { Text("HTTPS RSS/Atom Feed URL") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                if (name.isBlank() || !feedUrl.trim().startsWith("https://")) {
                    error = "Enter a name and a valid HTTPS feed URL."
                } else {
                    onAddSource(name, feedUrl, category)
                    name = ""; feedUrl = ""; error = null
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Add Verified HTTPS Source") }
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(error!!, style = MaterialTheme.typography.bodySmall, color = semantic.errorText)
        }
    }
}

@Composable
private fun AdminPulseStatsCard(
    stats: PulseStats,
    stories: List<PulseStory>,
    sources: List<PulseSource>
) {
    val semantic = LocalChenuxColors.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("Live Pulse Statistics", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
        Spacer(Modifier.height(8.dp))
        val pending = maxOf(stats.pendingStories.toInt(), stories.count { it.status == "pending" })
        val approved = maxOf(stats.approvedStories.toInt(), stories.count { it.status == "approved" })
        val activeSrc = maxOf(stats.activeSources.toInt(), sources.count { it.enabled })
        val disabledSrc = maxOf(stats.disabledSources.toInt(), sources.count { !it.enabled })
        Text("Stories — Pending: $pending • Approved: $approved • Rejected: ${stats.rejectedStories}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        Text("Sources — Active: $activeSrc • Disabled: $disabledSrc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        Text("Notifications — Sent: ${stats.notificationsSent} • Scheduled: ${stats.scheduledNotifications}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        Text("Subscribers: ${stats.subscribersCount} • Last Run: ${stats.lastCollectedLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPulseConfigCard(
    config: PulseConfig,
    onSaveConfig: (PulseConfig) -> Unit
) {
    val semantic = LocalChenuxColors.current
    var autoCollect by remember(config.autoCollectEnabled) { mutableStateOf(config.autoCollectEnabled) }
    var autoApprove by remember(config.autoApproveStories) { mutableStateOf(config.autoApproveStories) }
    var interval by remember(config.collectIntervalHours) { mutableStateOf(config.collectIntervalHours.toString()) }
    var maxPerDay by remember(config.maxNotificationsPerDay) { mutableStateOf(config.maxNotificationsPerDay.toString()) }
    var digestHour by remember(config.digestHourUtc) { mutableStateOf(config.digestHourUtc.toString()) }
    var enabledCats by remember(config.enabledCategories) { mutableStateOf(config.enabledCategories.toSet()) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("Automation & Category Controls", style = MaterialTheme.typography.titleMedium, color = semantic.accentText)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Automatic Server Collection", color = MaterialTheme.colorScheme.onSurface)
            Switch(autoCollect, { autoCollect = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Auto-approve Official Sources", color = MaterialTheme.colorScheme.onSurface)
            Switch(autoApprove, { autoApprove = it })
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(interval, { interval = it.filter(Char::isDigit).take(2) }, label = { Text("Interval (h)") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.weight(1f))
            OutlinedTextField(maxPerDay, { maxPerDay = it.filter(Char::isDigit).take(2) }, label = { Text("Max/day") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.weight(1f))
            OutlinedTextField(digestHour, { digestHour = it.filter(Char::isDigit).take(2) }, label = { Text("Digest UTC") }, singleLine = true, colors = chenuxTextFieldColors(), modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PulseCatalog.categories.forEach { cat ->
                val active = cat in enabledCats
                FilterChip(
                    selected = active,
                    onClick = { enabledCats = if (active) enabledCats - cat else enabledCats + cat },
                    label = { Text(cat) },
                    colors = chenuxChipColors()
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        NeonGradientButton(
            text = "Save Pulse Configuration",
            onClick = {
                onSaveConfig(
                    config.copy(
                        autoCollectEnabled = autoCollect,
                        autoApproveStories = autoApprove,
                        collectIntervalHours = (interval.toLongOrNull() ?: 3L).coerceIn(1L, 24L),
                        maxNotificationsPerDay = (maxPerDay.toLongOrNull() ?: 6L).coerceIn(1L, 20L),
                        digestHourUtc = (digestHour.toLongOrNull() ?: 2L).coerceIn(0L, 23L),
                        enabledCategories = enabledCats.toList()
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
