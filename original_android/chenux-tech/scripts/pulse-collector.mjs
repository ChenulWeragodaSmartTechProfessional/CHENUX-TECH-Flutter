import crypto from "node:crypto";
import dns from "node:dns/promises";
import net from "node:net";
import { initializeApp, cert } from "firebase-admin/app";
import { FieldValue, Timestamp, getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { XMLParser } from "fast-xml-parser";
import { GoogleGenAI } from "@google/genai";

// 100% Free Plan (Firebase Spark + GitHub Actions) runner for CHENUX TECH Pulse.
// Secrets are read exclusively from environment variables (GitHub Repository Secrets).
const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-chenuxte-776d1cd5-9a8f-4a2d-acf1-aede5845d0d1";

const rawServiceAccount = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
if (!rawServiceAccount) {
  console.error("Missing FIREBASE_SERVICE_ACCOUNT_JSON secret.");
  process.exit(1);
}

initializeApp({ credential: cert(JSON.parse(rawServiceAccount)) });
const db = getFirestore(FIRESTORE_DATABASE_ID);
const messaging = getMessaging();

const GEMINI_API_KEY = process.env.GEMINI_API_KEY || "";
const MAX_CONSECUTIVE_FAILURES = 5;
const MAX_FEED_BYTES = 2 * 1024 * 1024;
const MAX_ITEMS_PER_FEED = 8;
const FETCH_TIMEOUT_MS = 12_000;

const ALLOWED_CATEGORIES = new Set([
  "Artificial Intelligence",
  "Smartphones",
  "Computers and Hardware",
  "Space and Astronomy",
  "Gaming",
  "Software",
  "Cybersecurity",
  "Web Development",
  "Scientific Discoveries",
  "International Technology Events",
  "Developer Tools",
]);

const xmlParser = new XMLParser({
  ignoreAttributes: false,
  attributeNamePrefix: "@_",
  textNodeName: "#text",
  trimValues: true,
});

const sha256Hex = (input) =>
  crypto.createHash("sha256").update(input, "utf8").digest("hex");

const stripHtml = (input = "") =>
  String(input)
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/<script[\s\S]*?<\/script>/gi, " ")
    .replace(/<style[\s\S]*?<\/style>/gi, " ")
    .replace(/<[^>]+>/g, " ")
    .replace(/&nbsp;/gi, " ")
    .replace(/&amp;/gi, "&")
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'")
    .replace(/\s+/g, " ")
    .trim();

function isPrivateIp(ip) {
  const ver = net.isIP(ip);
  if (ver === 4) {
    const p = ip.split(".").map((n) => Number.parseInt(n, 10));
    if (p.length !== 4 || p.some(Number.isNaN)) return true;
    const [a, b] = p;
    return (
      a === 0 ||
      a === 10 ||
      a === 127 ||
      (a === 169 && b === 254) ||
      (a === 172 && b >= 16 && b <= 31) ||
      (a === 192 && b === 168) ||
      (a === 100 && b >= 64 && b <= 127) ||
      a >= 224
    );
  }
  if (ver === 6) {
    const lower = ip.toLowerCase();
    if (lower === "::1" || lower === "::") return true;
    if (lower.startsWith("fc") || lower.startsWith("fd") || lower.startsWith("fe80")) return true;
    if (lower.startsWith("::ffff:")) return isPrivateIp(lower.replace("::ffff:", ""));
    return false;
  }
  return true;
}

async function assertSafeHttpsUrl(rawUrl) {
  const parsed = new URL(String(rawUrl).trim());
  if (parsed.protocol !== "https:" || parsed.username || parsed.password) {
    throw new Error("Only safe public HTTPS URLs are allowed");
  }
  const host = parsed.hostname.toLowerCase();
  if (host === "localhost" || host.endsWith(".local") || host.endsWith(".internal")) {
    throw new Error("Blocked internal host");
  }
  if (net.isIP(host) && isPrivateIp(host)) throw new Error("Blocked private IP");
  const records = await dns.lookup(host, { all: true, verbatim: true });
  if (!records.length || records.some((r) => isPrivateIp(r.address))) {
    throw new Error("Host resolved to private or empty IP");
  }
  return parsed;
}

function sanitizeHttpsOrEmpty(raw) {
  if (typeof raw !== "string") return "";
  const t = raw.trim();
  if (!t.startsWith("https://") || t.length > 600) return "";
  try {
    const u = new URL(t);
    return u.protocol === "https:" && !u.username && !u.password ? u.toString().slice(0, 600) : "";
  } catch {
    return "";
  }
}

const readText = (v) =>
  typeof v === "string" || typeof v === "number"
    ? String(v)
    : v && typeof v === "object"
    ? String(v["#text"] ?? v["@_href"] ?? "")
    : "";

function parseDateSafe(raw) {
  const ms = Date.parse(raw);
  return !Number.isNaN(ms) && ms > 0 ? new Date(Math.min(ms, Date.now())) : new Date();
}

function extractImage(entry) {
  const cands = [
    entry["media:content"]?.["@_url"],
    entry["media:thumbnail"]?.["@_url"],
    String(entry.enclosure?.["@_type"] ?? "").startsWith("image/")
      ? entry.enclosure?.["@_url"]
      : "",
  ];
  for (const c of cands) {
    const clean = sanitizeHttpsOrEmpty(c);
    if (clean) return clean;
  }
  return "";
}

function parseRssOrAtom(xml) {
  const doc = xmlParser.parse(xml);
  const items = [];
  const rssItems = doc?.rss?.channel?.item;
  if (rssItems) {
    for (const entry of (Array.isArray(rssItems) ? rssItems : [rssItems]).slice(0, MAX_ITEMS_PER_FEED)) {
      const title = stripHtml(readText(entry?.title)).slice(0, 220);
      const url = sanitizeHttpsOrEmpty(readText(entry?.link));
      if (!title || !url) continue;
      items.push({
        title,
        url,
        excerpt: stripHtml(readText(entry?.description) || readText(entry?.["content:encoded"]) || title).slice(0, 800),
        publishedAt: parseDateSafe(readText(entry?.pubDate) || readText(entry?.["dc:date"])),
        imageUrl: extractImage(entry),
      });
    }
    return items;
  }
  const atomEntries = doc?.feed?.entry;
  if (atomEntries) {
    for (const entry of (Array.isArray(atomEntries) ? atomEntries : [atomEntries]).slice(0, MAX_ITEMS_PER_FEED)) {
      const title = stripHtml(readText(entry?.title)).slice(0, 220);
      let url = "";
      if (Array.isArray(entry?.link)) {
        const alt = entry.link.find((l) => l?.["@_rel"] === "alternate") ?? entry.link[0];
        url = sanitizeHttpsOrEmpty(alt?.["@_href"]);
      } else {
        url = sanitizeHttpsOrEmpty(readText(entry?.link));
      }
      if (!title || !url) continue;
      items.push({
        title,
        url,
        excerpt: stripHtml(readText(entry?.summary) || readText(entry?.content) || title).slice(0, 800),
        publishedAt: parseDateSafe(readText(entry?.updated) || readText(entry?.published)),
        imageUrl: extractImage(entry),
      });
    }
  }
  return items;
}

function classify(defaultCat, title, excerpt) {
  const t = `${title} ${excerpt}`.toLowerCase();
  const storyType = /\b(conference|summit|keynote|launch event|webinar|i\/o|wwdc|build|ignite|devday|unpacked)\b/.test(t)
    ? "event"
    : /\b(discovers|discovery|telescope|mission|researchers|breakthrough|galaxy|quantum|exoplanet)\b/.test(t)
    ? "discovery"
    : /\b(announces|launches|introduces|releases|available now|rolling out|version \d|update \d)\b/.test(t)
    ? "release"
    : "news";
  const breaking = /\b(breaking|critical vulnerability|zero-day|emergency patch|major launch|historic)\b/.test(t);
  let category = ALLOWED_CATEGORIES.has(defaultCat) ? defaultCat : "Software";
  if (/\b(vulnerability|ransomware|malware|cybersecurity|phishing|zero-day|cve-)\b/.test(t)) category = "Cybersecurity";
  else if (/\b(gemini|openai|llm|artificial intelligence|machine learning|neural|copilot|ai model)\b/.test(t)) category = "Artificial Intelligence";
  else if (/\b(nasa|esa|mars|moon|webb|orbit|rocket|astronomy|spacecraft|starship)\b/.test(t)) category = "Space and Astronomy";
  else if (/\b(browser|webassembly|css|html|javascript|web platform|firefox|chrome|edge)\b/.test(t)) category = "Web Development";
  else if (/\b(gpu|cpu|chip|silicon|rtx|processor|ssd|hardware)\b/.test(t)) category = "Computers and Hardware";
  else if (/\b(iphone|galaxy|pixel|android \d|smartphone|snapdragon|foldable)\b/.test(t)) category = "Smartphones";
  else if (/\b(xbox|playstation|gaming|directx|vulkan|unity|unreal)\b/.test(t)) category = "Gaming";
  else if (/\b(github|sdk|ide|compiler|kotlin|developer|api|open source|cli)\b/.test(t)) category = "Developer Tools";
  return { category, storyType, breaking };
}

async function fetchXmlSafely(rawUrl) {
  let current = rawUrl;
  for (let hop = 0; hop <= 2; hop++) {
    const safeUrl = await assertSafeHttpsUrl(current);
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
    try {
      const res = await fetch(safeUrl.toString(), {
        redirect: "manual",
        signal: controller.signal,
        headers: {
          "User-Agent": "CHENUX-TECH-Pulse-Free/1.0 (+https://www.youtube.com/@chenuxtech)",
          Accept: "application/rss+xml, application/atom+xml, application/xml, text/xml",
        },
      });
      if (res.status >= 300 && res.status < 400) {
        const loc = res.headers.get("location");
        if (!loc || hop === 2) throw new Error(`Redirect error ${res.status}`);
        current = new URL(loc, safeUrl).toString();
        continue;
      }
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const text = await res.text();
      if (Buffer.byteLength(text, "utf8") > MAX_FEED_BYTES) throw new Error("Feed too large");
      return text;
    } finally {
      clearTimeout(timer);
    }
  }
  throw new Error("Redirect limit exceeded");
}

async function summarize(title, excerpt, sourceName) {
  const fallback = { summaryEn: excerpt.slice(0, 320), summarySi: "" };
  if (!GEMINI_API_KEY || GEMINI_API_KEY.length < 10) return fallback;
  try {
    const ai = new GoogleGenAI({ apiKey: GEMINI_API_KEY });
    const res = await ai.models.generateContent({
      model: "gemini-2.5-flash",
      contents: [
        "Write original concise summaries strictly from this verified tech item (never invent dates or facts).",
        'Return JSON {"summaryEn":"...","summarySi":"..."} (max 2 sentences each).',
        `Source: ${sourceName}`,
        `Title: ${title}`,
        `Excerpt: ${excerpt.slice(0, 600)}`,
      ].join("\n"),
      config: { responseMimeType: "application/json", temperature: 0.2 },
    });
    const parsed = JSON.parse((res.text || "{}").trim());
    return {
      summaryEn: stripHtml(parsed.summaryEn || "").slice(0, 1100) || fallback.summaryEn,
      summarySi: stripHtml(parsed.summarySi || "").slice(0, 1500),
    };
  } catch {
    return fallback;
  }
}

async function sendToEligibleDevices({ notifId, title, body, category, notificationType, targetLanguage, storyId }) {
  const devicesSnap = await db.collectionGroup("devices").where("notificationsEnabled", "==", true).get();
  if (devicesSnap.empty) return 0;

  const nowHourUtc = new Date().getUTCHours();
  const tokens = [];
  for (const d of devicesSnap.docs) {
    const userId = String(d.get("userId") ?? "");
    const fcmToken = String(d.get("fcmToken") ?? "").trim();
    if (!userId || fcmToken.length < 10) continue;
    const prefs = (await db.collection("users").doc(userId).collection("notification_prefs").doc("settings").get()).data() || {};
    if (prefs.permissionGranted !== true || prefs.enabled !== true) continue;
    if (targetLanguage !== "all" && (prefs.preferredLanguage || "en") !== targetLanguage) continue;
    if (prefs.quietHoursEnabled && notificationType !== "breaking") {
      const s = Number(prefs.quietHoursStart ?? 22);
      const e = Number(prefs.quietHoursEnd ?? 7);
      const quiet = s === e ? false : s < e ? nowHourUtc >= s && nowHourUtc < e : nowHourUtc >= s || nowHourUtc < e;
      if (quiet) continue;
    }
    if (Array.isArray(prefs.preferredCategories) && prefs.preferredCategories.length > 0 && notificationType !== "digest" && !prefs.preferredCategories.includes(category)) continue;
    tokens.push(fcmToken);
  }
  const unique = [...new Set(tokens)];
  if (!unique.length) return 0;

  let sent = 0;
  for (let i = 0; i < unique.length; i += 500) {
    const batch = unique.slice(i, i + 500);
    const res = await messaging.sendEachForMulticast({
      tokens: batch,
      notification: { title: title.slice(0, 120), body: body.slice(0, 240) },
      data: {
        notif_id: notifId,
        notification_type: notificationType,
        category,
        pulse_story_id: storyId,
        open_pulse: "true",
      },
      android: {
        priority: notificationType === "breaking" ? "high" : "normal",
        notification: {
          channelId:
            notificationType === "breaking"
              ? "pulse_breaking"
              : notificationType === "digest"
              ? "pulse_digest"
              : notificationType === "event"
              ? "pulse_events"
              : "pulse_updates",
        },
      },
    });
    sent += res.successCount;
  }
  return sent;
}

async function main() {
  const cfg = (await db.collection("pulse_config").doc("global").get()).data() || {};
  const enabledCats =
    Array.isArray(cfg.enabledCategories) && cfg.enabledCategories.length > 0
      ? new Set(cfg.enabledCategories)
      : ALLOWED_CATEGORIES;
  const autoApprove = cfg.autoApproveStories === true;
  const runLabel = new Date().toISOString().slice(0, 16).replace("T", " ") + " UTC";

  let added = 0;
  let totalSent = 0;
  if (cfg.autoCollectEnabled !== false) {
    const sourcesSnap = await db.collection("pulse_sources").where("enabled", "==", true).get();
    for (const sDoc of sourcesSnap.docs) {
      const s = sDoc.data();
      const prevFails = Number(s.consecutiveFailures ?? 0);
      try {
        const xml = await fetchXmlSafely(s.feedUrl);
        for (const item of parseRssOrAtom(xml)) {
          const hash = sha256Hex(`${item.url.toLowerCase()}|${item.title.toLowerCase()}`);
          const ref = db.collection("pulse_stories").doc(`ps_${hash.slice(0, 24)}`);
          if ((await ref.get()).exists) continue;
          const { category, storyType, breaking } = classify(s.category, item.title, item.excerpt);
          if (!enabledCats.has(category)) continue;
          const sum = await summarize(item.title, item.excerpt, s.name || sDoc.id);
          await ref.set({
            title: item.title,
            summaryEn: sum.summaryEn,
            summarySi: sum.summarySi,
            sourceName: String(s.name || sDoc.id).slice(0, 80),
            sourceUrl: item.url,
            imageUrl: item.imageUrl,
            category,
            storyType,
            breaking,
            status: autoApprove ? "approved" : "pending",
            publishedDateLabel: item.publishedAt.toISOString().slice(0, 10),
            eventDateLabel: storyType === "event" ? item.publishedAt.toISOString().slice(0, 10) : "",
            dedupeHash: hash,
            publishedAt: Timestamp.fromDate(item.publishedAt),
            createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp(),
          });
          added++;
          if (autoApprove && breaking) {
            totalSent += await sendToEligibleDevices({
              notifId: `auto_${hash.slice(0, 20)}`,
              title: `${s.name}: ${item.title}`,
              body: sum.summaryEn || item.title,
              category,
              notificationType: "breaking",
              targetLanguage: "all",
              storyId: ref.id,
            });
          }
        }
        await sDoc.ref.update({ lastFetchStatus: "ok", consecutiveFailures: 0, lastFetchedLabel: runLabel, updatedAt: FieldValue.serverTimestamp() });
      } catch (err) {
        const nextFails = prevFails + 1;
        await sDoc.ref.update({
          lastFetchStatus: "error",
          consecutiveFailures: nextFails,
          enabled: nextFails < MAX_CONSECUTIVE_FAILURES,
          lastFetchedLabel: nextFails >= MAX_CONSECUTIVE_FAILURES ? `Auto-disabled (${runLabel})` : `Error (${runLabel})`,
          updatedAt: FieldValue.serverTimestamp(),
        });
        console.warn(`Source failed (${s.name}):`, err.message);
      }
    }
  }

  // Dispatch due scheduled notifications via free FCM HTTP v1.
  const dueSnap = await db
    .collection("pulse_scheduled_notifications")
    .where("status", "==", "scheduled")
    .where("scheduledForEpochMs", "<=", Date.now())
    .limit(20)
    .get();
  for (const doc of dueSnap.docs) {
    const d = doc.data();
    try {
      totalSent += await sendToEligibleDevices({
        notifId: doc.id,
        title: String(d.title ?? "CHENUX TECH Pulse"),
        body: String(d.message ?? ""),
        category: String(d.category ?? "Artificial Intelligence"),
        notificationType: String(d.notificationType ?? "announcement"),
        targetLanguage: String(d.targetLanguage ?? "all"),
        storyId: String(d.storyId ?? ""),
      });
      await doc.ref.update({ status: "sent", updatedAt: FieldValue.serverTimestamp() });
    } catch {
      await doc.ref.update({ status: "failed", updatedAt: FieldValue.serverTimestamp() });
    }
  }

  // Build daily digest once per UTC day strictly from real approved stories.
  const dateLabel = new Date().toISOString().slice(0, 10);
  const digestRef = db.collection("pulse_digests").doc(`digest_${dateLabel.replace(/-/g, "")}`);
  if (!(await digestRef.get()).exists) {
    const since = Timestamp.fromDate(new Date(Date.now() - 24 * 60 * 60 * 1000));
    const snap = await db.collection("pulse_stories").where("status", "==", "approved").where("publishedAt", ">=", since).orderBy("publishedAt", "desc").limit(20).get();
    if (!snap.empty) {
      const stories = snap.docs.map((x) => ({ id: x.id, ...x.data() }));
      const headlineEn = `Daily Tech Digest — ${dateLabel}`;
      const summaryEn = stories.slice(0, 5).map((st, i) => `${i + 1}. **${st.title}** (${st.sourceName})`).join("\n");
      await digestRef.set({
        dateLabel,
        headlineEn,
        headlineSi: `දෛනික තාක්ෂණ සාරාංශය — ${dateLabel}`,
        summaryEn,
        summarySi: "",
        topStoryIds: stories.slice(0, 5).map((x) => x.id),
        productReleaseIds: stories.filter((x) => x.storyType === "release").map((x) => x.id).slice(0, 10),
        upcomingEventIds: stories.filter((x) => x.storyType === "event").map((x) => x.id).slice(0, 10),
        aiUpdateIds: stories.filter((x) => x.category === "Artificial Intelligence").map((x) => x.id).slice(0, 10),
        discoveryIds: stories.filter((x) => x.storyType === "discovery").map((x) => x.id).slice(0, 10),
        published: true,
        createdAt: FieldValue.serverTimestamp(),
      });
    }
  }

  // Update real pulse_stats/global counts.
  const [allStories, allSources, queuedSnap, devSnap, prevStats] = await Promise.all([
    db.collection("pulse_stories").get(),
    db.collection("pulse_sources").get(),
    db.collection("pulse_scheduled_notifications").where("status", "==", "scheduled").get(),
    db.collectionGroup("devices").where("notificationsEnabled", "==", true).get(),
    db.collection("pulse_stats").doc("global").get(),
  ]);
  let pendingStories = 0, approvedStories = 0, rejectedStories = 0, activeSources = 0, disabledSources = 0;
  allStories.forEach((d) => {
    const st = d.get("status");
    if (st === "approved") approvedStories++;
    else if (st === "rejected") rejectedStories++;
    else pendingStories++;
  });
  allSources.forEach((d) => (d.get("enabled") === true ? activeSources++ : disabledSources++));
  await db.collection("pulse_stats").doc("global").set({
    pendingStories,
    approvedStories,
    rejectedStories,
    activeSources,
    disabledSources,
    notificationsSent: Math.max(0, Number(prevStats.get("notificationsSent") ?? 0)) + totalSent,
    scheduledNotifications: queuedSnap.size,
    subscribersCount: devSnap.size,
    lastCollectedLabel: runLabel,
    updatedAt: FieldValue.serverTimestamp(),
  });

  console.log(`Pulse free sync finished: added=${added}, notificationsSent=${totalSent}`);
}

main().catch((err) => {
  console.error("Pulse free collector failed:", err);
  process.exit(1);
});
