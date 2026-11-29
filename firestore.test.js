const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("campusItems").where("campusScope", "==", "CAMPUS").get());
  await assertFails(unauthDb.collection("publicProfiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("usernames").doc("alice_cs").get());
  await assertFails(unauthDb.collection("studentIds").doc("CF-100001").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get());
});

test("PublicProfile & UsernameLookup enforce ownership, uniqueness, no scraping, and PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      studentId: "CF-ALICE1",
      username: "alice_cs",
      displayName: "Alice Rivera",
      department: "Computer Science",
      campusVerified: true,
      itemsFoundCount: 0,
      itemsReturnedCount: 0,
      streakDays: 1,
      friendUids: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_cs").set({
      userId: ALICE_UID,
      username: "alice_cs",
      studentId: "CF-ALICE1",
      displayName: "Alice Rivera",
      department: "Computer Science",
      campusVerified: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Username lookup allows exact get by signed-in user, denies list scraping
  await assertSucceeds(bobDb.collection("usernames").doc("alice_cs").get());
  await assertFails(bobDb.collection("usernames").get());

  // Bob cannot hijack Alice's claimed @username or invalid format
  await assertFails(
    bobDb.collection("usernames").doc("alice_cs").set({
      userId: BOB_UID,
      username: "alice_cs",
      displayName: "Bob Impostor",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("usernames").doc("BAD HANDLE!").set({
      userId: BOB_UID,
      username: "BAD HANDLE!",
      displayName: "Bob",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user profile mutation denied
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE_UID).update({
      username: "hacked_user",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Private PII strictly owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      universityEmail: "alice@stanford.edu",
      mobileNumber: "+15551234567",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get());
});

test("CampusItems allow map-free scoped campus queries, owner-only edits, and terminal RESOLVED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("campusItems").doc("item_1").set({
      userId: ALICE_UID,
      authorName: "Alice Rivera",
      authorUsername: "alice_cs",
      authorStudentId: "CF-ALICE1",
      type: "LOST",
      title: "Silver MacBook Air",
      description: "Left near 2nd floor quiet pods",
      category: "Electronics",
      locationName: "Main Library",
      status: "OPEN",
      campusScope: "CAMPUS",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Scoped campus query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("campusItems").where("campusScope", "==", "CAMPUS").get());
  await assertFails(bobDb.collection("campusItems").get());

  // Non-owner cannot edit or delete
  await assertFails(
    bobDb.collection("campusItems").doc("item_1").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("campusItems").doc("item_1").delete());

  // Owner resolves item, then terminal lock blocks further updates
  await assertSucceeds(
    aliceDb.collection("campusItems").doc("item_1").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("campusItems").doc("item_1").update({
      title: "Reopened",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("AI-verified DailyMilestones are strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 1500);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("milestones").doc("2026-11-29").set({
      userId: ALICE_UID,
      dateKey: "2026-11-29",
      completedTasks: ["verify_spot"],
      pointsEarned: 25,
      lastVerifiedTask: "verify_spot",
      lastDetectedObject: "Campus Lost & Found Desk Sign",
      lastAiFeedback: "Verified campus drop-off counter photo.",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("milestones").doc("2026-11-29").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("milestones").doc("2026-11-29").update({
      pointsEarned: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Friendships and 1-to-1 Chats restrict access strictly to members/participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const members = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    aliceDb.collection("friendships").doc("alice_bob").set({
      memberUids: members,
      requesterId: ALICE_UID,
      recipientId: BOB_UID,
      requesterName: "Alice",
      requesterUsername: "alice_cs",
      requesterStudentId: "CF-ALICE1",
      recipientName: "Bob",
      recipientUsername: "bob_eng",
      recipientStudentId: "CF-BOB222",
      status: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Requester cannot self-accept; recipient can accept
  await assertFails(
    aliceDb.collection("friendships").doc("alice_bob").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("friendships").doc("alice_bob").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(charlieDb.collection("friendships").doc("alice_bob").get());

  // Chat thread + message isolation
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").set({
      participantUids: members,
      userAId: ALICE_UID,
      userBId: BOB_UID,
      userAName: "Alice",
      userBName: "Bob",
      lastMessage: "Hey, I found your keys!",
      lastSenderId: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").set({
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Thank you so much! Where can we meet?",
      participantUids: members,
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").collection("messages").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("chats").doc("chat_ab").get());
  await assertFails(
    charlieDb.collection("chats").doc("chat_ab").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_ab").collection("messages").where("participantUids", "array-contains", ALICE_UID).get()
  );
});

test("Achievements allow friend likes & comments while blocking non-friends", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const visible = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    aliceDb.collection("achievements").doc("post_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_cs",
      authorStudentId: "CF-ALICE1",
      title: "5-Day Campus Helper Streak!",
      description: "Returned two lost items near the Student Union.",
      badgeType: "STREAK",
      visibleToUids: visible,
      likesCount: 0,
      commentsCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Friend Bob can read, like, comment, and increment count
  await assertSucceeds(bobDb.collection("achievements").where("visibleToUids", "array-contains", BOB_UID).get());
  await assertSucceeds(
    bobDb.collection("achievements").doc("post_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      authorName: "Bob",
      visibleToUids: visible,
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("achievements").doc("post_1").collection("comments").doc("c1").set({
      userId: BOB_UID,
      authorName: "Bob",
      text: "Way to go Alice!",
      visibleToUids: visible,
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("achievements").doc("post_1").update({
      likesCount: 1,
      commentsCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Non-friend Charlie cannot read, like, or comment
  await assertFails(charlieDb.collection("achievements").doc("post_1").get());
  await assertFails(
    charlieDb.collection("achievements").doc("post_1").collection("likes").doc(CHARLIE_UID).set({
      userId: CHARLIE_UID,
      authorName: "Charlie",
      visibleToUids: [ALICE_UID, CHARLIE_UID],
      createdAt: new Date(Date.now() - 300),
    })
  );
});
