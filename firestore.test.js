const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    displayName: "Alice",
    heightCm: 165.0,
    unitSystem: "IMPERIAL",
    preferredRegion: "US",
    currentBraSize: "34C",
    fitConcerns: ["BAND_RIDES_UP", "GAPING_CUPS"],
    frameAnatomy: "BROAD_TAPERED",
    hrtStage: "DEVELOPING_6_18M",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validFitScanPayload(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    usSize: "32DD",
    ukSize: "32DD",
    euSize: "70E",
    frSize: "85E",
    auSize: "10DD",
    jpSize: "E70",
    sisterSizeUp: "34D",
    sisterSizeDown: "30DDD",
    bandInches: 31.4,
    bustInches: 36.8,
    underbustCm: 79.8,
    overbustCm: 93.5,
    confidenceScore: 91,
    captureMode: "DUAL_VIEW_CV",
    breastShape: "TEARDROP",
    projectionLevel: "MODERATE",
    rootWidth: "AVERAGE",
    fullnessBalance: "FULL_ON_BOTTOM",
    aiSummary:
      "Balanced moderate projection with snug ribcage anchor; 32DD eliminates band ride-up while matching cup volume.",
    recommendedStyles: ["Balconette", "Demi T-Shirt", "Plunge"],
    fitDiagnosisNotes: [
      "Center gore should tack flat against sternum.",
      "Start on loosest hook to preserve band longevity.",
    ],
    cvQualitySummary: "33 landmarks locked · Camera tilt 1.2° · Dual view calibrated",
    userNotes: "",
    pinned: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBrandEntryPayload(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    brandName: "Natori",
    styleName: "Feathers Contour Plunge",
    sizeTried: "32DD",
    bandFit: "PERFECT",
    cupFit: "PERFECT",
    comfortRating: 5,
    notes: "Seamless under fitted tees, zero gaping.",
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

test("Unauthenticated users cannot read or write any Silhouet collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("fitScans").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("brandDiary").get()
  );
});

test("UserFitProfile: owner can create, read, and update; rejects shadow fields & cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update of allowed fields including HRT calibration succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      heightCm: 168.5,
      preferredRegion: "UK",
      frameAnatomy: "BROAD_TAPERED",
      hrtStage: "MATURING_18_36M",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid HRT stage enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hrtStage: "INVALID_STAGE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost/shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      heightCm: 169.0,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation & root collection listing denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("FitScanRecord: owner create, list, notes/pin update, delete succeed; invalid & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list succeeds (matches Kotlin observeFitScans)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fitScans").get()
  );

  // Create valid scan without redundant `id` field
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fitScans")
      .doc("scan_001")
      .set(validFitScanPayload(ALICE_UID, created))
  );

  // Allowed partial update: notes + pinned
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fitScans")
      .doc("scan_001")
      .update({
        userNotes: "Verified with tape measure — spot on!",
        pinned: false,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject modifying immutable AI measurement fields on update
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fitScans")
      .doc("scan_001")
      .update({
        usSize: "36C",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject writing @DocumentId `id` field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fitScans")
      .doc("scan_002")
      .set({
        ...validFitScanPayload(ALICE_UID, created),
        id: "scan_002",
      })
  );

  // Cross-user denial
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fitScans").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fitScans")
      .doc("scan_001")
      .delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fitScans")
      .doc("scan_001")
      .delete()
  );
});

test("BrandFitEntry: owner CRUD succeeds; rating bounds & cross-user isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("brandDiary")
      .doc("entry_001")
      .set(validBrandEntryPayload(ALICE_UID, created))
  );

  // List matches Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("brandDiary").get()
  );

  // Valid update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("brandDiary")
      .doc("entry_001")
      .update({
        comfortRating: 4,
        notes: "Band stretched slightly after 3 washes.",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Invalid comfortRating (> 5) fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("brandDiary")
      .doc("entry_002")
      .set({
        ...validBrandEntryPayload(ALICE_UID, created),
        comfortRating: 9,
      })
  );

  // Cross-user read/write fails
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("brandDiary")
      .doc("entry_001")
      .get()
  );
});
