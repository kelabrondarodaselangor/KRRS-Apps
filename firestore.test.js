const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_krrs_001";
const SECRETARY_UID = "sec_krrs_002";
const TREASURER_UID = "tres_krrs_003";
const MEMBER_UID = "comm_krrs_004";
const OUTSIDER_UID = "outsider_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

async function seedUsers() {
  const ts = pastTime(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "kelabrondarodaselangor@gmail.com",
      displayName: "KRRS Admin",
      role: "ADMINISTRATOR",
      activeStatus: true,
      phoneNumber: "0123456789",
      notificationsEnabled: true,
      adminUids: [ADMIN_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(SECRETARY_UID).set({
      uid: SECRETARY_UID,
      email: "secretary@krrs.org",
      displayName: "KRRS Secretary",
      role: "SECRETARY",
      activeStatus: true,
      phoneNumber: "0123456780",
      notificationsEnabled: true,
      adminUids: [ADMIN_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(TREASURER_UID).set({
      uid: TREASURER_UID,
      email: "treasurer@krrs.org",
      displayName: "KRRS Treasurer",
      role: "TREASURER",
      activeStatus: true,
      phoneNumber: "0123456781",
      notificationsEnabled: true,
      adminUids: [ADMIN_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      email: "committee@krrs.org",
      displayName: "Committee Member",
      role: "COMMITTEE_MEMBER",
      activeStatus: true,
      phoneNumber: "0123456782",
      notificationsEnabled: true,
      adminUids: [ADMIN_UID],
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("members").get());
  await assertFails(unauth.collection("financialTransactions").get());
  await assertFails(unauth.collection("meetings").get());
  await assertFails(unauth.collection("attendance").get());
  await assertFails(unauth.collection("users").doc("x").get());
});

test("Bootstrap admin registration & email spoofing rejection", async () => {
  const now = pastTime(2000);
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "kelabrondarodaselangor@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "kelabrondarodaselangor@gmail.com",
      displayName: "KRRS Admin",
      role: "ADMINISTRATOR",
      activeStatus: true,
      phoneNumber: "",
      notificationsEnabled: true,
      adminUids: [ADMIN_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Email spoofing with email_verified = false must fail
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "kelabrondarodaselangor@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set({
      uid: "spoof_uid",
      email: "kelabrondarodaselangor@gmail.com",
      displayName: "Spoofed Admin",
      role: "ADMINISTRATOR",
      activeStatus: true,
      phoneNumber: "",
      notificationsEnabled: true,
      adminUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Non-admin cannot self-assign ADMINISTRATOR role or escalate via update", async () => {
  const now = pastTime(2000);
  const userDb = testEnv
    .authenticatedContext(MEMBER_UID, {
      email: "committee@krrs.org",
      email_verified: true,
    })
    .firestore();

  // Self-assigning ADMINISTRATOR on create fails
  await assertFails(
    userDb.collection("users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      email: "committee@krrs.org",
      displayName: "Sneaky User",
      role: "ADMINISTRATOR",
      activeStatus: true,
      phoneNumber: "",
      notificationsEnabled: true,
      adminUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Registering as COMMITTEE_MEMBER succeeds
  await assertSucceeds(
    userDb.collection("users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      email: "committee@krrs.org",
      displayName: "Committee Member",
      role: "COMMITTEE_MEMBER",
      activeStatus: true,
      phoneNumber: "",
      notificationsEnabled: true,
      adminUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-escalating role on update fails
  await assertFails(
    userDb.collection("users").doc(MEMBER_UID).update({
      role: "ADMINISTRATOR",
      updatedAt: pastTime(500),
    })
  );

  // Updating allowed profile fields succeeds
  await assertSucceeds(
    userDb.collection("users").doc(MEMBER_UID).update({
      displayName: "Updated Committee Member",
      phoneNumber: "0198887777",
      updatedAt: pastTime(500),
    })
  );
});

test("Members RBAC, shadow update rejection, and query alignment", async () => {
  await seedUsers();
  const now = pastTime(2000);
  const secDb = testEnv.authenticatedContext(SECRETARY_UID).firestore();
  const tresDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const validMember = {
    membershipNumber: "KRRS-2026-001",
    fullName: "Ahmad Faizal",
    icNumber: "900101-10-5543",
    dateOfBirth: "1990-01-01",
    gender: "MALE",
    address: "Shah Alam, Selangor",
    phoneNumber: "0123334444",
    email: "ahmad@example.com",
    membershipDate: "2026-01-15",
    status: "ACTIVE",
    position: "Ordinary Member",
    createdByUid: SECRETARY_UID,
    authorizedUids: [ADMIN_UID, SECRETARY_UID, TREASURER_UID, MEMBER_UID],
    createdAt: now,
    updatedAt: now,
  };

  // Treasurer cannot create member
  await assertFails(
    tresDb.collection("members").doc("mem_1").set({ ...validMember, createdByUid: TREASURER_UID })
  );

  // Secretary can create member (no id field)
  await assertSucceeds(secDb.collection("members").doc("mem_1").set(validMember));

  // Shadow update with ghost field fails
  await assertFails(
    secDb.collection("members").doc("mem_1").update({
      fullName: "Ahmad Faizal Bin Ali",
      isVerified: true,
      updatedAt: pastTime(500),
    })
  );

  // Partial update by Secretary succeeds
  await assertSucceeds(
    secDb.collection("members").doc("mem_1").update({
      status: "INACTIVE",
      updatedAt: pastTime(500),
    })
  );

  // Filtered query succeeds for authorized user; unfiltered query fails for non-bootstrap user
  await assertSucceeds(
    tresDb.collection("members").where("authorizedUids", "array-contains", TREASURER_UID).get()
  );
  await assertFails(tresDb.collection("members").get());
  await assertFails(outsiderDb.collection("members").doc("mem_1").get());
});

test("FinancialTransactions RBAC & validation", async () => {
  await seedUsers();
  const now = pastTime(2000);
  const tresDb = testEnv.authenticatedContext(TREASURER_UID).firestore();
  const secDb = testEnv.authenticatedContext(SECRETARY_UID).firestore();
  const commDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  const validTxn = {
    transactionCode: "TXN-202612-001",
    transactionDate: "2026-12-01",
    monthKey: "2026-12",
    yearKey: "2026",
    transactionType: "MEMBERSHIP_FEE",
    description: "Annual Membership Fee",
    amount: 120.0,
    paymentMethod: "DUITNOW_QR",
    recordedByName: "KRRS Treasurer",
    recordedByUid: TREASURER_UID,
    remarks: "Paid on time",
    authorizedUids: [ADMIN_UID, TREASURER_UID],
    createdAt: now,
    updatedAt: now,
  };

  // Secretary cannot create transaction
  await assertFails(
    secDb.collection("financialTransactions").doc("txn_1").set({ ...validTxn, recordedByUid: SECRETARY_UID })
  );

  // Treasurer can create transaction
  await assertSucceeds(tresDb.collection("financialTransactions").doc("txn_1").set(validTxn));

  // Negative amount fails
  await assertFails(
    tresDb.collection("financialTransactions").doc("txn_2").set({ ...validTxn, amount: -50.0 })
  );

  // Committee member cannot get financial doc
  await assertFails(commDb.collection("financialTransactions").doc("txn_1").get());
});

test("Meetings, Agendas parent check, & Attendance composite key duplicate prevention", async () => {
  await seedUsers();
  const now = pastTime(2000);
  const secDb = testEnv.authenticatedContext(SECRETARY_UID).firestore();
  const tresDb = testEnv.authenticatedContext(TREASURER_UID).firestore();

  // Seed a member
  await secDb.collection("members").doc("mem_1").set({
    membershipNumber: "KRRS-001",
    fullName: "Siti Nurhaliza",
    icNumber: "920202-10-1234",
    dateOfBirth: "1992-02-02",
    gender: "FEMALE",
    address: "Klang, Selangor",
    phoneNumber: "0134445555",
    email: "siti@example.com",
    membershipDate: "2026-01-01",
    status: "ACTIVE",
    position: "Committee Member",
    createdByUid: SECRETARY_UID,
    authorizedUids: [ADMIN_UID, SECRETARY_UID, TREASURER_UID, MEMBER_UID],
    createdAt: now,
    updatedAt: now,
  });

  // Create meeting
  await assertSucceeds(
    secDb.collection("meetings").doc("mtg_1").set({
      meetingCode: "MTG-2026-01",
      title: "AGM 2026",
      meetingDate: "2026-12-15",
      meetingTime: "20:00",
      venue: "Dewan Shah Alam",
      agendaSummary: "Annual budget & rides",
      minutes: "",
      status: "SCHEDULED",
      createdByUid: SECRETARY_UID,
      authorizedUids: [ADMIN_UID, SECRETARY_UID, TREASURER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Agenda referencing non-existent meeting fails
  await assertFails(
    secDb.collection("meetingAgendas").doc("ag_bad").set({
      meetingId: "non_existent",
      orderIndex: 1,
      title: "Opening",
      presenter: "Chairman",
      notes: "",
      completedStatus: false,
      createdByUid: SECRETARY_UID,
      authorizedUids: [ADMIN_UID, SECRETARY_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid agenda succeeds
  await assertSucceeds(
    secDb.collection("meetingAgendas").doc("ag_1").set({
      meetingId: "mtg_1",
      orderIndex: 1,
      title: "Opening Remarks",
      presenter: "Chairman",
      notes: "Welcome members",
      completedStatus: false,
      createdByUid: SECRETARY_UID,
      authorizedUids: [ADMIN_UID, SECRETARY_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attendance with wrong document ID (not meetingId_memberId) fails
  await assertFails(
    secDb.collection("attendance").doc("random_att_id").set({
      meetingId: "mtg_1",
      meetingTitle: "AGM 2026",
      meetingDate: "2026-12-15",
      memberId: "mem_1",
      memberName: "Siti Nurhaliza",
      membershipNumber: "KRRS-001",
      status: "PRESENT",
      markedByUid: SECRETARY_UID,
      markedByName: "KRRS Secretary",
      authorizedUids: [ADMIN_UID, SECRETARY_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Treasurer cannot mark attendance
  await assertFails(
    tresDb.collection("attendance").doc("mtg_1_mem_1").set({
      meetingId: "mtg_1",
      meetingTitle: "AGM 2026",
      meetingDate: "2026-12-15",
      memberId: "mem_1",
      memberName: "Siti Nurhaliza",
      membershipNumber: "KRRS-001",
      status: "PRESENT",
      markedByUid: TREASURER_UID,
      markedByName: "KRRS Treasurer",
      authorizedUids: [ADMIN_UID, TREASURER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Secretary marks attendance with deterministic key mtg_1_mem_1
  await assertSucceeds(
    secDb.collection("attendance").doc("mtg_1_mem_1").set({
      meetingId: "mtg_1",
      meetingTitle: "AGM 2026",
      meetingDate: "2026-12-15",
      memberId: "mem_1",
      memberName: "Siti Nurhaliza",
      membershipNumber: "KRRS-001",
      status: "PRESENT",
      markedByUid: SECRETARY_UID,
      markedByName: "KRRS Secretary",
      authorizedUids: [ADMIN_UID, SECRETARY_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("ActivityLogs are append-only and immutable", async () => {
  await seedUsers();
  const now = pastTime(2000);
  const secDb = testEnv.authenticatedContext(SECRETARY_UID).firestore();

  await assertSucceeds(
    secDb.collection("activityLogs").doc("log_1").set({
      action: "CREATE_MEMBER",
      module: "MEMBERS",
      description: "Registered member KRRS-001",
      actorUid: SECRETARY_UID,
      actorName: "KRRS Secretary",
      authorizedUids: [ADMIN_UID, SECRETARY_UID],
      createdAt: now,
    })
  );

  await assertFails(
    secDb.collection("activityLogs").doc("log_1").update({
      description: "Tampered log",
    })
  );
  await assertFails(secDb.collection("activityLogs").doc("log_1").delete());
});
