const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require("@firebase/rules-unit-testing");
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp
} = require("firebase/firestore");

const PROJECT_ID = "black-city-466409";
const DATABASE_ID = "ai-studio-android-blackmes-a4776233-c04e-41a3-8548-43abbf1ce2d6";

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085
    }
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

test("unauthenticated users cannot read or write bookmarks or mini_apps", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(getDoc(doc(unauthDb, "users/alice/bookmarks/bm_1")));
  await assertFails(
    setDoc(doc(unauthDb, "users/alice/bookmarks/bm_1"), {
      ownerUid: "alice",
      title: "Secret",
      category: "Note",
      pinned: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertFails(getDoc(doc(unauthDb, "users/alice/mini_apps/app_1")));
});

test("owner can create, update, read, and delete bookmark; other user is denied", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DATABASE_ID);
  const bmRefAlice = doc(aliceDb, "users/alice/bookmarks/bm_1");
  const bmRefBob = doc(bobDb, "users/alice/bookmarks/bm_1");

  await assertSucceeds(
    setDoc(bmRefAlice, {
      ownerUid: "alice",
      title: "Saved Link",
      note: "Channel update link",
      link: "https://t.me/telegram",
      category: "Link",
      pinned: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await assertSucceeds(getDoc(bmRefAlice));
  await assertFails(getDoc(bmRefBob));
  await assertFails(deleteDoc(bmRefBob));

  await assertSucceeds(
    updateDoc(bmRefAlice, {
      title: "Updated Link",
      pinned: false,
      updatedAt: serverTimestamp()
    })
  );

  await assertFails(
    updateDoc(bmRefAlice, {
      ownerUid: "bob",
      updatedAt: serverTimestamp()
    })
  );

  await assertSucceeds(deleteDoc(bmRefAlice));
});

test("invalid bookmark payload and unknown collection are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);

  await assertFails(
    setDoc(doc(aliceDb, "users/alice/bookmarks/bad_cat"), {
      ownerUid: "alice",
      title: "Bad",
      category: "InvalidCategory",
      pinned: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await assertFails(
    setDoc(doc(aliceDb, "users/alice/bookmarks/empty_title"), {
      ownerUid: "alice",
      title: "",
      category: "Note",
      pinned: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await assertFails(
    setDoc(doc(aliceDb, "other_collection/doc_1"), {
      hello: "world"
    })
  );
});

test("owner can create and delete pinned mini app shortcut", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DATABASE_ID);

  await assertSucceeds(
    setDoc(doc(aliceDb, "users/alice/mini_apps/wallet_bot"), {
      ownerUid: "alice",
      botUsername: "wallet",
      title: "Wallet Mini App",
      startParam: "home",
      launchUrl: "https://t.me/wallet?startapp=home",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await assertSucceeds(getDoc(doc(aliceDb, "users/alice/mini_apps/wallet_bot")));
  await assertFails(
    setDoc(doc(bobDb, "users/alice/mini_apps/wallet_bot_hack"), {
      ownerUid: "bob",
      botUsername: "wallet",
      title: "Hijack",
      launchUrl: "https://t.me/wallet",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await assertSucceeds(deleteDoc(doc(aliceDb, "users/alice/mini_apps/wallet_bot")));
});
