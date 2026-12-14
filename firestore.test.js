const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_augur_123";
const BOB_UID = "bob_augur_456";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validProfilePayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    displayName: "Archana",
    aiConsentAccepted: true,
    reminderOffsets: [30, 7, 3, 1],
    currency: "INR",
    darkModePreference: "SYSTEM",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDocumentPayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    title: "Hostel Rental Agreement",
    category: "AGREEMENT",
    tags: ["rental", "hostel"],
    sourceType: "TEXT",
    rawText: "Security deposit of INR 25000 refundable within 45 days.",
    summary: "11-month residential lease with 2-month notice clause.",
    extractionStatus: "PENDING_REVIEW",
    extractedFields: [
      {
        key: "Security Deposit",
        value: "INR 25,000",
        confidence: 0.94,
        sourcePage: 1,
        uncertain: false,
      },
    ],
    overallConcernLevel: "MODERATE",
    signRecommendation: "NEGOTIATE_BEFORE_SIGNING",
    clauses: [
      {
        clauseNumber: "4.2",
        page: 1,
        originalText: "Security deposit refunded within 45 days without interest.",
        plainExplanation: "Landlord holds your deposit for 45 days after move-out.",
        concernLevel: "MODERATE",
        whyConcerning: "Delayed deposit return can tie up funds.",
        consequences: "Wait up to 45 days post-handover.",
        suggestedQuestion: "Can the deposit return window be shortened to 15 days?",
        reviewed: false,
      },
    ],
    suspiciousIndicators: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validWarrantyPayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    documentId: "doc_1",
    productName: "ThinkPad X1 Carbon",
    seller: "Lenovo India",
    purchaseDate: "2026-01-15",
    durationMonths: 24,
    expiryDate: "2028-01-15",
    price: 129990,
    currency: "INR",
    coveredItems: ["Motherboard", "Display"],
    excludedItems: ["Liquid damage"],
    claimSteps: ["Call support with invoice"],
    sourceLabel: "DOCUMENT",
    verified: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSubscriptionPayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    documentId: "",
    name: "Cloud Drive Pro",
    category: "Cloud Storage",
    price: 130,
    currency: "INR",
    frequency: "MONTHLY",
    nextRenewalDate: "2027-01-05",
    paymentMethod: "UPI AutoPay",
    status: "ACTIVE",
    autopayStatus: "ENABLED",
    autopayProvider: "GPay UPI",
    revocationNote: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPurchasePayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    documentId: "doc_1",
    linkedWarrantyId: "war_1",
    productName: "ThinkPad X1 Carbon",
    seller: "Lenovo India",
    category: "Electronics",
    amount: 129990,
    currency: "INR",
    purchaseDate: "2026-01-15",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validReminderPayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    targetType: "SUBSCRIPTION",
    targetId: "sub_1",
    title: "Cloud Drive Pro renews soon",
    dueDate: "2027-01-05",
    offsetDays: 7,
    status: "SCHEDULED",
    dedupeKey: "SUBSCRIPTION:sub_1:2027-01-05:7",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("documents").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .set(validDocumentPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("subscriptions").get()
  );
});

test("Owner can create, read, list, update, and delete private profile & vault documents", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkModePreference: "DARK",
      updatedAt: pastDate(1000),
    })
  );

  // Reject listing /users root collection (PII protection)
  await assertFails(aliceDb.collection("users").get());

  // Documents CRUD & partial updates matching Kotlin repository
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .set(validDocumentPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .update({
        extractionStatus: "VERIFIED",
        extractedFields: [
          {
            key: "Security Deposit",
            value: "INR 25,000",
            confidence: 1.0,
            sourcePage: 1,
            uncertain: false,
          },
        ],
        updatedAt: pastDate(1000),
      })
  );

  // Reject ghost field / @DocumentId 'id' injection on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_2")
      .set({ ...validDocumentPayload(ALICE_UID), id: "doc_2" })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_3")
      .set({
        ...validDocumentPayload(ALICE_UID),
        createdAt: new Date(Date.now() + 120000),
      })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .update({
        createdAt: pastDate(500),
        updatedAt: pastDate(500),
      })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .set(validDocumentPayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("warranties")
      .doc("war_1")
      .set(validWarrantyPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("documents").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("documents")
      .doc("doc_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("warranties")
      .doc("war_1")
      .delete()
  );
  // Identity spoofing inside Bob's own path with Alice's userId
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("documents")
      .doc("spoof_1")
      .set(validDocumentPayload(ALICE_UID))
  );
});

test("Warranties, Subscriptions, Purchases, Reminders, and Assistant Messages enforce rules and terminal locks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  // Warranty
  await assertSucceeds(
    userRef.collection("warranties").doc("war_1").set(validWarrantyPayload(ALICE_UID))
  );
  await assertSucceeds(userRef.collection("warranties").get());

  // Subscription + AutoPay update
  await assertSucceeds(
    userRef
      .collection("subscriptions")
      .doc("sub_1")
      .set(validSubscriptionPayload(ALICE_UID))
  );
  await assertSucceeds(
    userRef.collection("subscriptions").doc("sub_1").update({
      autopayStatus: "DISABLED",
      revocationNote: "Revoked via UPI app on Dec 9",
      updatedAt: pastDate(1000),
    })
  );

  // Purchase
  await assertSucceeds(
    userRef.collection("purchases").doc("pur_1").set(validPurchasePayload(ALICE_UID))
  );
  await assertSucceeds(userRef.collection("purchases").get());

  // Reminder + Terminal COMPLETED state lock
  await assertSucceeds(
    userRef.collection("reminders").doc("rem_1").set(validReminderPayload(ALICE_UID))
  );
  await assertSucceeds(
    userRef.collection("reminders").doc("rem_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    userRef.collection("reminders").doc("rem_1").update({
      status: "SCHEDULED",
      updatedAt: pastDate(500),
    })
  );

  // Assistant messages are append-only (no updates)
  await assertSucceeds(
    userRef.collection("assistantMessages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "USER",
      content: "When does my laptop warranty expire?",
      citations: [],
      createdAt: pastDate(2000),
    })
  );
  await assertFails(
    userRef.collection("assistantMessages").doc("msg_1").update({
      content: "Tampered message",
    })
  );
  await assertSucceeds(
    userRef.collection("assistantMessages").doc("msg_1").delete()
  );
});
