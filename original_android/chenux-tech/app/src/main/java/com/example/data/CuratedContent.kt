package com.example.data

object CuratedContent {
    const val ADMIN_EMAIL = "chenuxtech@gmail.com"
    const val YOUTUBE_HANDLE = "@chenuxtech"
    const val YOUTUBE_CHANNEL_URL = "https://www.youtube.com/@chenuxtech"
    const val YOUTUBE_VIDEOS_URL = "https://www.youtube.com/@chenuxtech/videos"
    const val YOUTUBE_SHORTS_URL = "https://www.youtube.com/@chenuxtech/shorts"
    const val YOUTUBE_SUBSCRIBE_URL = "https://www.youtube.com/@chenuxtech?sub_confirmation=1"

    val newsCategories = listOf(
        "All", "AI", "Smartphones", "Computers", "Software", "Space", "Science", "Technology", "Gaming"
    )

    // Extracts a valid YouTube video ID from a watch URL, youtu.be link, embed URL, shorts URL, or raw 11-char ID.
    // Returns null if input does not look like a valid YouTube video ID.
    fun extractYoutubeVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val urlRegex = Regex("""(?:v=|youtu\.be/|shorts/|embed/|live/)([a-zA-Z0-9_-]{11})""")
        val fromUrl = urlRegex.find(trimmed)?.groupValues?.getOrNull(1)
        if (fromUrl != null) return fromUrl
        return if (trimmed.matches(Regex("""^[a-zA-Z0-9_-]{11}$"""))) trimmed else null
    }

    fun isShortsUrl(input: String): Boolean =
        input.contains("/shorts/", ignoreCase = true)

    fun localCuratedAiReply(prompt: String, language: String): String {
        val lower = prompt.lowercase()
        return if (language == "si") {
            when {
                "kotlin" in lower || "android" in lower || "compose" in lower ->
                    """
                    **CHENUX මාර්ගෝපදේශය (දේශීය මාදිලිය):**

                    Kotlin සහ Jetpack Compose සමඟ Android apps සෑදීමේදී `StateFlow` + `ViewModel` භාවිතා කරන්න.

                    ```kotlin
                    @Composable
                    fun GreetingBadge(name: String) {
                        Text(text = "ආයුබෝවන්, ${'$'}name!")
                    }
                    ```

                    **Tech News** හි ඇති අපේ සිංහල තාක්ෂණික ලිපි කියවා වැඩිදුර දැනගන්න.
                    """.trimIndent()
                "python" in lower ->
                    """
                    **CHENUX මාර්ගෝපදේශය (දේශීය මාදිලිය):**

                    Python ඉතා පහසුවෙන් ඉගෙන ගත හැකි බලවත් භාෂාවකි.

                    ```python
                    def greet(name: str) -> str:
                        return f"ආයුබෝවන් {name} — CHENUX TECH"

                    print(greet("Developer"))
                    ```
                    """.trimIndent()
                else ->
                    """
                    **CHENUX AI — දේශීය මාර්ගෝපදේශ මාදිලිය**

                    සජීවී AI දැනට අක්‍රිය කර ඇත. ඔබ ඇසූ දේ: _"${prompt.take(120)}"_

                    - **News** හි AI, Cloud Computing, Quantum Computing, Wi-Fi/Mobile Data සහ Black Holes ගැන සම්පූර්ණ සිංහල ලිපි කියවිය හැක.
                    - **Tools** හි QR Generator, JSON Formatter, Password Generator ඇතුළු ප්‍රායෝගික මෙවලම් 13 ක් ඇත.
                    - පරිපාලක පුවරුවෙන් (Admin Console) සජීවී Gemini AI නැවත සක්‍රිය කළ හැක.
                    """.trimIndent()
            }
        } else {
            when {
                "kotlin" in lower || "compose" in lower || "android" in lower ->
                    """
                    **CHENUX Local Guide (Live AI Disabled)**

                    Modern Android development pairs **Kotlin**, **Coroutines**, **StateFlow**, and **Jetpack Compose**.

                    ```kotlin
                    @Composable
                    fun StatusPill(label: String) {
                        Surface(shape = CircleShape) {
                            Text(text = label, modifier = Modifier.padding(12.dp))
                        }
                    }
                    ```
                    """.trimIndent()
                "python" in lower ->
                    """
                    **CHENUX Local Guide (Live AI Disabled)**

                    Start with Python type hints, list comprehensions, and virtual environments:

                    ```python
                    items = [1, 2, 3, 4, 5]
                    squares = [x * x for x in items]
                    print(squares)
                    ```
                    """.trimIndent()
                "security" in lower || "password" in lower || "cyber" in lower ->
                    """
                    **CHENUX Local Guide (Live AI Disabled)**

                    Strong security combines:
                    1. High-entropy passwords (16+ chars with mixed classes) — try **Tools → Password Gen**.
                    2. Never exposing API secrets in client code.
                    3. Zero-trust database rules with schema checks and least privilege.
                    """.trimIndent()
                else ->
                    """
                    **CHENUX AI — Local Guide Mode**

                    Live AI is currently paused by the administrator, so I'm replying from the built-in guide for: _"${prompt.take(120)}"_.

                    Try asking about **Kotlin**, **Python**, or **Cybersecurity**, explore our 5 full-length Sinhala technology articles in **News**, or open the 13 offline utilities in **Tools**.
                    """.trimIndent()
            }
        }
    }
}
