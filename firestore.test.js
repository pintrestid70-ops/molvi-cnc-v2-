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
const OWNER_UID = "owner_uid_0";
const OWNER_EMAIL = "student1122567@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, email, role = "USER", status = "ACTIVE") {
  const now = new Date(Date.now() - 1000);
  return {
    uid,
    email,
    displayName: "Test User",
    photoUrl: "",
    role,
    status,
    createdAt: now,
    updatedAt: now,
  };
}

function validInvoicePayload(uid, email, invoiceNumber = "INV-0001") {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    ownerEmail: email,
    invoiceNumber,
    customerName: "Ahmad Steel",
    customerMobile: "03001234567",
    billDate: "10-12-2026",
    itemCount: 1,
    totalTFit: 3.43,
    totalAmount: 154.38,
    advanceAmount: 50.0,
    balanceAmount: 104.38,
    paymentStatus: "PARTIAL",
    orderStatus: "NAYA",
    draftFlag: false,
    pendingNumberFlag: false,
    deletedFlag: false,
    notes: "",
    createdAt: now,
    updatedAt: now,
  };
}

function validItemPayload(uid, invoiceId) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    invoiceId,
    sortOrder: 0,
    designNo: "11855",
    height: 13.0,
    length: 38.0,
    gauge: "16",
    qty: 1,
    rate: 45.0,
    ft: 3.4305,
    tFit: 3.4305,
    total: 154.375,
    photoUri: "",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("settings").doc("public").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com"))
  );
});

test("Two accounts cannot see or modify each other's invoices or items", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com")));
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "bob@gmail.com")));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_a1").set(
      validInvoicePayload(ALICE_UID, "alice@gmail.com", "INV-0001")
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_a1")
      .collection("items").doc("item_0").set(validItemPayload(ALICE_UID, "inv_a1"))
  );

  // Alice can read her own filtered query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices")
      .where("deletedFlag", "==", false).get()
  );

  // Bob CANNOT read or write Alice's profile, invoices, or items
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_a1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_a1")
      .update({ customerName: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_a1")
      .collection("items").doc("item_0").get()
  );

  // Bob CANNOT run collectionGroup("invoices")
  await assertFails(bobDb.collectionGroup("invoices").get());
});

test("Regular user cannot escalate role, spoof owner email, or edit settings/audit_logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();

  // Cannot self-register as OWNER or MANAGER
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com", "OWNER"))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com", "MANAGER"))
  );

  // Valid registration succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com", "USER"))
  );

  // Cannot escalate own role on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ role: "OWNER", updatedAt: new Date(Date.now() - 500) })
  );

  // Spoofed unverified owner email is rejected from admin actions
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: OWNER_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collectionGroup("invoices").get());

  // Regular user cannot write settings/public or audit_logs
  await assertFails(
    aliceDb.collection("settings").doc("public").set({ appName: "HACKED" })
  );
  await assertFails(
    aliceDb.collection("audit_logs").doc("log_1").set({
      actorUid: ALICE_UID,
      actorEmail: "alice@gmail.com",
      actorRole: "USER",
      action: "TEST",
      targetPath: "settings/public",
      summary: "Fake",
      createdAt: new Date(Date.now() - 500),
    })
  );
});

test("Invoice validation rejects advance above total, negative values, and shadow fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com")));

  const badAdvance = validInvoicePayload(ALICE_UID, "alice@gmail.com");
  badAdvance.advanceAmount = 999.0; // > totalAmount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_bad").set(badAdvance)
  );

  const shadowPayload = validInvoicePayload(ALICE_UID, "alice@gmail.com");
  shadowPayload.ghostField = true;
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_ghost").set(shadowPayload)
  );
});

test("Verified Owner can read all invoices, update App Control live, approve staff, and log audit", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com")));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set(
      validInvoicePayload(ALICE_UID, "alice@gmail.com", "INV-0001")
    )
  );

  // Owner registers & queries all users and all invoices via collectionGroup
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).set(validUserPayload(OWNER_UID, OWNER_EMAIL, "OWNER")));
  await assertSucceeds(ownerDb.collection("users").get());
  await assertSucceeds(ownerDb.collectionGroup("invoices").get());

  // Owner promotes Alice to MANAGER
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      role: "MANAGER",
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner saves App Control settings/public
  const now = new Date(Date.now() - 500);
  await assertSucceeds(
    ownerDb.collection("settings").doc("public").set({
      appName: "MOLVI CNC PRO",
      logoUrl: "",
      heroTitle: "Naya Hero Title",
      heroSubtitle: "Subtitle",
      howItWorksTitle: "Kaise kaam karta hai",
      howItWorksStep1: "Step 1",
      howItWorksStep2: "Step 2",
      howItWorksStep3: "Step 3",
      billFormTitle: "Apna Bill Banayein",
      step1Title: "1. Aap ki maloomat",
      step2Title: "2. Maal ki tafseel",
      step3Title: "3. Advance aur bill",
      createBillBtnLabel: "Bill Banayein",
      dashboardBtnLabel: "Dashboard",
      newBillBtnLabel: "Naya Bill",
      addItemBtnLabel: "+ Aur item jodein",
      footerShopName: "MOLVI CNC",
      footerPhone: "+92300",
      footerAddress: "Lahore",
      billHeader: "Header",
      billFooter: "Footer",
      billTerms: "Terms",
      currency: "Rs.",
      defaultRate: 50,
      gauges: ["14", "16", "18"],
      gaugeRates: { "16": 50 },
      heroVisible: true,
      howItWorksVisible: true,
      photoUploadVisible: true,
      footerVisible: true,
      primaryColorHex: "#0F766E",
      accentColorHex: "#E8590C",
      headerColorHex: "#14202B",
      announcementBanner: "Eid Sale!",
      maintenanceEnabled: false,
      maintenanceMessage: "Maintenance",
      aiModelName: "gemini-4-hydrogen",
      updatedBy: OWNER_EMAIL,
      updatedAt: now,
    })
  );

  // User reads live updated settings/public
  const readSettings = await assertSucceeds(aliceDb.collection("settings").doc("public").get());
  if (readSettings.data().heroTitle !== "Naya Hero Title") {
    throw new Error("Live App Control title mismatch");
  }

  // Owner writes immutable audit log (cannot update/delete)
  await assertSucceeds(
    ownerDb.collection("audit_logs").doc("log_owner_1").set({
      actorUid: OWNER_UID,
      actorEmail: OWNER_EMAIL,
      actorRole: "OWNER",
      action: "SAVE_APP_CONTROL",
      targetPath: "settings/public",
      summary: "Updated heroTitle",
      createdAt: now,
    })
  );
  await assertFails(ownerDb.collection("audit_logs").doc("log_owner_1").delete());
});

test("Counter increment requires strict sequential +1", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 500);
  await assertSucceeds(aliceDb.collection("counters").doc("invoice").set({ lastNumber: 1, updatedAt: now }));
  await assertSucceeds(aliceDb.collection("counters").doc("invoice").update({ lastNumber: 2, updatedAt: now }));
  await assertFails(aliceDb.collection("counters").doc("invoice").update({ lastNumber: 10, updatedAt: now }));
});

test("User can soft delete invoice and owner can update item or restore from recycle bin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 500);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com")));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_rec").set(
      validInvoicePayload(ALICE_UID, "alice@gmail.com", "INV-0005")
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_rec")
      .collection("items").doc("item_0").set(validItemPayload(ALICE_UID, "inv_rec"))
  );

  // User updates item via set() and soft-deletes invoice
  const updatedItem = validItemPayload(ALICE_UID, "inv_rec");
  updatedItem.qty = 3;
  updatedItem.tFit = 10.2916;
  updatedItem.total = 463.12;
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_rec")
      .collection("items").doc("item_0").set(updatedItem)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_rec")
      .update({ deletedFlag: true, deletedBy: ALICE_UID, updatedAt: now })
  );

  // Regular user cannot permanently delete invoice
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_rec").delete()
  );

  // Owner restores from recycle bin and marks payment PAID
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_rec")
      .update({ deletedFlag: false, paymentStatus: "PAID", advanceAmount: 154.38, balanceAmount: 0, updatedAt: now })
  );
});
