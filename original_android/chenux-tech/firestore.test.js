const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_EMAIL = "chenuxtech@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("articles").where("published", "==", true).get());
  await assertFails(db.collection("competition_entries").where("reviewStatus", "==", "clean").get());
  await assertFails(db.collection("app_config").doc("global").get());
});

test("User profile create, partial update, isolation, and shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      preferredLanguage: "en",
      darkTheme: true,
      notificationsEnabled: true,
      totalScore: 0,
      completedLessonsCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "si",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field / privilege escalation blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Time Traveler",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hack" }));
});

test("Bookmarks, progress, and chats are strictly isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      userId: ALICE_UID,
      targetId: "art_1",
      targetType: "article",
      title: "AI Breakthrough",
      subtitle: "AI",
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("py_1").set({
      userId: ALICE_UID,
      categoryId: "python",
      completed: true,
      quizScore: 95,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("progress").doc("py_1").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").set({
      userId: ALICE_UID,
      title: "Kotlin Coroutines",
      language: "en",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").collection("messages").doc("m_1").set({
      userId: ALICE_UID,
      senderRole: "user",
      text: "Explain StateFlow",
      modelLabel: "",
      createdAt: past,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chats").doc("chat_1").collection("messages").get()
  );
});

test("Admin email spoofing blocked; verified admin can publish articles & config", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const userDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const articlePayload = {
    title: "Gemini 4 Hydrogen Guide",
    summary: "Fast reasoning with thinking control",
    content: "Detailed article content",
    category: "AI",
    authorName: "CHENUX TECH",
    readTimeMinutes: 5,
    featured: true,
    published: true,
    createdAt: past,
    updatedAt: past,
  };

  await assertFails(spoofDb.collection("articles").doc("a_1").set(articlePayload));
  await assertFails(userDb.collection("articles").doc("a_1").set(articlePayload));
  await assertSucceeds(adminDb.collection("articles").doc("a_1").set(articlePayload));

  // Regular user can list published articles, NOT unfiltered all
  await assertSucceeds(userDb.collection("articles").where("published", "==", true).get());
  await assertFails(userDb.collection("articles").get());

  // App config
  await assertFails(
    userDb.collection("app_config").doc("global").set({
      aiEnabled: true,
      aiModel: "gemini-4-hydrogen",
      dailyAiLimit: 50,
      competitionsEnabled: true,
      demoBannerVisible: false,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("app_config").doc("global").set({
      aiEnabled: true,
      aiModel: "gemini-4-hydrogen",
      dailyAiLimit: 50,
      competitionsEnabled: true,
      demoBannerVisible: false,
      updatedAt: past,
    })
  );
  await assertSucceeds(userDb.collection("app_config").doc("global").get());
});

test("Competition entries anti-cheat flagging and admin review", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 4000);
  const entryId = `${ALICE_UID}_comp_1`;

  await assertSucceeds(
    aliceDb.collection("competition_entries").doc(entryId).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      competitionId: "comp_1",
      roundNumber: 1,
      score: 80,
      timeTakenSeconds: 45,
      leaveEventsCount: 0,
      reviewStatus: "clean",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Clean leaderboard query succeeds
  await assertSucceeds(
    bobDb.collection("competition_entries").where("reviewStatus", "==", "clean").get()
  );

  // Owner can flag themselves on leave event
  await assertSucceeds(
    aliceDb.collection("competition_entries").doc(entryId).update({
      leaveEventsCount: 1,
      reviewStatus: "flagged",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner CANNOT unflag themselves back to clean/approved
  await assertFails(
    aliceDb.collection("competition_entries").doc(entryId).update({
      reviewStatus: "clean",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner CANNOT decrement leaveEventsCount
  await assertFails(
    aliceDb.collection("competition_entries").doc(entryId).update({
      leaveEventsCount: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can approve or disqualify flagged entry
  await assertSucceeds(
    adminDb.collection("competition_entries").doc(entryId).update({
      reviewStatus: "approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Videos collection supports featured ordering and embed flags for verified admin only", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const userDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const videoPayload = {
    title: "Python Basics",
    youtubeId: "dQw4w9WgXcQ",
    category: "Programming",
    shortVideo: false,
    durationLabel: "",
    viewsLabel: "",
    published: true,
    featuredVideo: true,
    sortOrder: 0,
    allowEmbed: true,
    createdAt: past,
    updatedAt: past,
  };

  await assertFails(userDb.collection("videos").doc("v_1").set(videoPayload));
  await assertSucceeds(adminDb.collection("videos").doc("v_1").set(videoPayload));
  await assertSucceeds(userDb.collection("videos").where("published", "==", true).get());
  await assertFails(userDb.collection("videos").get());

  // Non-admin cannot reorder or delete
  await assertFails(
    userDb.collection("videos").doc("v_1").update({
      sortOrder: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(userDb.collection("videos").doc("v_1").delete());

  // Verified admin can reorder and update embed toggle
  await assertSucceeds(
    adminDb.collection("videos").doc("v_1").update({
      sortOrder: 2,
      allowEmbed: false,
      featuredVideo: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("videos").doc("v_1").delete());
});

test("Pulse notification preferences and FCM devices are owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const prefs = {
    userId: ALICE_UID,
    permissionGranted: true,
    enabled: true,
    breakingNews: true,
    dailyDigest: true,
    aiUpdates: true,
    productLaunches: false,
    eventReminders: true,
    preferredCategories: ["Artificial Intelligence", "Cybersecurity"],
    preferredLanguage: "en",
    frequency: "realtime",
    quietHoursEnabled: true,
    quietHoursStart: 22,
    quietHoursEnd: 7,
    updatedAt: past,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notification_prefs").doc("settings").set(prefs)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notification_prefs").doc("settings").get()
  );

  // Invalid quiet hours rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notification_prefs").doc("settings").update({
      quietHoursStart: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("android_primary").set({
      userId: ALICE_UID,
      fcmToken: "fake_test_token_1234567890",
      platform: "android",
      notificationsEnabled: true,
      preferredLanguage: "en",
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("android_primary").get()
  );
});

test("Pulse stories, sources, digests, scheduled notifications, and stats enforce zero-trust access", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const userDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  const pendingStory = {
    title: "NASA Mission Update",
    summaryEn: "Official mission telemetry update.",
    summarySi: "",
    sourceName: "NASA",
    sourceUrl: "https://www.nasa.gov/feed/",
    imageUrl: "",
    category: "Space and Astronomy",
    storyType: "discovery",
    breaking: false,
    status: "pending",
    publishedDateLabel: "Dec 24, 2026",
    eventDateLabel: "",
    dedupeHash: "abcdef1234567890",
    publishedAt: past,
    createdAt: past,
    updatedAt: past,
  };

  // Non-admin cannot create stories
  await assertFails(userDb.collection("pulse_stories").doc("s_1").set(pendingStory));
  // Admin can create pending story
  await assertSucceeds(adminDb.collection("pulse_stories").doc("s_1").set(pendingStory));
  // Non-HTTPS source URL rejected even for admin
  await assertFails(
    adminDb.collection("pulse_stories").doc("s_bad").set({
      ...pendingStory,
      sourceUrl: "http://insecure.example.com/feed",
    })
  );

  // Regular user cannot read pending story or unfiltered list
  await assertFails(userDb.collection("pulse_stories").doc("s_1").get());
  await assertFails(userDb.collection("pulse_stories").get());

  // Admin approves story; user can now query approved stories
  await assertSucceeds(
    adminDb.collection("pulse_stories").doc("s_1").update({
      status: "approved",
      breaking: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    userDb.collection("pulse_stories").where("status", "==", "approved").get()
  );

  // Official Pulse source validation
  await assertSucceeds(
    adminDb.collection("pulse_sources").doc("src_google").set({
      name: "Google Blog",
      feedUrl: "https://blog.google/rss/",
      category: "Software",
      enabled: true,
      official: true,
      lastFetchStatus: "idle",
      consecutiveFailures: 0,
      lastFetchedLabel: "Never",
      updatedAt: past,
    })
  );
  await assertSucceeds(userDb.collection("pulse_sources").where("enabled", "==", true).get());
  await assertFails(userDb.collection("pulse_sources").doc("src_google").update({ enabled: false, updatedAt: past }));

  // Scheduled notifications & stats are admin-only
  const sched = {
    title: "Digest Reminder",
    message: "Top stories ready",
    category: "Artificial Intelligence",
    notificationType: "digest",
    targetLanguage: "all",
    storyId: "",
    status: "scheduled",
    scheduledForLabel: "Tomorrow 08:00 UTC",
    scheduledForEpochMs: Date.now() + 86400000,
    createdAt: past,
    updatedAt: past,
  };
  await assertFails(userDb.collection("pulse_scheduled_notifications").doc("n_1").set(sched));
  await assertSucceeds(adminDb.collection("pulse_scheduled_notifications").doc("n_1").set(sched));
  await assertFails(userDb.collection("pulse_scheduled_notifications").get());

  await assertFails(userDb.collection("pulse_stats").doc("global").get());
  await assertSucceeds(
    adminDb.collection("pulse_stats").doc("global").set({
      pendingStories: 0,
      approvedStories: 1,
      rejectedStories: 0,
      activeSources: 1,
      disabledSources: 0,
      notificationsSent: 0,
      scheduledNotifications: 1,
      subscribersCount: 1,
      lastCollectedLabel: "Dec 24, 2026",
      updatedAt: past,
    })
  );
});

