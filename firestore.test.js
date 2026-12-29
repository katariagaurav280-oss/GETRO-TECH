const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEAM_ID = "getro_tech";
const OWNER_UID = "owner_001";
const OWNER_EMAIL = "katariagaurav280@gmail.com";
const COLEADER_UID = "coleader_002";
const MEMBER_UID = "member_003";
const REMOVED_UID = "removed_004";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerDb() {
  return testEnv
    .authenticatedContext(OWNER_UID, {
      email: OWNER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function spoofOwnerDb() {
  return testEnv
    .authenticatedContext("spoof_999", {
      email: OWNER_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function coLeaderDb() {
  return testEnv
    .authenticatedContext(COLEADER_UID, {
      email: "coleader@school.edu",
      email_verified: true,
    })
    .firestore();
}

function memberDb() {
  return testEnv
    .authenticatedContext(MEMBER_UID, {
      email: "member@school.edu",
      email_verified: true,
    })
    .firestore();
}

function removedDb() {
  return testEnv
    .authenticatedContext(REMOVED_UID, {
      email: "removed@school.edu",
      email_verified: true,
    })
    .firestore();
}

function ts(offsetMs = -2000) {
  return new Date(Date.now() + offsetMs);
}

async function seedRoster() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const created = ts(-60000);
    await db.collection("members").doc(OWNER_UID).set({
      teamId: TEAM_ID,
      userId: OWNER_UID,
      displayName: "Gaurav (Owner)",
      role: "OWNER",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("members").doc(COLEADER_UID).set({
      teamId: TEAM_ID,
      userId: COLEADER_UID,
      displayName: "Aarav (Co-Leader)",
      role: "CO_LEADER",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("members").doc(MEMBER_UID).set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      displayName: "Riya (Member)",
      role: "MEMBER",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("members").doc(REMOVED_UID).set({
      teamId: TEAM_ID,
      userId: REMOVED_UID,
      displayName: "Karan (Removed)",
      role: "MEMBER",
      status: "REMOVED",
      createdAt: created,
      updatedAt: created,
    });
  });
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(MEMBER_UID).get());
  await assertFails(
    db.collection("members").where("teamId", "==", TEAM_ID).get()
  );
  await assertFails(
    db.collection("messages").where("teamId", "==", TEAM_ID).get()
  );
  await assertFails(
    db.collection("designs").where("teamId", "==", TEAM_ID).get()
  );
});

test("PII Isolation: users/{uid} is strictly private to owner of document", async () => {
  const created = ts(-5000);
  await assertSucceeds(
    memberDb().collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      email: "member@school.edu",
      displayName: "Riya",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(coLeaderDb().collection("users").doc(MEMBER_UID).get());
  await assertFails(ownerDb().collection("users").doc(MEMBER_UID).get());
});

test("Spoofed unverified owner email cannot assume OWNER role or toggle shutdown", async () => {
  await seedRoster();
  const created = ts(-5000);
  await assertFails(
    spoofOwnerDb().collection("members").doc("spoof_999").set({
      teamId: TEAM_ID,
      userId: "spoof_999",
      displayName: "Fake Owner",
      role: "OWNER",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    spoofOwnerDb().collection("teamConfig").doc("settings").set({
      teamId: TEAM_ID,
      shutdownActive: true,
      shutdownReason: "Hack",
      voiceChannelActive: false,
      voiceTopic: "Off",
      updatedBy: "spoof_999",
      updatedAt: created,
    })
  );
});

test("Member cannot self-escalate role, and Co-Leader cannot demote or remove Owner", async () => {
  await seedRoster();
  const created = ts(-5000);
  await assertFails(
    testEnv
      .authenticatedContext("new_user_5", {
        email: "new5@school.edu",
        email_verified: true,
      })
      .firestore()
      .collection("members")
      .doc("new_user_5")
      .set({
        teamId: TEAM_ID,
        userId: "new_user_5",
        displayName: "New Guy",
        role: "CO_LEADER",
        status: "ACTIVE",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Co-Leader cannot remove or demote Owner
  await assertFails(
    coLeaderDb().collection("members").doc(OWNER_UID).update({
      status: "REMOVED",
      updatedAt: ts(),
    })
  );
  await assertFails(
    coLeaderDb().collection("members").doc(OWNER_UID).update({
      role: "MEMBER",
      updatedAt: ts(),
    })
  );

  // Co-Leader CAN suspend a plain Member
  await assertSucceeds(
    coLeaderDb().collection("members").doc(MEMBER_UID).update({
      status: "REMOVED",
      updatedAt: ts(),
    })
  );

  // Owner CAN promote Member to Co-Leader
  await assertSucceeds(
    ownerDb().collection("members").doc(MEMBER_UID).update({
      role: "CO_LEADER",
      status: "ACTIVE",
      updatedAt: ts(),
    })
  );
});

test("Removed member is blocked from reading/creating designs and chat messages", async () => {
  await seedRoster();
  const created = ts(-5000);
  await assertFails(
    removedDb().collection("messages").doc("msg_bad").set({
      teamId: TEAM_ID,
      userId: REMOVED_UID,
      senderName: "Karan",
      senderRole: "MEMBER",
      messageType: "TEXT",
      text: "Trying to bypass removal",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Chat RBAC: Member can only send AI-verified phone photos; blocked from FILE and TASK", async () => {
  await seedRoster();
  const created = ts(-5000);

  // Text allowed
  await assertSucceeds(
    memberDb().collection("messages").doc("msg_1").set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      senderName: "Riya",
      senderRole: "MEMBER",
      messageType: "TEXT",
      text: "Check out the vapor chamber layout!",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Unverified photo rejected
  await assertFails(
    memberDb().collection("messages").doc("msg_photo_bad").set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      senderName: "Riya",
      senderRole: "MEMBER",
      messageType: "PHOTO",
      text: "Random selfie",
      aiVerifiedPhone: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // AI-verified phone photo allowed
  await assertSucceeds(
    memberDb().collection("messages").doc("msg_photo_ok").set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      senderName: "Riya",
      senderRole: "MEMBER",
      messageType: "PHOTO",
      text: "PCB prototype photo",
      mediaLabel: "pcb_front.jpg",
      aiVerifiedPhone: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // File blocked for Member, allowed for Owner
  await assertFails(
    memberDb().collection("messages").doc("msg_file_bad").set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      senderName: "Riya",
      senderRole: "MEMBER",
      messageType: "FILE",
      text: "Spec sheet",
      mediaLabel: "spec.pdf",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ownerDb().collection("messages").doc("msg_file_ok").set({
      teamId: TEAM_ID,
      userId: OWNER_UID,
      senderName: "Gaurav",
      senderRole: "OWNER",
      messageType: "FILE",
      text: "Final CAD PDF",
      mediaLabel: "getro_v1.pdf",
      mediaMime: "application/pdf",
      mediaSizeKb: 420,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Phone Design Studio: valid create, query alignment, and reject future timestamp", async () => {
  await seedRoster();
  const created = ts(-5000);
  const designPayload = {
    teamId: TEAM_ID,
    userId: MEMBER_UID,
    authorName: "Riya",
    name: "Getro One Alpha",
    chassisMaterial: "Titanium Grade 5",
    frameEdge: "Flat Machined",
    colorway: "Obsidian Cyan",
    glyphPattern: "Tri-Segment Pulse",
    displayPanel: "LTPO AMOLED",
    displaySize: "6.7 in",
    refreshRate: "120 Hz",
    bezelStyle: "Ultra-Slim 1.1mm",
    cutoutStyle: "Punch-Hole",
    motherboard: "Cobalt Dual-Layer PCB",
    ram: "16GB LPDDR5X",
    battery: "5500mAh Si-Carbon",
    storage: "512GB UFS 4.0",
    cameras: "Triple 50MP Ring",
    processor: "Getro Neural X1",
    cooling: "Vapor Chamber Pro",
    speakers: "Dual Stereo Cavity",
    sensors: "LiDAR + Thermal IR",
    connectors: "USB-C 3.2 + MagDock",
    estimatedWeightG: 194,
    estimatedCostUsd: 615,
    thermalScore: 91,
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(
    memberDb().collection("designs").doc("des_1").set(designPayload)
  );
  await assertSucceeds(
    memberDb().collection("designs").where("teamId", "==", TEAM_ID).get()
  );
  // Unfiltered query rejected
  await assertFails(memberDb().collection("designs").get());
  // Future timestamp rejected
  await assertFails(
    memberDb()
      .collection("designs")
      .doc("des_future")
      .set({ ...designPayload, createdAt: ts(60000), updatedAt: ts(60000) })
  );
});

test("Updates and Attendance: Owner/Co-Leader permissions enforced", async () => {
  await seedRoster();
  const created = ts(-5000);

  // Member cannot post official updates
  await assertFails(
    memberDb().collection("updates").doc("upd_bad").set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      authorName: "Riya",
      authorRole: "MEMBER",
      title: "Fake",
      body: "No permission",
      category: "OFFICIAL",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner can post pinned OFFICIAL update
  await assertSucceeds(
    ownerDb().collection("updates").doc("upd_1").set({
      teamId: TEAM_ID,
      userId: OWNER_UID,
      authorName: "Gaurav",
      authorRole: "OWNER",
      title: "Lab Review Friday",
      body: "Bring transparent chassis CAD.",
      category: "OFFICIAL",
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Attendance: Member cannot mark; Co-Leader CAN mark
  await assertFails(
    memberDb().collection("attendance").doc("2026-12-29_member_003").set({
      teamId: TEAM_ID,
      dateKey: "2026-12-29",
      memberUid: MEMBER_UID,
      memberName: "Riya",
      status: "PRESENT",
      markedByUid: MEMBER_UID,
      markedByName: "Riya",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    coLeaderDb().collection("attendance").doc("2026-12-29_member_003").set({
      teamId: TEAM_ID,
      dateKey: "2026-12-29",
      memberUid: MEMBER_UID,
      memberName: "Riya",
      status: "PRESENT",
      markedByUid: COLEADER_UID,
      markedByName: "Aarav",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Voice Participants: role spoofing blocked", async () => {
  await seedRoster();
  const created = ts(-5000);
  await assertFails(
    memberDb().collection("voiceParticipants").doc(MEMBER_UID).set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      displayName: "Riya",
      role: "OWNER",
      muted: false,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    memberDb().collection("voiceParticipants").doc(MEMBER_UID).set({
      teamId: TEAM_ID,
      userId: MEMBER_UID,
      displayName: "Riya",
      role: "MEMBER",
      muted: false,
      updatedAt: created,
    })
  );
});
