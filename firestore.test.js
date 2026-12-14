const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_phonk_123";
const BOB_UID = "bob_funk_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTrackPayload(uid, trackId = "7eP1g", extra = {}) {
  return {
    userId: uid,
    trackId,
    title: "Drift Phonk Immortal",
    artistName: "PhonkMaster",
    artistHandle: "phonkmaster",
    genre: "Phonk",
    artworkUrl: "https://creatornode.audius.co/ipfs/QmArtwork",
    streamUrl: `https://api.audius.co/v1/tracks/${trackId}/stream`,
    durationSeconds: 185,
    createdAt: new Date(Date.now() - 2000),
    ...extra,
  };
}

function validPlaylistPayload(uid, extra = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Night Drift Phonk",
    description: "Late night highway phonk & electro funk",
    coverArtworkUrl: "https://creatornode.audius.co/ipfs/QmArtwork",
    trackCount: 0,
    createdAt: now,
    updatedAt: now,
    ...extra,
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

test("Unauthenticated user: cannot read or write favorites, playlists, or history", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favorites")
      .doc("7eP1g")
      .set(validTrackPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
});

test("Favorites: owner can create, list, get, and delete; rejects shadow fields and @DocumentId id key", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const favRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("favorites")
    .doc("7eP1g");

  await assertSucceeds(favRef.set(validTrackPayload(ALICE_UID, "7eP1g")));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
  await assertSucceeds(favRef.get());

  // Reject extra `id` field (conflicts with @DocumentId) and future timestamps
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favorites")
      .doc("3bK9x")
      .set({
        id: "3bK9x",
        ...validTrackPayload(ALICE_UID, "3bK9x"),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favorites")
      .doc("3bK9x")
      .set(
        validTrackPayload(ALICE_UID, "3bK9x", {
          createdAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Reject update (favorites are immutable)
  await assertFails(favRef.update({ title: "Tampered" }));

  // Delete succeeds
  await assertSucceeds(favRef.delete());
});

test("Cross-user isolation: Bob cannot read or write Alice's library", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_1")
      .set(validPlaylistPayload(ALICE_UID))
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_1")
      .update({ name: "Hijacked" })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("favorites")
      .doc("7eP1g")
      .set(validTrackPayload(BOB_UID, "7eP1g"))
  );
});

test("Playlists & playlist tracks: owner create, partial update, track add, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const playlistRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("playlists")
    .doc("pl_phonk");

  await assertSucceeds(playlistRef.set(validPlaylistPayload(ALICE_UID)));

  // Rename action
  await assertSucceeds(
    playlistRef.update({
      name: "Phonk & Funk Vol 2",
      description: "Updated mix",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    playlistRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Add track to existing playlist
  const trackRef = playlistRef.collection("tracks").doc("7eP1g");
  await assertSucceeds(trackRef.set(validTrackPayload(ALICE_UID, "7eP1g")));

  // Update playlist cover & trackCount
  await assertSucceeds(
    playlistRef.update({
      coverArtworkUrl: "https://creatornode.audius.co/ipfs/QmArtwork",
      trackCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject adding track to non-existent playlist
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("missing_playlist")
      .collection("tracks")
      .doc("7eP1g")
      .set(validTrackPayload(ALICE_UID, "7eP1g"))
  );

  await assertSucceeds(trackRef.delete());
  await assertSucceeds(playlistRef.delete());
});

test("History: owner can create and update playedAt while preserving createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const histRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("history")
    .doc("3bK9x");

  const initialTime = new Date(Date.now() - 5000);
  await assertSucceeds(
    histRef.set(
      validTrackPayload(ALICE_UID, "3bK9x", {
        title: "Midnight Electro Funk",
        genre: "Funk",
        createdAt: initialTime,
        playedAt: initialTime,
      })
    )
  );

  // Subsequent play updates playedAt
  await assertSucceeds(
    histRef.update({
      playedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating createdAt or userId
  await assertFails(
    histRef.update({
      createdAt: new Date(Date.now() - 500),
      playedAt: new Date(Date.now() - 500),
    })
  );
});
