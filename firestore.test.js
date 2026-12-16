const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_studio_123";
const BOB_UID = "bob_studio_456";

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

test("Unauthenticated user cannot read or write creations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("creations").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("creations").doc("item_1").set({
      userId: ALICE_UID,
      kind: "IMAGE",
      title: "Sunset",
      prompt: "Sunset over Dar es Salaam",
      favorite: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, toggle favorite, update details, and delete creations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty collection list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").get()
  );

  // Create valid poster creation (no @DocumentId id field, optional fields present)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("poster_1").set({
      userId: ALICE_UID,
      kind: "POSTER",
      title: "Bongo Flava Night",
      prompt: "Concert poster with neon gold lights",
      subtitle: "Music Cover",
      imageBase64: "ZmFrZV9iYXNlNjQ=",
      aspectRatio: "1:1",
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Toggle favorite partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("poster_1").update({
      favorite: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Edit title/textContent/localFileName partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("poster_1").update({
      title: "Bongo Flava VIP Night",
      localFileName: "poster_1.png",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List ordered query matches Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").orderBy("createdAt", "desc").get()
  );

  // Delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("poster_1").delete()
  );
});

test("Rejects ghost fields, id field, invalid kind, future timestamp, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const nowPast = new Date(Date.now() - 5000);

  // Rejects @DocumentId 'id' inside document body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("bad_id").set({
      id: "bad_id",
      userId: ALICE_UID,
      kind: "SONG",
      title: "Wimbo",
      prompt: "Bongo flava love song",
      favorite: false,
      createdAt: nowPast,
      updatedAt: nowPast,
    })
  );

  // Rejects ghost field (Shadow Update test)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("ghost_1").set({
      userId: ALICE_UID,
      kind: "SONG",
      title: "Wimbo",
      prompt: "Bongo flava",
      favorite: false,
      isAdmin: true,
      createdAt: nowPast,
      updatedAt: nowPast,
    })
  );

  // Rejects invalid kind
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("bad_kind").set({
      userId: ALICE_UID,
      kind: "UNKNOWN_TYPE",
      title: "Test",
      prompt: "Test",
      favorite: false,
      createdAt: nowPast,
      updatedAt: nowPast,
    })
  );

  // Rejects tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("future_ts").set({
      userId: ALICE_UID,
      kind: "MUSIC",
      title: "Beat",
      prompt: "Singeli 180 BPM",
      favorite: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Seed Alice's item and ensure Bob cannot read, update, or delete it
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("alice_song").set({
      userId: ALICE_UID,
      kind: "SONG",
      title: "Mapenzi",
      prompt: "Romantic Swahili Bongo Flava",
      textContent: "Verse 1...",
      favorite: false,
      createdAt: nowPast,
      updatedAt: nowPast,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("creations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("creations").doc("alice_song").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("creations").doc("alice_song").update({
      favorite: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("creations").doc("alice_song").delete());

  // Rejects immutable field mutation on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("alice_song").update({
      kind: "MUSIC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creations").doc("alice_song").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
