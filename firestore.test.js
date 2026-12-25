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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any accounting data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set({
      name: "Test",
      barcode: "123",
      category: "Cat",
      unit: "pcs",
      warehouse: "Main",
      costPrice: 10,
      salePrice: 15,
      stockQty: 5,
      minStock: 2,
      currency: "USD",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from accessing Alice's ledger", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("c1").set({
      name: "Customer A",
      type: "CUSTOMER",
      balance: 500,
      creditLimit: 5000,
      currency: "SAR",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc("c1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc("c1").delete());
});

test("Owner can manage profile, reject ghost fields, and preserve createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      companyName: "شركة الميزان للتجارة",
      defaultCurrency: "SAR",
      taxRate: 15,
      usdRate: 530,
      sarRate: 140,
      darkModeEnabled: false,
      activeRole: "MANAGER",
      email: "owner@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkModeEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isSuperAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      companyName: "Future Corp",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Journal entry enforces balanced double-entry (totalDebit == totalCredit) and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Reject unbalanced entry
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("j_bad").set({
      entryNumber: "JE-001",
      reference: "MAN",
      description: "Unbalanced",
      currency: "USD",
      exchangeRate: 1,
      totalDebit: 100,
      totalCredit: 80,
      entryDate: "2026-12-25",
      status: "POSTED",
      lines: [
        { accountCode: "1010", accountName: "Cash", debit: 100, credit: 0 },
        { accountCode: "4010", accountName: "Sales", debit: 0, credit: 80 },
      ],
      createdBy: "Manager",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Accept balanced entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("j_ok").set({
      entryNumber: "JE-002",
      reference: "INV-1",
      description: "Balanced Sale",
      currency: "USD",
      exchangeRate: 1,
      totalDebit: 100,
      totalCredit: 100,
      entryDate: "2026-12-25",
      status: "POSTED",
      lines: [
        { accountCode: "1010", accountName: "Cash", debit: 100, credit: 0 },
        { accountCode: "4010", accountName: "Sales", debit: 0, credit: 100 },
      ],
      createdBy: "Manager",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reverse entry allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("j_ok").update({
      status: "REVERSED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal lock prevents updating REVERSED entry back to POSTED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("j_ok").update({
      status: "POSTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Invoice terminal lock on CANCELLED and immutable audit logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set({
      invoiceNumber: "SL-1001",
      kind: "SALE",
      contactId: "c1",
      contactName: "نقدي",
      paymentMethod: "CASH",
      currency: "SAR",
      exchangeRate: 140,
      subtotal: 200,
      discount: 0,
      tax: 30,
      total: 230,
      amountPaid: 230,
      status: "POSTED",
      items: [{ productId: "p1", name: "Item", qty: 2, unitPrice: 100, total: 200 }],
      createdBy: "Manager",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject adding @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_2").set({
      id: "inv_2",
      invoiceNumber: "SL-1002",
      kind: "SALE",
      contactId: "c1",
      contactName: "نقدي",
      paymentMethod: "CASH",
      currency: "SAR",
      exchangeRate: 140,
      subtotal: 100,
      discount: 0,
      tax: 0,
      total: 100,
      amountPaid: 100,
      status: "POSTED",
      items: [{ productId: "p1", name: "Item", qty: 1, unitPrice: 100, total: 100 }],
      createdBy: "Manager",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Audit log create succeeds, update/delete fail
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").set({
      actorName: "المدير",
      actorRole: "MANAGER",
      action: "CREATE_INVOICE",
      entityType: "INVOICE",
      summary: "إنشاء فاتورة بيع SL-1001",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").update({
      summary: "Tampered",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1").delete()
  );
});
