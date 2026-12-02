const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1").set({
      userId: ALICE_UID,
      name: "Bank",
      accountType: "BANK",
      openingBalanceMinor: 0,
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("User profile: create, partial update, immutable guards, ghost field rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // Valid create
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      currencyCode: "INR",
      darkModePreference: "SYSTEM",
      budgetAlertsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      currencyCode: "USD",
      darkModePreference: "DARK",
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user isolation
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
});

test("Accounts & Transactions: relational existsAfter, transfers, refunds, and cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // Create two accounts
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bank").set({
      userId: ALICE_UID,
      name: "HDFC Savings",
      accountType: "BANK",
      openingBalanceMinor: 500000,
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_upi").set({
      userId: ALICE_UID,
      name: "UPI Wallet",
      accountType: "UPI",
      openingBalanceMinor: 100000,
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid expense
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountMinor: 45000,
      category: "Groceries",
      title: "Fresh Market",
      notes: "Weekly produce",
      occurredOn: "2026-11-15",
      monthKey: "2026-11",
      accountId: "acc_bank",
      toAccountId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid transfer between owned accounts
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_2").set({
      userId: ALICE_UID,
      txType: "TRANSFER",
      amountMinor: 20000,
      category: "Transfer",
      title: "Top up UPI",
      notes: "",
      occurredOn: "2026-11-16",
      monthKey: "2026-11",
      accountId: "acc_bank",
      toAccountId: "acc_upi",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject transfer to same account
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad_self").set({
      userId: ALICE_UID,
      txType: "TRANSFER",
      amountMinor: 10000,
      category: "Transfer",
      title: "Self Transfer",
      notes: "",
      occurredOn: "2026-11-16",
      monthKey: "2026-11",
      accountId: "acc_bank",
      toAccountId: "acc_bank",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject orphaned account reference
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_orphan").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountMinor: 1000,
      category: "Dining",
      title: "Coffee",
      notes: "",
      occurredOn: "2026-11-16",
      monthKey: "2026-11",
      accountId: "acc_nonexistent",
      toAccountId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject mismatched monthKey vs occurredOn
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad_month").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountMinor: 1000,
      category: "Dining",
      title: "Spoofed Month",
      notes: "",
      occurredOn: "2026-11-16",
      monthKey: "2026-10",
      accountId: "acc_bank",
      toAccountId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp & redundant @DocumentId `id` field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_future").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountMinor: 1000,
      category: "Dining",
      title: "Future Tx",
      notes: "",
      occurredOn: "2026-11-16",
      monthKey: "2026-11",
      accountId: "acc_bank",
      toAccountId: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_with_id").set({
      id: "tx_with_id",
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountMinor: 1000,
      category: "Dining",
      title: "Extra ID",
      notes: "",
      occurredOn: "2026-11-16",
      monthKey: "2026-11",
      accountId: "acc_bank",
      toAccountId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid list queries mirroring Kotlin repository
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Cross-user list and read denial
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete()
  );
});

test("Budgets & Recurring Rules: create, update, list, and validation bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1").set({
      userId: ALICE_UID,
      name: "Main Bank",
      accountType: "BANK",
      openingBalanceMinor: 0,
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid budget
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-11_Groceries").set({
      userId: ALICE_UID,
      category: "Groceries",
      monthKey: "2026-11",
      limitMinor: 800000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject zero or negative budget limit
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-11_Dining").set({
      userId: ALICE_UID,
      category: "Dining",
      monthKey: "2026-11",
      limitMinor: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid recurring rule
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("recurring").doc("rec_rent").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountMinor: 2200000,
      category: "Housing",
      title: "Apartment Rent",
      accountId: "acc_1",
      dayOfMonth: 2,
      lastAppliedMonth: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial update marking applied month
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("recurring").doc("rec_rent").update({
      lastAppliedMonth: "2026-11",
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid dayOfMonth (> 28)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("recurring").doc("rec_bad").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountMinor: 50000,
      category: "Utilities",
      title: "Bad Day",
      accountId: "acc_1",
      dayOfMonth: 31,
      lastAppliedMonth: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid list queries
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("budgets").get()
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("recurring").get()
  );
});

test("AI Usage Daily Quota: strict 15/day monotonic enforcement, no decrement, no delete", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(20000);
  const usageRef = alice.collection("users").doc(ALICE_UID).collection("aiUsage").doc("2026-11-30");

  // Reject creating with count != 1
  await assertFails(
    usageRef.set({
      userId: ALICE_UID,
      dateKey: "2026-11-30",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid initial create at count = 1
  await assertSucceeds(
    usageRef.set({
      userId: ALICE_UID,
      dateKey: "2026-11-30",
      messageCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid monotonic increments up to 15
  for (let next = 2; next <= 15; next++) {
    await assertSucceeds(
      usageRef.update({
        messageCount: next,
        updatedAt: pastDate(1000),
      })
    );
  }

  // Reject 16th message (exceeds daily limit)
  await assertFails(
    usageRef.update({
      messageCount: 16,
      updatedAt: pastDate(500),
    })
  );

  // Reject resetting count back to 1
  await assertFails(
    usageRef.update({
      messageCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Reject deleting daily quota doc to bypass limit
  await assertFails(usageRef.delete());

  // Cross-user isolation
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("aiUsage").doc("2026-11-30").get()
  );
});

test("Savings Goals & Quick Templates: CRUD, bounds validation, and account integrity", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_main").set({
      userId: ALICE_UID,
      name: "Primary Bank",
      accountType: "BANK",
      openingBalanceMinor: 100000,
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid goal create & contribution update
  const goalRef = alice.collection("users").doc(ALICE_UID).collection("goals").doc("goal_ef");
  await assertSucceeds(
    goalRef.set({
      userId: ALICE_UID,
      name: "Emergency Fund",
      category: "Safety",
      targetMinor: 10000000,
      savedMinor: 2500000,
      targetDate: "2027-06-30",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    goalRef.update({
      savedMinor: 3000000,
      updatedAt: pastDate(1000),
    })
  );

  // Reject negative savedMinor
  await assertFails(
    goalRef.update({
      savedMinor: -100,
      updatedAt: pastDate(500),
    })
  );

  // Valid quick-add template referencing owned account
  const tplRef = alice.collection("users").doc(ALICE_UID).collection("templates").doc("tpl_coffee");
  await assertSucceeds(
    tplRef.set({
      userId: ALICE_UID,
      label: "Morning Coffee",
      txType: "EXPENSE",
      amountMinor: 15000,
      category: "Dining",
      title: "Cafe Coffee",
      accountId: "acc_main",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject template referencing non-existent account
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("templates").doc("tpl_bad").set({
      userId: ALICE_UID,
      label: "Orphan",
      txType: "EXPENSE",
      amountMinor: 5000,
      category: "Dining",
      title: "Bad",
      accountId: "acc_missing",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid list queries + cross-user denial
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("goals").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("templates").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("goals").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("templates").get());
});

test("Rewards Wallet & AI Bonus Credits: +1 per ad, 20/day cap, redemption, and bonus AI unlock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(20000);
  const walletRef = alice.collection("users").doc(ALICE_UID).collection("rewards").doc("wallet");
  const usageRef = alice.collection("users").doc(ALICE_UID).collection("aiUsage").doc("2026-11-30");

  // Reject minting 10 credits on create
  await assertFails(
    walletRef.set({
      userId: ALICE_UID,
      creditsBalance: 10,
      adsWatchedToday: 1,
      lastWatchDate: "2026-11-30",
      totalAdsWatched: 1,
      proPassUntilMillis: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid initial ad watch (+1 credit)
  await assertSucceeds(
    walletRef.set({
      userId: ALICE_UID,
      creditsBalance: 1,
      adsWatchedToday: 1,
      lastWatchDate: "2026-11-30",
      totalAdsWatched: 1,
      proPassUntilMillis: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Watch 19 more ads today (up to 20/day cap)
  for (let i = 2; i <= 20; i++) {
    await assertSucceeds(
      walletRef.update({
        creditsBalance: i,
        adsWatchedToday: i,
        lastWatchDate: "2026-11-30",
        totalAdsWatched: i,
        updatedAt: pastDate(1000),
      })
    );
  }

  // Reject 21st ad on the same day
  await assertFails(
    walletRef.update({
      creditsBalance: 21,
      adsWatchedToday: 21,
      lastWatchDate: "2026-11-30",
      totalAdsWatched: 21,
      updatedAt: pastDate(500),
    })
  );

  // Valid redemption of 5 credits for 24h Pro Pass + bonus AI limit
  await assertSucceeds(
    walletRef.update({
      creditsBalance: 15,
      proPassUntilMillis: Date.now() + 86400000,
      updatedAt: pastDate(500),
    })
  );

  // Create AI usage doc with redeemed bonusLimit (before sending first message today)
  await assertSucceeds(
    usageRef.set({
      userId: ALICE_UID,
      dateKey: "2026-11-30",
      messageCount: 0,
      bonusLimit: 10,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Can now increment messageCount beyond 15 up to 25 (15 base + 10 bonus)
  for (let c = 1; c <= 16; c++) {
    await assertSucceeds(
      usageRef.update({
        messageCount: c,
        updatedAt: pastDate(400),
      })
    );
  }

  // Cross-user isolation on rewards wallet
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("rewards").doc("wallet").get()
  );
});

test("Udhaar Khata, Split Groups/Expenses, and Append-Only Security Audit Events", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(15000);

  // 1. Valid Khata entry & partial settlement
  const khataRef = alice.collection("users").doc(ALICE_UID).collection("khata").doc("kh_1");
  await assertSucceeds(
    khataRef.set({
      userId: ALICE_UID,
      partyName: "Rohan Verma",
      phoneLabel: "+91 98765 43210",
      direction: "LENT",
      bookScope: "BUSINESS",
      amountMinor: 500000,
      settledMinor: 0,
      status: "OPEN",
      dueDate: "2026-12-20",
      notes: "Invoice advance",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    khataRef.update({
      settledMinor: 200000,
      status: "PARTIAL",
      updatedAt: pastDate(1000),
    })
  );
  // Reject over-settlement (settledMinor > amountMinor)
  await assertFails(
    khataRef.update({
      settledMinor: 600000,
      status: "SETTLED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("khata").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("khata").get());

  // 2. Valid Split Group & Split Expense with relational existsAfter check
  const groupRef = alice.collection("users").doc(ALICE_UID).collection("splitGroups").doc("grp_goa");
  await assertSucceeds(
    groupRef.set({
      userId: ALICE_UID,
      name: "Goa Trip 2026",
      category: "Trip",
      members: ["You", "Rohan", "Priya"],
      settled: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  const expRef = alice.collection("users").doc(ALICE_UID).collection("splitExpenses").doc("exp_1");
  await assertSucceeds(
    expRef.set({
      userId: ALICE_UID,
      groupId: "grp_goa",
      title: "Beach Villa Stay",
      amountMinor: 900000,
      paidBy: "You",
      participants: ["You", "Rohan", "Priya"],
      occurredOn: "2026-12-01",
      notes: "2 nights",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Reject orphan expense referencing missing group
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("splitExpenses").doc("exp_orphan").set({
      userId: ALICE_UID,
      groupId: "grp_missing",
      title: "Orphan Dinner",
      amountMinor: 100000,
      paidBy: "You",
      participants: ["You", "Rohan"],
      occurredOn: "2026-12-01",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("splitGroups").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("splitExpenses").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("splitGroups").get());

  // 3. Append-Only Security Audit Events (create + list succeed, update & delete strictly denied)
  const secRef = alice.collection("users").doc(ALICE_UID).collection("securityEvents").doc("sec_1");
  await assertSucceeds(
    secRef.set({
      userId: ALICE_UID,
      eventType: "LOCK_ENABLED",
      severity: "INFO",
      summary: "Biometric vault lock enabled via Android Keystore",
      deviceModel: "Pixel 9",
      createdAt: ts,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("securityEvents").get());
  await assertFails(secRef.update({ summary: "Tampered audit log" }));
  await assertFails(secRef.delete());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("securityEvents").get());

  // 4. Daily Check-In Streak & AI Tool Counter on Rewards Wallet
  const walletRef = alice.collection("users").doc(ALICE_UID).collection("rewards").doc("wallet");
  await assertSucceeds(
    walletRef.set({
      userId: ALICE_UID,
      creditsBalance: 0,
      adsWatchedToday: 0,
      lastWatchDate: "",
      totalAdsWatched: 0,
      proPassUntilMillis: 0,
      streakDays: 1,
      lastCheckInDate: "2026-12-01",
      aiToolsUsedToday: 0,
      lastAiToolDate: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Reject double check-in on the same day
  await assertFails(
    walletRef.update({
      streakDays: 2,
      lastCheckInDate: "2026-12-01",
      updatedAt: pastDate(500),
    })
  );
  // Allow AI tool counter increment without minting credits
  await assertSucceeds(
    walletRef.update({
      aiToolsUsedToday: 1,
      lastAiToolDate: "2026-12-01",
      updatedAt: pastDate(500),
    })
  );
});



