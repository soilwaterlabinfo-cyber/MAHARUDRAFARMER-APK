const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const FARMER_A = "farmer_alice";
const FARMER_B = "farmer_bob";
const ADMIN_UID = "admin_director";
const ADMIN_EMAIL = "soilwaterlab.info@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 2000) {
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("members").doc(FARMER_A).get());
  await assertFails(unauth.collection("shareTransactions").where("userId", "==", FARMER_A).get());
  await assertFails(unauth.collection("projects").where("published", "==", true).get());
  await assertFails(unauth.collection("companySettings").doc("default").get());
  await assertFails(
    unauth.collection("members").doc(FARMER_A).set({
      userId: FARMER_A,
      memberNumber: "",
      fullName: "Ramesh Patil",
      mobile: "9876543210",
      village: "Shirur",
      landAcres: 3.5,
      totalShares: 0,
      totalInvestedAmount: 0,
      kycStatus: "PENDING",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofAdmin = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofAdmin.collection("companySettings").doc("default").set({
      companyName: "MAHARUDRA FARMER PRODUCER COMPANY LIMITED",
      sharePrice: 100,
      minShares: 10,
      updatedBy: "spoof_uid",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("User profile prevents role self-escalation and ghost fields", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();

  // Cannot self-assign role = admin
  await assertFails(
    alice.collection("users").doc(FARMER_A).set({
      userId: FARMER_A,
      displayName: "Alice Farmer",
      email: "alice@example.com",
      role: "admin",
      preferredLang: "mr",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Valid farmer create succeeds
  await assertSucceeds(
    alice.collection("users").doc(FARMER_A).set({
      userId: FARMER_A,
      displayName: "Alice Farmer",
      email: "alice@example.com",
      role: "farmer",
      preferredLang: "mr",
      createdAt: pastTime(5000),
      updatedAt: pastTime(5000),
    })
  );

  // Farmer cannot escalate role via update
  await assertFails(
    alice.collection("users").doc(FARMER_A).update({
      role: "admin",
      updatedAt: pastTime(),
    })
  );

  // Shadow update with ghost field fails
  await assertFails(
    alice.collection("users").doc(FARMER_A).update({
      preferredLang: "en",
      isSuperAdmin: true,
      updatedAt: pastTime(),
    })
  );

  // Valid language update succeeds
  await assertSucceeds(
    alice.collection("users").doc(FARMER_A).update({
      preferredLang: "en",
      updatedAt: pastTime(),
    })
  );
});

test("Member registration, KYC isolation, and Admin approval", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  const bob = testEnv.authenticatedContext(FARMER_B).firestore();
  const admin = adminContext().firestore();

  // Farmer cannot self-approve or pre-populate shares
  await assertFails(
    alice.collection("members").doc(FARMER_A).set({
      userId: FARMER_A,
      memberNumber: "MRF-00001",
      fullName: "Alice Deshmukh",
      mobile: "9876543210",
      village: "Baramati",
      landAcres: 4.0,
      totalShares: 50,
      totalInvestedAmount: 5000,
      kycStatus: "APPROVED",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Valid farmer registration succeeds
  await assertSucceeds(
    alice.collection("members").doc(FARMER_A).set({
      userId: FARMER_A,
      memberNumber: "",
      fullName: "Alice Deshmukh",
      mobile: "9876543210",
      village: "Baramati",
      taluka: "Baramati",
      district: "Pune",
      aadhaarLast4: "4321",
      landAcres: 4.0,
      totalShares: 0,
      totalInvestedAmount: 0,
      kycStatus: "PENDING",
      createdAt: pastTime(5000),
      updatedAt: pastTime(5000),
    })
  );

  // Bob cannot read Alice's PII member profile or run unfiltered list
  await assertFails(bob.collection("members").doc(FARMER_A).get());
  await assertFails(bob.collection("members").get());

  // Alice can query her own member profile
  await assertSucceeds(alice.collection("members").where("userId", "==", FARMER_A).get());

  // Farmer cannot tamper with kycStatus or totalShares on update
  await assertFails(
    alice.collection("members").doc(FARMER_A).update({
      kycStatus: "APPROVED",
      updatedAt: pastTime(),
    })
  );

  // Admin can approve KYC and assign memberNumber
  await assertSucceeds(
    admin.collection("members").doc(FARMER_A).update({
      kycStatus: "APPROVED",
      memberNumber: "MRF-00101",
      updatedAt: pastTime(),
    })
  );
});

test("Share transactions enforce ₹100 math, ownership, and Admin-only approval", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  const bob = testEnv.authenticatedContext(FARMER_B).firestore();
  const admin = adminContext().firestore();

  // Mismatched totalAmount rejected
  await assertFails(
    alice.collection("shareTransactions").doc("tx_bad").set({
      userId: FARMER_A,
      memberName: "Alice Deshmukh",
      memberNumber: "MRF-00101",
      sharesCount: 10,
      sharePrice: 100,
      totalAmount: 500,
      paymentMode: "UPI",
      utrReference: "UTR123456789",
      receiptNumber: "",
      certificateNumber: "",
      status: "PENDING",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Valid share purchase request succeeds (no `id` field)
  await assertSucceeds(
    alice.collection("shareTransactions").doc("tx_1").set({
      userId: FARMER_A,
      memberName: "Alice Deshmukh",
      memberNumber: "MRF-00101",
      sharesCount: 10,
      sharePrice: 100,
      totalAmount: 1000,
      paymentMode: "UPI",
      utrReference: "UTR987654321",
      receiptNumber: "",
      certificateNumber: "",
      status: "PENDING",
      createdAt: pastTime(5000),
      updatedAt: pastTime(5000),
    })
  );

  // Bob cannot read or list Alice's transactions
  await assertFails(bob.collection("shareTransactions").doc("tx_1").get());
  await assertFails(bob.collection("shareTransactions").get());

  // Alice's scoped query succeeds
  await assertSucceeds(
    alice.collection("shareTransactions").where("userId", "==", FARMER_A).get()
  );

  // Alice cannot self-approve
  await assertFails(
    alice.collection("shareTransactions").doc("tx_1").update({
      status: "APPROVED",
      receiptNumber: "REC-001",
      certificateNumber: "CERT-001",
      updatedAt: pastTime(),
    })
  );

  // Admin approves transaction and issues receipt & certificate numbers
  await assertSucceeds(
    admin.collection("shareTransactions").doc("tx_1").update({
      status: "APPROVED",
      receiptNumber: "REC-2026-0001",
      certificateNumber: "MRF-CERT-0001",
      remarks: "UTR verified in FPO bank ledger",
      updatedAt: pastTime(),
    })
  );
});

test("Projects and projectTransactions enforce relational parent check and isolation", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  const admin = adminContext().firestore();

  // Farmer cannot create projects
  await assertFails(
    alice.collection("projects").doc("proj_seeds").set({
      titleEn: "Seeds Supply",
      titleMr: "बी-बियाणे व्यवसाय",
      category: "SEEDS",
      descriptionEn: "Quality seeds for farmers",
      descriptionMr: "शेतकऱ्यांसाठी दर्जेदार बियाणे",
      targetAmount: 500000,
      raisedAmount: 0,
      minInvestment: 500,
      status: "ACTIVE",
      published: true,
      createdBy: FARMER_A,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Admin creates published project
  await assertSucceeds(
    admin.collection("projects").doc("proj_seeds").set({
      titleEn: "Seeds & Fertilizer Supply",
      titleMr: "बी-बियाणे व खत व्यवसाय",
      category: "SEEDS",
      descriptionEn: "Quality seeds & fertilizers at fair rates.",
      descriptionMr: "शेतकऱ्यांसाठी दर्जेदार बी-बियाणे व खत पुरवठा.",
      targetAmount: 500000,
      raisedAmount: 0,
      minInvestment: 500,
      expectedReturnLabel: "10-12% Annual Patronage",
      utilizationSummary: "Procurement and village-level distribution.",
      status: "ACTIVE",
      published: true,
      createdBy: ADMIN_UID,
      createdAt: pastTime(5000),
      updatedAt: pastTime(5000),
    })
  );

  // Farmer filtered query for published projects succeeds; unfiltered fails
  await assertSucceeds(alice.collection("projects").where("published", "==", true).get());
  await assertFails(alice.collection("projects").get());

  // Project investment referencing non-existent project fails
  await assertFails(
    alice.collection("projectTransactions").doc("ptx_bad").set({
      userId: FARMER_A,
      projectId: "missing_project",
      projectTitle: "Fake",
      memberName: "Alice",
      txType: "INVESTMENT",
      amount: 1000,
      paymentRef: "UPI1234",
      status: "PENDING",
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Valid farmer investment succeeds
  await assertSucceeds(
    alice.collection("projectTransactions").doc("ptx_1").set({
      userId: FARMER_A,
      projectId: "proj_seeds",
      projectTitle: "Seeds & Fertilizer Supply",
      memberName: "Alice Deshmukh",
      txType: "INVESTMENT",
      amount: 1000,
      paymentRef: "UPI556677",
      notes: "Kharif season participation",
      status: "PENDING",
      createdAt: pastTime(2000),
      updatedAt: pastTime(2000),
    })
  );

  // Scoped query succeeds
  await assertSucceeds(
    alice.collection("projectTransactions").where("userId", "==", FARMER_A).get()
  );
});

test("Audit logs are append-only and admin-readable only", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  const admin = adminContext().firestore();

  await assertSucceeds(
    alice.collection("auditLogs").doc("log_1").set({
      actorUid: FARMER_A,
      actorName: "Alice",
      action: "SHARE_REQUEST",
      entityType: "shareTransactions",
      entityId: "tx_1",
      summary: "Requested 10 shares (₹1,000)",
      createdAt: pastTime(),
    })
  );

  await assertFails(alice.collection("auditLogs").doc("log_1").get());
  await assertFails(admin.collection("auditLogs").doc("log_1").update({ summary: "Tampered" }));
  await assertFails(admin.collection("auditLogs").doc("log_1").delete());
  await assertSucceeds(admin.collection("auditLogs").get());
});
