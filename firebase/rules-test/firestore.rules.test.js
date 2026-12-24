/**
 * The Firestore rules, run against the emulator with the file the
 * project deploys: `firebase/firestore.rules`. Start with `npm test` in this folder.
 */

import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { collection, deleteDoc, doc, getDoc, getDocs, query, setDoc, updateDoc, where } from "firebase/firestore";

let testEnv;

const signedIn = (uid, provider, entitlements) =>
  testEnv.authenticatedContext(uid, { firebase: { sign_in_provider: provider }, revenueCatEntitlements: entitlements }).firestore();

const plus = (uid) => signedIn(uid, "google.com", ["plus"]);
const free = (uid) => signedIn(uid, "google.com", []);
const guest = (uid, entitlements = []) => signedIn(uid, "anonymous", entitlements);
const nobody = () => testEnv.unauthenticatedContext().firestore();

const deck = (changes = {}) => ({ owner: "owner", name: "Deck", level: "CASUAL", cards: [], status: "PRIVATE", ...changes });
const report = (changes = {}) => ({ deckId: "APPROVED", cardId: "c1", reporter: "other", ...changes });
const deckDoc = (db, id) => doc(db, "customDecks", id);
const decksWhere = (db, field, value) => getDocs(query(collection(db, "customDecks"), where(field, "==", value)));
const reportDoc = (db, id) => doc(db, "deckReports", id);

const STATUSES = ["PRIVATE", "PENDING", "APPROVED", "REJECTED"];

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: "clink-rules-test",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") },
  });
});

after(async () => {
  await testEnv?.cleanup();
});

/** One deck of `owner` per status, its id being the status; an admin; one report by `reporter`. */
beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const status of STATUSES) await setDoc(deckDoc(db, status), deck({ status }));
    await setDoc(doc(db, "admins", "admin"), { name: "admin" });
    await setDoc(reportDoc(db, "APPROVED_reporter"), report({ reporter: "reporter" }));
  });
});

describe("D4: own decks", () => {
  test("signed out: no read, no create", async () => {
    await assertFails(getDoc(deckDoc(nobody(), "APPROVED")));
    await assertFails(setDoc(deckDoc(nobody(), "new"), deck()));
  });

  test("only a signed-in Clink+ user creates, and only for themselves", async () => {
    await assertSucceeds(setDoc(deckDoc(plus("owner"), "new"), deck()));
    await assertFails(setDoc(deckDoc(free("owner"), "new2"), deck()));
    await assertFails(setDoc(deckDoc(guest("owner", ["plus"]), "new3"), deck()));
    await assertFails(setDoc(deckDoc(plus("other"), "new4"), deck()));
  });

  const { name: _, ...nameless } = deck();
  const invalid = {
    "empty name": deck({ name: "" }),
    "31 character name": deck({ name: "x".repeat(31) }),
    "unknown level": deck({ level: "X" }),
    "101 cards": deck({ cards: Array(101).fill({}) }),
    "extra field": deck({ extra: 1 }),
    "missing field": nameless,
  };
  for (const [what, data] of Object.entries(invalid)) {
    test(`${what} is refused`, () => assertFails(setDoc(deckDoc(plus("owner"), "new"), data)));
  }

  test("30 characters and 100 cards are allowed", () =>
    assertSucceeds(setDoc(deckDoc(plus("owner"), "new"), deck({ name: "x".repeat(30), cards: Array(100).fill({}) }))));

  test("without Clink+ the owner still reads and deletes, but can't update", async () => {
    await assertSucceeds(getDoc(deckDoc(free("owner"), "PRIVATE")));
    await assertFails(setDoc(deckDoc(free("owner"), "PRIVATE"), deck({ name: "New" })));
    await assertSucceeds(deleteDoc(deckDoc(free("owner"), "PRIVATE")));
  });

  test("nobody else updates or deletes a deck, or takes it over", async () => {
    for (const status of STATUSES) {
      await assertFails(setDoc(deckDoc(plus("other"), status), deck({ name: "New" })));
      await assertFails(setDoc(deckDoc(plus("other"), status), deck({ owner: "other" })));
      await assertFails(deleteDoc(deckDoc(plus("other"), status)));
    }
  });
});

describe("P3: approval", () => {
  test("the owner sends a deck but never approves or rejects it", async () => {
    const db = plus("owner");
    await assertSucceeds(setDoc(deckDoc(db, "new"), deck({ status: "PENDING" })));
    await assertFails(setDoc(deckDoc(db, "new2"), deck({ status: "APPROVED" })));
    await assertFails(setDoc(deckDoc(db, "new3"), deck({ status: "REJECTED" })));
    await assertFails(updateDoc(deckDoc(db, "PENDING"), { status: "APPROVED" }));
  });

  test("an approved deck can't be changed and stay approved", async () => {
    await assertFails(updateDoc(deckDoc(plus("owner"), "APPROVED"), { name: "New" }));
    await assertSucceeds(updateDoc(deckDoc(plus("owner"), "APPROVED"), { name: "New", status: "PENDING" }));
  });

  test("others, guests too, read approved decks only", async () => {
    for (const db of [free("other"), guest("other")]) {
      await assertSucceeds(getDoc(deckDoc(db, "APPROVED")));
      for (const status of ["PRIVATE", "PENDING", "REJECTED"]) await assertFails(getDoc(deckDoc(db, status)));
      await assertFails(getDoc(deckDoc(db, "missing")));
    }
  });

  test("only the owner and admins list decks", async () => {
    await assertFails(getDocs(collection(plus("other"), "customDecks")));
    await assertFails(getDocs(collection(plus("owner"), "customDecks")));
    await assertFails(decksWhere(plus("other"), "status", "APPROVED"));
    await assertFails(decksWhere(plus("other"), "owner", "owner"));
    await assertSucceeds(decksWhere(plus("owner"), "owner", "owner"));
    await assertSucceeds(decksWhere(free("admin"), "status", "PENDING"));
  });

  test("an admin changes the status, nothing else", async () => {
    const db = free("admin");
    await assertSucceeds(updateDoc(deckDoc(db, "PENDING"), { status: "APPROVED" }));
    await assertSucceeds(updateDoc(deckDoc(db, "APPROVED"), { status: "REJECTED" }));
    await assertFails(updateDoc(deckDoc(db, "PENDING"), { status: "PRIVATE" }));
    await assertFails(updateDoc(deckDoc(db, "PRIVATE"), { status: "APPROVED", cards: [{ text: "x" }] }));
    await assertFails(updateDoc(deckDoc(plus("other"), "PENDING"), { status: "APPROVED" }));
  });

  test("nobody makes admins from the app; one sees only one's own entry", async () => {
    await assertSucceeds(getDoc(doc(free("admin"), "admins", "admin")));
    await assertSucceeds(getDoc(doc(free("other"), "admins", "other")));
    await assertFails(getDoc(doc(free("other"), "admins", "admin")));
    await assertFails(setDoc(doc(plus("other"), "admins", "other"), {}));
    await assertFails(setDoc(doc(free("admin"), "admins", "other"), {}));
  });
});

describe("P3: reports", () => {
  test("anyone signed in reports a card of an approved deck, once per deck", async () => {
    await assertSucceeds(setDoc(reportDoc(guest("other"), "APPROVED_other"), report()));
    await assertSucceeds(setDoc(reportDoc(guest("other"), "APPROVED_other"), report({ cardId: "c2" })));
    await assertFails(setDoc(reportDoc(nobody(), "APPROVED_other"), report()));
  });

  test("a report that isn't one's own, or isn't well formed, is refused", async () => {
    const db = free("other");
    await assertFails(setDoc(reportDoc(db, "PENDING_other"), report({ deckId: "PENDING" })));
    await assertFails(setDoc(reportDoc(db, "missing_other"), report({ deckId: "missing" })));
    await assertFails(setDoc(reportDoc(db, "APPROVED_owner"), report({ reporter: "owner" })));
    await assertFails(setDoc(reportDoc(db, "another"), report()));
    await assertFails(setDoc(reportDoc(db, "APPROVED_other"), report({ extra: 1 })));
    await assertFails(setDoc(reportDoc(db, "APPROVED_other"), report({ cardId: "x".repeat(33) })));
  });

  test("only admins list all reports; one lists one's own", async () => {
    const own = (db, uid) => getDocs(query(collection(db, "deckReports"), where("reporter", "==", uid)));
    await assertSucceeds(getDocs(collection(free("admin"), "deckReports")));
    await assertSucceeds(own(free("reporter"), "reporter"));
    await assertFails(getDocs(collection(free("other"), "deckReports")));
    await assertFails(own(free("other"), "reporter"));
  });

  test("only the reporter and admins delete a report", async () => {
    await assertFails(deleteDoc(reportDoc(free("other"), "APPROVED_reporter")));
    await assertSucceeds(deleteDoc(reportDoc(free("reporter"), "APPROVED_reporter")));
    await assertSucceeds(setDoc(reportDoc(free("reporter"), "APPROVED_reporter"), report({ reporter: "reporter" })));
    await assertSucceeds(deleteDoc(reportDoc(free("admin"), "APPROVED_reporter")));
  });
});

describe("reported players", () => {
  const playerReport = (changes = {}) => ({ reporter: "alice", reported: "bob", name: "Bob", text: "hi", ...changes });
  const playerReports = (db) => collection(db, "playerReports");
  const at = (db, id) => doc(db, "playerReports", id);

  beforeEach(() => testEnv.withSecurityRulesDisabled((context) => setDoc(at(context.firestore(), "r1"), playerReport())));

  test("anyone signed in reports, guests too", async () => {
    await assertSucceeds(setDoc(at(free("alice"), "new"), playerReport()));
    await assertSucceeds(setDoc(at(guest("alice"), "new2"), playerReport()));
    await assertFails(setDoc(at(nobody(), "new3"), playerReport()));
  });

  test("only as oneself, about someone else", async () => {
    await assertFails(setDoc(at(free("alice"), "new"), playerReport({ reporter: "carol" })));
    await assertFails(setDoc(at(free("alice"), "new"), playerReport({ reported: "alice" })));
  });

  test("exactly the four fields", async () => {
    await assertFails(setDoc(at(free("alice"), "new"), playerReport({ extra: 1 })));
    const { text, ...withoutText } = playerReport();
    await assertFails(setDoc(at(free("alice"), "new"), withoutText));
  });

  test("the text has up to 300 characters, the name up to 20", async () => {
    await assertSucceeds(setDoc(at(free("alice"), "empty"), playerReport({ text: "" })));
    await assertSucceeds(setDoc(at(free("alice"), "long"), playerReport({ text: "a".repeat(300) })));
    await assertFails(setDoc(at(free("alice"), "longer"), playerReport({ text: "a".repeat(301) })));
    await assertFails(setDoc(at(free("alice"), "name"), playerReport({ name: "a".repeat(21) })));
  });

  test("the reporter reads, lists and deletes one's own", async () => {
    await assertSucceeds(getDoc(at(free("alice"), "r1")));
    await assertSucceeds(getDocs(query(playerReports(free("alice")), where("reporter", "==", "alice"))));
    await assertSucceeds(deleteDoc(at(free("alice"), "r1")));
  });

  test("the reported player and others neither read nor delete", async () => {
    for (const uid of ["bob", "carol"]) {
      await assertFails(getDoc(at(free(uid), "r1")));
      await assertFails(deleteDoc(at(free(uid), "r1")));
      await assertFails(getDocs(playerReports(free(uid))));
    }
  });

  test("admins list and delete all", async () => {
    await assertSucceeds(getDocs(playerReports(free("admin"))));
    await assertSucceeds(deleteDoc(at(free("admin"), "r1")));
  });

  test("nobody changes a report", async () => {
    for (const uid of ["alice", "bob", "admin"]) await assertFails(updateDoc(at(free(uid), "r1"), { text: "other" }));
  });
});

describe("paid cards and Clink+ picks", () => {
  const cards = (db, id) => getDoc(doc(db, "packCards", id));
  const picks = (db, uid = "u") => doc(db, "plusPicks", uid);
  const rights = (...entitlements) => signedIn("u", "google.com", entitlements);
  const picked = (...themeIds) =>
    testEnv.withSecurityRulesDisabled((context) => setDoc(picks(context.firestore()), { themeIds }));

  beforeEach(async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      const db = context.firestore();
      await setDoc(doc(db, "packs", "truth-spicy"), { access: "PLUS" });
      await setDoc(doc(db, "packs", "truth-office"), { access: "THEME", theme: "office" });
      for (const id of ["truth-spicy", "truth-office"]) await setDoc(doc(db, "packCards", id), { cards: [] });
      for (const id of ["office", "couples", "night2am"]) await setDoc(doc(db, "themes", id), { level: "CASUAL" });
    });
  });

  test("Spicy cards need Clink+", async () => {
    await assertFails(cards(rights(), "truth-spicy"));
    await assertFails(cards(nobody(), "truth-spicy"));
    await assertSucceeds(cards(rights("plus"), "truth-spicy"));
  });

  test("a theme's cards need the theme bought, or picked with an active Clink+", async () => {
    await assertSucceeds(cards(rights("pack_office"), "truth-office"));
    await assertFails(cards(rights("plus"), "truth-office"));
    await picked("office");
    await assertSucceeds(cards(rights("plus"), "truth-office"));
    await assertFails(cards(rights(), "truth-office"));
  });

  test("themes are read by anyone and written by nobody", async () => {
    await assertSucceeds(getDoc(doc(rights(), "themes", "office")));
    await assertFails(setDoc(doc(rights("plus"), "themes", "office"), {}));
  });

  test("Clink+ picks two existing themes", async () => {
    await assertFails(setDoc(picks(rights("plus")), { themeIds: ["office", "couples", "night2am"] }));
    await assertFails(setDoc(picks(rights()), { themeIds: ["office", "couples"] }));
    await assertFails(setDoc(picks(rights("plus")), { themeIds: ["office", "office"] }));
    await assertFails(setDoc(picks(rights("plus")), { themeIds: ["ghost"] }));
    await assertFails(setDoc(picks(rights("plus")), { themeIds: ["office"], extra: 1 }));
    await assertFails(setDoc(picks(rights("plus", "pack_office")), { themeIds: ["office"] }));
    await assertFails(setDoc(picks(guest("u", ["plus"])), { themeIds: ["office"] }));
    await assertSucceeds(setDoc(picks(rights("plus")), { themeIds: ["office", "couples"] }));
  });

  test("a pick goes away only once its theme is bought", async () => {
    await picked("office", "couples");
    await assertFails(setDoc(picks(rights("plus")), { themeIds: ["couples"] }));
    await assertFails(setDoc(picks(rights("plus")), { themeIds: ["night2am", "couples"] }));
    await assertFails(deleteDoc(picks(rights("plus"))));
    await assertSucceeds(setDoc(picks(rights("plus", "pack_office")), { themeIds: ["couples"] }));
    await picked("office", "couples");
    await assertSucceeds(setDoc(picks(rights("pack_office")), { themeIds: ["couples"] }));
  });

  test("a second pick needs an active Clink+", async () => {
    await picked("office");
    await assertFails(setDoc(picks(rights()), { themeIds: ["office", "couples"] }));
    await assertSucceeds(setDoc(picks(rights("plus")), { themeIds: ["office", "couples"] }));
  });

  test("nobody reads someone else's picks", async () => {
    await assertFails(getDoc(picks(rights("plus"), "someone")));
  });
});
