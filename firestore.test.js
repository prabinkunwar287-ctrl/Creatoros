const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_creator_2";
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

test("Unauthenticated users cannot read or write any CreatorOS collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("characters").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("prompts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("productions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_1").set({
      userId: ALICE_UID,
      name: "Aria",
      archetype: "Host",
      visualDna: "Studio rim lighting",
      voiceTone: "Crisp",
      signaturePalette: "Amber",
      avatarKey: "aria",
      accentHex: 0xFFFFB020,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create, update, list, and delete characters while rejecting ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const charsCol = aliceDb.collection("users").doc(ALICE_UID).collection("characters");

  await assertSucceeds(
    charsCol.doc("char_aria").set({
      userId: ALICE_UID,
      name: "Aria Vance",
      archetype: "Tech & AI Host",
      visualDna: "Dark bob hair, charcoal blazer, warm amber rim light",
      voiceTone: "Crisp 155 WPM",
      signaturePalette: "Amber + Obsidian",
      avatarKey: "aria",
      accentHex: 0xFFFFB020,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(charsCol.get());

  await assertSucceeds(
    charsCol.doc("char_aria").update({
      name: "Aria Vance 2.0",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId 'id' injection on create
  await assertFails(
    charsCol.doc("char_bad").set({
      id: "char_bad",
      userId: ALICE_UID,
      name: "Bad",
      archetype: "Host",
      visualDna: "Test",
      voiceTone: "Test",
      signaturePalette: "Test",
      avatarKey: "aria",
      accentHex: 0xFFFFB020,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    charsCol.doc("char_aria").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(charsCol.doc("char_aria").delete());
});

test("Cross-user isolation blocks Bob from reading or writing Alice's prompts and productions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("prompts").doc("prompt_1").set({
      userId: ALICE_UID,
      title: "3s Hook",
      category: "Hook",
      templateText: "9:16 close-up of {{character}}",
      tags: "hook,9:16",
      usageCount: 1,
      favorite: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("prompts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("prompts").doc("prompt_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("prompts").doc("prompt_1").update({
      favorite: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Production and storyboard shots batch write succeeds and validates parent existence", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const prodRef = aliceDb.collection("users").doc(ALICE_UID).collection("productions").doc("prod_1");
  const shotRef = prodRef.collection("shots").doc("shot_1");

  // Batch create production + shot together (exercises existsAfter)
  const batch = aliceDb.batch();
  batch.set(prodRef, {
    userId: ALICE_UID,
    title: "3 Camera Tricks",
    topicBrief: "Vertical framing tips for creators",
    platform: "Reels",
    targetDurationSec: 30,
    characterId: "char_aria",
    characterName: "Aria Vance",
    hookLine: "Stop framing 9:16 like 16:9.",
    retentionStrategy: "Cut every 4 seconds.",
    captionText: "Save this framing guide.",
    hashtags: "#ReelsTips",
    status: "Ready",
    createdAt: now,
    updatedAt: now,
  });
  batch.set(shotRef, {
    userId: ALICE_UID,
    productionId: "prod_1",
    shotOrder: 1,
    timecode: "00:00 - 00:04",
    durationSec: 4,
    shotType: "Hook Close-Up",
    cameraMove: "Push In",
    visualPrompt: "9:16 vertical close-up of Aria Vance",
    voiceoverLine: "Stop framing vertical video like cinema.",
    onScreenText: "STOP DOING THIS",
    completed: false,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Toggle completed on shot
  await assertSucceeds(
    shotRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Orphaned shot without parent production must fail
  const orphanShotRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("productions")
    .doc("nonexistent_prod")
    .collection("shots")
    .doc("shot_orphan");
  await assertFails(
    orphanShotRef.set({
      userId: ALICE_UID,
      productionId: "nonexistent_prod",
      shotOrder: 1,
      timecode: "00:00 - 00:04",
      durationSec: 4,
      shotType: "Hook",
      cameraMove: "Static",
      visualPrompt: "Orphan shot",
      voiceoverLine: "Hello",
      onScreenText: "ORPHAN",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});
