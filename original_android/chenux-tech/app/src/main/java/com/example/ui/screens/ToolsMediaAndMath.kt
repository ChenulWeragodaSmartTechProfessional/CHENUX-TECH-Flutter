package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.chenuxChipColors
import com.example.ui.components.chenuxTextFieldColors
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalChenuxColors
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ColorPickerTool() {
    val context = LocalContext.current
    var r by remember { mutableFloatStateOf(0f) }
    var g by remember { mutableFloatStateOf(240f) }
    var b by remember { mutableFloatStateOf(255f) }
    val ri = r.roundToInt().coerceIn(0, 255)
    val gi = g.roundToInt().coerceIn(0, 255)
    val bi = b.roundToInt().coerceIn(0, 255)
    val color = Color(ri, gi, bi)
    val hex = "#%02X%02X%02X".format(ri, gi, bi)
    val hsl = rgbToHsl(ri, gi, bi)

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(color)
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(hex, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleLarge, color = LocalChenuxColors.current.accentText)
                Text("rgb($ri, $gi, $bi)  •  hsl(${hsl.first}°, ${hsl.second}%, ${hsl.third}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { copyToClipboard(context, "HEX", hex) }) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy HEX")
            }
        }
        Text("Red: $ri"); Slider(r, { r = it }, valueRange = 0f..255f)
        Text("Green: $gi"); Slider(g, { g = it }, valueRange = 0f..255f)
        Text("Blue: $bi"); Slider(b, { b = it }, valueRange = 0f..255f)
    }
}

@Composable
fun HexConverterTool() {
    val context = LocalContext.current
    var hexInput by remember { mutableStateOf("#007BFF") }
    val clean = hexInput.trim().removePrefix("#")
    val valid = clean.matches(Regex("^[0-9a-fA-F]{6}$"))
    val r = if (valid) clean.substring(0, 2).toInt(16) else 0
    val g = if (valid) clean.substring(2, 4).toInt(16) else 0
    val b = if (valid) clean.substring(4, 6).toInt(16) else 0
    val hsl = rgbToHsl(r, g, b)

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = hexInput,
            onValueChange = { hexInput = it.take(7) },
            label = { Text("HEX Color (e.g. #007BFF)") },
            singleLine = true,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        if (valid) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(r, g, b))
            )
            Spacer(Modifier.height(10.dp))
            Text("RGB: rgb($r, $g, $b)", fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurface)
            Text("HSL: hsl(${hsl.first}°, ${hsl.second}%, ${hsl.third}%)", fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurface)
            Text("Kotlin Color: Color(0xFF${clean.uppercase()})", fontFamily = JetBrainsMonoFontFamily, color = LocalChenuxColors.current.accentText)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { copyToClipboard(context, "RGB", "rgb($r, $g, $b)") }) { Text("Copy RGB") }
        } else {
            Text("Enter a valid 6-digit hex code like #00F0FF", color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Int, Int, Int> {
    val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
    val max = maxOf(rf, gf, bf); val min = minOf(rf, gf, bf)
    val delta = max - min
    val l = (max + min) / 2f
    val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
    val h = when {
        delta == 0f -> 0f
        max == rf -> 60f * (((gf - bf) / delta) % 6f)
        max == gf -> 60f * (((bf - rf) / delta) + 2f)
        else -> 60f * (((rf - gf) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return Triple(h.roundToInt(), (s * 100).roundToInt(), (l * 100).roundToInt())
}

@Composable
fun UnitConverterTool() {
    val categories = listOf("Length", "Weight", "Temp", "Data")
    var category by remember { mutableStateOf("Length") }
    var valueText by remember { mutableStateOf("100") }
    val num = valueText.toDoubleOrNull() ?: 0.0

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }, colors = chenuxChipColors())
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = valueText,
            onValueChange = { valueText = it },
            label = { Text("Value") },
            singleLine = true,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        val results = when (category) {
            "Length" -> listOf(
                "$num m = ${"%.3f".format(num / 1000.0)} km",
                "$num m = ${"%.2f".format(num * 3.28084)} ft",
                "$num m = ${"%.2f".format(num * 39.3701)} in",
                "$num km = ${"%.3f".format(num * 0.621371)} miles"
            )
            "Weight" -> listOf(
                "$num kg = ${"%.2f".format(num * 2.20462)} lb",
                "$num kg = ${"%.1f".format(num * 1000.0)} g",
                "$num lb = ${"%.3f".format(num * 0.453592)} kg"
            )
            "Temp" -> listOf(
                "$num °C = ${"%.2f".format(num * 9 / 5 + 32)} °F",
                "$num °C = ${"%.2f".format(num + 273.15)} K",
                "$num °F = ${"%.2f".format((num - 32) * 5 / 9)} °C"
            )
            else -> listOf(
                "$num MB = ${"%.2f".format(num * 1024)} KB",
                "$num MB = ${"%.4f".format(num / 1024.0)} GB",
                "$num GB = ${"%.2f".format(num * 1024)} MB",
                "$num GB = ${"%.4f".format(num / 1024.0)} TB"
            )
        }
        results.forEach {
            Text(it, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodyMedium, color = LocalChenuxColors.current.accentText, modifier = Modifier.padding(vertical = 3.dp))
        }
    }
}

@Composable
fun CalculatorTool() {
    var expr by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("0") }

    val buttons = listOf(
        listOf("C", "⌫", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "00", "=")
    )

    fun evaluate(raw: String): String {
        return try {
            val clean = raw.replace("×", "*").replace("÷", "/").replace("−", "-")
            val value = evalSimpleExpr(clean)
            if (value % 1.0 == 0.0) value.toLong().toString() else "%.6f".format(value).trimEnd('0').trimEnd('.')
        } catch (_: Exception) {
            "Error"
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF070C17))
                .padding(16.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(expr.ifEmpty { " " }, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD0DEEF))
            Text(result, style = MaterialTheme.typography.displayMedium, color = Color(0xFF7BF2FF), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        buttons.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val isOp = key in listOf("÷", "×", "−", "+", "=")
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (key == "=") Color(0xFF007BFF) else if (isOp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .padding(vertical = 3.dp)
                            .clickable {
                                when (key) {
                                    "C" -> { expr = ""; result = "0" }
                                    "⌫" -> if (expr.isNotEmpty()) expr = expr.dropLast(1)
                                    "=" -> result = evaluate(expr)
                                    "%" -> result = evaluate("($expr)/100")
                                    else -> expr += key
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(key, style = MaterialTheme.typography.titleMedium, color = if (key == "=") Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

private fun evalSimpleExpr(s: String): Double {
    var pos = -1
    var ch = 0
    fun nextChar() { ch = if (++pos < s.length) s[pos].code else -1 }
    fun eat(c: Int): Boolean {
        while (ch == ' '.code) nextChar()
        if (ch == c) { nextChar(); return true }
        return false
    }
    fun parseExpression(): Double {
        var x = run {
            var v = 0.0
            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                val start = pos
                var f: Double
                if (eat('('.code)) {
                    f = parseExpression()
                    eat(')'.code)
                } else {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    f = s.substring(start, pos).toDouble()
                }
                return f
            }
            v = parseFactor()
            while (true) {
                v = when {
                    eat('*'.code) -> v * parseFactor()
                    eat('/'.code) -> v / parseFactor()
                    else -> return@run v
                }
            }
            v
        }
        while (true) {
            x = when {
                eat('+'.code) -> x + run {
                    var start = pos
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    s.substring(start, pos).toDouble()
                }
                eat('-'.code) -> x - run {
                    var start = pos
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    s.substring(start, pos).toDouble()
                }
                else -> return x
            }
        }
    }
    nextChar()
    return parseExpression()
}

@Composable
fun ImageCompressorTool() {
    val context = LocalContext.current
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalBytes by remember { mutableStateOf(0) }
    var quality by remember { mutableFloatStateOf(65f) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = stream.readBytes()
                originalBytes = raw.size
                originalBitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size)
            }
        }
    }

    val compressed = remember(originalBitmap, quality) {
        originalBitmap?.let { bmp ->
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality.roundToInt().coerceIn(10, 100), out)
            val bytes = out.toByteArray()
            bytes.size to BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Pick Image (Zero Permission)")
        }
        Spacer(Modifier.height(10.dp))
        Text("JPEG Quality: ${quality.roundToInt()}%")
        Slider(value = quality, onValueChange = { quality = it }, valueRange = 15f..100f)
        if (compressed != null) {
            val (compBytes, bmp) = compressed
            val savedPct = if (originalBytes > 0) ((1 - compBytes.toDouble() / originalBytes) * 100).roundToInt() else 0
            Text("Original: ${originalBytes / 1024} KB → Compressed: ${compBytes / 1024} KB (${savedPct}% smaller)", color = LocalChenuxColors.current.successText, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Image(bitmap = bmp.asImageBitmap(), contentDescription = "Compressed preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)))
        } else {
            Text("Select any photo to preview real JPEG compression locally.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ImageResizerTool() {
    val context = LocalContext.current
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var targetWidthText by remember { mutableStateOf("800") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                originalBitmap = bmp
                if (bmp != null) targetWidthText = (bmp.width / 2).coerceAtLeast(120).toString()
            }
        }
    }

    val resized = remember(originalBitmap, targetWidthText) {
        originalBitmap?.let { bmp ->
            val w = targetWidthText.toIntOrNull()?.coerceIn(64, 2400) ?: 800
            val h = ((bmp.height.toFloat() / bmp.width) * w).roundToInt().coerceAtLeast(64)
            Bitmap.createScaledBitmap(bmp, w, h, true)
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Pick Image to Resize")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = targetWidthText,
            onValueChange = { targetWidthText = it.filter(Char::isDigit).take(4) },
            label = { Text("Target Width (px, aspect locked)") },
            singleLine = true,
            colors = chenuxTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        if (originalBitmap != null && resized != null) {
            Text("${originalBitmap!!.width}×${originalBitmap!!.height} → ${resized.width}×${resized.height}", color = LocalChenuxColors.current.accentText, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Image(bitmap = resized.asImageBitmap(), contentDescription = "Resized preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)))
        } else {
            Text("Pick a photo to scale it cleanly while preserving aspect ratio.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
