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

// ---------------- Unauthenticated & Cross-User Isolation ----------------

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        userId: ALICE_UID,
        type: "expense",
        category: "Food",
        amount: 250,
        notes: "Lunch",
        timestamp: past,
        monthKey: "2026-12",
        dayKey: "2026-12-16",
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Cross-user access and collectionGroup/user list queries are denied", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      email: "bob@example.com",
      displayName: "Bob",
      createdAt: past,
      updatedAt: past,
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("bob_tx")
      .set({
        userId: BOB_UID,
        type: "expense",
        category: "Rent",
        amount: 12000,
        notes: "December",
        timestamp: past,
        monthKey: "2026-12",
        dayKey: "2026-12-01",
        createdAt: past,
        updatedAt: past,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("transactions").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("bob_tx")
      .update({ amount: 1, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("bob_tx")
      .delete()
  );
});

// ---------------- User Profile ----------------

test("UserProfile: owner create, displayName/photoUrl update, privilege escalation & future timestamp rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice K.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable email mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "hacked@example.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject role escalation fields
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      email: "bob@example.com",
      displayName: "Bob",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// ---------------- Preferences ----------------

test("Preferences: Kotlin-mirrored create, update, and invalid enum rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const prefRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("preferences")
    .doc("app");

  await assertSucceeds(
    prefRef.set({
      userId: ALICE_UID,
      themeMode: "dark",
      languageCode: "en",
      currencyCode: "INR",
      currencySymbol: "₹",
      notifications: {
        budgetAlerts: true,
        monthlySummary: true,
        savingsReminders: true,
        unusualSpending: true,
        dailyReminder: true,
      },
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    prefRef.update({
      themeMode: "light",
      languageCode: "hi",
      currencyCode: "USD",
      currencySymbol: "$",
      notifications: {
        budgetAlerts: false,
        monthlySummary: true,
        savingsReminders: true,
        unusualSpending: false,
        dailyReminder: true,
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject unsupported languageCode
  await assertFails(
    prefRef.update({
      languageCode: "fr",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// ---------------- Transactions ----------------

test("Transactions: create, orderBy query, partial update, @DocumentId id rejection, and bounds check", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const txCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions");

  // Create expense with paymentMethod (no @DocumentId "id")
  await assertSucceeds(
    txCol.doc("tx_1").set({
      userId: ALICE_UID,
      type: "expense",
      category: "Food",
      amount: 450.5,
      notes: "Dinner with friends",
      paymentMethod: "UPI",
      timestamp: created,
      monthKey: "2026-12",
      dayKey: "2026-12-16",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create income omitting optional paymentMethod
  await assertSucceeds(
    txCol.doc("tx_2").set({
      userId: ALICE_UID,
      type: "income",
      category: "Salary",
      amount: 85000,
      notes: "",
      timestamp: created,
      monthKey: "2026-12",
      dayKey: "2026-12-16",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mirror Kotlin observeTransactions orderBy query
  await assertSucceeds(txCol.orderBy("timestamp", "desc").get());

  // Partial update on tx_1
  await assertSucceeds(
    txCol.doc("tx_1").update({
      type: "expense",
      category: "Shopping",
      amount: 999,
      notes: "Updated note",
      paymentMethod: "Credit Card",
      timestamp: created,
      monthKey: "2026-12",
      dayKey: "2026-12-16",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId "id" key on create
  await assertFails(
    txCol.doc("tx_bad_id").set({
      id: "tx_bad_id",
      userId: ALICE_UID,
      type: "expense",
      category: "Food",
      amount: 100,
      notes: "",
      timestamp: created,
      monthKey: "2026-12",
      dayKey: "2026-12-16",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject non-positive amount
  await assertFails(
    txCol.doc("tx_zero").set({
      userId: ALICE_UID,
      type: "expense",
      category: "Food",
      amount: 0,
      notes: "",
      timestamp: created,
      monthKey: "2026-12",
      dayKey: "2026-12-16",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject createdAt tampering
  await assertFails(
    txCol.doc("tx_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(txCol.doc("tx_2").delete());
});

// ---------------- Budgets ----------------

test("Budgets: create, update, and invalid limit rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const budgetRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("budgets")
    .doc("2026-12");

  await assertSucceeds(
    budgetRef.set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      monthlyLimit: 25000,
      categoryLimits: { Food: 6000, Travel: 4000 },
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    budgetRef.update({
      monthKey: "2026-12",
      monthlyLimit: 30000,
      categoryLimits: { Food: 7000 },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    budgetRef.update({
      monthKey: "2026-12",
      monthlyLimit: -100,
      categoryLimits: {},
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// ---------------- Savings Goals ----------------

test("SavingsGoals: create, orderBy query, contribution partial update, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const target = new Date(Date.now() + 30 * 86400 * 1000);
  const goalsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("savings_goals");

  await assertSucceeds(
    goalsCol.doc("goal_1").set({
      userId: ALICE_UID,
      title: "Emergency Fund",
      targetAmount: 100000,
      savedAmount: 25000,
      targetDate: target,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(goalsCol.orderBy("targetDate", "asc").get());

  // Mirror addGoalContribution partial update
  await assertSucceeds(
    goalsCol.doc("goal_1").update({
      savedAmount: 100000,
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative savedAmount
  await assertFails(
    goalsCol.doc("goal_1").update({
      savedAmount: -10,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(goalsCol.doc("goal_1").delete());
});

// ---------------- Notifications ----------------

test("Notifications: create, orderBy query, mark read partial update, reject body tamper on update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const notifCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("notifications");

  await assertSucceeds(
    notifCol.doc("notif_1").set({
      userId: ALICE_UID,
      category: "budget_alert",
      title: "80% Monthly Budget Reached",
      body: "You have spent ₹20,000 of your ₹25,000 budget.",
      read: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(notifCol.orderBy("createdAt", "desc").get());

  await assertSucceeds(
    notifCol.doc("notif_1").update({
      read: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Only read & updatedAt may change on notifications
  await assertFails(
    notifCol.doc("notif_1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(notifCol.doc("notif_1").delete());
});
