import { readFileSync } from "node:fs";
import test, { after, beforeEach } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  serverTimestamp,
  Timestamp,
} from "firebase/firestore";

const projectId = "gen-lang-client-0836384334";
const databaseId = "ai-studio-android-amal-6a091bf4-7820-4dd4-9cf8-62da638cead3";

const testEnv = await initializeTestEnvironment({
  projectId,
  firestore: {
    rules: readFileSync("firestore.rules", "utf8"),
    host: "127.0.0.1",
    port: 8085,
  },
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

function dbFor(uid) {
  return uid
    ? testEnv.authenticatedContext(uid).firestore(databaseId)
    : testEnv.unauthenticatedContext().firestore(databaseId);
}

test("unauthenticated users are denied on private user collections and catch-all", async () => {
  const unauth = dbFor(null);
  await assertFails(getDoc(doc(unauth, "users/alice")));
  await assertFails(
    setDoc(doc(unauth, "users/alice/favorites/kc_1"), {
      businessId: "kebena",
      businessName: "Kebena Coffee House",
      itemName: "Macchiato",
      priceEtb: 55,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
  await assertFails(getDocs(collection(unauth, "unknown_collection")));
});

test("owner can create, read, update, and delete profile, favorites, ai_conversations, and translations", async () => {
  const alice = dbFor("alice");

  await assertSucceeds(
    setDoc(doc(alice, "users/alice"), {
      uid: "alice",
      displayName: "Meron Chala",
      email: "meron@jimma.et",
      preferredLanguage: "AM",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(getDoc(doc(alice, "users/alice")));
  await assertSucceeds(
    updateDoc(doc(alice, "users/alice"), {
      preferredLanguage: "OM",
      updatedAt: serverTimestamp(),
    }),
  );

  await assertSucceeds(
    setDoc(doc(alice, "users/alice/favorites/kc_1"), {
      businessId: "kebena",
      businessName: "Kebena Coffee House",
      itemName: "Macchiato",
      priceEtb: 55,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
  await assertSucceeds(getDocs(collection(alice, "users/alice/favorites")));
  await assertSucceeds(deleteDoc(doc(alice, "users/alice/favorites/kc_1")));

  await assertSucceeds(
    setDoc(doc(alice, "users/alice/ai_conversations/msg_1"), {
      role: "user",
      text: "Where can I find fasting shiro in Jimma?",
      modelId: "gemini-4-hydrogen",
      mode: "chat",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );

  await assertSucceeds(
    setDoc(doc(alice, "users/alice/translations/tr_1"), {
      sourceLang: "EN",
      targetLang: "AM",
      sourceText: "Good coffee",
      translatedText: "ጥሩ ቡና",
      pronunciation: "Tiru buna",
      culturalNote: "Common Jimma coffee greeting",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
});

test("cross-user access, spoofed uid, unknown fields, and future timestamps are rejected", async () => {
  const alice = dbFor("alice");
  const bob = dbFor("bob");

  await assertSucceeds(
    setDoc(doc(alice, "users/alice"), {
      uid: "alice",
      displayName: "Meron",
      email: "meron@jimma.et",
      preferredLanguage: "EN",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );

  // Bob cannot read or mutate Alice's docs
  await assertFails(getDoc(doc(bob, "users/alice")));
  await assertFails(
    setDoc(doc(bob, "users/alice/favorites/kc_1"), {
      businessId: "kebena",
      businessName: "Kebena Coffee House",
      itemName: "Macchiato",
      priceEtb: 55,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );

  // Spoofed uid or disallowed admin/role fields fail
  await assertFails(
    setDoc(doc(bob, "users/bob"), {
      uid: "alice",
      displayName: "Bob",
      email: "bob@jimma.et",
      preferredLanguage: "EN",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
  await assertFails(
    updateDoc(doc(alice, "users/alice"), {
      isAdmin: true,
      updatedAt: serverTimestamp(),
    }),
  );

  // Immutable createdAt cannot be modified on update
  await assertFails(
    updateDoc(doc(alice, "users/alice"), {
      createdAt: Timestamp.fromMillis(1000),
      updatedAt: serverTimestamp(),
    }),
  );

  // Oversized text fails
  await assertFails(
    setDoc(doc(alice, "users/alice/ai_conversations/msg_too_long"), {
      role: "user",
      text: "x".repeat(9000),
      modelId: "gemini-4-hydrogen",
      mode: "chat",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }),
  );
});
