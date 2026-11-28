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

test("Unauthenticated user cannot read or write any MewTime user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("routines").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("routines")
      .doc("r1")
      .set({
        userId: ALICE_UID,
        subject: "Physics",
        dayOfWeek: 1,
        startTime: "09:00",
        endTime: "10:00",
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("User profile create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Create valid profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      birth: "2003-04-12",
      institute: "MIT",
      session: "2026-27",
      dept: "Physics",
      remindMinutes: 15,
      soundEnabled: true,
      mewMode: "focus",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial mode update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      mewMode: "night",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid mewMode or future timestamp or shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      mewMode: "invalid_mode",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).get()
  );
});

test("Routines, Lessons, Semesters, Courses, and Events CRUD & validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Routine create + list
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("routines")
      .doc("r1")
      .set({
        userId: ALICE_UID,
        subject: "Nuclear Physics II",
        dayOfWeek: 2,
        startTime: "10:30",
        endTime: "12:00",
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("routines").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("routines").get()
  );
  // Reject @DocumentId "id" key injection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("routines")
      .doc("r2")
      .set({
        id: "r2",
        userId: ALICE_UID,
        subject: "Chemistry",
        dayOfWeek: 3,
        startTime: "09:00",
        endTime: "10:00",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Lesson create + update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("lessons")
      .doc("l1")
      .set({
        userId: ALICE_UID,
        date: "2026-11-28",
        subject: "Nuclear Physics II",
        topic: "Radioactive Decay",
        notes: "Reviewed half-life equations",
        links: ["https://example.com/lecture"],
        attachmentNames: ["notes.pdf"],
        attachmentPaths: ["attachments/notes.pdf"],
        createdAt: past,
        updatedAt: past,
      })
  );

  // Semester + Course relational parent gate
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("semesters")
      .doc("missing_sem")
      .collection("courses")
      .doc("c1")
      .set({
        userId: ALICE_UID,
        semesterId: "missing_sem",
        name: "Quantum Mechanics",
        examDate: "2026-12-15",
        syllabus: "Wavefunctions",
        link: "",
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("semesters")
      .doc("sem1")
      .set({
        userId: ALICE_UID,
        name: "Fall 2026",
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("semesters")
      .doc("sem1")
      .collection("courses")
      .doc("c1")
      .set({
        userId: ALICE_UID,
        semesterId: "sem1",
        name: "Quantum Mechanics",
        examDate: "2026-12-15",
        syllabus: "Wavefunctions & operators",
        link: "https://example.com/qm",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Personal Event
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("events")
      .doc("ev1")
      .set({
        userId: ALICE_UID,
        date: "2026-11-28",
        title: "Dentist",
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("events")
      .doc("ev1")
      .delete()
  );
});
