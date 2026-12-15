const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("budgets").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("savings_goals").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("spending_alerts").get());
});

test("Cross-user reads and writes are strictly denied", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("transactions").doc("tx_bob").set({
      userId: BOB_UID,
      type: "EXPENSE",
      amount: 150,
      category: "Food",
      paymentMethod: "UPI",
      dateMillis: Date.now() - 5000,
      essential: false,
      source: "MANUAL",
      createdAt: created,
      updatedAt: created,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(BOB_UID).get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("transactions").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("transactions").doc("tx_bob").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("transactions").doc("tx_bob").update({
    amount: 1,
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("User profile, settings, and transactions mirror Kotlin payloads and enforce schema", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Profile create + update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      email: "aarav@college.edu",
      collegeName: "IIT Delhi",
      monthlyPocketMoney: 8000,
      currency: "INR",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      collegeName: "NIT Trichy",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Settings create + update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      darkModeEnabled: true,
      ignoreEssentialsInNoSpend: true,
      alertsEnabled: true,
      apkDownloadUrl: "https://github.com/example/trackstack/releases/latest",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Transaction create (no @DocumentId `id` field)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: 120.5,
      category: "Food",
      paymentMethod: "UPI",
      description: "Hostel canteen lunch",
      merchant: "Campus Canteen",
      dateMillis: Date.now() - 5000,
      essential: false,
      source: "MANUAL",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject @DocumentId `id` key in payload
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_2").set({
      id: "tx_2",
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: 50,
      category: "Travel",
      paymentMethod: "Cash",
      dateMillis: Date.now() - 5000,
      essential: false,
      source: "MANUAL",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update succeeds while preserving createdAt
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").update({
      amount: 135,
      description: "Updated lunch",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_3").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: 99,
      category: "Food",
      paymentMethod: "UPI",
      dateMillis: Date.now(),
      essential: false,
      source: "MANUAL",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject removed VOICE source
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_voice").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: 99,
      category: "Food",
      paymentMethod: "UPI",
      dateMillis: Date.now() - 5000,
      essential: false,
      source: "VOICE",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Budgets, category budgets, alerts, savings, scores, no-spend, receipts, and AI chat succeed for owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12").set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      pocketMoney: 10000,
      totalLimit: 6000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("category_budgets").doc("2026-12_Food").set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      category: "Food",
      limitAmount: 2500,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("spending_alerts").doc("2026-12_75").set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      thresholdPercent: 75,
      title: "75% Budget Reached",
      message: "You have used 75% of your December budget.",
      read: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("savings_goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "New Headphones",
      targetAmount: 3000,
      savedAmount: 500,
      targetDateLabel: "2027-02-01",
      badgeName: "Smart Saver",
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("savings_contributions").doc("contrib_1").set({
      userId: ALICE_UID,
      goalId: "goal_1",
      goalTitle: "New Headphones",
      amount: 500,
      note: "Week 1 savings",
      createdAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("money_scores").doc("2026-12").set({
      userId: ALICE_UID,
      dateKey: "2026-12",
      score: 84,
      tier: "Finance Pro",
      budgetScore: 26,
      consistencyScore: 17,
      savingsScore: 16,
      trackingScore: 13,
      noSpendScore: 12,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("no_spend_days").doc("2026-12-15").set({
      userId: ALICE_UID,
      dateKey: "2026-12-15",
      noSpendMarked: true,
      note: "Cooked in hostel",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("receipts").doc("rcpt_1").set({
      userId: ALICE_UID,
      merchant: "Campus Store",
      amount: 240,
      receiptDateLabel: "2026-12-15",
      rawOcrText: "Campus Store Total Rs 240",
      transactionId: "tx_1",
      createdAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("assistant_conversations").doc("conv_default").set({
      userId: ALICE_UID,
      title: "December Budget Coach",
      lastMessagePreview: "How can I save more on food?",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("assistant_messages").doc("msg_1").set({
      userId: ALICE_UID,
      conversationId: "conv_default",
      sender: "USER",
      text: "How can I save more on food?",
      offlineFallback: false,
      createdAt: past,
    })
  );
});
