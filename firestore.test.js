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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write user data or plan configs", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("plan_configs").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("calls").get());
});

test("User profile creation enforces initial FREE state and prevents trial abuse", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Valid initial FREE profile
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      onboardingDone: false,
      planTier: "FREE",
      trialUsed: false,
      trialActive: false,
      trialEndsAtMillis: 0,
      callsUsedThisPeriod: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject creating profile as PREMIUM directly
  await assertFails(
    alice.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      onboardingDone: false,
      planTier: "PREMIUM_MONTHLY",
      trialUsed: false,
      trialActive: true,
      trialEndsAtMillis: Date.now() + 86400000,
      callsUsedThisPeriod: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Eligible first-time 3-day trial activation succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      planTier: "PREMIUM_MONTHLY",
      trialUsed: true,
      trialActive: true,
      trialEndsAtMillis: Date.now() + 3 * 86400000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cancel back to FREE succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      planTier: "FREE",
      trialActive: false,
      trialEndsAtMillis: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Repeated trial reactivation is rejected because trialUsed is already true
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      planTier: "PREMIUM_YEARLY",
      trialUsed: true,
      trialActive: true,
      trialEndsAtMillis: Date.now() + 3 * 86400000,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Ghost field update rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation on calls, settings, transcripts, and reminders", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("settings").doc("assistant").set({
      userId: ALICE_UID,
      assistantEnabled: true,
      screenUnknownOnly: true,
      autoTakeoverPrompt: true,
      selectedVoiceId: "nova_calm",
      selectedLanguageCode: "en-US",
      greetingMessage: "Hello, I am Alice's Call AI assistant. Who is calling?",
      customInstructions: "Ask for purpose and urgency.",
      spamAction: "SILENCE",
      unknownAction: "ALLOW",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("calls").doc("call_1").set({
      userId: ALICE_UID,
      callerName: "City Dental Clinic",
      callerNumber: "+15550102030",
      callStatus: "AI_HANDLED",
      purposeTag: "Appointment",
      summary: "Confirmed Thursday dental checkup at 3 PM.",
      detailedSummary: "Receptionist confirmed Thursday appointment at 3 PM and requested arrival 10 minutes early.",
      extractedInfo: "Thursday 3:00 PM",
      followUpNote: "",
      importantFlag: true,
      durationSeconds: 74,
      transcriptPreview: "Hi, calling from City Dental Clinic to confirm...",
      sourceType: "LIVE_SESSION",
      startedAtMillis: Date.now() - 60000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("calls").doc("call_1").collection("transcript").doc("line_0").set({
      userId: ALICE_UID,
      speaker: "AI",
      text: "Hello, I am Call AI assisting Alice. Who is calling?",
      orderIndex: 0,
      createdAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      callId: "call_1",
      title: "Call back City Dental if rescheduling",
      dueLabel: "Tomorrow, 9:00 AM",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can list her own collections
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("calls").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("calls").doc("call_1").collection("transcript").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("reminders").get());

  // Bob cannot read or mutate Alice's data
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("settings").doc("assistant").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("calls").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("calls").doc("call_1").update({ summary: "hijack" }));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").delete());
});

test("Reject invalid future timestamps and @DocumentId id field injection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const future = new Date(Date.now() + 120000);

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_bad_ts").set({
      userId: ALICE_UID,
      callId: "call_1",
      title: "Future tamper",
      dueLabel: "Today",
      completed: false,
      createdAt: future,
      updatedAt: future,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_bad_id").set({
      id: "rem_bad_id",
      userId: ALICE_UID,
      callId: "call_1",
      title: "Has id field",
      dueLabel: "Today",
      completed: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Plan configs are read-only for signed-in clients", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection("plan_configs").get());
  await assertFails(
    alice.collection("plan_configs").doc("FREE").set({
      tier: "FREE",
      callLimit: 99999,
      maxDurationMinutes: 999,
      historyDays: 999,
      adsEnabled: false,
    })
  );
});
