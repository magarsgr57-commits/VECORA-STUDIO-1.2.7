const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vexora_001";
const BOB_UID = "bob_vexora_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write profiles or subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Sagar Magar",
      vexoraHandle: "Vexora_001",
      membershipTier: "FREE",
      language: "EN",
      themeMode: "DARK",
      defaultExportQuality: "1080p",
      defaultFps: 30,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
});

test("User profile creation enforces FREE tier and blocks self-escalation to PRO_MAX", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Valid FREE profile creation succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Sagar Magar",
      vexoraHandle: "Vexora_001",
      membershipTier: "FREE",
      language: "EN",
      themeMode: "DARK",
      defaultExportQuality: "1080p",
      defaultFps: 30,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid partial settings update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "NE",
      defaultFps: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Client cannot escalate membershipTier
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipTier: "PRO_MAX",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user creation with PRO tier fails
  await assertFails(
    testEnv.authenticatedContext(BOB_UID).firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "Bob",
      vexoraHandle: "Vexora_002",
      membershipTier: "PRO",
      language: "EN",
      themeMode: "DARK",
      defaultExportQuality: "1080p",
      defaultFps: 30,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "Cyberpunk Edit",
      durationMs: 15000,
      aspectRatio: "9:16",
      clipCount: 3,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Favorites, Exports, and Purchase submission rules enforce Kotlin payload parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  // Favorites CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("lut_teal_orange").set({
      userId: ALICE_UID,
      itemType: "LUT",
      itemId: "teal_orange",
      itemName: "Teal & Orange",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );

  // Export History Create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("exports").doc("exp_1").set({
      userId: ALICE_UID,
      projectTitle: "Night Reel",
      resolution: "1080p",
      fps: 60,
      format: "MP4",
      codec: "H264",
      fileSizeBytes: 12450000,
      durationMs: 15000,
      outputUri: "content://media/external/video/media/42",
      status: "COMPLETED",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Purchase submission only allowed as PENDING_VERIFICATION
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchases").doc("ord_1001").set({
      userId: ALICE_UID,
      productId: "vexora_pro_monthly",
      orderId: "GPA.3311-2222-3333",
      purchaseToken: "tok_real_play_billing_token_123456",
      verificationStatus: "PENDING_VERIFICATION",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Self-verifying a purchase from client fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchases").doc("ord_1002").set({
      userId: ALICE_UID,
      productId: "vexora_pro_monthly",
      orderId: "GPA.3311-2222-9999",
      purchaseToken: "tok_fake_verified_token_123456",
      verificationStatus: "VERIFIED",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_future").set({
      userId: ALICE_UID,
      title: "Future Edit",
      durationMs: 5000,
      aspectRatio: "16:9",
      clipCount: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
