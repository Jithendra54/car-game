const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_racer_1";
const BOB_UID = "bob_racer_2";
const CHARLIE_UID = "charlie_racer_3";
const DAVE_UID = "dave_racer_4";
const HOST_UID = "host_admin_uid";
const HOST_EMAIL = "jvienu549584@gmail.com";
const MONTH_KEY = "2026-12";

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
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("races").where("status", "==", "waiting").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      racerName: "Intruder",
      credits: 6000,
      totalWins: 0,
      totalRaces: 0,
      selectedCarId: "apex_volt",
      touchDriveDefault: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User profile and garage cars enforce strict owner isolation and immutable createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      racerName: "AliceApex",
      credits: 6000,
      totalWins: 0,
      totalRaces: 0,
      selectedCarId: "apex_volt",
      touchDriveDefault: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("garage").doc("apex_volt").set({
      userId: ALICE_UID,
      carId: "apex_volt",
      speedLevel: 1,
      accelLevel: 1,
      handlingLevel: 1,
      nitroLevel: 1,
      gearRatio: 0.5,
      suspensionStiffness: 0.5,
      driftBias: 0.5,
      downforce: 0.5,
      paintHex: "#00F0FF",
      underglowHex: "#00F0FF",
      rimStyle: "CARBON_AERO",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on garage car succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("garage").doc("apex_volt").update({
      speedLevel: 2,
      gearRatio: 0.72,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject cross-user read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("garage").get());
});

test("Multiplayer race creation, join, filtered queries, and telemetry sync", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("races").doc("race_1").set({
      hostId: ALICE_UID,
      hostName: "AliceApex",
      roomName: "Midnight Coast Run",
      trackId: "coastal_neon",
      status: "waiting",
      maxPlayers: 4,
      memberUids: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("races").doc("race_1").collection("racers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      raceId: "race_1",
      racerName: "AliceApex",
      carId: "apex_volt",
      paintHex: "#00F0FF",
      memberUids: [ALICE_UID],
      posX: 0,
      posZ: 0,
      yaw: 0,
      speedKmh: 0,
      lap: 1,
      progress: 0,
      finishedMs: 0,
      updatedAt: past,
    })
  );

  // Filtered waiting query succeeds, unfiltered races query fails
  await assertSucceeds(aliceDb.collection("races").where("status", "==", "waiting").get());
  await assertFails(aliceDb.collection("races").get());

  // Bob joins waiting race
  await assertSucceeds(
    bobDb.collection("races").doc("race_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    bobDb.collection("races").doc("race_1").collection("racers").doc(BOB_UID).set({
      userId: BOB_UID,
      raceId: "race_1",
      racerName: "BobDrift",
      carId: "apex_volt",
      paintHex: "#FF2A85",
      memberUids: [ALICE_UID, BOB_UID],
      posX: 4.5,
      posZ: 0,
      yaw: 0,
      speedKmh: 120,
      lap: 1,
      progress: 0.1,
      finishedMs: 0,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Filtered racers query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("races").doc("race_1").collection("racers").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("races").doc("race_1").collection("racers").get());
});

test("Monthly tournament Top-3 verification gates VIP direct host messaging and lounge", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const daveDb = testEnv.authenticatedContext(DAVE_UID).firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID, { email: HOST_EMAIL, email_verified: true }).firestore();
  const spoofedHostDb = testEnv.authenticatedContext("spoof_uid", { email: HOST_EMAIL, email_verified: false }).firestore();

  const past = new Date(Date.now() - 2000);

  // Alice finishes 1st with 42000ms in atomic batch with top3 summary
  const batchA = aliceDb.batch();
  batchA.set(aliceDb.collection("tournaments").doc(MONTH_KEY).collection("entries").doc(ALICE_UID), {
    userId: ALICE_UID,
    monthKey: MONTH_KEY,
    racerName: "AliceApex",
    carId: "apex_volt",
    carName: "Apex Volt RS",
    carPr: 1850,
    bestTimeMs: 42000,
    createdAt: past,
    updatedAt: past,
  });
  batchA.set(aliceDb.collection("tournaments").doc(MONTH_KEY).collection("summary").doc("top3"), {
    monthKey: MONTH_KEY,
    top1Uid: ALICE_UID,
    top1Name: "AliceApex",
    top1TimeMs: 42000,
    top2Uid: "",
    top2Name: "",
    top2TimeMs: 0,
    top3Uid: "",
    top3Name: "",
    top3TimeMs: 0,
    updatedAt: past,
  });
  await assertSucceeds(batchA.commit());

  // Bob finishes 2nd (44000ms), Charlie finishes 3rd (46000ms), Dave finishes 4th (51000ms)
  const batchB = bobDb.batch();
  batchB.set(bobDb.collection("tournaments").doc(MONTH_KEY).collection("entries").doc(BOB_UID), {
    userId: BOB_UID, monthKey: MONTH_KEY, racerName: "BobDrift", carId: "valkyrie_gt",
    carName: "Valkyrie GT-R", carPr: 2100, bestTimeMs: 44000, createdAt: past, updatedAt: past,
  });
  batchB.update(bobDb.collection("tournaments").doc(MONTH_KEY).collection("summary").doc("top3"), {
    top1Uid: ALICE_UID, top1Name: "AliceApex", top1TimeMs: 42000,
    top2Uid: BOB_UID, top2Name: "BobDrift", top2TimeMs: 44000,
    top3Uid: "", top3Name: "", top3TimeMs: 0,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(batchB.commit());

  const batchC = charlieDb.batch();
  batchC.set(charlieDb.collection("tournaments").doc(MONTH_KEY).collection("entries").doc(CHARLIE_UID), {
    userId: CHARLIE_UID, monthKey: MONTH_KEY, racerName: "CharlieGT", carId: "spectre_neon",
    carName: "Spectre Neon X", carPr: 2250, bestTimeMs: 46000, createdAt: past, updatedAt: past,
  });
  batchC.update(charlieDb.collection("tournaments").doc(MONTH_KEY).collection("summary").doc("top3"), {
    top1Uid: ALICE_UID, top1Name: "AliceApex", top1TimeMs: 42000,
    top2Uid: BOB_UID, top2Name: "BobDrift", top2TimeMs: 44000,
    top3Uid: CHARLIE_UID, top3Name: "CharlieGT", top3TimeMs: 46000,
    updatedAt: new Date(Date.now() - 800),
  });
  await assertSucceeds(batchC.commit());

  await assertSucceeds(
    daveDb.collection("tournaments").doc(MONTH_KEY).collection("entries").doc(DAVE_UID).set({
      userId: DAVE_UID, monthKey: MONTH_KEY, racerName: "Dave4th", carId: "apex_volt",
      carName: "Apex Volt RS", carPr: 1700, bestTimeMs: 51000, createdAt: past, updatedAt: past,
    })
  );

  // Dave (Rank #4) is BLOCKED from creating a VIP thread or messaging Host or posting in VIP Lounge
  await assertFails(
    daveDb.collection("vipThreads").doc(DAVE_UID).set({
      playerId: DAVE_UID, playerName: "Dave4th", monthKey: MONTH_KEY, rank: 3,
      lastMessage: "Let me in!", createdAt: past, updatedAt: past,
    })
  );
  await assertFails(
    daveDb.collection("vipLounge").doc(MONTH_KEY).collection("messages").doc("msg_bad").set({
      monthKey: MONTH_KEY, senderId: DAVE_UID, senderName: "Dave4th", senderRole: "vip",
      vipRank: 3, vipUids: [ALICE_UID, BOB_UID, CHARLIE_UID], body: "Sneaking in", createdAt: past,
    })
  );

  // Alice (Rank #1) CAN create VIP thread and message Host directly
  const dmBatch = aliceDb.batch();
  dmBatch.set(aliceDb.collection("vipThreads").doc(ALICE_UID), {
    playerId: ALICE_UID, playerName: "AliceApex", monthKey: MONTH_KEY, rank: 1,
    lastMessage: "Hey host, #1 checking in!", createdAt: past, updatedAt: past,
  });
  dmBatch.set(aliceDb.collection("vipThreads").doc(ALICE_UID).collection("messages").doc("m1"), {
    playerId: ALICE_UID, senderId: ALICE_UID, senderName: "AliceApex", senderRole: "vip",
    monthKey: MONTH_KEY, body: "Hey host, #1 checking in!", createdAt: past,
  });
  await assertSucceeds(dmBatch.commit());

  // Verified Host CAN list all VIP threads and reply to Alice
  await assertSucceeds(hostDb.collection("vipThreads").get());
  await assertSucceeds(
    hostDb.collection("vipThreads").doc(ALICE_UID).collection("messages").doc("m2").set({
      playerId: ALICE_UID, senderId: HOST_UID, senderName: "Tournament Host", senderRole: "host",
      monthKey: MONTH_KEY, body: "Congrats on #1 this month!", createdAt: new Date(Date.now() - 400),
    })
  );

  // Unverified spoofed host email MUST fail
  await assertFails(spoofedHostDb.collection("vipThreads").get());

  // VIP Lounge: Alice sends, Bob reads via vipUids filter, Dave cannot read
  await assertSucceeds(
    aliceDb.collection("vipLounge").doc(MONTH_KEY).collection("messages").doc("lounge_1").set({
      monthKey: MONTH_KEY, senderId: ALICE_UID, senderName: "AliceApex", senderRole: "vip",
      vipRank: 1, vipUids: [ALICE_UID, BOB_UID, CHARLIE_UID], body: "GG Top 3!", createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("vipLounge").doc(MONTH_KEY).collection("messages")
      .where("vipUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    daveDb.collection("vipLounge").doc(MONTH_KEY).collection("messages").get()
  );
});
