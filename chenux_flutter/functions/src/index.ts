import * as crypto from "node:crypto";
import * as dns from "node:dns/promises";
import * as net from "node:net";
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, Timestamp, getFirestore } from "firebase-admin/firestore";
import { getMessaging, MulticastMessage } from "firebase-admin/messaging";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions";
import { XMLParser } from "fast-xml-parser";
import { GoogleGenAI } from "@google/genai";

initializeApp();

// Matches the named Firestore database ID configured in firebase.json and the Android app.
const FIRESTORE_DATABASE_ID =
  "ai-studio-android-chenuxte-776d1cd5-9a8f-4a2d-acf1-aede5845d0d1";
const db = getFirestore(FIRESTORE_DATABASE_ID);
const messaging = getMessaging();

// Server-side secret managed via: firebase functions:secrets:set GEMINI_API_KEY
const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");

const ADMIN_EMAIL = "chenuxtech@gmail.com";
const MAX_CONSECUTIVE_FAILURES = 5;
const MAX_FEED_BYTES = 2 * 1024 * 1024; // 2 MB cap per RSS/Atom response
const MAX_ITEMS_PER_FEED = 8;
const FETCH_TIMEOUT_MS = 12_000;

const ALLOWED_PULSE_CATEGORIES = new Set([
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

interface PulseSourceDoc {
  name?: string;
  feedUrl?: string;
  category?: string;
  enabled?: boolean;
  official?: boolean;
  lastFetchStatus?: string;
  consecutiveFailures?: number;
}

interface PulseConfigDoc {
  autoCollectEnabled?: boolean;
  collectIntervalHours?: number;
  autoApproveStories?: boolean;
  maxNotificationsPerDay?: number;
  enabledCategories?: string[];
  digestHourUtc?: number;
}

interface ParsedFeedItem {
  title: string;
  url: string;
  excerpt: string;
  publishedAt: Date;
  imageUrl: string;
}

interface PulsePrefsDoc {
  enabled?: boolean;
  permissionGranted?: boolean;
  breakingNews?: boolean;
  dailyDigest?: boolean;
  aiUpdates?: boolean;
  productLaunches?: boolean;
  eventReminders?: boolean;
  preferredCategories?: string[];
  preferredLanguage?: string;
  frequency?: string;
  quietHoursEnabled?: boolean;
  quietHoursStart?: number;
  quietHoursEnd?: number;
}

const xmlParser = new XMLParser({
  ignoreAttributes: false,
  attributeNamePrefix: "@_",
  textNodeName: "#text",
  trimValues: true,
});

function sha256Hex(input: string): string {
  return crypto.createHash("sha256").update(input, "utf8").digest("hex");
}

function stripHtmlAndCollapse(input: string): string {
  return input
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
}

function isPrivateOrReservedIp(ip: string): boolean {
  const version = net.isIP(ip);
  if (version === 4) {
    const parts = ip.split(".").map((n) => Number.parseInt(n, 10));
    if (parts.length !== 4 || parts.some((n) => Number.isNaN(n))) return true;
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true; // link-local / cloud metadata
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true; // CGNAT
    if (a >= 224) return true; // multicast/reserved
    return false;
  }
  if (version === 6) {
    const lower = ip.toLowerCase();
    if (lower === "::1" || lower === "::") return true;
    if (lower.startsWith("fc") || lower.startsWith("fd")) return true; // unique local
    if (lower.startsWith("fe80")) return true; // link-local
    if (lower.startsWith("::ffff:")) {
      return isPrivateOrReservedIp(lower.replace("::ffff:", ""));
    }
    return false;
  }
  return true;
}

async function assertSafeHttpsUrl(rawUrl: string): Promise<URL> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl.trim());
  } catch {
    throw new Error("Invalid URL format");
  }
  if (parsed.protocol !== "https:") {
    throw new Error("Only HTTPS URLs are allowed");
  }
  if (parsed.username || parsed.password) {
    throw new Error("URLs with embedded credentials are not allowed");
  }
  const hostname = parsed.hostname.toLowerCase();
  if (
    hostname === "localhost" ||
    hostname.endsWith(".local") ||
    hostname.endsWith(".internal")
  ) {
    throw new Error("Blocked internal hostname");
  }
  if (net.isIP(hostname) && isPrivateOrReservedIp(hostname)) {
    throw new Error("Blocked private or reserved IP");
  }
  const records = await dns.lookup(hostname, { all: true, verbatim: true });
  if (records.length === 0) {
    throw new Error("Unable to resolve feed host");
  }
  for (const record of records) {
    if (isPrivateOrReservedIp(record.address)) {
      throw new Error("Feed host resolved to a private or reserved IP");
    }
  }
  return parsed;
}

function sanitizeHttpsUrlOrEmpty(raw: unknown): string {
  if (typeof raw !== "string") return "";
  const trimmed = raw.trim();
  if (!trimmed.startsWith("https://") || trimmed.length > 600) return "";
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== "https:" || parsed.username || parsed.password) {
      return "";
    }
    return parsed.toString().slice(0, 600);
  } catch {
    return "";
  }
}

function readTextValue(val: unknown): string {
  if (typeof val === "string") return val;
  if (typeof val === "number") return String(val);
  if (val && typeof val === "object") {
    const rec = val as Record<string, unknown>;
    if (typeof rec["#text"] === "string") return rec["#text"];
    if (typeof rec["@_href"] === "string") return rec["@_href"];
  }
  return "";
}

function parseDateSafe(raw: string): Date {
  const parsed = Date.parse(raw);
  if (!Number.isNaN(parsed) && parsed > 0) {
    const now = Date.now();
    // Clamp slightly future clock skew to now.
    return new Date(Math.min(parsed, now));
  }
  return new Date();
}

function formatDateLabel(date: Date): string {
  return date.toISOString().slice(0, 10);
}

function extractImageUrlFromEntry(entry: Record<string, unknown>): string {
  const mediaContent = entry["media:content"] as Record<string, unknown> | undefined;
  const mediaThumb = entry["media:thumbnail"] as Record<string, unknown> | undefined;
  const enclosure = entry["enclosure"] as Record<string, unknown> | undefined;

  const candidates: unknown[] = [
    mediaContent?.["@_url"],
    mediaThumb?.["@_url"],
    enclosure && String(enclosure["@_type"] ?? "").startsWith("image/")
      ? enclosure["@_url"]
      : "",
  ];
  for (const c of candidates) {
    const clean = sanitizeHttpsUrlOrEmpty(c);
    if (clean) return clean;
  }
  return "";
}

function parseRssOrAtom(xmlText: string): ParsedFeedItem[] {
  const doc = xmlParser.parse(xmlText) as Record<string, unknown>;
  const items: ParsedFeedItem[] = [];

  // RSS 2.0
  const rssChannel = (doc.rss as Record<string, unknown> | undefined)?.channel as
    | Record<string, unknown>
    | undefined;
  if (rssChannel?.item) {
    const rawItems = Array.isArray(rssChannel.item)
      ? rssChannel.item
      : [rssChannel.item];
    for (const raw of rawItems.slice(0, MAX_ITEMS_PER_FEED)) {
      if (!raw || typeof raw !== "object") continue;
      const entry = raw as Record<string, unknown>;
      const title = stripHtmlAndCollapse(readTextValue(entry.title)).slice(0, 220);
      const url = sanitizeHttpsUrlOrEmpty(readTextValue(entry.link));
      if (!title || !url) continue;
      const excerpt = stripHtmlAndCollapse(
        readTextValue(entry.description) ||
          readTextValue(entry["content:encoded"]) ||
          title
      ).slice(0, 800);
      const dateRaw =
        readTextValue(entry.pubDate) || readTextValue(entry["dc:date"]);
      items.push({
        title,
        url,
        excerpt,
        publishedAt: parseDateSafe(dateRaw),
        imageUrl: extractImageUrlFromEntry(entry),
      });
    }
    return items;
  }

  // Atom
  const feed = doc.feed as Record<string, unknown> | undefined;
  if (feed?.entry) {
    const rawEntries = Array.isArray(feed.entry) ? feed.entry : [feed.entry];
    for (const raw of rawEntries.slice(0, MAX_ITEMS_PER_FEED)) {
      if (!raw || typeof raw !== "object") continue;
      const entry = raw as Record<string, unknown>;
      const title = stripHtmlAndCollapse(readTextValue(entry.title)).slice(0, 220);
      let linkUrl = "";
      if (Array.isArray(entry.link)) {
        const alt = entry.link.find(
          (l) =>
            l &&
            typeof l === "object" &&
            (l as Record<string, unknown>)["@_rel"] === "alternate"
        ) as Record<string, unknown> | undefined;
        linkUrl = sanitizeHttpsUrlOrEmpty(
          alt?.["@_href"] ?? (entry.link[0] as Record<string, unknown>)?.["@_href"]
        );
      } else {
        linkUrl = sanitizeHttpsUrlOrEmpty(readTextValue(entry.link));
      }
      if (!title || !linkUrl) continue;
      const excerpt = stripHtmlAndCollapse(
        readTextValue(entry.summary) || readTextValue(entry.content) || title
      ).slice(0, 800);
      const dateRaw =
        readTextValue(entry.updated) || readTextValue(entry.published);
      items.push({
        title,
        url: linkUrl,
        excerpt,
        publishedAt: parseDateSafe(dateRaw),
        imageUrl: extractImageUrlFromEntry(entry),
      });
    }
  }

  return items;
}

function classifyStoryTypeAndBreaking(title: string, excerpt: string): {
  storyType: "news" | "release" | "event" | "discovery";
  breaking: boolean;
} {
  const combined = `${title} ${excerpt}`.toLowerCase();
  const isEvent = /\b(conference|summit|keynote|launch event|webinar|i\/o|wwdc|build|ignite|devday|unpacked|announced date)\b/.test(
    combined
  );
  const isRelease = /\b(announces|launches|introduces|releases|available now|rolling out|version \d|update \d)\b/.test(
    combined
  );
  const isDiscovery = /\b(discovers|discovery|telescope|mission|researchers|breakthrough|galaxy|quantum|study finds|exoplanet)\b/.test(
    combined
  );
  const breaking = /\b(breaking|critical vulnerability|zero-day|emergency patch|major launch|historic)\b/.test(
    combined
  );

  if (isEvent) return { storyType: "event", breaking };
  if (isDiscovery) return { storyType: "discovery", breaking };
  if (isRelease) return { storyType: "release", breaking };
  return { storyType: "news", breaking };
}

function refineCategory(defaultCategory: string, title: string, excerpt: string): string {
  const text = `${title} ${excerpt}`.toLowerCase();
  if (/\b(vulnerability|ransomware|malware|cybersecurity|phishing|zero-day|encryption|cve-)\b/.test(text)) {
    return "Cybersecurity";
  }
  if (/\b(gemini|openai|llm|artificial intelligence|machine learning|neural|copilot|ai model)\b/.test(text)) {
    return "Artificial Intelligence";
  }
  if (/\b(nasa|esa|mars|moon|webb|orbit|rocket|astronomy|spacecraft|starship)\b/.test(text)) {
    return "Space and Astronomy";
  }
  if (/\b(browser|webassembly|css|html|javascript|web platform|firefox|chrome|edge)\b/.test(text)) {
    return "Web Development";
  }
  if (/\b(gpu|cpu|chip|silicon|rtx|processor|ssd|hardware|motherboard)\b/.test(text)) {
    return "Computers and Hardware";
  }
  if (/\b(iphone|galaxy|pixel|android \d|smartphone|snapdragon|foldable)\b/.test(text)) {
    return "Smartphones";
  }
  if (/\b(xbox|playstation|gaming|directx|vulkan|unity|unreal|game engine)\b/.test(text)) {
    return "Gaming";
  }
  if (/\b(github|sdk|ide|compiler|kotlin|developer|api|open source|cli)\b/.test(text)) {
    return "Developer Tools";
  }
  return ALLOWED_PULSE_CATEGORIES.has(defaultCategory) ? defaultCategory : "Software";
}

async function generateOriginalSummaries(
  apiKey: string,
  title: string,
  excerpt: string,
  sourceName: string
): Promise<{ summaryEn: string; summarySi: string }> {
  const safeFallbackEn = excerpt.slice(0, 320);
  if (!apiKey || apiKey.trim().length < 10) {
    return { summaryEn: safeFallbackEn, summarySi: "" };
  }

  try {
    const ai = new GoogleGenAI({ apiKey });
    const prompt = [
      "You are an editor for CHENUX TECH Pulse.",
      "Write original short summaries (do NOT copy sentences verbatim) based strictly on the provided verified feed item.",
      "Never invent dates, specs, or facts not present in the source text.",
      'Return strict JSON with keys "summaryEn" (max 2 concise English sentences) and "summarySi" (natural Sinhala translation, max 2 concise sentences).',
      `Source: ${sourceName}`,
      `Title: ${title}`,
      `Excerpt: ${excerpt.slice(0, 600)}`,
    ].join("\n");

    const response = await ai.models.generateContent({
      model: "gemini-2.5-flash",
      contents: prompt,
      config: {
        responseMimeType: "application/json",
        temperature: 0.2,
      },
    });
    const text = response.text?.trim() ?? "";
    const parsed = JSON.parse(text) as { summaryEn?: string; summarySi?: string };
    const summaryEn = stripHtmlAndCollapse(String(parsed.summaryEn ?? "")).slice(0, 1100);
    const summarySi = stripHtmlAndCollapse(String(parsed.summarySi ?? "")).slice(0, 1500);
    return {
      summaryEn: summaryEn || safeFallbackEn,
      summarySi,
    };
  } catch (err) {
    logger.warn("Gemini summary fallback triggered", { sourceName, err: String(err) });
    return { summaryEn: safeFallbackEn, summarySi: "" };
  }
}

async function fetchFeedXmlSafely(rawFeedUrl: string): Promise<string> {
  let currentUrl = rawFeedUrl;
  // Manually follow up to 2 redirects, re-validating SSRF rules at every hop.
  for (let hop = 0; hop <= 2; hop++) {
    const safeUrl = await assertSafeHttpsUrl(currentUrl);
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
    try {
      const response = await fetch(safeUrl.toString(), {
        method: "GET",
        redirect: "manual",
        signal: controller.signal,
        headers: {
          "User-Agent": "CHENUX-TECH-Pulse/1.0 (+https://www.youtube.com/@chenuxtech)",
          Accept: "application/rss+xml, application/atom+xml, application/xml, text/xml",
        },
      });
      if (response.status >= 300 && response.status < 400) {
        const loc = response.headers.get("location");
        if (!loc || hop === 2) {
          throw new Error(`Too many or empty redirects (${response.status})`);
        }
        currentUrl = new URL(loc, safeUrl).toString();
        continue;
      }
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      const contentLength = Number(response.headers.get("content-length") ?? "0");
      if (contentLength > MAX_FEED_BYTES) {
        throw new Error("Feed payload exceeds maximum allowed size");
      }
      const text = await response.text();
      if (Buffer.byteLength(text, "utf8") > MAX_FEED_BYTES) {
        throw new Error("Feed payload exceeds maximum allowed size");
      }
      return text;
    } finally {
      clearTimeout(timer);
    }
  }
  throw new Error("Failed to fetch feed after redirects");
}

async function recomputePulseStats(
  lastCollectedLabel?: string,
  sentDelta = 0
): Promise<void> {
  const [storiesSnap, sourcesSnap, schedSnap, devicesSnap, statsSnap] =
    await Promise.all([
      db.collection("pulse_stories").get(),
      db.collection("pulse_sources").get(),
      db
        .collection("pulse_scheduled_notifications")
        .where("status", "==", "scheduled")
        .get(),
      db
        .collectionGroup("devices")
        .where("notificationsEnabled", "==", true)
        .get(),
      db.collection("pulse_stats").doc("global").get(),
    ]);

  let pendingStories = 0;
  let approvedStories = 0;
  let rejectedStories = 0;
  storiesSnap.forEach((doc) => {
    const s = String(doc.get("status") ?? "pending");
    if (s === "approved") approvedStories++;
    else if (s === "rejected") rejectedStories++;
    else pendingStories++;
  });

  let activeSources = 0;
  let disabledSources = 0;
  sourcesSnap.forEach((doc) => {
    if (doc.get("enabled") === true) activeSources++;
    else disabledSources++;
  });

  const existing = statsSnap.data() ?? {};
  const notificationsSent =
    Math.max(0, Number(existing.notificationsSent ?? 0)) + Math.max(0, sentDelta);
  const label =
    lastCollectedLabel ??
    (typeof existing.lastCollectedLabel === "string"
      ? existing.lastCollectedLabel
      : "Not yet run");

  await db.collection("pulse_stats").doc("global").set(
    {
      pendingStories,
      approvedStories,
      rejectedStories,
      activeSources,
      disabledSources,
      notificationsSent,
      scheduledNotifications: schedSnap.size,
      subscribersCount: devicesSnap.size,
      lastCollectedLabel: label.slice(0, 80),
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: false }
  );
}

async function runFeedCollection(geminiKey: string): Promise<{
  added: number;
  skipped: number;
  failedSources: number;
}> {
  const configSnap = await db.collection("pulse_config").doc("global").get();
  const config = (configSnap.data() ?? {}) as PulseConfigDoc;
  if (config.autoCollectEnabled === false) {
    logger.info("Pulse auto-collection is disabled in pulse_config/global.");
    return { added: 0, skipped: 0, failedSources: 0 };
  }

  const enabledCats =
    Array.isArray(config.enabledCategories) && config.enabledCategories.length > 0
      ? new Set(config.enabledCategories)
      : ALLOWED_PULSE_CATEGORIES;
  const autoApprove = config.autoApproveStories === true;

  const sourcesSnap = await db
    .collection("pulse_sources")
    .where("enabled", "==", true)
    .get();

  let added = 0;
  let skipped = 0;
  let failedSources = 0;
  const runLabel = new Date().toISOString().slice(0, 16).replace("T", " ") + " UTC";

  for (const sourceDoc of sourcesSnap.docs) {
    const source = sourceDoc.data() as PulseSourceDoc;
    const sourceName = String(source.name ?? sourceDoc.id).slice(0, 80);
    const feedUrl = String(source.feedUrl ?? "");
    const baseCategory = String(source.category ?? "Software");
    const prevFailures = Number(source.consecutiveFailures ?? 0);

    try {
      const xml = await fetchFeedXmlSafely(feedUrl);
      const parsedItems = parseRssOrAtom(xml);

      for (const item of parsedItems) {
        const dedupeHash = sha256Hex(`${item.url.toLowerCase()}|${item.title.toLowerCase()}`);
        const storyDocRef = db.collection("pulse_stories").doc(`ps_${dedupeHash.slice(0, 24)}`);
        const existing = await storyDocRef.get();
        if (existing.exists) {
          skipped++;
          continue;
        }

        const category = refineCategory(baseCategory, item.title, item.excerpt);
        if (!enabledCats.has(category)) {
          skipped++;
          continue;
        }

        const { storyType, breaking } = classifyStoryTypeAndBreaking(item.title, item.excerpt);
        const summaries = await generateOriginalSummaries(
          geminiKey,
          item.title,
          item.excerpt,
          sourceName
        );

        await storyDocRef.set({
          title: item.title.slice(0, 220),
          summaryEn: summaries.summaryEn,
          summarySi: summaries.summarySi,
          sourceName,
          sourceUrl: item.url,
          imageUrl: item.imageUrl,
          category,
          storyType,
          breaking,
          status: autoApprove ? "approved" : "pending",
          publishedDateLabel: formatDateLabel(item.publishedAt),
          eventDateLabel: storyType === "event" ? formatDateLabel(item.publishedAt) : "",
          dedupeHash,
          publishedAt: Timestamp.fromDate(item.publishedAt),
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
        added++;

        if (autoApprove && breaking) {
          await dispatchFcmForStoryOrAnnouncement({
            notifId: `auto_${dedupeHash.slice(0, 20)}`,
            title: `${sourceName}: ${item.title}`.slice(0, 120),
            body: (summaries.summaryEn || item.title).slice(0, 240),
            category,
            notificationType: "breaking",
            targetLanguage: "all",
            storyId: storyDocRef.id,
            maxPerDay: Number(config.maxNotificationsPerDay ?? 6),
          });
        }
      }

      await sourceDoc.ref.update({
        lastFetchStatus: "ok",
        consecutiveFailures: 0,
        lastFetchedLabel: runLabel,
        updatedAt: FieldValue.serverTimestamp(),
      });
    } catch (err) {
      failedSources++;
      const nextFailures = prevFailures + 1;
      const shouldDisable = nextFailures >= MAX_CONSECUTIVE_FAILURES;
      logger.error("Failed collecting Pulse source", {
        sourceId: sourceDoc.id,
        sourceName,
        nextFailures,
        shouldDisable,
        err: String(err),
      });
      await sourceDoc.ref.update({
        lastFetchStatus: "error",
        consecutiveFailures: nextFailures,
        enabled: shouldDisable ? false : true,
        lastFetchedLabel: shouldDisable ? `Auto-disabled (${runLabel})` : `Error (${runLabel})`,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  }

  await recomputePulseStats(runLabel, 0);
  logger.info("Pulse collection run finished", { added, skipped, failedSources });
  return { added, skipped, failedSources };
}

function isInQuietHoursUtcAware(prefs: PulsePrefsDoc, nowHourUtc: number): boolean {
  if (!prefs.quietHoursEnabled) return false;
  // Convert UTC hour roughly to Asia/Colombo (UTC+5:30) only when Sinhala users haven't provided TZ.
  // Exact device-side quiet hours are enforced again in ChenuxMessagingService.
  const start = Number(prefs.quietHoursStart ?? 22);
  const end = Number(prefs.quietHoursEnd ?? 7);
  if (start === end) return false;
  return start < end
    ? nowHourUtc >= start && nowHourUtc < end
    : nowHourUtc >= start || nowHourUtc < end;
}

function matchesUserPrefs(
  prefs: PulsePrefsDoc,
  category: string,
  notificationType: string,
  targetLanguage: string
): boolean {
  if (prefs.permissionGranted !== true || prefs.enabled !== true) return false;
  if (targetLanguage !== "all" && (prefs.preferredLanguage ?? "en") !== targetLanguage) {
    return false;
  }
  if (prefs.frequency === "important_only" && notificationType !== "breaking" && notificationType !== "event") {
    return false;
  }
  if (notificationType === "breaking" && prefs.breakingNews === false) return false;
  if (notificationType === "digest" && prefs.dailyDigest === false) return false;
  if (notificationType === "event" && prefs.eventReminders === false) return false;
  if (category === "Artificial Intelligence" && prefs.aiUpdates === false) return false;
  if (
    Array.isArray(prefs.preferredCategories) &&
    prefs.preferredCategories.length > 0 &&
    notificationType !== "digest" &&
    !prefs.preferredCategories.includes(category)
  ) {
    return false;
  }
  return true;
}

async function dispatchFcmForStoryOrAnnouncement(params: {
  notifId: string;
  title: string;
  body: string;
  category: string;
  notificationType: "breaking" | "digest" | "event" | "announcement";
  targetLanguage: "all" | "en" | "si";
  storyId: string;
  maxPerDay: number;
}): Promise<number> {
  const devicesSnap = await db
    .collectionGroup("devices")
    .where("notificationsEnabled", "==", true)
    .get();

  if (devicesSnap.empty) return 0;

  const nowHourUtc = new Date().getUTCHours();
  const eligibleTokens: string[] = [];

  for (const deviceDoc of devicesSnap.docs) {
    const userId = String(deviceDoc.get("userId") ?? "");
    const fcmToken = String(deviceDoc.get("fcmToken") ?? "").trim();
    if (!userId || fcmToken.length < 10) continue;

    const prefsSnap = await db
      .collection("users")
      .doc(userId)
      .collection("notification_prefs")
      .doc("settings")
      .get();
    const prefs = (prefsSnap.data() ?? {}) as PulsePrefsDoc;

    if (!matchesUserPrefs(prefs, params.category, params.notificationType, params.targetLanguage)) {
      continue;
    }
    if (params.notificationType !== "breaking" && isInQuietHoursUtcAware(prefs, nowHourUtc)) {
      continue;
    }
    eligibleTokens.push(fcmToken);
  }

  const uniqueTokens = Array.from(new Set(eligibleTokens));
  if (uniqueTokens.length === 0) return 0;

  let totalSent = 0;
  for (let i = 0; i < uniqueTokens.length; i += 500) {
    const batch = uniqueTokens.slice(i, i + 500);
    const payload: MulticastMessage = {
      tokens: batch,
      notification: {
        title: params.title.slice(0, 120),
        body: params.body.slice(0, 240),
      },
      data: {
        notif_id: params.notifId,
        notification_type: params.notificationType,
        category: params.category,
        pulse_story_id: params.storyId,
        open_pulse: "true",
        max_per_day: String(Math.max(1, Math.min(20, params.maxPerDay))),
      },
      android: {
        priority: params.notificationType === "breaking" ? "high" : "normal",
        notification: {
          channelId:
            params.notificationType === "breaking"
              ? "pulse_breaking"
              : params.notificationType === "digest"
              ? "pulse_digest"
              : params.notificationType === "event"
              ? "pulse_events"
              : "pulse_updates",
        },
      },
    };
    const res = await messaging.sendEachForMulticast(payload);
    totalSent += res.successCount;

    // Clean up invalid / unregistered tokens automatically.
    const invalidTokens: string[] = [];
    res.responses.forEach((resp, idx) => {
      const code = resp.error?.code;
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        invalidTokens.push(batch[idx]);
      }
    });
    if (invalidTokens.length > 0) {
      await Promise.all(
        devicesSnap.docs
          .filter((d) => invalidTokens.includes(String(d.get("fcmToken") ?? "")))
          .map((d) => d.ref.delete().catch(() => undefined))
      );
    }
  }

  return totalSent;
}

async function assertAdminCallable(auth: { uid?: string; token?: Record<string, unknown> } | undefined): Promise<void> {
  if (!auth?.uid) {
    throw new HttpsError("unauthenticated", "Sign in with Google to continue.");
  }
  const email = String(auth.token?.email ?? "");
  const verified = auth.token?.email_verified === true;
  if (email === ADMIN_EMAIL && verified) return;

  const adminDoc = await db.collection("admins").doc(auth.uid).get();
  if (adminDoc.exists) return;

  throw new HttpsError("permission-denied", "Admin privileges required.");
}

const PULSE_CATEGORIES = [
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
];

export const listManagedUsers = onCall(
  { timeoutSeconds: 60, memory: "512MiB" },
  async (request) => {
    await assertAdminCallable(request.auth);
    const rawLimit = Number(request.data?.maxResults ?? 50);
    const maxResults = Number.isFinite(rawLimit)
      ? Math.min(100, Math.max(1, Math.floor(rawLimit)))
      : 50;
    const pageToken =
      typeof request.data?.pageToken === "string" && request.data.pageToken.length <= 2048
        ? request.data.pageToken
        : undefined;
    const result = await getAuth().listUsers(maxResults, pageToken);
    const profiles =
      result.users.length > 0
        ? await db.getAll(
            ...result.users.map((user) => db.collection("users").doc(user.uid))
          )
        : [];
    return {
      users: result.users.map((user, index) => {
        const profile = profiles[index].data() ?? {};
        return {
          uid: user.uid,
          email: user.email ?? "",
          displayName: user.displayName ?? String(profile.displayName ?? "CHENUX Member"),
          photoUrl: user.photoURL ?? String(profile.photoUrl ?? ""),
          disabled: user.disabled,
          emailVerified: user.emailVerified,
          creationTime: user.metadata.creationTime ?? "",
          lastSignInTime: user.metadata.lastSignInTime ?? "",
          profile: {
            preferredLanguage: profile.preferredLanguage === "si" ? "si" : "en",
            darkTheme: profile.darkTheme !== false,
            notificationsEnabled: profile.notificationsEnabled !== false,
            totalScore: Number(profile.totalScore ?? 0),
            completedLessonsCount: Number(profile.completedLessonsCount ?? 0),
          },
        };
      }),
      nextPageToken: result.pageToken ?? null,
    };
  }
);

export const manageUserAccount = onCall(
  { timeoutSeconds: 60, memory: "512MiB" },
  async (request) => {
    await assertAdminCallable(request.auth);
    const body = (request.data ?? {}) as Record<string, unknown>;
    const uid = String(body.uid ?? "");
    const displayName = String(body.displayName ?? "").trim();
    const preferredLanguage = String(body.preferredLanguage ?? "");
    if (!/^[A-Za-z0-9_-]{1,128}$/.test(uid)) {
      throw new HttpsError("invalid-argument", "A valid user ID is required.");
    }
    if (displayName.length < 1 || displayName.length > 60) {
      throw new HttpsError("invalid-argument", "Display name must be 1–60 characters.");
    }
    if (preferredLanguage !== "en" && preferredLanguage !== "si") {
      throw new HttpsError("invalid-argument", "Language must be en or si.");
    }
    if (
      typeof body.darkTheme !== "boolean" ||
      typeof body.notificationsEnabled !== "boolean" ||
      typeof body.disabled !== "boolean"
    ) {
      throw new HttpsError("invalid-argument", "All account settings are required.");
    }
    const currentUid = request.auth?.uid;
    if (uid === currentUid && body.disabled === true) {
      throw new HttpsError("failed-precondition", "An administrator cannot disable their own account.");
    }

    const auth = getAuth();
    const account = await auth.getUser(uid);
    const adminRecord = await db.collection("admins").doc(uid).get();
    if (
      body.disabled !== account.disabled &&
      ((account.email ?? "").toLowerCase() === ADMIN_EMAIL || adminRecord.exists)
    ) {
      throw new HttpsError("failed-precondition", "Administrator accounts cannot be disabled here.");
    }

    await auth.updateUser(uid, { displayName, disabled: body.disabled });
    const profileRef = db.collection("users").doc(uid);
    const profileSnapshot = await profileRef.get();
    const profile = profileSnapshot.data() ?? {};
    const now = FieldValue.serverTimestamp();
    const effectiveNotificationsEnabled =
      body.notificationsEnabled === true && body.disabled === false;
    const totalScore = Number(profile.totalScore ?? 0);
    const completedLessonsCount = Number(profile.completedLessonsCount ?? 0);
    await profileRef.set(
      {
        userId: uid,
        displayName,
        ...(account.photoURL ? { photoUrl: account.photoURL } : {}),
        preferredLanguage,
        darkTheme: body.darkTheme,
        notificationsEnabled: body.notificationsEnabled,
        totalScore:
          Number.isSafeInteger(totalScore) && totalScore >= 0
            ? Math.min(100000, totalScore)
            : 0,
        completedLessonsCount:
          Number.isSafeInteger(completedLessonsCount) && completedLessonsCount >= 0
            ? Math.min(500, completedLessonsCount)
            : 0,
        createdAt: profile.createdAt ?? now,
        updatedAt: now,
      },
      { merge: true }
    );

    const prefsRef = profileRef.collection("notification_prefs").doc("settings");
    const prefsSnapshot = await prefsRef.get();
    const prefs = prefsSnapshot.data() ?? {};
    await prefsRef.set(
      {
        userId: uid,
        permissionGranted: prefs.permissionGranted === true,
        enabled: effectiveNotificationsEnabled,
        breakingNews: prefs.breakingNews !== false,
        dailyDigest: prefs.dailyDigest !== false,
        aiUpdates: prefs.aiUpdates !== false,
        productLaunches: prefs.productLaunches !== false,
        eventReminders: prefs.eventReminders !== false,
        preferredCategories: Array.isArray(prefs.preferredCategories)
          ? prefs.preferredCategories
          : PULSE_CATEGORIES,
        preferredLanguage,
        frequency: ["realtime", "every_4h", "daily", "important_only"].includes(
          String(prefs.frequency)
        )
          ? prefs.frequency
          : "realtime",
        quietHoursEnabled: prefs.quietHoursEnabled !== false,
        quietHoursStart: Number(prefs.quietHoursStart ?? 22),
        quietHoursEnd: Number(prefs.quietHoursEnd ?? 7),
        updatedAt: now,
      },
      { merge: true }
    );

    const devices = await profileRef.collection("devices").get();
    for (let offset = 0; offset < devices.docs.length; offset += 450) {
      const batch = db.batch();
      for (const device of devices.docs.slice(offset, offset + 450)) {
        batch.update(device.ref, {
          notificationsEnabled: effectiveNotificationsEnabled,
          preferredLanguage,
          updatedAt: now,
        });
      }
      await batch.commit();
    }

    return {
      uid,
      displayName,
      disabled: body.disabled,
      preferredLanguage,
      notificationsEnabled: body.notificationsEnabled,
    };
  }
);

// 1. Polls hourly and collects at the configured interval from enabled official feeds.
export const collectPulseNews = onSchedule(
  {
    schedule: "0 * * * *",
    timeZone: "UTC",
    secrets: [GEMINI_API_KEY],
    timeoutSeconds: 300,
    memory: "512MiB",
  },
  async () => {
    const configSnap = await db.collection("pulse_config").doc("global").get();
    const config = (configSnap.data() ?? {}) as PulseConfigDoc;
    if (config.autoCollectEnabled === false) {
      logger.info("Pulse auto-collection is disabled in pulse_config/global.");
      return;
    }

    const configuredInterval = Number(config.collectIntervalHours ?? 3);
    const intervalHours =
      Number.isInteger(configuredInterval) &&
      configuredInterval >= 1 &&
      configuredInterval <= 24
        ? configuredInterval
        : 3;
    const nowMs = Date.now();
    const schedulerRef = db.collection("pulse_scheduler_state").doc("collection");
    const shouldCollect = await db.runTransaction(async (transaction) => {
      const state = await transaction.get(schedulerRef);
      const lastAttempt = state.get("lastAttemptAt");
      if (
        lastAttempt instanceof Timestamp &&
        nowMs - lastAttempt.toMillis() < intervalHours * 60 * 60 * 1000
      ) {
        return false;
      }
      transaction.set(
        schedulerRef,
        { lastAttemptAt: Timestamp.fromMillis(nowMs) },
        { merge: true }
      );
      return true;
    });
    if (!shouldCollect) {
      logger.info("Skipping collection; configured interval has not elapsed.", {
        intervalHours,
      });
      return;
    }
    await runFeedCollection(GEMINI_API_KEY.value());
  }
);

// 2. Daily technology digest built strictly from verified approved stories from the past 24 hours.
export const generateDailyPulseDigest = onSchedule(
  {
    schedule: "0 * * * *",
    timeZone: "UTC",
    secrets: [GEMINI_API_KEY],
    timeoutSeconds: 180,
    memory: "256MiB",
  },
  async () => {
    const now = new Date();
    const configSnap = await db.collection("pulse_config").doc("global").get();
    const configuredHour = Number(configSnap.get("digestHourUtc") ?? 2);
    const digestHour =
      Number.isInteger(configuredHour) && configuredHour >= 0 && configuredHour <= 23
        ? configuredHour
        : 2;
    if (now.getUTCHours() !== digestHour) {
      return;
    }
    const dateLabel = formatDateLabel(now);
    const since = Timestamp.fromDate(new Date(now.getTime() - 24 * 60 * 60 * 1000));

    const snap = await db
      .collection("pulse_stories")
      .where("status", "==", "approved")
      .where("publishedAt", ">=", since)
      .orderBy("publishedAt", "desc")
      .limit(40)
      .get();

    if (snap.empty) {
      logger.info("No verified approved stories in last 24h; skipping empty daily digest.");
      return;
    }

    const stories = snap.docs.map((d) => ({
      id: d.id,
      title: String(d.get("title") ?? ""),
      summaryEn: String(d.get("summaryEn") ?? ""),
      category: String(d.get("category") ?? ""),
      storyType: String(d.get("storyType") ?? "news"),
    }));

    const topStoryIds = stories.slice(0, 5).map((s) => s.id);
    const productReleaseIds = stories.filter((s) => s.storyType === "release").map((s) => s.id).slice(0, 10);
    const upcomingEventIds = stories.filter((s) => s.storyType === "event").map((s) => s.id).slice(0, 10);
    const aiUpdateIds = stories
      .filter((s) => s.category === "Artificial Intelligence")
      .map((s) => s.id)
      .slice(0, 10);
    const discoveryIds = stories.filter((s) => s.storyType === "discovery").map((s) => s.id).slice(0, 10);

    let headlineEn = `Daily Tech Digest — ${dateLabel}`;
    let headlineSi = `දෛනික තාක්ෂණ සාරාංශය — ${dateLabel}`;
    let summaryEn = stories
      .slice(0, 5)
      .map((s, idx) => `${idx + 1}. ${s.title}`)
      .join("\n")
      .slice(0, 2900);
    let summarySi = "";

    const apiKey = GEMINI_API_KEY.value();
    if (apiKey && apiKey.trim().length >= 10) {
      try {
        const ai = new GoogleGenAI({ apiKey });
        const prompt = [
          "Summarize ONLY the verified technology stories listed below into a concise daily digest.",
          "Do NOT add any news, dates, or events not listed here.",
          'Return strict JSON with keys "headlineEn", "headlineSi", "summaryEn", "summarySi".',
          JSON.stringify(stories.slice(0, 8)),
        ].join("\n");
        const res = await ai.models.generateContent({
          model: "gemini-2.5-flash",
          contents: prompt,
          config: { responseMimeType: "application/json", temperature: 0.2 },
        });
        const parsed = JSON.parse(res.text?.trim() ?? "{}") as Record<string, unknown>;
        headlineEn = stripHtmlAndCollapse(String(parsed.headlineEn ?? headlineEn)).slice(0, 200);
        headlineSi = stripHtmlAndCollapse(String(parsed.headlineSi ?? headlineSi)).slice(0, 240);
        summaryEn = stripHtmlAndCollapse(String(parsed.summaryEn ?? summaryEn)).slice(0, 2900);
        summarySi = stripHtmlAndCollapse(String(parsed.summarySi ?? "")).slice(0, 3900);
      } catch (err) {
        logger.warn("Daily digest Gemini synthesis fallback", { err: String(err) });
      }
    }

    const digestId = `digest_${dateLabel.replace(/-/g, "")}`;
    await db.collection("pulse_digests").doc(digestId).set({
      dateLabel,
      headlineEn,
      headlineSi,
      summaryEn,
      summarySi,
      topStoryIds,
      productReleaseIds,
      upcomingEventIds,
      aiUpdateIds,
      discoveryIds,
      published: true,
      createdAt: FieldValue.serverTimestamp(),
    });

    const sent = await dispatchFcmForStoryOrAnnouncement({
      notifId: digestId,
      title: headlineEn.slice(0, 120),
      body: summaryEn.slice(0, 220),
      category: "Software",
      notificationType: "digest",
      targetLanguage: "all",
      storyId: "",
      maxPerDay: 6,
    });
    await recomputePulseStats(undefined, sent);
  }
);

// 3. Checks scheduled notifications every 15 minutes and dispatches due items.
export const dispatchScheduledPulseNotifications = onSchedule(
  {
    schedule: "every 15 minutes",
    timeZone: "UTC",
    timeoutSeconds: 120,
    memory: "256MiB",
  },
  async () => {
    const nowMs = Date.now();
    const dueSnap = await db
      .collection("pulse_scheduled_notifications")
      .where("status", "==", "scheduled")
      .where("scheduledForEpochMs", "<=", nowMs)
      .limit(20)
      .get();

    if (dueSnap.empty) return;

    const configSnap = await db.collection("pulse_config").doc("global").get();
    const maxPerDay = Number(configSnap.get("maxNotificationsPerDay") ?? 6);
    let totalSent = 0;

    for (const doc of dueSnap.docs) {
      const data = doc.data();
      try {
        const sent = await dispatchFcmForStoryOrAnnouncement({
          notifId: doc.id,
          title: String(data.title ?? "CHENUX TECH Pulse"),
          body: String(data.message ?? ""),
          category: String(data.category ?? "Artificial Intelligence"),
          notificationType: (["breaking", "digest", "event", "announcement"].includes(
            String(data.notificationType)
          )
            ? String(data.notificationType)
            : "announcement") as "breaking" | "digest" | "event" | "announcement",
          targetLanguage: (["all", "en", "si"].includes(String(data.targetLanguage))
            ? String(data.targetLanguage)
            : "all") as "all" | "en" | "si",
          storyId: String(data.storyId ?? ""),
          maxPerDay,
        });
        totalSent += sent;
        await doc.ref.update({
          status: "sent",
          updatedAt: FieldValue.serverTimestamp(),
        });
      } catch (err) {
        logger.error("Failed dispatching scheduled notification", { id: doc.id, err: String(err) });
        await doc.ref.update({
          status: "failed",
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    }

    await recomputePulseStats(undefined, totalSent);
  }
);

// 4. Admin-only callable to run collection on demand.
export const triggerPulseCollection = onCall(
  { secrets: [GEMINI_API_KEY], timeoutSeconds: 300, memory: "512MiB" },
  async (request) => {
    await assertAdminCallable(request.auth);
    return runFeedCollection(GEMINI_API_KEY.value());
  }
);

// 5. Admin-only callable to send an immediate notification without waiting for the scheduler.
export const sendManualPulseNotification = onCall(
  { timeoutSeconds: 60, memory: "256MiB" },
  async (request) => {
    await assertAdminCallable(request.auth);
    const bodyData = (request.data ?? {}) as Record<string, unknown>;
    const title = stripHtmlAndCollapse(String(bodyData.title ?? "")).slice(0, 120);
    const message = stripHtmlAndCollapse(String(bodyData.message ?? "")).slice(0, 500);
    const category = String(bodyData.category ?? "Artificial Intelligence").slice(0, 60);
    const notificationType = (["breaking", "digest", "event", "announcement"].includes(
      String(bodyData.notificationType)
    )
      ? String(bodyData.notificationType)
      : "announcement") as "breaking" | "digest" | "event" | "announcement";
    const targetLanguage = (["all", "en", "si"].includes(String(bodyData.targetLanguage))
      ? String(bodyData.targetLanguage)
      : "all") as "all" | "en" | "si";
    const storyId = String(bodyData.storyId ?? "").slice(0, 120);

    if (!title || !message) {
      throw new HttpsError("invalid-argument", "Title and message are required.");
    }

    const configSnap = await db.collection("pulse_config").doc("global").get();
    const maxPerDay = Number(configSnap.get("maxNotificationsPerDay") ?? 6);
    const notifId = `manual_${Date.now()}`;

    const sent = await dispatchFcmForStoryOrAnnouncement({
      notifId,
      title,
      body: message,
      category,
      notificationType,
      targetLanguage,
      storyId,
      maxPerDay,
    });

    await db.collection("pulse_scheduled_notifications").doc(notifId).set({
      title,
      message,
      category,
      notificationType,
      targetLanguage,
      storyId,
      status: "sent",
      scheduledForLabel: "Sent immediately",
      scheduledForEpochMs: Date.now(),
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    await recomputePulseStats(undefined, sent);
    return { sentCount: sent, notifId };
  }
);
