const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_gauraj_1";
const ADMIN_EMAIL = "yadavkundanyadav81@gmail.com";
const OTHER_VERIFIED_EMAIL = "intruder@gmail.com";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureTime() {
  return new Date(Date.now() + 60000);
}

function validCustomer() {
  return {
    name: "Rahul Sharma",
    phone: "9876543210",
    house: "Ward 4, Station Road",
    city: "Patna",
    pincode: "800001",
  };
}

function adminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function spoofedAdminDb() {
  return testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function nonOwnerGmailDb() {
  return testEnv
    .authenticatedContext("other_verified_uid", {
      email: OTHER_VERIFIED_EMAIL,
      email_verified: true,
    })
    .firestore();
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

// --- 1. UNAUTHENTICATED ACCESS DENIAL ---

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("store_settings").doc("default").get());
  await assertFails(
    unauthDb.collection("categories").where("active", "==", true).get()
  );
  await assertFails(
    unauthDb.collection("products").where("active", "==", true).get()
  );
  await assertFails(
    unauthDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );
});

// --- 2. USER DELIVERY PROFILE PII ISOLATION ---

test("Customer can create, read, and update own delivery profile; cannot access others", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      ...validCustomer(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      city: "Gaya",
      updatedAt: pastTime(1000),
    })
  );

  // Reject cross-user PII read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      city: "Hijacked",
      updatedAt: pastTime(500),
    })
  );
  // Reject listing users collection
  await assertFails(aliceDb.collection("users").get());
  // Reject ghost field shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastTime(500),
    })
  );
  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(100),
      updatedAt: pastTime(100),
    })
  );
});

// --- 3. STORE SETTINGS, CATEGORIES, PRODUCTS & EMAIL SPOOFING ---

test("Admin manages store_settings, categories, and products; customers can only read active catalog", async () => {
  const aDb = adminDb();
  const spoofDb = spoofedAdminDb();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime(10000);

  // Store settings create & update by verified admin
  await assertSucceeds(
    aDb.collection("store_settings").doc("default").set({
      brandName: "GSP MART",
      deliveryFee: 30,
      primaryColorHex: "#F59E0B",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("store_settings").doc("default").update({
      deliveryFee: 25,
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("store_settings").doc("default").get());
  await assertFails(
    aliceDb.collection("store_settings").doc("default").update({
      deliveryFee: 0,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    spoofDb.collection("store_settings").doc("default").update({
      deliveryFee: 0,
      updatedAt: pastTime(500),
    })
  );

  // Category create by verified admin; denied for customer and spoofed email
  await assertSucceeds(
    aDb.collection("categories").doc("cat_rice").set({
      name: "Rice & Atta",
      icon: "🌾",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("categories").doc("cat_bad").set({
      name: "Fake",
      icon: "X",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    spoofDb.collection("categories").doc("cat_spoof").set({
      name: "Spoof",
      icon: "X",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Product create & price update by verified admin (no @DocumentId `id` key)
  await assertSucceeds(
    aDb.collection("products").doc("prod_atta").set({
      name: "Aashirvaad Shudh Chakki Atta (10kg)",
      category: "Rice & Atta",
      price: 465,
      discount: 15,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("products").doc("prod_atta").update({
      price: 450,
      updatedAt: pastTime(1000),
    })
  );

  // Reject product with `@DocumentId` id field or future timestamp
  await assertFails(
    aDb.collection("products").doc("prod_with_id").set({
      id: "prod_with_id",
      name: "Bad Product",
      category: "Rice & Atta",
      price: 100,
      discount: 0,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aDb.collection("products").doc("prod_future").set({
      name: "Future Product",
      category: "Rice & Atta",
      price: 100,
      discount: 0,
      active: true,
      createdAt: futureTime(),
      updatedAt: futureTime(),
    })
  );

  // Query alignment: filtered active == true succeeds, unfiltered fails
  await assertSucceeds(
    aliceDb.collection("categories").where("active", "==", true).get()
  );
  await assertFails(aliceDb.collection("categories").get());
  await assertSucceeds(
    aliceDb.collection("products").where("active", "==", true).get()
  );
  await assertFails(aliceDb.collection("products").get());
});

// --- 4. ORDERS PII ISOLATION, LIFECYCLE & ADMIN MANAGEMENT ---

test("Customer places own Pending order; PII isolated; admin lists and updates status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aDb = adminDb();
  const ts = pastTime(10000);

  // Alice creates valid Pending order (mirrors Kotlin OrderRepository.placeOrder)
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_4821").set({
      userId: ALICE_UID,
      orderCode: "4821",
      customer: validCustomer(),
      items: "Aashirvaad Shudh Chakki Atta (10kg) (x1)",
      total: 425,
      status: "Pending",
      date: "2026-12-03",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject forging another user's order or creating pre-Delivered order
  await assertFails(
    aliceDb.collection("orders").doc("ord_spoof").set({
      userId: BOB_UID,
      orderCode: "4822",
      customer: validCustomer(),
      items: "Ghee (x1)",
      total: 645,
      status: "Pending",
      date: "2026-12-03",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_delivered").set({
      userId: ALICE_UID,
      orderCode: "4823",
      customer: validCustomer(),
      items: "Ghee (x1)",
      total: 645,
      status: "Delivered",
      date: "2026-12-03",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customer filtered query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("orders").get());

  // Bob cannot read Alice's order (PII protection)
  await assertFails(bobDb.collection("orders").doc("ord_4821").get());
  await assertFails(
    bobDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );

  // Customer cannot change own status to Delivered or alter total
  await assertFails(
    aliceDb.collection("orders").doc("ord_4821").update({
      status: "Delivered",
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_4821").update({
      total: 1,
      updatedAt: pastTime(500),
    })
  );

  // Non-owner verified Gmail cannot list all orders or modify order status
  const intruderDb = nonOwnerGmailDb();
  await assertFails(intruderDb.collection("orders").get());
  await assertFails(
    intruderDb.collection("orders").doc("ord_4821").update({
      status: "Packed",
      updatedAt: pastTime(500),
    })
  );

  // Verified admin can list all orders, update status, and delete order
  await assertSucceeds(aDb.collection("orders").get());
  await assertSucceeds(
    aDb.collection("orders").doc("ord_4821").update({
      status: "Packed",
      updatedAt: pastTime(500),
    })
  );
  await assertSucceeds(aDb.collection("orders").doc("ord_4821").delete());

  // Customer cannot delete orders or self-grant admin
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ role: "admin" }));
});
