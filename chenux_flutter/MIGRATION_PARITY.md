# CHENUX TECH migration parity report

## Scope and method

Compared the Flutter app and backend with the original Android app's production
Kotlin/Compose source, app assets, Firestore rules, Cloud Functions, and feed
collector. The original source tree was left unchanged. This report describes
source-level parity and local validation; Firebase credentials and a configured
Firebase iOS app were not available for live service tests.

## Feature parity

| Original area | Flutter implementation | Status / verification |
| --- | --- | --- |
| Splash, sign-in, home, and navigation | Flutter launch/auth flows, home navigation, profile/settings, offline entry, dark/light theme, and English/Sinhala preference | Implemented; widget tests exercise offline home and News navigation |
| News and original editorial content | Bundled original Sinhala articles/images/fonts plus published Firestore articles and article bookmarks | Implemented; real bundled content retained |
| CHENUX AI | Firebase AI chat, language-aware responses, feature/config gating, and per-user usage controls | Implemented; live model calls require Firebase setup |
| Tech Pulse | Firestore stories/digests, preferences, categories, source management, moderation, and collection controls | Implemented; live operations require admin auth and Firebase |
| Pulse notifications | Permission-aware FCM registration, Android channels, iOS notification setup, preference synchronization, admin immediate-send and scheduled-send/cancel flows | Implemented at source level; actual device delivery requires native Firebase config and APNs setup |
| Admin user management | Paged Firebase Authentication account listing, search of loaded pages, editable display name/language/theme/notification settings, and disable/re-enable; server callables enforce administrator checks and protect admin/self accounts | Implemented; no permanent account deletion or role assignment is exposed |
| Videos | Firestore-backed videos, playback, bookmarks, and admin create/edit/order/feature/publish/delete operations | Implemented |
| Competitions | Competition listing and participation, score/time handling, leaderboard, entry moderation, review, and winner announcement | Implemented |
| Builder tools | Thirteen offline utilities, including QR, JSON, HTML, and media/math tools | Implemented; widget test covers tool navigation and JSON formatter |
| Firebase/backend | Firebase Auth, named Firestore database, callable Functions, App Check setup, existing rules/schema, and scheduled Functions | Source contracts aligned; Functions TypeScript compilation passes |

### Backend and scheduling changes

- Flutter and Cloud Functions use the existing named Firestore database
  `ai-studio-android-chenuxte-776d1cd5-9a8f-4a2d-acf1-aede5845d0d1`.
- Mobile device documents now use the same schema as the existing rules, use
  valid deterministic document IDs, and accept the `ios` platform value.
- Admin user operations use callable Functions and Firebase Admin Auth rather
  than attempting privileged client-side Auth changes.
- Collection interval and UTC digest-hour configuration are now honored by the
  scheduled Functions. GitHub's collector workflow is manual-only; scheduled
  notifications have one automated dispatcher to avoid overlapping senders.
- Admin-created article, video, competition, and app-config writes were aligned
  with the existing Firestore validators.

## Platform and release configuration

- Android application ID remains `com.aistudio.chenuxtech.qvxkmp`.
- Android release builds no longer use the debug signing key.
- iOS uses the same bundle ID, has remote-notification background mode and
  push entitlement configuration, and injects the Google Sign-In URL scheme
  from the native Firebase plist during Xcode builds.
- `.github/workflows/release-build.yml` defines release APK/AAB builds and an
  unsigned iOS app build on a macOS runner. Android and iOS Firebase files are
  supplied through encrypted Actions secrets and are not committed.
- Android artifacts are unsigned. The iOS artifact is unsigned and zipped.
  Add release signing separately before distribution.

## Validation and limitations

- `flutter analyze --no-pub`: passed with no issues.
- `flutter test`: passed (2 widget tests).
- `npm run build` in `functions/`: passed (TypeScript compile).
- Android APK build was attempted but could not run because this environment
  has no Android SDK.
- iOS build was not run: this environment is Linux and has no Xcode.
- GitHub Actions workflows were configured but not executed here. Their builds
  and artifact uploads are therefore not claimed as passed.
- No Firebase native config is checked in. Register the iOS app in Firebase,
  add the documented encrypted Actions secrets, and configure the APNs key in
  Firebase Console to enable authenticated iOS runtime and push delivery.
- No live Firebase Auth, Firestore, Functions, App Check, or FCM integration
  tests were possible without project credentials and configured services.
