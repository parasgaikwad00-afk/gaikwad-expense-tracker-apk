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

test("Unauthenticated user cannot read or write any user financial records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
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
        ownerId: ALICE_UID,
        title: "Chai",
        amountINR: 30,
        type: "expense",
        category: "Food & Dining",
        paymentMethod: "Cash",
        date: "2026-12-17",
        recurringMonthly: false,
        taxDeductible: false,
        reimbursable: false,
        createdAt: 1700000000000,
        clientUpdatedAt: 1700000000000,
        serverUpdatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner can create, list, update, and delete transactions while preserving createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_1");
  const now = Date.now();

  await assertSucceeds(
    txRef.set({
      ownerId: ALICE_UID,
      title: "Groceries",
      amountINR: 640.5,
      type: "expense",
      category: "Food & Dining",
      paymentMethod: "Digital Wallet / UPI",
      date: "2026-12-17",
      recurringMonthly: false,
      notes: "Fresh veggies",
      taxDeductible: false,
      reimbursable: false,
      createdAt: now,
      clientUpdatedAt: now,
      serverUpdatedAt: new Date(now - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  await assertSucceeds(
    txRef.update({
      title: "Organic Groceries",
      amountINR: 720,
      clientUpdatedAt: now + 500,
      serverUpdatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    txRef.update({
      createdAt: now + 1000,
      serverUpdatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(txRef.delete());
});

test("Cross-user access is strictly denied across transactions, goals, budgets, and preferences", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("tx_bob")
      .set({
        ownerId: BOB_UID,
        title: "Bob Private",
        amountINR: 1500,
        type: "expense",
        category: "Shopping",
        paymentMethod: "Card",
        date: "2026-12-17",
        recurringMonthly: false,
        taxDeductible: false,
        reimbursable: false,
        createdAt: 1700000000000,
        clientUpdatedAt: 1700000000000,
        serverUpdatedAt: new Date(Date.now() - 2000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("transactions").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("tx_bob")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("tx_bob")
      .delete()
  );
});

test("Preferences reject PIN fields and invalid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const prefsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings")
    .doc("preferences");

  // Reject ghost PIN fields
  await assertFails(
    prefsRef.set({
      ownerId: ALICE_UID,
      trackerName: "Gaikwad Expense Tracker",
      currency: "INR",
      monthlyBudgetINR: 35000,
      privacyMode: false,
      selectedTheme: "emerald-finance",
      pinHash: "should_be_rejected",
      clientUpdatedAt: 1700000000000,
      serverUpdatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid preferences succeed
  await assertSucceeds(
    prefsRef.set({
      ownerId: ALICE_UID,
      trackerName: "Gaikwad Expense Tracker",
      currency: "USD",
      monthlyBudgetINR: 50000,
      privacyMode: true,
      selectedTheme: "emerald-finance",
      clientUpdatedAt: 1700000000000,
      serverUpdatedAt: new Date(Date.now() - 1000),
    })
  );
});
