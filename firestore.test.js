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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function makeUserPayload(uid, name = "سارة أحمد", handle = "sara_nabd") {
  const now = pastDate(5000);
  return {
    userId: uid,
    displayName: name,
    handle,
    bio: "صانعة محتوى قصير",
    publicProfile: true,
    followersCount: 0,
    followingCount: 0,
    likesCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function makeVideoPayload(creatorId, visibility = "PUBLIC") {
  const now = pastDate(5000);
  return {
    creatorId,
    creatorName: "سارة أحمد",
    creatorHandle: "sara_nabd",
    caption: "غروب سينمائي في القاهرة",
    hashtags: ["نبض", "سينما", "سفر"],
    category: "سينمائي",
    videoUri: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
    filterId: "NEON_CYBER",
    playbackSpeed: 1.0,
    rotationDegrees: 0,
    musicTitle: "إيقاع النيون",
    overlayText: "لحظة لا تُنسى",
    durationMs: 15000,
    visibility,
    likesCount: 0,
    commentsCount: 0,
    sharesCount: 0,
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

test("Unauthenticated user: denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").where("publicProfile", "==", true).get());
  await assertFails(unauthDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("videos").doc("vid_1").set(makeVideoPayload(ALICE_UID)));
});

test("UserProfile: create, owner partial update, shadow field & PII/immutability guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID)));

  // Valid partial update by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "سارة المبدعة",
      bio: "تصوير ومونتاج",
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...makeUserPayload(BOB_UID, "بوب", "bob_nabd"),
      isAdmin: true,
    })
  );

  // Reject cross-user profile edit
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "مخترق",
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt overwrite
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Filtered public profile query succeeds, unfiltered fails
  await assertSucceeds(aliceDb.collection("users").where("publicProfile", "==", true).get());
  await assertFails(aliceDb.collection("users").get());
});

test("VideoPost: create, filtered feed queries, creator edits, and @DocumentId `id` rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("videos").doc("vid_pub_1").set(makeVideoPayload(ALICE_UID, "PUBLIC")));
  await assertSucceeds(aliceDb.collection("videos").doc("vid_priv_1").set(makeVideoPayload(ALICE_UID, "PRIVATE")));

  // Reject @DocumentId "id" key in document body
  await assertFails(
    aliceDb.collection("videos").doc("vid_bad_id").set({
      id: "vid_bad_id",
      ...makeVideoPayload(ALICE_UID, "PUBLIC"),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("videos").doc("vid_future").set({
      ...makeVideoPayload(ALICE_UID, "PUBLIC"),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Bob can query PUBLIC videos, cannot read Alice's PRIVATE video, cannot run unfiltered list
  await assertSucceeds(bobDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(bobDb.collection("videos").doc("vid_pub_1").get());
  await assertFails(bobDb.collection("videos").doc("vid_priv_1").get());
  await assertFails(bobDb.collection("videos").get());

  // Alice can query her own videos (including private) via creatorId filter
  await assertSucceeds(aliceDb.collection("videos").where("creatorId", "==", ALICE_UID).get());

  // Bob cannot edit Alice's video caption
  await assertFails(
    bobDb.collection("videos").doc("vid_pub_1").update({
      caption: "تعديل غير مصرح",
      updatedAt: pastDate(500),
    })
  );
});

test("Atomic Like & Follow batch writes and Comments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID)));
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, "عمر", "omar_nabd")));
  await assertSucceeds(aliceDb.collection("videos").doc("vid_1").set(makeVideoPayload(ALICE_UID, "PUBLIC")));

  // Bob atomically likes vid_1
  const likeBatch = bobDb.batch();
  likeBatch.set(bobDb.collection("videos").doc("vid_1").collection("likes").doc(BOB_UID), {
    userId: BOB_UID,
    videoId: "vid_1",
    createdAt: pastDate(1000),
  });
  likeBatch.set(bobDb.collection("users").doc(BOB_UID).collection("likedVideos").doc("vid_1"), {
    userId: BOB_UID,
    videoId: "vid_1",
    createdAt: pastDate(1000),
  });
  likeBatch.update(bobDb.collection("videos").doc("vid_1"), {
    likesCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(likeBatch.commit());

  // Direct spoofed likesCount increment WITHOUT creating like doc must fail
  await assertFails(
    aliceDb.collection("videos").doc("vid_1").update({
      likesCount: 99,
      updatedAt: pastDate(500),
    })
  );

  // Bob atomically follows Alice
  const followBatch = bobDb.batch();
  followBatch.set(bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID), {
    targetUserId: ALICE_UID,
    targetDisplayName: "سارة أحمد",
    targetHandle: "sara_nabd",
    createdAt: pastDate(900),
  });
  followBatch.update(bobDb.collection("users").doc(ALICE_UID), {
    followersCount: 1,
    updatedAt: pastDate(900),
  });
  followBatch.update(bobDb.collection("users").doc(BOB_UID), {
    followingCount: 1,
    updatedAt: pastDate(900),
  });
  await assertSucceeds(followBatch.commit());

  // Bob comments on vid_1
  const commentBatch = bobDb.batch();
  commentBatch.set(bobDb.collection("videos").doc("vid_1").collection("comments").doc("c_1"), {
    videoId: "vid_1",
    videoCreatorId: ALICE_UID,
    videoVisibility: "PUBLIC",
    authorId: BOB_UID,
    authorName: "عمر",
    text: "تصوير رائع جداً!",
    createdAt: pastDate(800),
  });
  commentBatch.update(bobDb.collection("videos").doc("vid_1"), {
    commentsCount: 1,
    updatedAt: pastDate(800),
  });
  await assertSucceeds(commentBatch.commit());

  // Query comments with videoVisibility == PUBLIC succeeds
  await assertSucceeds(
    aliceDb
      .collection("videos")
      .doc("vid_1")
      .collection("comments")
      .where("videoVisibility", "==", "PUBLIC")
      .get()
  );

  // Alice (video creator) can delete Bob's comment; Bob cannot delete after another user's comment
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_1").collection("comments").doc("c_1").delete()
  );
});

function makeLiveStreamPayload(hostId, overrides = {}) {
  const now = pastDate(4000);
  return {
    hostId,
    hostName: "سارة أحمد",
    hostHandle: "sara_ytok",
    title: "بث مباشر - دردشة وتصوير",
    category: "سينمائي",
    status: "LIVE",
    micMuted: false,
    viewersCount: 0,
    heartsCount: 0,
    messagesCount: 0,
    lastReactionSeq: 0,
    startedAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("LiveStream: create, lobby list, host controls, preview frame, and cross-user denial", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauth denied
  await assertFails(unauthDb.collection("liveStreams").where("status", "==", "LIVE").get());
  await assertFails(unauthDb.collection("liveStreams").doc("live_1").set(makeLiveStreamPayload(ALICE_UID)));

  // Reject ghost field / @DocumentId "id" / non-zero initial counters
  await assertFails(
    aliceDb.collection("liveStreams").doc("live_bad_id").set({
      id: "live_bad_id",
      ...makeLiveStreamPayload(ALICE_UID),
    })
  );
  await assertFails(
    aliceDb.collection("liveStreams").doc("live_bad_count").set(
      makeLiveStreamPayload(ALICE_UID, { viewersCount: 10 })
    )
  );
  await assertFails(
    aliceDb.collection("liveStreams").doc("live_bad_status").set(
      makeLiveStreamPayload(ALICE_UID, { status: "ENDED" })
    )
  );

  // Valid live stream creation by Alice
  await assertSucceeds(aliceDb.collection("liveStreams").doc("live_1").set(makeLiveStreamPayload(ALICE_UID)));

  // Filtered lobby query succeeds, unfiltered fails
  await assertSucceeds(bobDb.collection("liveStreams").where("status", "==", "LIVE").get());
  await assertFails(bobDb.collection("liveStreams").get());

  // Host updates mic, pinnedMessage, and previewFrameData
  await assertSucceeds(
    aliceDb.collection("liveStreams").doc("live_1").update({
      micMuted: true,
      pinnedMessage: "مرحباً بالجميع في بث واي توك!",
      previewFrameData: "base64previewdata",
      updatedAt: pastDate(500),
    })
  );

  // Oversized preview frame rejected (> 120000 chars)
  await assertFails(
    aliceDb.collection("liveStreams").doc("live_1").update({
      previewFrameData: "a".repeat(120001),
      updatedAt: pastDate(400),
    })
  );

  // Bob cannot edit Alice's stream title or mic state
  await assertFails(
    bobDb.collection("liveStreams").doc("live_1").update({
      title: "عنوان مخترق",
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    bobDb.collection("liveStreams").doc("live_1").update({
      micMuted: false,
      updatedAt: pastDate(300),
    })
  );
});

test("LiveStream: atomic viewer join/leave, chat, reactions, and terminal ENDED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("liveStreams").doc("live_1").set(makeLiveStreamPayload(ALICE_UID)));

  // Spoofed viewersCount increment without viewer doc fails
  await assertFails(
    bobDb.collection("liveStreams").doc("live_1").update({
      viewersCount: 1,
      updatedAt: pastDate(1500),
    })
  );

  // Atomic viewer join succeeds
  const joinBatch = bobDb.batch();
  joinBatch.set(bobDb.collection("liveStreams").doc("live_1").collection("viewers").doc(BOB_UID), {
    streamId: "live_1",
    userId: BOB_UID,
    displayName: "عمر",
    joinedAt: pastDate(1400),
  });
  joinBatch.update(bobDb.collection("liveStreams").doc("live_1"), {
    viewersCount: 1,
    updatedAt: pastDate(1400),
  });
  await assertSucceeds(joinBatch.commit());

  // Bob sends chat message (hostBadge=true must fail for non-host)
  await assertFails(
    bobDb.collection("liveStreams").doc("live_1").collection("messages").doc("msg_spoof").set({
      streamId: "live_1",
      streamHostId: ALICE_UID,
      streamStatus: "LIVE",
      authorId: BOB_UID,
      authorName: "عمر",
      hostBadge: true,
      text: "أنا المضيف!",
      createdAt: pastDate(1200),
    })
  );

  // Valid chat message + messagesCount increment batch
  const msgBatch = bobDb.batch();
  msgBatch.set(bobDb.collection("liveStreams").doc("live_1").collection("messages").doc("msg_1"), {
    streamId: "live_1",
    streamHostId: ALICE_UID,
    streamStatus: "LIVE",
    authorId: BOB_UID,
    authorName: "عمر",
    hostBadge: false,
    text: "بث رائع جداً!",
    createdAt: pastDate(1100),
  });
  msgBatch.update(bobDb.collection("liveStreams").doc("live_1"), {
    messagesCount: 1,
    updatedAt: pastDate(1100),
  });
  await assertSucceeds(msgBatch.commit());

  // Filtered messages query succeeds
  await assertSucceeds(
    bobDb
      .collection("liveStreams")
      .doc("live_1")
      .collection("messages")
      .where("streamStatus", "==", "LIVE")
      .get()
  );

  // Host sends message with hostBadge=true
  await assertSucceeds(
    aliceDb.collection("liveStreams").doc("live_1").collection("messages").doc("msg_host").set({
      streamId: "live_1",
      streamHostId: ALICE_UID,
      streamStatus: "LIVE",
      authorId: ALICE_UID,
      authorName: "سارة أحمد",
      hostBadge: true,
      text: "أهلاً بك يا عمر!",
      createdAt: pastDate(1000),
    })
  );

  // Reaction burst update succeeds (+1 heart, +1 seq)
  await assertSucceeds(
    bobDb.collection("liveStreams").doc("live_1").update({
      heartsCount: 1,
      lastReactionEmoji: "❤️",
      lastReactionSeq: 1,
      updatedAt: pastDate(900),
    })
  );

  // Atomic viewer leave succeeds
  const leaveBatch = bobDb.batch();
  leaveBatch.delete(bobDb.collection("liveStreams").doc("live_1").collection("viewers").doc(BOB_UID));
  leaveBatch.update(bobDb.collection("liveStreams").doc("live_1"), {
    viewersCount: 0,
    updatedAt: pastDate(800),
  });
  await assertSucceeds(leaveBatch.commit());

  // Bob cannot end Alice's stream
  await assertFails(
    bobDb.collection("liveStreams").doc("live_1").update({
      status: "ENDED",
      viewersCount: 0,
      endedAt: pastDate(700),
      updatedAt: pastDate(700),
    })
  );

  // Alice ends stream (terminal lock)
  await assertSucceeds(
    aliceDb.collection("liveStreams").doc("live_1").update({
      status: "ENDED",
      viewersCount: 0,
      endedAt: pastDate(600),
      updatedAt: pastDate(600),
    })
  );

  // After ENDED: no more reactions, messages, or re-opening
  await assertFails(
    bobDb.collection("liveStreams").doc("live_1").update({
      heartsCount: 2,
      lastReactionEmoji: "🔥",
      lastReactionSeq: 2,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("liveStreams").doc("live_1").update({
      status: "LIVE",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    bobDb.collection("liveStreams").doc("live_1").collection("messages").doc("msg_after").set({
      streamId: "live_1",
      streamHostId: ALICE_UID,
      streamStatus: "LIVE",
      authorId: BOB_UID,
      authorName: "عمر",
      hostBadge: false,
      text: "هل انتهى البث؟",
      createdAt: pastDate(300),
    })
  );

  // Bob cannot read ENDED stream, Alice (host) can still read and delete
  await assertFails(bobDb.collection("liveStreams").doc("live_1").get());
  await assertSucceeds(aliceDb.collection("liveStreams").doc("live_1").get());
  await assertSucceeds(aliceDb.collection("liveStreams").doc("live_1").delete());
});

test("SavedVideos, BlockedUsers, and Notifications rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("videos").doc("vid_1").set(makeVideoPayload(ALICE_UID, "PUBLIC")));

  // Bob saves vid_1, cannot read Alice's savedVideos
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("savedVideos").doc("vid_1").set({
      userId: BOB_UID,
      videoId: "vid_1",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("savedVideos").get()
  );

  // Bob blocks Alice, cannot block himself
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("blockedUsers").doc(ALICE_UID).set({
      userId: BOB_UID,
      targetUserId: ALICE_UID,
      targetDisplayName: "سارة أحمد",
      createdAt: pastDate(900),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("blockedUsers").doc(BOB_UID).set({
      userId: BOB_UID,
      targetUserId: BOB_UID,
      createdAt: pastDate(900),
    })
  );

  // Bob sends LIKE notification to Alice (readState=false)
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      recipientId: ALICE_UID,
      actorId: BOB_UID,
      actorName: "عمر",
      type: "LIKE",
      targetId: "vid_1",
      previewText: "أعجب بفيديوك",
      readState: false,
      createdAt: pastDate(800),
    })
  );
  // Bob cannot spoof actorId or read Alice's notifications
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_spoof").set({
      recipientId: ALICE_UID,
      actorId: ALICE_UID,
      actorName: "مزيف",
      type: "FOLLOW",
      readState: false,
      createdAt: pastDate(700),
    })
  );
  // Alice marks notification as read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").update({
      readState: true,
    })
  );
});

test("Conversations, Direct Messages, and Reports rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid_003").firestore();
  const convId = `${ALICE_UID}_${BOB_UID}`;

  // Alice creates conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "سارة", [BOB_UID]: "عمر" },
      lastMessageText: "أهلاً يا عمر!",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: pastDate(1000),
      createdAt: pastDate(1000),
    })
  );

  // Alice sends first message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_1").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "سارة",
      text: "أهلاً يا عمر!",
      createdAt: pastDate(900),
    })
  );

  // Bob can read conversation & query messages with array-contains
  await assertSucceeds(
    bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Charlie (outsider) denied on conversation and messages
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Report creation & immutability
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      targetType: "VIDEO",
      targetId: "vid_1",
      reason: "محتوى غير لائق",
      details: "وصف إضافي",
      status: "OPEN",
      createdAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("reports").doc("rep_1").update({ status: "CLOSED" }));
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertSucceeds(bobDb.collection("reports").where("reporterId", "==", BOB_UID).get());
});
