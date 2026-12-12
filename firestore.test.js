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

test("Unauthenticated user: denied read and write across all finance collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/financeAccounts`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/financeBudgets`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/financeTransactions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/financeRecurring`).get());

  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/financeAccounts/acc_1`).set({
      name: "Cash",
      accountType: "CASH",
      balanceCents: 10000,
      archived: false,
      clientUpdatedAt: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's finance docs", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/financeAccounts/acc_1`).set({
      name: "Alice Bank",
      accountType: "BANK",
      balanceCents: 250000,
      archived: false,
      clientUpdatedAt: 1700000000000,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/financeAccounts/acc_1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/financeAccounts`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/financeAccounts/acc_1`).update({
      balanceCents: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/financeAccounts/acc_1`).delete());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/financeBudgets/2026-12`).set({
      monthlyIncomeCents: 100000,
      needsPercent: 50,
      wantsPercent: 30,
      savingsPercent: 20,
      clientUpdatedAt: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("FinanceAccount: Kotlin-mirrored create, partial update, list, delete, and schema/ghost-field rejections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeAccounts/acc_cash`).set({
      name: "Cash Wallet",
      accountType: "CASH",
      balanceCents: 50000,
      archived: false,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List subcollection succeeds even with empty or populated docs
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/financeAccounts`).get());

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeAccounts/acc_cash`).update({
      balanceCents: 65000,
      clientUpdatedAt: 1700000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/financeAccounts/acc_cash`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost 'id' field (@DocumentId guard)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/financeAccounts/acc_ghost`).set({
      id: "acc_ghost",
      name: "Ghost",
      accountType: "CASH",
      balanceCents: 0,
      archived: false,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp poisoning
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/financeAccounts/acc_future`).set({
      name: "Future",
      accountType: "CASH",
      balanceCents: 100,
      archived: false,
      clientUpdatedAt: 1700000000000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/financeAccounts/acc_cash`).delete());
});

test("FinanceBudget: 50/30/20 sum=100 invariant and update validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeBudgets/2026-12`).set({
      monthlyIncomeCents: 1500000,
      needsPercent: 50,
      wantsPercent: 30,
      savingsPercent: 20,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeBudgets/2026-12`).update({
      needsPercent: 55,
      wantsPercent: 25,
      savingsPercent: 20,
      clientUpdatedAt: 1700000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Sum != 100 must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/financeBudgets/2026-12`).update({
      needsPercent: 60,
      wantsPercent: 30,
      savingsPercent: 20,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("FinanceTransaction & FinanceRecurringRule: optional fields, enums, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Transaction without optional fields (filtered out just like Kotlin .filterValues { it != null })
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeTransactions/tx_1`).set({
      amountCents: 25000,
      dateMillis: 1700000000000,
      txType: "EXPENSE",
      category: "Groceries",
      bucket: "NEEDS",
      accountSyncId: "acc_cash",
      notes: "Weekly market",
      hasReceipt: true,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Transfer transaction with toAccountSyncId
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeTransactions/tx_2`).set({
      amountCents: 100000,
      dateMillis: 1700000000000,
      txType: "TRANSFER",
      category: "Savings Transfer",
      bucket: "SAVINGS",
      accountSyncId: "acc_bank",
      toAccountSyncId: "acc_savings",
      notes: "",
      hasReceipt: false,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid negative/zero amount must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/financeTransactions/tx_bad`).set({
      amountCents: 0,
      dateMillis: 1700000000000,
      txType: "EXPENSE",
      category: "Groceries",
      bucket: "NEEDS",
      accountSyncId: "acc_cash",
      notes: "",
      hasReceipt: false,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Recurring rule create & partial update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeRecurring/rec_1`).set({
      title: "Apartment Rent",
      amountCents: 450000,
      txType: "EXPENSE",
      category: "Rent & Housing",
      bucket: "NEEDS",
      accountSyncId: "acc_bank",
      frequency: "MONTHLY",
      nextDueDateMillis: 1701388800000,
      active: true,
      notes: "Due 1st of month",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/financeRecurring/rec_1`).update({
      nextDueDateMillis: 1704067200000,
      lastGeneratedMillis: 1701388800000,
      clientUpdatedAt: 1701388800000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
