package com.example.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.ui.AiStreamState
import com.example.ui.components.BrandMarkBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownTextView
import com.example.ui.components.NeonPulseLoader
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalChenuxColors
import com.example.ui.theme.NeonCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScreen(
    threads: List<ChatThread>,
    activeChatId: String?,
    messages: List<ChatMessage>,
    streamState: AiStreamState,
    aiEnabled: Boolean,
    aiModelLabel: String,
    onSelectChat: (String?) -> Unit,
    onDeleteChat: (String) -> Unit,
    onSendMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val semantic = LocalChenuxColors.current
    var input by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val suggestions = remember(strings.languageCode) {
        if (strings.languageCode == "si") {
            listOf(
                "Kotlin Coroutines සරලව පැහැදිලි කරන්න",
                "Python list comprehension උදාහරණයක් දෙන්න",
                "Cybersecurity මූලික නීති 5ක්",
                "HTML & CSS glass card එකක් ලියන්න"
            )
        } else {
            listOf(
                "Explain Kotlin StateFlow with example",
                "Write a Python REST API client",
                "How do transformers work in AI?",
                "5 essential Linux security commands"
            )
        }
    }

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty() || streamState is AiStreamState.Streaming) {
            listState.animateScrollToItem(maxOf(0, messages.size))
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chat History", style = MaterialTheme.typography.titleLarge)
                    AssistChip(
                        onClick = {
                            onSelectChat(null)
                            showHistorySheet = false
                        },
                        label = { Text(strings.aiNewChat) },
                        leadingIcon = { Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                if (threads.isEmpty()) {
                    Text(
                        "No saved conversations yet. Start asking CHENUX AI!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    threads.forEach { thread ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderAccent = if (thread.id == activeChatId) NeonCyan else null,
                            onClick = {
                                onSelectChat(thread.id)
                                showHistorySheet = false
                            },
                            padding = 12.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(thread.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(thread.language.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                IconButton(onClick = { onDeleteChat(thread.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete chat", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BrandMarkBadge(size = 38.dp)
                Column {
                    Text(strings.aiAssistantName, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        text = if (aiEnabled) "Live AI • $aiModelLabel (EN / සිංහල)" else strings.aiGuideModeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (aiEnabled) semantic.accentText else semantic.warningText
                    )
                }
            }
            Row {
                IconButton(onClick = { showHistorySheet = true }, modifier = Modifier.testTag("ai_history_button")) {
                    Icon(Icons.Rounded.History, contentDescription = "Chat history", tint = MaterialTheme.colorScheme.onBackground)
                }
                IconButton(onClick = { onSelectChat(null) }, modifier = Modifier.testTag("ai_new_chat_button")) {
                    Icon(Icons.Rounded.AddComment, contentDescription = strings.aiNewChat, tint = semantic.accentText)
                }
            }
        }

        if (!aiEnabled) {
            Surface(
                color = if (semantic.isDark) Color(0xFF3E2B0D) else Color(0xFFFFF3CD),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Local Guide Mode active (live AI disabled in Admin Console).",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (semantic.isDark) Color(0xFFFFE0A3) else Color(0xFF664200),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(ElectricBlue, NeonCyan))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Text("How can I upgrade your build today?", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Ask programming, AI, Linux, or Android questions in English or සිංහල.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.senderRole == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(if (isUser) 0.84f else 0.94f),
                        borderAccent = if (isUser) ElectricBlue.copy(alpha = 0.7f) else NeonCyan.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = if (isUser) 20.dp else 6.dp,
                            bottomEnd = if (isUser) 6.dp else 20.dp
                        ),
                        padding = 14.dp
                    ) {
                        if (isUser) {
                            Text(msg.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        } else {
                            MarkdownTextView(markdown = msg.text)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = msg.modelLabel.ifBlank { "CHENUX AI" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.accentText
                                )
                                IconButton(
                                    onClick = { copyToClipboard(context, "AI Response", msg.text) },
                                    modifier = Modifier.testTag("copy_ai_response_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy response", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            when (streamState) {
                is AiStreamState.Thinking -> item {
                    GlassCard(modifier = Modifier.fillMaxWidth(0.75f), padding = 14.dp) {
                        NeonPulseLoader(label = "CHENUX AI is thinking...")
                    }
                }
                is AiStreamState.Streaming -> item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(0.94f),
                        borderAccent = NeonCyan.copy(alpha = 0.7f),
                        padding = 14.dp
                    ) {
                        MarkdownTextView(markdown = streamState.partialText)
                        Spacer(Modifier.height(4.dp))
                        NeonPulseLoader(label = streamState.modelLabel)
                    }
                }
                is AiStreamState.Error -> item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderAccent = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        padding = 14.dp
                    ) {
                        Text(
                            text = "Error: ${streamState.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                AiStreamState.Idle -> Unit
            }
        }

        // Suggested prompts
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(suggestions) { suggestion ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.clickable {
                        onSendMessage(suggestion)
                    }
                ) {
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(strings.aiInputHint, style = MaterialTheme.typography.bodyMedium) },
                maxLines = 3,
                shape = RoundedCornerShape(18.dp),
                colors = chenuxTextFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            Surface(
                onClick = {
                    if (input.isNotBlank()) {
                        onSendMessage(input)
                        input = ""
                    }
                },
                shape = CircleShape,
                color = ElectricBlue,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("ai_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message", tint = Color.White)
                }
            }
        }
    }
}
