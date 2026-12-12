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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "troymarchant127@gmail.com";
const VALID_HASH = "a".repeat(64);

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProMemberPayload(uid, email = "alice@example.com") {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username: "tuner_alice",
    email,
    displayName: "Alice",
    productId: "hexbin_pro_unlock",
    orderId: "GPA.3388-1122-4455-99887",
    purchaseTokenHash: VALID_HASH,
    proActive: true,
    purchaseStateLabel: "PURCHASED",
    purchasedAtMs: Date.now() - 5000,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read, list, or write pro_members or users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("pro_members").get());
  await assertFails(unauthDb.collection("pro_members").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("pro_members").doc(ALICE_UID).set(validProMemberPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated owner: valid ProMember create, partial username update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    aliceDb.collection("pro_members").doc(ALICE_UID).set(validProMemberPayload(ALICE_UID))
  );

  // Partial handle update matching CloudSyncManager.updateProMemberUsername()
  await assertSucceeds(
    aliceDb.collection("pro_members").doc(ALICE_UID).update({
      username: "tuner_alice_v2",
      displayName: "Alice Pro",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(aliceDb.collection("pro_members").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("pro_members").doc(ALICE_UID).delete());
});

test("Security bounds: reject @DocumentId field, future timestamps, shadow keys, invalid hash, and immutable createdAt change", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Reject extra `id` field
  const withDocId = { ...validProMemberPayload(ALICE_UID), id: ALICE_UID };
  await assertFails(aliceDb.collection("pro_members").doc(ALICE_UID).set(withDocId));

  // Reject ghost/shadow field
  const withGhost = { ...validProMemberPayload(ALICE_UID), isAdmin: true };
  await assertFails(aliceDb.collection("pro_members").doc(ALICE_UID).set(withGhost));

  // Reject tampered future timestamp
  const futurePayload = { ...validProMemberPayload(ALICE_UID), createdAt: new Date(Date.now() + 60000) };
  await assertFails(aliceDb.collection("pro_members").doc(ALICE_UID).set(futurePayload));

  // Reject short/invalid purchaseTokenHash or wrong SKU
  await assertFails(
    aliceDb.collection("pro_members").doc(ALICE_UID).set({
      ...validProMemberPayload(ALICE_UID),
      purchaseTokenHash: "too_short",
    })
  );
  await assertFails(
    aliceDb.collection("pro_members").doc(ALICE_UID).set({
      ...validProMemberPayload(ALICE_UID),
      productId: "wrong_sku",
    })
  );

  // Seed valid doc then try immutable createdAt mutation
  await assertSucceeds(aliceDb.collection("pro_members").doc(ALICE_UID).set(validProMemberPayload(ALICE_UID)));
  await assertFails(
    aliceDb.collection("pro_members").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation: non-admin user cannot read, list, or write another user's ProMember doc", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("pro_members").doc(BOB_UID).set(validProMemberPayload(BOB_UID, "bob@example.com"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertFails(aliceDb.collection("pro_members").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("pro_members").get());
  await assertFails(
    aliceDb.collection("pro_members").doc(BOB_UID).update({
      username: "hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin roster & email spoofing protection: verified admin lists roster; unverified spoofed admin is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("pro_members").doc(ALICE_UID).set(validProMemberPayload(ALICE_UID));
    await ctx.firestore().collection("pro_members").doc(BOB_UID).set(validProMemberPayload(BOB_UID, "bob@example.com"));
  });

  // Spoofed admin (email_verified: false) MUST FAIL
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofAdminDb.collection("pro_members").get());
  await assertFails(spoofAdminDb.collection("pro_members").doc(ALICE_UID).get());

  // Verified admin succeeds matching CloudSyncManager.observeAllProMembersForAdmin()
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(adminDb.collection("pro_members").orderBy("updatedAt", "desc").limit(100).get());
  await assertSucceeds(adminDb.collection("pro_members").doc(ALICE_UID).get());
});

test("User files subcollection preserves owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("files").doc("file_tune_bin_512").set({
      fileId: "file_tune_bin_512",
      userId: ALICE_UID,
      fileName: "tune.bin",
      fileSizeBytes: 512,
      crc32Hex: "1234ABCD",
      sha256Hex: VALID_HASH,
      entropy: 6.2,
      ecmFamily: "Raw Binary",
      xdfProfileName: "",
      scalarsSummary: "",
      notes: "Stock",
      updatedAt: Date.now(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("files").orderBy("updatedAt", "desc").limit(30).get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("files").get());
});
