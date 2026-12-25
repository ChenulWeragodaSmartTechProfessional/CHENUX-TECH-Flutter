package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private const val TAG = "PulseFreeRssSyncer"
private const val MAX_FEED_BYTES = 2 * 1024 * 1024 // 2 MB cap
private const val MAX_ITEMS_PER_SOURCE = 6

data class PulseRssEntry(
    val title: String,
    val sourceUrl: String,
    val excerpt: String,
    val imageUrl: String,
    val publishedDateLabel: String,
    val publishedEpochMs: Long
)

data class PulseSyncReport(
    val added: Int,
    val skipped: Int,
    val failedSources: Int,
    val summaryMessage: String
)

/**
 * 100% Free-Plan (Firebase Spark) RSS/Atom collector running directly over HTTPS.
 * Uses Android's built-in XmlPullParser with DTD/external entities disabled and OkHttp.
 */
object PulseFreeRssSyncer {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val allowedDatePatterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd"
    )

    private fun isSafeHttpsUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("https://") || trimmed.length > 600) return false
        return try {
            val u = URL(trimmed)
            val host = u.host.lowercase(Locale.US)
            u.protocol.equals("https", true) &&
                u.userInfo.isNullOrEmpty() &&
                host.isNotBlank() &&
                host != "localhost" &&
                !host.endsWith(".local") &&
                !host.endsWith(".internal")
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeUrlOrEmpty(raw: String?): String {
        val s = raw?.trim().orEmpty()
        return if (isSafeHttpsUrl(s)) s.take(600) else ""
    }

    private fun stripHtml(raw: String): String = raw
        .replace(Regex("<!\\[CDATA\\[(.*?)]]>", RegexOption.DOT_MATCHES_ALL), "$1")
        .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&#39;", "'", ignoreCase = true)
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun parseDateMillis(raw: String): Long {
        val clean = raw.trim()
        if (clean.isBlank()) return System.currentTimeMillis()
        for (pattern in allowedDatePatterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                if (pattern.contains("'Z'")) {
                    fmt.timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(clean)?.time
                if (parsed != null && parsed > 0L) {
                    return minOf(parsed, System.currentTimeMillis())
                }
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return System.currentTimeMillis()
    }

    private fun formatDateLabel(epochMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(epochMs))
    }

    suspend fun fetchFeedEntries(feedUrl: String): List<PulseRssEntry> = withContext(Dispatchers.IO) {
        val xml = fetchHttpsXmlSafely(feedUrl)
        parseRssOrAtom(xml)
    }

    private fun fetchHttpsXmlSafely(initialUrl: String): String {
        var currentUrl = initialUrl.trim()
        for (hop in 0..2) {
            if (!isSafeHttpsUrl(currentUrl)) {
                throw IllegalArgumentException("Only safe public HTTPS feed URLs are allowed.")
            }
            val request = Request.Builder()
                .url(currentUrl)
                .header("User-Agent", "CHENUX-TECH-Pulse-Android/1.0 (+https://www.youtube.com/@chenuxtech)")
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code in 300..399) {
                    val loc = response.header("Location")
                        ?: throw IllegalStateException("Empty redirect (${response.code})")
                    if (hop == 2) throw IllegalStateException("Too many redirects")
                    currentUrl = URL(URL(currentUrl), loc).toString()
                } else {
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty response body")
                    val contentLength = body.contentLength()
                    if (contentLength > MAX_FEED_BYTES) {
                        throw IllegalStateException("Feed exceeds 2 MB limit")
                    }
                    val bytes = body.byteStream().use { input ->
                        val buffer = ByteArray(8192)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            total += read
                            if (total > MAX_FEED_BYTES) {
                                throw IllegalStateException("Feed exceeds 2 MB limit")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray()
                    }
                    return String(bytes, Charsets.UTF_8)
                }
            }
        }
        throw IllegalStateException("Failed fetching feed after redirects")
    }

    private fun parseRssOrAtom(xmlText: String): List<PulseRssEntry> {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
            try {
                setFeature("http://xmlpull.org/v1/doc/features.html#process-docdecl", false)
            } catch (_: Exception) {
                // ignore if parser implementation doesn't expose this feature
            }
        }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xmlText))

        val entries = mutableListOf<PulseRssEntry>()
        var inItem = false
        var isAtom = false
        var currentTag = ""

        var title = ""
        var link = ""
        var excerpt = ""
        var imageUrl = ""
        var dateRaw = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && entries.size < MAX_ITEMS_PER_SOURCE) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.US)
                    currentTag = tag
                    when (tag) {
                        "feed" -> isAtom = true
                        "item", "entry" -> {
                            inItem = true
                            title = ""
                            link = ""
                            excerpt = ""
                            imageUrl = ""
                            dateRaw = ""
                        }
                        "link" -> if (inItem && isAtom) {
                            val rel = parser.getAttributeValue(null, "rel").orEmpty()
                            val href = parser.getAttributeValue(null, "href").orEmpty()
                            if (href.isNotBlank() && (rel.isBlank() || rel.equals("alternate", true) || link.isBlank())) {
                                link = sanitizeUrlOrEmpty(href)
                            }
                        }
                        "media:content", "media:thumbnail" -> if (inItem && imageUrl.isBlank()) {
                            imageUrl = sanitizeUrlOrEmpty(parser.getAttributeValue(null, "url"))
                        }
                        "enclosure" -> if (inItem && imageUrl.isBlank()) {
                            val mime = parser.getAttributeValue(null, "type").orEmpty().lowercase(Locale.US)
                            if (mime.startsWith("image/")) {
                                imageUrl = sanitizeUrlOrEmpty(parser.getAttributeValue(null, "url"))
                            }
                        }
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (inItem) {
                    val text = parser.text.orEmpty()
                    if (text.isNotBlank()) {
                        when (currentTag) {
                            "title" -> title += text
                            "link" -> if (!isAtom) link += text
                            "description", "summary", "content", "content:encoded" -> {
                                if (excerpt.length < 900) excerpt += " $text"
                            }
                            "pubdate", "dc:date", "updated", "published" -> {
                                if (dateRaw.isBlank()) dateRaw = text
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.US)
                    if (tag == "item" || tag == "entry") {
                        inItem = false
                        val cleanTitle = stripHtml(title).take(220)
                        val cleanUrl = sanitizeUrlOrEmpty(link)
                        if (cleanTitle.isNotBlank() && cleanUrl.isNotBlank()) {
                            val cleanExcerpt = stripHtml(excerpt).ifBlank { cleanTitle }.take(800)
                            val epoch = parseDateMillis(dateRaw)
                            entries.add(
                                PulseRssEntry(
                                    title = cleanTitle,
                                    sourceUrl = cleanUrl,
                                    excerpt = cleanExcerpt,
                                    imageUrl = imageUrl,
                                    publishedDateLabel = formatDateLabel(epoch),
                                    publishedEpochMs = epoch
                                )
                            )
                        }
                    }
                    if (currentTag == tag) currentTag = ""
                }
            }
            try {
                eventType = parser.next()
            } catch (e: Exception) {
                Log.w(TAG, "Stopped XML parsing early: ${e.message}")
                break
            }
        }
        return entries
    }

    fun classifyStoryTypeAndBreaking(title: String, excerpt: String): Pair<String, Boolean> {
        val combined = "$title $excerpt".lowercase(Locale.US)
        val isEvent = Regex("\\b(conference|summit|keynote|launch event|webinar|i/o|wwdc|build|ignite|devday|unpacked|announced date)\\b").containsMatchIn(combined)
        val isRelease = Regex("\\b(announces|launches|introduces|releases|available now|rolling out|version \\d|update \\d)\\b").containsMatchIn(combined)
        val isDiscovery = Regex("\\b(discovers|discovery|telescope|mission|researchers|breakthrough|galaxy|quantum|study finds|exoplanet)\\b").containsMatchIn(combined)
        val breaking = Regex("\\b(breaking|critical vulnerability|zero-day|emergency patch|major launch|historic)\\b").containsMatchIn(combined)

        val storyType = when {
            isEvent -> "event"
            isDiscovery -> "discovery"
            isRelease -> "release"
            else -> "news"
        }
        return storyType to breaking
    }

    fun refineCategory(defaultCategory: String, title: String, excerpt: String): String {
        val text = "$title $excerpt".lowercase(Locale.US)
        return when {
            Regex("\\b(vulnerability|ransomware|malware|cybersecurity|phishing|zero-day|encryption|cve-)\\b").containsMatchIn(text) -> "Cybersecurity"
            Regex("\\b(gemini|openai|llm|artificial intelligence|machine learning|neural|copilot|ai model)\\b").containsMatchIn(text) -> "Artificial Intelligence"
            Regex("\\b(nasa|esa|mars|moon|webb|orbit|rocket|astronomy|spacecraft|starship)\\b").containsMatchIn(text) -> "Space and Astronomy"
            Regex("\\b(browser|webassembly|css|html|javascript|web platform|firefox|chrome|edge)\\b").containsMatchIn(text) -> "Web Development"
            Regex("\\b(gpu|cpu|chip|silicon|rtx|processor|ssd|hardware|motherboard)\\b").containsMatchIn(text) -> "Computers and Hardware"
            Regex("\\b(iphone|galaxy|pixel|android \\d|smartphone|snapdragon|foldable)\\b").containsMatchIn(text) -> "Smartphones"
            Regex("\\b(xbox|playstation|gaming|directx|vulkan|unity|unreal|game engine)\\b").containsMatchIn(text) -> "Gaming"
            Regex("\\b(github|sdk|ide|compiler|kotlin|developer|api|open source|cli)\\b").containsMatchIn(text) -> "Developer Tools"
            defaultCategory in PulseCatalog.categories -> defaultCategory
            else -> "Software"
        }
    }
}
