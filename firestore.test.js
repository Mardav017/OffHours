const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTask(uid, overrides = {}) {
  const ts = new Date(Date.now() - 10000);
  return {
    userId: uid,
    title: "Buy bread",
    notes: "Sourdough from bakery",
    durationMinutes: 20,
    priority: 2,
    type: "personal",
    status: "scheduled",
    originalDate: "2026-12-21",
    carryOverCount: 0,
    locked: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validSettings(uid, overrides = {}) {
  const ts = new Date(Date.now() - 10000);
  return {
    userId: uid,
    workStart: "09:30",
    workEnd: "19:30",
    workDays: [1, 2, 3, 4, 5],
    bufferMinutes: 10,
    notificationLeadMinutes: 5,
    autoApplyAssistantActions: false,
    themeMode: "system",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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

test("Unauthenticated users cannot access tasks or settings", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set(validTask(ALICE_UID)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());
});

test("Owner can create, list, update, and delete valid tasks", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = db.collection("users").doc(ALICE_UID).collection("tasks");

  await assertSucceeds(col.doc("task_1").set(validTask(ALICE_UID)));
  await assertSucceeds(col.get());
  await assertSucceeds(
    col.doc("task_1").update({
      title: "Buy whole wheat bread",
      status: "done",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(col.doc("task_1").delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("tasks").doc("bob_1").set(validTask(BOB_UID));
    await ctx.firestore().collection("users").doc(BOB_UID).collection("settings").doc("preferences").set(validSettings(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_1").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("preferences").get());
});

test("Invalid task payloads, ghost fields, future timestamps, and immutable field edits are rejected", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = db.collection("users").doc(ALICE_UID).collection("tasks");

  await assertFails(col.doc("bad_id").set(validTask(ALICE_UID, { id: "bad_id" })));
  await assertFails(col.doc("bad_ghost").set(validTask(ALICE_UID, { isAdmin: true })));
  await assertFails(col.doc("bad_type").set(validTask(ALICE_UID, { type: "hobby" })));
  await assertFails(col.doc("bad_duration").set(validTask(ALICE_UID, { durationMinutes: 2 })));
  await assertFails(col.doc("bad_future").set(validTask(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) })));
  await assertFails(col.doc("bad_pref").set(validTask(ALICE_UID, { preferredTime: "25:99" })));

  await assertSucceeds(col.doc("valid_1").set(validTask(ALICE_UID)));
  await assertFails(col.doc("valid_1").update({ createdAt: new Date(Date.now() - 500), updatedAt: new Date(Date.now() - 500) }));
  await assertFails(col.doc("valid_1").update({ userId: BOB_UID, updatedAt: new Date(Date.now() - 500) }));
});

test("Owner can manage valid settings document and rejects invalid theme/time", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const doc = db.collection("users").doc(ALICE_UID).collection("settings").doc("preferences");

  await assertSucceeds(doc.set(validSettings(ALICE_UID)));
  await assertSucceeds(
    doc.update({
      themeMode: "dark",
      bufferMinutes: 15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(doc.update({ themeMode: "neon", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(doc.update({ workStart: "9:30", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(doc.update({ bufferMinutes: 120, updatedAt: new Date(Date.now() - 500) }));
});
