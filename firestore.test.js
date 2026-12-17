const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const EVE_UID = "eve_uid_003";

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

test("Unauthenticated users cannot read or write profiles, private accounts, or conversations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").where("discoverable", "==", true).get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice",
      displayName: "Alice",
      discoverable: true,
      profileCompleted: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection("conversations").get());
});

test("User profile creation, PII isolation, and cross-user protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Alice creates public profile and private PII account
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_gp",
      displayName: "Alice Horizon",
      bio: "Encrypted global presence",
      country: "United States",
      discoverable: true,
      profileCompleted: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      phoneE164: "+14155550101",
      twoFactorEnabled: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob can discover Alice's public profile when discoverable=true
  await assertSucceeds(
    bobDb.collection("users").where("discoverable", "==", true).get()
  );
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());

  // Bob CANNOT read or modify Alice's private PII doc (email, phone, 2FA)
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked" })
  );

  // Reject ghost field / @DocumentId 'id' poisoning
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      username: "bob_gp",
      displayName: "Bob",
      discoverable: true,
      profileCompleted: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Conversations & messages: E2EE human messages and private AI visibility", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Alice creates a direct conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      type: "direct",
      title: "Alice & Bob",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice sends E2EE human message visible to both Alice and Bob
  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_human_1")
      .set({
        conversationId: "conv_1",
        senderUid: ALICE_UID,
        senderType: "human",
        messageType: "text",
        memberUids: [ALICE_UID, BOB_UID],
        visibleToUids: [ALICE_UID, BOB_UID],
        ciphertext: "base64ciphertext==",
        iv: "base64iv==",
        ephemeralPublicKey: "base64pub==",
        ratchetCounter: 1,
        wrappedKeyByUid: { [ALICE_UID]: "k1", [BOB_UID]: "k2" },
        deliveryStatus: "sent",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Alice sends private AI prompt visible ONLY to Alice
  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_ai_1")
      .set({
        conversationId: "conv_1",
        senderUid: ALICE_UID,
        senderType: "ai_prompt",
        messageType: "ai_prompt",
        memberUids: [ALICE_UID, BOB_UID],
        visibleToUids: [ALICE_UID],
        aiPlaintext: "Summarize our plan privately",
        deliveryStatus: "read",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Bob can query messages visible to Bob, and gets msg_human_1, NOT msg_ai_1
  const bobMsgs = await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .where("visibleToUids", "array-contains", BOB_UID)
      .get()
  );
  if (bobMsgs.size !== 1) {
    throw new Error(`Expected Bob to see 1 message, saw ${bobMsgs.size}`);
  }
  await assertFails(
    bobDb
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_ai_1")
      .get()
  );

  // Eve (non-member) cannot read conversation or query Alice's/unfiltered messages
  await assertFails(eveDb.collection("conversations").doc("conv_1").get());
  await assertFails(
    eveDb
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );
  await assertFails(
    eveDb
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .where("visibleToUids", "array-contains", ALICE_UID)
      .get()
  );
});

test("Support tickets, Watch rooms, Dual screen, and Whiteboards enforce membership and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Support ticket
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("ticket_1").set({
      userId: ALICE_UID,
      ticketNumber: "TGR-10042",
      category: "technical",
      subject: "Audio check",
      description: "Testing microphone routing in call.",
      status: "open",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("support_tickets").doc("ticket_1").get());
  await assertSucceeds(
    aliceDb.collection("support_tickets").where("userId", "==", ALICE_UID).get()
  );

  // Watch room
  await assertSucceeds(
    aliceDb.collection("watch_rooms").doc("watch_1").set({
      hostUid: ALICE_UID,
      title: "Launch Keynote",
      videoUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
      memberUids: [ALICE_UID, BOB_UID],
      playing: true,
      positionMs: 12000,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("watch_rooms").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(eveDb.collection("watch_rooms").doc("watch_1").get());

  // Dual Screen session
  await assertSucceeds(
    aliceDb.collection("dual_sessions").doc("dual_1").set({
      hostUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      title: "Dual Screen Review",
      status: "active",
      hostSharing: true,
      guestSharing: false,
      voiceActive: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(eveDb.collection("dual_sessions").doc("dual_1").get());

  // Whiteboard + stroke
  await assertSucceeds(
    aliceDb.collection("whiteboards").doc("wb_1").set({
      ownerUid: ALICE_UID,
      title: "Architecture",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb
      .collection("whiteboards")
      .doc("wb_1")
      .collection("strokes")
      .doc("stroke_1")
      .set({
        authorUid: BOB_UID,
        memberUids: [ALICE_UID, BOB_UID],
        tool: "pen",
        colorHex: "#14B8A6",
        strokeWidth: 6.0,
        pointsJson: "[[10,10],[25,30]]",
        undone: false,
        createdAt: past,
      })
  );
  await assertFails(eveDb.collection("whiteboards").doc("wb_1").get());

  // Tampered future timestamp must fail
  await assertFails(
    aliceDb.collection("whiteboards").doc("wb_future").set({
      ownerUid: ALICE_UID,
      title: "Future",
      memberUids: [ALICE_UID],
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});
