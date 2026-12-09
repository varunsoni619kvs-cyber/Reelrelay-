const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_123";
const BOB_UID = "bob_creator_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validReelPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Daily Newspaper Analysis Reel",
    reelUrl: "https://www.instagram.com/reel/C8xYz12AbCd/",
    shortcode: "C8xYz12AbCd",
    source: "MANUAL",
    automationEnabled: true,
    triggerMode: "SPECIFIC_WORDS",
    triggerKeywords: ["news", "analysis"],
    matchType: "CONTAINS",
    dmMessage: "Here is today's full newspaper analysis link:",
    dmLink: "https://example.com/newspaper-analysis",
    publicReplyEnabled: true,
    publicReplyText: "Sent to your DM!",
    includePastComments: true,
    sentCount: 0,
    repliedCommentIds: [],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLogPayload(uid, overrides = {}) {
  return {
    userId: uid,
    reelId: "reel_1",
    reelTitle: "Daily Newspaper Analysis Reel",
    commentId: "17841234567890",
    commenterUsername: "reader_rahul",
    commentText: "news please",
    matchedTrigger: "news",
    sentDmPreview: "Here is today's full newspaper analysis link:\n\nhttps://example.com/newspaper-analysis",
    mode: "LIVE",
    status: "SENT",
    createdAt: new Date(Date.now() - 1000),
    ...overrides,
  };
}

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

test("Unauthenticated user cannot read or write reels or dm_logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/reels`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/reels/reel_1`).set(validReelPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/dm_logs`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/dm_logs/log_1`).set(validLogPayload(ALICE_UID))
  );
});

test("Owner can create, list, toggle, edit, record delivery, and delete reels", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const reelRef = aliceDb.doc(`users/${ALICE_UID}/reels/reel_1`);

  // Empty subcollection list succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/reels`).get());

  // Create valid reel without @DocumentId `id` field
  await assertSucceeds(reelRef.set(validReelPayload(ALICE_UID)));

  // List populated reels ordered by updatedAt (mirrors Kotlin repository)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/reels`).orderBy("updatedAt", "desc").get()
  );

  // Action 1: Toggle automationEnabled
  await assertSucceeds(
    reelRef.update({
      automationEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 2: Edit automation rule (switch to ANY_COMMENT & customize DM)
  await assertSucceeds(
    reelRef.update({
      title: "Morning Newspaper Breakdown",
      reelUrl: "https://www.instagram.com/reel/C8xYz12AbCd/",
      shortcode: "C8xYz12AbCd",
      automationEnabled: true,
      triggerMode: "ANY_COMMENT",
      triggerKeywords: [],
      matchType: "EXACT",
      dmMessage: "Thanks for commenting! Read today's analysis here:",
      dmLink: "https://example.com/today",
      publicReplyEnabled: false,
      publicReplyText: "",
      includePastComments: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Action 3: Sync Instagram metadata
  await assertSucceeds(
    reelRef.update({
      instagramMediaId: "18012345678901234",
      title: "Morning Newspaper Breakdown",
      reelUrl: "https://www.instagram.com/reel/C8xYz12AbCd/",
      shortcode: "C8xYz12AbCd",
      thumbnailUrl: "https://cdn.example.com/thumb.jpg",
      source: "INSTAGRAM",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Action 4: Record DM dispatch
  await assertSucceeds(
    reelRef.update({
      sentCount: 1,
      repliedCommentIds: ["17841234567890"],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(reelRef.delete());
});

test("Security bounds reject shadow fields, @DocumentId id, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Reject ghost/shadow field
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/reels/reel_shadow`)
      .set(validReelPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject @DocumentId `id` written into payload
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/reels/reel_with_id`)
      .set(validReelPayload(ALICE_UID, { id: "reel_with_id" }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/reels/reel_future`)
      .set(validReelPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject invalid enum value
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/reels/reel_bad_enum`)
      .set(validReelPayload(ALICE_UID, { triggerMode: "EVERYTHING" }))
  );

  // Create valid doc, then verify immutable fields cannot change
  const reelRef = aliceDb.doc(`users/${ALICE_UID}/reels/reel_immutable`);
  await assertSucceeds(reelRef.set(validReelPayload(ALICE_UID)));

  await assertFails(
    reelRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    reelRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's reels and dm_logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().doc(`users/${ALICE_UID}/reels/reel_1`).set(validReelPayload(ALICE_UID));
    await context.firestore().doc(`users/${ALICE_UID}/dm_logs/log_1`).set(validLogPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/reels`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/reels/reel_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/reels/reel_1`).update({
      automationEnabled: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/reels/reel_1`).delete());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/dm_logs`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/dm_logs/log_2`).set(validLogPayload(BOB_UID))
  );
});

test("DM activity logs are append-only and owner-scoped", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logRef = aliceDb.doc(`users/${ALICE_UID}/dm_logs/log_1`);

  await assertSucceeds(logRef.set(validLogPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/dm_logs`).orderBy("createdAt", "desc").get()
  );

  // Updates to logs are strictly forbidden
  await assertFails(logRef.update({ status: "FAILED" }));

  // Owner can delete log
  await assertSucceeds(logRef.delete());
});
