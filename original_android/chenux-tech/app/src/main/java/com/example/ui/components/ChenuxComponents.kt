package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalChenuxColors
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NotoSansSinhalaFontFamily
import com.example.ui.theme.containsSinhala

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

@Composable
fun chenuxTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    disabledTextColor = LocalChenuxColors.current.disabledText,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f),
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = LocalChenuxColors.current.accentText,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedLeadingIconColor = LocalChenuxColors.current.accentText,
    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = LocalChenuxColors.current.accentGlow
)

@Composable
fun chenuxChipColors(): SelectableChipColors {
    val semantic = LocalChenuxColors.current
    return FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = semantic.chipSelectedBg,
        selectedLabelColor = semantic.chipSelectedText,
        selectedLeadingIconColor = semantic.chipSelectedText
    )
}

@Composable
fun CyberBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val bg = MaterialTheme.colorScheme.background
    val isDark = LocalChenuxColors.current.isDark
    val glowPrimary = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.08f)
    val glowSecondary = MaterialTheme.colorScheme.secondary.copy(alpha = if (isDark) 0.11f else 0.06f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowPrimary, Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.15f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowSecondary, Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.35f),
                        radius = size.width * 0.7f
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.92f, size.height * 0.35f)
                )
            }
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderAccent: Color? = null,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalChenuxColors.current.isDark
    val borderColor = borderAccent ?: MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.7f else 0.85f)
    val surfaceBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.surfaceContainerLow
            )
        )
    }
    val baseMod = modifier
        .clip(shape)
        .background(surfaceBrush)
        .border(BorderStroke(1.dp, borderColor), shape)
    val clickableMod = if (onClick != null) baseMod.clickable(onClick = onClick) else baseMod

    Column(
        modifier = clickableMod.padding(padding)
    ) {
        // Guarantee high-contrast text color inside every GlassCard across both dark & light themes
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    icon: ImageVector = Icons.Rounded.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        padding = 20.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LocalChenuxColors.current.accentText,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                NeonGradientButton(
                    text = actionLabel,
                    onClick = onAction
                )
            }
        }
    }
}

@Composable
fun NeonGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(Color(0xFF005BD1), Color(0xFF00839E)))
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.surfaceContainerHighest
            )
        )
    }
    val mod = modifier
        .let { if (testTag != null) it.testTag(testTag) else it }
        .height(50.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(brush)
        .clickable(enabled = enabled, onClick = onClick)

    Row(
        modifier = mod.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) Color.White else LocalChenuxColors.current.disabledText,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) Color.White else LocalChenuxColors.current.disabledText
        )
    }
}

@Composable
fun BrandMarkBadge(size: Dp = 36.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Color(0xFF080B0E))
            .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_chenux_mark),
            contentDescription = "CHENUX TECH Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = LocalChenuxColors.current.accentText
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.verticalGradient(listOf(LocalChenuxColors.current.accentGlow, ElectricBlue)))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (actionLabel != null && onAction != null) {
            Surface(
                onClick = onAction,
                shape = CircleShape,
                color = Color.Transparent
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
fun NeonPulseLoader(label: String = "Processing...", modifier: Modifier = Modifier) {
    val glow = LocalChenuxColors.current.accentGlow
    val transition = rememberInfiniteTransition(label = "neon_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(glow.copy(alpha = ((alpha + index * 0.28f) % 1f).coerceIn(0.28f, 1f)))
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CodeBlockCard(
    code: String,
    language: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val highlighted = highlightCode(code)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF070C17))
            .border(1.dp, Color(0xFF28426B), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F1B33))
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = language.uppercase().ifEmpty { "CODE" },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6CF3FF)
            )
            IconButton(
                onClick = { copyToClipboard(context, "Code", code) },
                modifier = Modifier.testTag("copy_code_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy code",
                    tint = Color(0xFFD0DEF2),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                text = highlighted,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = Color(0xFFF1F5F9)
            )
        }
    }
}

private val keywordRegex = Regex(
    "\\b(val|var|fun|class|data|object|import|package|return|if|else|when|for|while|try|catch|const|let|async|await|function|def|public|private|static|void|record|from|true|false|null|None|print|console)\\b"
)
private val stringRegex = Regex("\"[^\"]*\"|'[^']*'")
private val commentRegex = Regex("(//.*|#.*)")
private val numberRegex = Regex("\\b\\d+(?:\\.\\d+)?\\b")

fun highlightCode(code: String): AnnotatedString = buildAnnotatedString {
    append(code)
    numberRegex.findAll(code).forEach {
        addStyle(SpanStyle(color = Color(0xFFFFCA68)), it.range.first, it.range.last + 1)
    }
    keywordRegex.findAll(code).forEach {
        addStyle(SpanStyle(color = Color(0xFF70D6FF), fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
    }
    stringRegex.findAll(code).forEach {
        addStyle(SpanStyle(color = EmeraldSuccess), it.range.first, it.range.last + 1)
    }
    commentRegex.findAll(code).forEach {
        addStyle(SpanStyle(color = Color(0xFF94A8C7), fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
    }
}

@Composable
fun MarkdownTextView(
    markdown: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val semantic = LocalChenuxColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val parts = markdown.split("```")
        parts.forEachIndexed { idx, segment ->
            if (idx % 2 == 1) {
                val firstNl = segment.indexOf('\n')
                val lang = if (firstNl > 0) segment.substring(0, firstNl).trim() else "code"
                val body = if (firstNl > 0) segment.substring(firstNl + 1).trimEnd() else segment.trim()
                CodeBlockCard(code = body, language = lang)
            } else {
                val lines = segment.trim('\n').lines()
                lines.forEach { line ->
                    val t = line.trim()
                    val useSinhala = containsSinhala(t)
                    val baseStyle = if (useSinhala) {
                        MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = NotoSansSinhalaFontFamily,
                            lineHeight = 26.sp
                        )
                    } else MaterialTheme.typography.bodyMedium
                    when {
                        t.isEmpty() -> Spacer(Modifier.height(2.dp))
                        t.startsWith("### ") -> Text(
                            text = parseInlineMarkdown(t.removePrefix("### "), semantic.inlineCodeText, semantic.inlineCodeBg),
                            style = if (useSinhala) MaterialTheme.typography.titleSmall.copy(fontFamily = NotoSansSinhalaFontFamily, lineHeight = 24.sp) else MaterialTheme.typography.titleSmall,
                            color = semantic.accentText
                        )
                        t.startsWith("## ") -> Text(
                            text = parseInlineMarkdown(t.removePrefix("## "), semantic.inlineCodeText, semantic.inlineCodeBg),
                            style = if (useSinhala) MaterialTheme.typography.titleMedium.copy(fontFamily = NotoSansSinhalaFontFamily, lineHeight = 26.sp) else MaterialTheme.typography.titleMedium,
                            color = textColor
                        )
                        t.startsWith("# ") -> Text(
                            text = parseInlineMarkdown(t.removePrefix("# "), semantic.inlineCodeText, semantic.inlineCodeBg),
                            style = if (useSinhala) MaterialTheme.typography.titleLarge.copy(fontFamily = NotoSansSinhalaFontFamily, lineHeight = 30.sp) else MaterialTheme.typography.titleLarge,
                            color = textColor
                        )
                        t.startsWith("- ") || t.startsWith("* ") -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("•", color = semantic.accentText, style = baseStyle)
                            Text(
                                text = parseInlineMarkdown(t.drop(2), semantic.inlineCodeText, semantic.inlineCodeBg),
                                style = baseStyle,
                                color = textColor
                            )
                        }
                        else -> Text(
                            text = parseInlineMarkdown(t, semantic.inlineCodeText, semantic.inlineCodeBg),
                            style = baseStyle,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}

private fun parseInlineMarkdown(input: String, codeFg: Color, codeBg: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end > i + 2) {
                    val startIdx = length
                    append(input.substring(i + 2, end))
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), startIdx, length)
                    i = end + 2
                } else {
                    append(input[i]); i++
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end > i + 1) {
                    val startIdx = length
                    append(input.substring(i + 1, end))
                    addStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = codeFg,
                            background = codeBg
                        ),
                        startIdx,
                        length
                    )
                    i = end + 1
                } else {
                    append(input[i]); i++
                }
            }
            else -> {
                append(input[i])
                i++
            }
        }
    }
}
