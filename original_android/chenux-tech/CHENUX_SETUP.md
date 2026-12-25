# CHENUX TECH — Setup & Architecture Guide

Native Android app built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Firebase Auth (Google Sign-In)**, **Cloud Firestore (Enterprise Named DB)**, **Firebase AI Logic (`gemini-4-hydrogen` + `gemini-3.5-flash-lite` failover)**, and **Firebase App Check**.

## Folder Structure

```
app/src/main/java/com/example/
├── MainActivity.kt              # App Check init + edge-to-edge entry
├── core/
│   ├── AppCheckInit.kt          # Debug token (.commit()) & reCAPTCHA Enterprise
│   ├── AppStrings.kt            # English & Sinhala (සිංහල) strings
│   ├── AuthHelper.kt            # Credential Manager Google Sign-In & NonCancellable signOut
│   └── FirestoreErrorHandler.kt # Structured JSON error logger
├── data/
│   ├── Models.kt                # @Keep / @IgnoreExtraProperties Firestore & domain models
│   ├── CuratedContent.kt        # 12 learning tracks, demo news/videos/competitions, local AI guide
│   ├── ChenuxRepository.kt      # Firestore named-DB repository + DataStore prefs
│   ├── ChenuxAiRepository.kt    # Firebase AI Logic streaming + split-timeout failover
│   └── QrCodeGenerator.kt       # Pure-Kotlin ISO/IEC 18004 QR code encoder
└── ui/
    ├── ChenuxApp.kt             # Adaptive NavigationBar / NavigationRail + routing
    ├── ChenuxViewModel.kt       # Reactive StateFlows & business actions
    ├── components/
    │   └── ChenuxComponents.kt  # GlassCard, NeonGradientButton, code highlighter, Markdown viewer
    ├── screens/
    │   ├── SplashAndAuthScreens.kt
    │   ├── HomeScreen.kt
    │   ├── LearnScreen.kt
    │   ├── AiScreen.kt
    │   ├── ToolsScreen.kt
    │   ├── ToolsMediaAndMath.kt
    │   ├── NewsScreen.kt
    │   ├── VideosScreen.kt
    │   ├── CompetitionsScreen.kt
    │   ├── ProfileAndSettingsScreens.kt
    │   └── AdminDashboardScreen.kt
    └── theme/
        ├── Color.kt
        ├── Type.kt              # Bundled Space Grotesk, Plus Jakarta Sans & JetBrains Mono
        └── Theme.kt             # Futuristic Dark + Light themes
```

## Firebase Configuration Notes

Provisioned automatically via AI Studio:
- `app/google-services.json`
- `app/src/main/res/values/firebase_applet_config.xml`
- `firestore.rules` (verified against local emulator via `node --test firestore.test.js`)

**Features requiring manual Firebase Console setup if desired later:**
- **Email/Password Authentication** (this app uses Google Sign-In via Credential Manager exclusively)
- **Cloud Storage** image uploads (article/avatar uploads)
- **Firebase Cloud Messaging (FCM)** remote push notifications
- **External AI Providers (OpenRouter / OpenAI)** via Cloud Functions (CHENUX AI uses Firebase AI Logic with App Check — zero API keys in the APK)
