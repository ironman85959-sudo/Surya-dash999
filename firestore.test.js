const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_runner_1";
const BOB_UID = "bob_runner_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Aarav Runner",
    coins: 250,
    highScore: 1200,
    bestDistanceMeters: 320,
    totalRuns: 3,
    selectedRunnerId: "aarav",
    unlockedRunnerIds: ["aarav"],
    magnetLevel: 1,
    shieldLevel: 1,
    boostLevel: 1,
    multiplierLevel: 1,
    completedMissionIds: [],
    tiltEnabled: false,
    soundEnabled: true,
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

test("Unauthenticated users cannot read or write profiles, runs, or leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("runs").get());
  await assertFails(
    unauthDb.collection("leaderboard").where("bestScore", ">=", 0).orderBy("bestScore", "desc").limit(25).get()
  );
});

test("Owner can create profile, run history, and leaderboard entry, and perform scoped updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Action: Record run completion
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 400,
      highScore: 3200,
      bestDistanceMeters: 850,
      totalRuns: 4,
      completedMissionIds: ["first_500m"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: Equip/unlock runner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 150,
      selectedRunnerId: "tara",
      unlockedRunnerIds: ["aarav", "tara"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action: Upgrade power-up
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 50,
      magnetLevel: 2,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Action: Update settings
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Surya Master",
      tiltEnabled: true,
      soundEnabled: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Run history subcollection create & list (NO @DocumentId id key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").set({
      score: 3200,
      distanceMeters: 850,
      coinsCollected: 150,
      runnerId: "aarav",
      realmShifts: 2,
      endedReason: "Caught by Guardian",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").orderBy("createdAt", "desc").limit(20).get()
  );

  // Leaderboard create, update, and filtered query
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      runnerName: "Surya Master",
      avatarRunnerId: "tara",
      bestScore: 3200,
      bestDistanceMeters: 850,
      createdAt: created,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      runnerName: "Surya Legend",
      avatarRunnerId: "tara",
      bestScore: 5400,
      bestDistanceMeters: 1200,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    aliceDb.collection("leaderboard").where("bestScore", ">=", 0).orderBy("bestScore", "desc").limit(25).get()
  );
});

test("Cross-user access, ghost fields, future timestamps, and unfiltered leaderboard scans are denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, created));
    await db.collection("leaderboard").doc(BOB_UID).set({
      userId: BOB_UID,
      runnerName: "Bob",
      avatarRunnerId: "veer",
      bestScore: 999,
      bestDistanceMeters: 250,
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));

  // Cross-user isolation
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ coins: 99999, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").get());
  await assertFails(aliceDb.collection("leaderboard").doc(BOB_UID).update({ bestScore: 0, updatedAt: new Date(Date.now() - 500) }));

  // Ghost field / immutable field mutation / future timestamp / invalid runner
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 500,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("bad_run").set({
      id: "bad_run",
      score: 100,
      distanceMeters: 50,
      coinsCollected: 10,
      runnerId: "aarav",
      realmShifts: 0,
      endedReason: "Fell",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Unfiltered leaderboard query fails (must include >= 0 filter matching rule)
  await assertFails(aliceDb.collection("leaderboard").get());
});
