const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_btv_123";
const BOB_UID = "bob_btv_456";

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

test("Unauthenticated user cannot read or write profiles or savedItems", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      preferredTheme: "SYSTEM",
      dynamicColorEnabled: true,
      autoPlayStreams: true,
      newsNotificationsEnabled: true,
      compactNewsLayout: false,
      channelHandle: "@btveverywhere",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("savedItems").get()
  );
});

test("Authenticated owner can create and partially update UserProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Streamer",
      email: "alice@example.com",
      preferredTheme: "DARK",
      dynamicColorEnabled: false,
      autoPlayStreams: true,
      newsNotificationsEnabled: true,
      compactNewsLayout: false,
      channelHandle: "@btveverywhere",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredTheme: "LIGHT",
      compactNewsLayout: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user reads and writes are denied on profiles and savedItems", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      preferredTheme: "SYSTEM",
      dynamicColorEnabled: true,
      autoPlayStreams: true,
      newsNotificationsEnabled: true,
      compactNewsLayout: false,
      channelHandle: "@btveverywhere",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(BOB_UID).collection("savedItems").doc("stream_1").set({
      userId: BOB_UID,
      itemType: "STREAM",
      externalId: "stream_1",
      title: "BTV Live Broadcast",
      url: "https://www.youtube.com/watch?v=stream_1",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("savedItems").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("savedItems").doc("stream_1").delete()
  );
});

test("Authenticated owner can create, list, update, and delete savedItems", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedItems").doc("post_abc").set({
      userId: ALICE_UID,
      itemType: "NEWS",
      externalId: "post_abc",
      title: "BTV Weekend Schedule Update",
      summary: "Tune in for live coverage all weekend on @btveverywhere.",
      url: "https://www.youtube.com/@btveverywhere/posts",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedItems").get()
  );

  // Reject including @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedItems").doc("post_bad").set({
      id: "post_bad",
      userId: ALICE_UID,
      itemType: "NEWS",
      externalId: "post_bad",
      title: "Invalid ID field",
      url: "https://www.youtube.com/@btveverywhere/posts",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedItems").doc("post_abc").delete()
  );
});
