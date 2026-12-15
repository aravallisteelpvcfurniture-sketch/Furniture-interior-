const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "owner_aravalli_01";
const BOB_UID = "other_shop_02";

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

const pastDate = () => new Date(Date.now() - 2000);
const futureDate = () => new Date(Date.now() + 120000);

test("Unauthenticated users cannot read or write any shop collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/customers`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/sales`).get());
  await assertFails(
    db.collection(`users/${ALICE_UID}/customers`).doc("cust_1").set({
      userId: ALICE_UID,
      name: "Test",
      phone: "9876543210",
      address: "Modasa",
      notes: "",
      openingBalance: 0,
      createdAtMillis: Date.now() - 2000,
      updatedAtMillis: Date.now() - 2000,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's shop data", async () => {
  const nowMs = Date.now() - 5000;
  const created = pastDate();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection(`users/${ALICE_UID}/customers`).doc("cust_1").set({
      userId: ALICE_UID,
      name: "Ramesh Patel",
      phone: "9898012345",
      address: "Modasa, Gujarat",
      notes: "",
      openingBalance: 1500,
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/customers`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").update({
      name: "Hijacked",
      updatedAt: pastDate(),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/customers`).doc("cust_1").delete());
});

test("Owner CRUD & anti-shadow-update checks on customers, sales, and payments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate();
  const nowMs = Date.now() - 5000;

  // Empty subcollection list succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/customers`).get());

  // Valid Customer create
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_101").set({
      userId: ALICE_UID,
      name: "Maheshbhai Shah",
      phone: "9825011223",
      address: "Shamlaji Road, Modasa",
      notes: "PVC Kitchen client",
      openingBalance: 0,
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shadow field injection fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_102").set({
      userId: ALICE_UID,
      id: "cust_102",
      name: "Bad Payload",
      phone: "",
      address: "",
      notes: "",
      openingBalance: 0,
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Customer update preserving createdAt
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_101").update({
      phone: "9825099887",
      updatedAtMillis: Date.now() - 1000,
      updatedAt: pastDate(),
    })
  );

  // Tampering createdAt fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_101").update({
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Tampering future timestamp fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/customers`).doc("cust_101").update({
      name: "Future Edit",
      updatedAt: futureDate(),
    })
  );

  // Valid Sale create & update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sales`).doc("sale_201").set({
      userId: ALICE_UID,
      invoiceNumber: "AX-1001",
      customerId: "cust_101",
      customerName: "Maheshbhai Shah",
      customerPhone: "9825099887",
      saleDateMillis: nowMs,
      items: [{ name: "PVC Modular Kitchen", qty: 1, unit: "Set", rate: 45000, total: 45000 }],
      subtotal: 45000,
      discount: 1000,
      gstPercent: 18,
      gstAmount: 7920,
      totalAmount: 51920,
      paidAmount: 20000,
      dueAmount: 31920,
      paymentMode: "UPI",
      notes: "1st installment received",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid Payment create
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_init_sale_201").set({
      userId: ALICE_UID,
      customerId: "cust_101",
      customerName: "Maheshbhai Shah",
      saleId: "sale_201",
      amount: 20000,
      type: "RECEIVED",
      mode: "UPI",
      dateMillis: nowMs,
      note: "Initial bill payment",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid negative payment fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_bad").set({
      userId: ALICE_UID,
      customerId: "cust_101",
      customerName: "Maheshbhai Shah",
      saleId: "",
      amount: -500,
      type: "RECEIVED",
      mode: "CASH",
      dateMillis: nowMs,
      note: "",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner CRUD succeeds on expenses, staff, attendance, carpenter, measurements, catalog, estimates, and settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate();
  const nowMs = Date.now() - 4000;

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/shop_settings`).doc("profile").set({
      userId: ALICE_UID,
      shopName: "Aravalli Steel PVC Furniture",
      shopLocation: "Modasa, Gujarat",
      shopPhone: "9876543210",
      gstNumber: "24AAAAA0000A1Z5",
      ownerName: "Owner",
      ownerPinHash: "1234",
      staffEnabled: true,
      language: "hi",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      title: "18mm PVC Foam Sheets",
      entryType: "PURCHASE",
      category: "PVC Sheet",
      vendorName: "Gujarat PVC Distributors",
      amount: 18500,
      paymentMode: "BANK",
      dateMillis: nowMs,
      note: "20 sheets",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/staff`).doc("staff_1").set({
      userId: ALICE_UID,
      name: "Suresh Mistri",
      phone: "9900112233",
      role: "Fitter",
      dailyWage: 750,
      monthlySalary: 22500,
      active: true,
      joinedDateMillis: nowMs,
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("att_staff_1_2026-12-15").set({
      userId: ALICE_UID,
      staffId: "staff_1",
      staffName: "Suresh Mistri",
      dateKey: "2026-12-15",
      status: "PRESENT",
      overtimeHours: 2,
      advancePaid: 200,
      note: "Site work",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/carpenter_works`).doc("carp_1").set({
      userId: ALICE_UID,
      carpenterName: "Kantilal Carpenter",
      phone: "9898112233",
      customerName: "Maheshbhai Shah",
      workDescription: "Wardrobe Fitting",
      workType: "SQFT",
      quantityOrSqft: 85,
      rate: 160,
      totalAmount: 13600,
      paidAmount: 5000,
      dateMillis: nowMs,
      status: "IN_PROGRESS",
      note: "",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/measurements`).doc("meas_1").set({
      userId: ALICE_UID,
      category: "STEEL_RAILING",
      customerName: "Jignesh Patel",
      customerPhone: "9824012345",
      siteLocation: "Meghraj Road, Modasa",
      materialSpec: "SS 304 Round Pipe + 12mm Glass",
      lengthFt: 32,
      heightFt: 3.5,
      quantity: 1,
      totalAreaOrRft: 32,
      rate: 950,
      extraCharges: 1500,
      totalAmount: 31900,
      dateMillis: nowMs,
      notes: "2nd Floor Balcony",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/catalog_items`).doc("cat_1").set({
      userId: ALICE_UID,
      name: "Waterproof PVC Modular Kitchen",
      category: "PVC Kitchen",
      finish: "Walnut & Gloss Ivory",
      dimensions: "10ft x 8ft",
      pricePerUnit: 1350,
      unit: "Sq.Ft",
      imageKey: "kitchen",
      description: "Termite-proof 18mm PVC foam board modular kitchen",
      inStock: true,
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/interior_estimates`).doc("est_1").set({
      userId: ALICE_UID,
      estimateNumber: "EST-1001",
      customerName: "Kiran Patel",
      customerPhone: "9879012345",
      projectType: "MODULAR_KITCHEN",
      layoutType: "L-Shape",
      materialGrade: "18mm Waterproof PVC",
      items: [{ name: "Lower Cabinet", areaSqft: 45, rate: 1350, total: 60750 }],
      subtotal: 60750,
      discount: 2000,
      gstPercent: 18,
      totalAmount: 69325,
      dateMillis: nowMs,
      status: "DRAFT",
      notes: "Soft close hinges included",
      createdAtMillis: nowMs,
      updatedAtMillis: nowMs,
      createdAt: created,
      updatedAt: created,
    })
  );
});
