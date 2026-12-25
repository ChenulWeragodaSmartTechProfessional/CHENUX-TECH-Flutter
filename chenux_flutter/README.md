# CHENUX TECH (Flutter)

Flutter migration of the CHENUX TECH Android application. The original Android
project remains unchanged in `../original_android`. The Flutter app includes the
original brand assets and fonts, five full Sinhala editorial articles, bilingual
AI guide/chat, Firestore-backed news/videos/competitions/Pulse, administrator
workflows, notifications, and all 13 offline builder tools.

## Requirements

- Flutter 3.50 or newer and Dart 3.14 or newer
- Android Studio/Android SDK for Android builds
- macOS with Xcode and CocoaPods for iOS builds
- Node.js 20 and Firebase CLI for Cloud Functions

## Firebase configuration

Firebase native configuration is intentionally not committed. Do not copy
service-account JSON, private keys, or local debug credentials into the source
tree.

1. In Firebase Console, use the existing CHENUX project or create a project and
   register these native app IDs:
   - Android: `com.aistudio.chenuxtech.qvxkmp`
   - iOS: `com.aistudio.chenuxtech.qvxkmp`
2. Download the matching Android config to
   `android/app/google-services.json`. The Google Services Gradle plugin is
   enabled only when this file exists. Keep the file local; it is git-ignored.
3. Add the matching `GoogleService-Info.plist` to `ios/Runner/`. The Xcode
   project build phase copies it into the app and configures the Google Sign-In
   URL scheme from `REVERSED_CLIENT_ID`; keep the plist local and git-ignored.
4. In Firebase Authentication, enable Google and Email/Password providers.
   Register the Android SHA-1/SHA-256 signing fingerprints and the iOS OAuth
   client settings in Firebase/Google Cloud Console.
5. Create or retain the named Firestore database
   `ai-studio-android-chenuxte-776d1cd5-9a8f-4a2d-acf1-aede5845d0d1`. The client
   and backend target this database, not `(default)`. Review `firestore.rules`
   before deploying.
6. Configure Firebase App Check:
   - Debug builds use the Firebase App Check debug provider. Register the
     locally logged debug token in Firebase Console; never commit/share it.
   - Release builds use Play Integrity on Android and DeviceCheck on iOS.
     Register the app fingerprints/capabilities and enable enforcement only
     after verifying production tokens.
7. For push notifications, enable FCM and configure the APNs authentication
   key/capabilities for the iOS app. The app asks the user for permission and
   stores the device token and notification preferences in Firestore.

To let GitHub Actions build configured release artifacts, add these encrypted
repository Actions secrets:

- `GOOGLE_SERVICES_JSON_BASE64`: base64-encoded Android `google-services.json`
  for package `com.aistudio.chenuxtech.qvxkmp`.
- `GOOGLE_SERVICE_INFO_PLIST_BASE64`: base64-encoded iOS
  `GoogleService-Info.plist` for bundle ID `com.aistudio.chenuxtech.qvxkmp`.

The workflow validates the Android package ID and injects both files only
during CI; it does not print or commit their contents. Without either secret,
the corresponding artifact is still built but has no Firebase runtime
configuration. Android artifacts are unsigned and the iOS app is built with
`--no-codesign`; configure a separate signing/release process before
distribution. The unsigned iOS app is uploaded as a ZIP artifact.

After adding native Firebase config locally:

```sh
cd chenux_flutter
flutter pub get
flutter run
```

Without native configuration, the app clearly reports the setup issue and
continues to provide the bundled editorial content and offline tools. Sign-in,
remote Firestore content, live Gemini responses, Cloud Functions, and FCM
require a configured Firebase project.

## Cloud Functions and feed collector

The Firebase Functions backend is under `functions/`; a manually runnable RSS
collector is under `scripts/`, and its GitHub Actions workflow is under
`.github/workflows/`. Scheduled collection and notification delivery are owned
by Cloud Functions to avoid duplicate schedulers. The admin Pulse configuration
controls the collection interval and UTC digest hour. Configure a Firebase CLI
project alias locally or provide
`--project <firebase-project-id>`, then install/build/deploy:

```sh
cd chenux_flutter
firebase login
firebase use --add
cd functions
npm install
npm run build
cd ..
firebase deploy --only firestore,functions
```

The Functions backend uses the `GEMINI_API_KEY` Firebase Secret Manager secret.
Set it without placing the value in source control:

```sh
firebase functions:secrets:set GEMINI_API_KEY
```

The optional GitHub Actions collector requires repository Actions secrets
`FIREBASE_SERVICE_ACCOUNT_JSON` and `GEMINI_API_KEY`. Use a least-privilege
service account and configure those values only in GitHub's encrypted secrets
settings. Do not put service-account data in `.env`, workflow YAML, or the
Flutter client.

## Build and validate

Android application ID is kept as `com.aistudio.chenuxtech.qvxkmp`.
The `.github/workflows/release-build.yml` workflow builds and uploads a release
APK and AAB on pushes or manual dispatch, and builds an unsigned iOS app on a
macOS runner. Android builds also run `flutter analyze` and `flutter test`.
These CI builds do not sign deliverables.

```sh
cd chenux_flutter
flutter analyze
flutter test
flutter build apk --release
flutter build appbundle --release
```

On macOS, with Xcode selected:

```sh
cd chenux_flutter
flutter build ios --release
```

iOS compilation requires macOS/Xcode; it cannot be run on Linux. For local
development on iOS, open `ios/Runner.xcodeproj` in Xcode after adding the
Firebase plist and configure signing, Push Notifications, Background Modes
(Remote notifications), and the APNs key in Firebase Console.
