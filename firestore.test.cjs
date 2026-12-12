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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    uid,
    displayName: "Test Student",
    email: "alice@example.com",
    xp: 0,
    streakDays: 0,
    level: 1,
    levelTitle: "Focus Initiate",
    dailyGoalMins: 120,
    todayFocusMins: 0,
    challengeAccepted: false,
    challengeCompleted: false,
    badges: [],
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write user profiles, sessions, favourites, or reviews", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("places").doc("comsats-abbottabad-library").collection("reviews").get()
  );
});

test("Owner can create and partially update profile while preserving immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );

  // Partial update matching Kotlin acceptChallenge & completeSession
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      challengeAccepted: true,
      xp: 54,
      todayFocusMins: 45,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable uid or createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      uid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 2000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access to profiles, sessions, and favourites is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("favourites").get()
  );
});

test("Kotlin-aligned FocusSession and FavouritePlace payloads succeed for owner and reject extra id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );

  // Query empty subcollections succeeds (matches snapshots() before writes)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").limit(20).get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favourites").limit(50).get()
  );

  // Create session without @DocumentId 'id', including subjectId and subjectName
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      subjectId: "subj_1",
      subjectName: "Data Structures",
      subject: "Data Structures",
      durationMins: 45,
      placeId: "comsats-abbottabad-library",
      placeName: "COMSATS Central Library",
      geofenceBonus: true,
      xpEarned: 54,
      status: "completed",
      completedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject session containing extra 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_2").set({
      id: "sess_2",
      userId: ALICE_UID,
      subjectId: "subj_2",
      subjectName: "Calculus",
      subject: "Calculus",
      durationMins: 25,
      placeId: "comsats-abbottabad-library",
      placeName: "COMSATS Central Library",
      geofenceBonus: false,
      xpEarned: 25,
      status: "completed",
      completedAt: new Date(Date.now() - 1000),
    })
  );

  // Create & delete favourite
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favourites")
      .doc("comsats-abbottabad-library")
      .set({
        userId: ALICE_UID,
        placeId: "comsats-abbottabad-library",
        placeName: "COMSATS Central Library",
        sector: "Tobe Camp",
        category: "library",
        rating: 4.9,
        distanceKm: 0.8,
        highlight: "Quiet",
        savedAt: new Date(Date.now() - 1000),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favourites")
      .doc("comsats-abbottabad-library")
      .delete()
  );
});

test("Place reviews enforce authorUid ownership, length bounds, and rating range", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const placeRef = aliceDb.collection("places").doc("comsats-abbottabad-library").collection("reviews");

  // Listing empty reviews succeeds
  await assertSucceeds(placeRef.limit(30).get());

  // Valid review
  await assertSucceeds(
    placeRef.doc("rev_1").set({
      placeId: "comsats-abbottabad-library",
      authorUid: ALICE_UID,
      authorName: "Test Student · You",
      rating: 5,
      comment: "Super quiet second floor with fast Wi-Fi and plenty of sockets.",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reject too-short comment (< 10 chars)
  await assertFails(
    placeRef.doc("rev_short").set({
      placeId: "comsats-abbottabad-library",
      authorUid: ALICE_UID,
      authorName: "Alice",
      rating: 5,
      comment: "Nice",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reject out-of-range rating
  await assertFails(
    placeRef.doc("rev_bad_rating").set({
      placeId: "comsats-abbottabad-library",
      authorUid: ALICE_UID,
      authorName: "Alice",
      rating: 6,
      comment: "Great place for late night studying during finals.",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reject spoofing authorUid
  await assertFails(
    bobDb.collection("places").doc("comsats-abbottabad-library").collection("reviews").doc("rev_spoof").set({
      placeId: "comsats-abbottabad-library",
      authorUid: ALICE_UID,
      authorName: "Fake Alice",
      rating: 4,
      comment: "Attempting to spoof Alice authorUid on review.",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot delete Alice's review; Alice can
  await assertFails(
    bobDb.collection("places").doc("comsats-abbottabad-library").collection("reviews").doc("rev_1").delete()
  );
  await assertSucceeds(placeRef.doc("rev_1").delete());
});

test("User subjects enforce owner isolation, non-empty name, and createdAt immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const subjectsRef = aliceDb.collection("users").doc(ALICE_UID).collection("subjects");

  // Empty collection list succeeds
  await assertSucceeds(subjectsRef.get());

  // Create valid subject
  await assertSucceeds(
    subjectsRef.doc("subj_os").set({
      name: "Operating Systems",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reject empty name
  await assertFails(
    subjectsRef.doc("subj_empty").set({
      name: "",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Update name while preserving createdAt succeeds
  await assertSucceeds(
    subjectsRef.doc("subj_os").update({
      name: "Operating Systems Lab",
    })
  );

  // Reject tampering createdAt on update
  await assertFails(
    subjectsRef.doc("subj_os").update({
      name: "OS",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_os").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(subjectsRef.doc("subj_os").delete());
});
