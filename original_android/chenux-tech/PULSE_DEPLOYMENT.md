# CHENUX TECH Pulse — 100% Free Plan Setup Guide ($0/month)

No **Firebase Blaze** plan or credit card is required. CHENUX TECH Pulse now runs completely on the **Firebase Spark (Free)** plan using:

- **Firestore (Free tier)** — stores verified stories, sources, digests, preferences, and real stats.
- **Firebase Auth (Google Sign-In, Free)** — protects user preferences and admin tools.
- **Firebase Cloud Messaging API v1 (Free, unlimited messages)** — delivers push alerts.
- **Firebase AI Logic (already connected)** — summarizes verified stories in English and Sinhala.

You have **two completely free ways** to collect official tech news:

---

## Option 1: In-App Sync (Works Immediately — Zero Extra Setup)

1. Sign in to the app as admin (`chenuxtech@gmail.com`).
2. Open **Admin Console → Pulse → Queue** (or **Sources**).
3. Tap **Sync Official Feeds** — the app automatically seeds the 11 verified official HTTPS RSS/Atom sources (if not already added), fetches real updates, deduplicates by SHA-256 hash, generates EN/SI summaries for the newest items, and saves them to Firestore.
4. Approve stories in **Queue** (or enable **Auto-approve Official Sources** under **Config & Stats**).
5. Tap **Publish Daily Digest from Approved** to create a verified bilingual daily digest.
6. Under **Notify**, tap **Preview on This Device (Free)** anytime to test real Android notifications with quiet hours, deduplication, and deep links.

---

## Option 2: Free 24/7 Automatic Updates via GitHub Actions (No Credit Card)

To collect feeds automatically every **3 hours**, build **daily digests**, and send **free FCM push notifications** while the app is closed, use the included GitHub Actions workflow (`.github/workflows/pulse-sync.yml` + `scripts/pulse-collector.mjs`).

- Private GitHub repos include **2,000 free minutes/month**; this workflow uses only **~120 minutes/month**. Public repos are **unlimited**.

### Steps
1. Open [Firebase Console](https://console.firebase.google.com/) → **Project Settings → Cloud Messaging** and verify **Firebase Cloud Messaging API (V1)** is enabled (free).
2. Go to **Project Settings → Service Accounts → Generate new private key** and copy the downloaded JSON contents. (Keep this private—never commit it to Git.)
3. Push this project to a **GitHub** repository (private recommended).
4. In GitHub → **Settings → Secrets and variables → Actions → New repository secret**, add:
   - **`FIREBASE_SERVICE_ACCOUNT_JSON`**: paste the full Firebase service account JSON.
   - **`GEMINI_API_KEY`** *(optional)*: free-tier key from Google AI Studio for original EN/SI short summaries. If omitted, the collector safely uses the feed's plain-text excerpt.
5. In Firebase Console → **Firestore → Indexes** (database `ai-studio-android-chenuxte-776d1cd5-9a8f-4a2d-acf1-aede5845d0d1`), create:
   - Composite index on `pulse_stories`: `status` (Ascending), `publishedAt` (Descending)
   - Composite index on `pulse_scheduled_notifications`: `status` (Ascending), `scheduledForEpochMs` (Ascending)
   - Single-field Collection Group index on `devices`: `notificationsEnabled` (Ascending)
6. Open GitHub → **Actions → CHENUX TECH Pulse Free Sync → Run workflow** to test immediately. After that, it runs automatically every 3 hours UTC!

---

## Optional: `functions/` Folder

The `functions/` directory is retained only as an optional alternative if you ever decide to switch to Firebase Cloud Functions on Blaze in the future. You can ignore it completely on the free Spark plan.

---

## 11 Verified Official HTTPS Feed Sources

- Google Blog (`https://blog.google/rss/`)
- Microsoft Blog (`https://blogs.microsoft.com/feed/`)
- Apple Newsroom (`https://www.apple.com/newsroom/rss-feed.rss`)
- Samsung Newsroom (`https://news.samsung.com/global/feed`)
- OpenAI News (`https://openai.com/news/rss.xml`)
- NASA News (`https://www.nasa.gov/feed/`)
- ESA Top News (`https://www.esa.int/rssfeed/TopNews`)
- NVIDIA Blog (`https://blogs.nvidia.com/feed/`)
- GitHub Blog (`https://github.blog/feed/`)
- Android Developers (`https://android-developers.googleblog.com/atom.xml`)
- Mozilla Blog (`https://blog.mozilla.org/feed/`)
