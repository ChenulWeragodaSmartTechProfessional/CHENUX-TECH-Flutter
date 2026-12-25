package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Base64
import android.webkit.WebView
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.LocalAppStrings
import com.example.data.QrCodeGenerator
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownTextView
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.chenuxChipColors
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalChenuxColors
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import kotlin.math.log2

data class ToolDescriptor(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

val chenuxTools = listOf(
    ToolDescriptor("qr", "QR Generator", "Real scannable QR codes", Icons.Rounded.QrCode2),
    ToolDescriptor("password", "Password Gen", "Strong cryptographic keys", Icons.Rounded.Password),
    ToolDescriptor("counter", "Text Counter", "Words, chars & read time", Icons.Rounded.TextFields),
    ToolDescriptor("json", "JSON Formatter", "Pretty-print & validate", Icons.Rounded.DataObject),
    ToolDescriptor("base64", "Base64 Codec", "Encode & decode UTF-8", Icons.Rounded.EnhancedEncryption),
    ToolDescriptor("colorpicker", "Color Picker", "RGB/HSL live swatches", Icons.Rounded.Palette),
    ToolDescriptor("hex", "HEX Converter", "HEX ↔ RGB ↔ HSL", Icons.Rounded.ColorLens),
    ToolDescriptor("unit", "Unit Converter", "Length, temp, data & more", Icons.Rounded.Straighten),
    ToolDescriptor("calc", "Calculator", "Fast expression math", Icons.Rounded.Calculate),
    ToolDescriptor("compress", "Img Compressor", "Real JPEG quality shrink", Icons.Rounded.Compress),
    ToolDescriptor("resize", "Img Resizer", "Scale with aspect lock", Icons.Rounded.AspectRatio),
    ToolDescriptor("markdown", "Markdown Editor", "Live formatted preview", Icons.Rounded.Description),
    ToolDescriptor("html", "HTML Preview", "Sandboxed live render", Icons.Rounded.Html)
)

@Composable
fun ToolsScreen(initialToolId: String? = null) {
    val strings = LocalAppStrings.current
    var activeToolId by remember(initialToolId) { mutableStateOf(initialToolId) }

    if (activeToolId != null) {
        val tool = chenuxTools.firstOrNull { it.id == activeToolId }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tool_detail_$activeToolId")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeToolId = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to tools", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(tool?.title ?: "Tool", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (activeToolId) {
                    "qr" -> QrGeneratorTool()
                    "password" -> PasswordGeneratorTool()
                    "counter" -> TextCounterTool()
                    "json" -> JsonFormatterTool()
                    "base64" -> Base64CodecTool()
                    "colorpicker" -> ColorPickerTool()
                    "hex" -> HexConverterTool()
                    "unit" -> UnitConverterTool()
                    "calc" -> CalculatorTool()
                    "compress" -> ImageCompressorTool()
                    "resize" -> ImageResizerTool()
                    "markdown" -> MarkdownEditorTool()
                    "html" -> HtmlLivePreviewTool()
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        return
    }

    val semantic = LocalChenuxColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tools_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.techTools, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            Text("13 fast, offline-ready utilities for builders", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(chenuxTools.chunked(2)) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { tool ->
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_card_${tool.id}"),
                        onClick = { activeToolId = tool.id },
                        padding = 14.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tool.icon, contentDescription = tool.title, tint = semantic.accentText, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(tool.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun QrGeneratorTool() {
    var text by remember { mutableStateOf("https://chenux.tech") }
    val qrBitmap: Bitmap = remember(text) { QrCodeGenerator.renderBitmap(text.take(120), 620) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(120) },
            label = { Text("URL or Text (max 120 chars)") },
            singleLine = false,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "Generated QR Code",
                modifier = Modifier.size(220.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("ISO/IEC 18004 Byte Mode • ECC Level L • Scannable directly from screen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PasswordGeneratorTool() {
    val context = LocalContext.current
    var length by remember { mutableFloatStateOf(16f) }
    var upper by remember { mutableStateOf(true) }
    var lower by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf(true) }
    var symbols by remember { mutableStateOf(true) }

    fun generate(): String {
        val pool = buildString {
            if (upper) append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
            if (lower) append("abcdefghijklmnopqrstuvwxyz")
            if (digits) append("0123456789")
            if (symbols) append("!@#\$%^&*()-_=+[]{}")
        }.ifEmpty { "abcdefghijklmnopqrstuvwxyz0123456789" }
        val rng = SecureRandom()
        return buildString {
            repeat(length.toInt().coerceIn(6, 48)) { append(pool[rng.nextInt(pool.length)]) }
        }
    }

    var password by remember { mutableStateOf(generate()) }
    val poolSize = (if (upper) 26 else 0) + (if (lower) 26 else 0) + (if (digits) 10 else 0) + (if (symbols) 19 else 0)
    val entropy = (length.toInt() * log2(maxOf(2, poolSize).toDouble())).toInt()
    val semantic = LocalChenuxColors.current
    val strengthColor = when {
        entropy >= 80 -> semantic.successText
        entropy >= 55 -> semantic.warningText
        else -> semantic.errorText
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = password,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.titleMedium,
            color = semantic.accentText
        )
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { (entropy / 120f).coerceIn(0f, 1f) },
            color = strengthColor,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Spacer(Modifier.height(4.dp))
        Text("Entropy: $entropy bits", style = MaterialTheme.typography.labelSmall, color = strengthColor)
        Spacer(Modifier.height(10.dp))
        Text("Length: ${length.toInt()}", style = MaterialTheme.typography.labelLarge)
        Slider(value = length, onValueChange = { length = it }, valueRange = 8f..40f)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(upper, { upper = it }); Text("A-Z") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(lower, { lower = it }); Text("a-z") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(digits, { digits = it }); Text("0-9") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(symbols, { symbols = it }); Text("#@!") }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            NeonGradientButton("Regenerate", { password = generate() }, icon = Icons.Rounded.Refresh, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { copyToClipboard(context, "Password", password) }, modifier = Modifier.height(50.dp), shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
            }
        }
    }
}

@Composable
private fun TextCounterTool() {
    var input by remember { mutableStateOf("CHENUX TECH builds futuristic Android experiences with Kotlin, Jetpack Compose, and AI.") }
    val chars = input.length
    val charsNoSpaces = input.count { !it.isWhitespace() }
    val words = input.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val sentences = input.split(Regex("[.!?]+")).count { it.isNotBlank() }
    val paragraphs = input.split(Regex("\\n+")).count { it.isNotBlank() }
    val readMin = maxOf(1, (words + 199) / 200)

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Paste or type text") },
            minLines = 5,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricBox("Words", "$words", Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            MetricBox("Chars", "$chars", Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            MetricBox("No Space", "$charsNoSpaces", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricBox("Sentences", "$sentences", Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            MetricBox("Paragraphs", "$paragraphs", Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            MetricBox("Read Time", "${readMin}m", Modifier.weight(1f))
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = LocalChenuxColors.current.accentText, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JsonFormatterTool() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("{\"app\":\"CHENUX TECH\",\"tools\":13,\"bilingual\":true}") }
    var output by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun format(indent: Int?) {
        try {
            val trimmed = input.trim()
            val formatted = when {
                trimmed.startsWith("[") -> {
                    val arr = JSONArray(trimmed)
                    if (indent != null) arr.toString(indent) else arr.toString()
                }
                else -> {
                    val obj = JSONObject(trimmed)
                    if (indent != null) obj.toString(indent) else obj.toString()
                }
            }
            output = formatted
            errorMsg = null
        } catch (e: Exception) {
            errorMsg = "Invalid JSON: ${e.message}"
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("JSON Input") },
            minLines = 5,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { format(2) }, modifier = Modifier.weight(1f)) { Text("Format") }
            OutlinedButton(onClick = { format(null) }, modifier = Modifier.weight(1f)) { Text("Minify") }
            if (output.isNotEmpty()) {
                IconButton(onClick = { copyToClipboard(context, "JSON", output) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy JSON")
                }
            }
        }
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (output.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(output, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall, color = LocalChenuxColors.current.successText)
        }
    }
}

@Composable
private fun Base64CodecTool() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("CHENUX TECH") }
    var output by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Text or Base64") },
            minLines = 3,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                output = Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                errorMsg = null
            }, modifier = Modifier.weight(1f)) { Text("Encode") }
            OutlinedButton(onClick = {
                try {
                    output = String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8)
                    errorMsg = null
                } catch (e: Exception) {
                    errorMsg = "Invalid Base64 input"
                }
            }, modifier = Modifier.weight(1f)) { Text("Decode") }
            if (output.isNotEmpty()) {
                IconButton(onClick = { copyToClipboard(context, "Base64", output) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                }
            }
        }
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (output.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(output, fontFamily = JetBrainsMonoFontFamily, color = LocalChenuxColors.current.accentText, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MarkdownEditorTool() {
    var preview by remember { mutableStateOf(false) }
    var source by remember {
        mutableStateOf(
            "# CHENUX Markdown\n\nBuild **fast** apps with `Jetpack Compose`.\n\n- Clean architecture\n- Dark glass UI\n\n```kotlin\nfun hello() = \"CHENUX\"\n```"
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !preview, onClick = { preview = false }, label = { Text("Write") }, colors = chenuxChipColors())
            FilterChip(selected = preview, onClick = { preview = true }, label = { Text("Preview") }, colors = chenuxChipColors())
        }
        Spacer(Modifier.height(10.dp))
        if (!preview) {
            OutlinedTextField(
                value = source,
                onValueChange = { source = it },
                minLines = 8,
                colors = chenuxTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            MarkdownTextView(markdown = source)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlLivePreviewTool() {
    var html by remember {
        mutableStateOf(
            """
            <style>
              body { background:#090F1D; color:#F0F6FF; font-family:sans-serif; padding:16px; }
              .card { background:#131D36; border:1px solid #00F0FF; border-radius:14px; padding:16px; }
              h2 { color:#00F0FF; margin-top:0; }
            </style>
            <div class="card">
              <h2>CHENUX Live HTML</h2>
              <p>Sandboxed preview (JavaScript disabled for safety).</p>
            </div>
            """.trimIndent()
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = html,
            onValueChange = { html = it },
            label = { Text("HTML / CSS") },
            minLines = 6,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Text("Live Sandboxed Preview", style = MaterialTheme.typography.labelLarge, color = LocalChenuxColors.current.accentText)
        Spacer(Modifier.height(6.dp))
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(14.dp)),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                }
            },
            update = { it.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null) }
        )
    }
}
