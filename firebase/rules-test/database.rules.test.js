/**
 * The Realtime Database rules, run against the emulator.
 *
 * These are the rules the project deploys: `firebase/database.rules.json`, read straight off disk. Start the suite
 * with `npm test` in this folder — it wraps `firebase emulators:exec`, which starts the emulator and stops it again.
 *
 * The first test is the one that matters most: it asserts a DENIAL. An emulator running without these rules permits
 * everything, so a suite of allowances alone would go green while proving nothing.
 */

import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { get, ref, serverTimestamp, set, update } from "firebase/database";

const PROJECT_ID = "clink-rules-test";

/** The lobby every test starts from: host `host`, one member `m1`, open. */
const LOBBY = "lobbies/L1";

let testEnv;

/** A client acting as [uid]; no argument means nobody is signed in. */
function as(uid) {
  return (uid ? testEnv.authenticatedContext(uid) : testEnv.unauthenticatedContext()).database();
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    database: { rules: readFileSync(new URL("../database.rules.json", import.meta.url), "utf8") },
  });
});

after(async () => {
  await testEnv?.cleanup();
});

beforeEach(async () => {
  await testEnv.clearDatabase();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await set(ref(context.database(), LOBBY), {
      meta: { hostUid: "host", status: "open", game: "SPIN_THE_BOTTLE", level: "CASUAL", hostName: "Mehmet" },
      members: {
        m1: { name: "Mert", avatarId: "cat", joinedAt: 1 },
      },
    });
  });
});

describe("the rules are in force", () => {
  // If this one ever passes by being allowed, the emulator is not running the rules and nothing below means anything.
  test("a stranger cannot read a lobby", async () => {
    await assertFails(get(ref(as(), LOBBY)));
  });

  test("the host can read their own lobby", async () => {
    await assertSucceeds(get(ref(as("host"), LOBBY)));
  });
});

describe("reading and writing a lobby", () => {
  test("a member can read the lobby they are in", async () => {
    await assertSucceeds(get(ref(as("m1"), LOBBY)));
  });

  test("someone who is not a member cannot read the lobby", async () => {
    await assertFails(get(ref(as("stranger"), LOBBY)));
  });

  test("only the host writes the lobby's state", async () => {
    await assertSucceeds(set(ref(as("host"), `${LOBBY}/state`), "{\"seq\":2}"));
    await assertFails(set(ref(as("m1"), `${LOBBY}/state`), "{\"seq\":99}"));
  });
});

describe("the lobby's meta", () => {
  test("the host creates the meta once", async () => {
    await assertSucceeds(
      set(ref(as("host2"), "lobbies/L2/meta"), { hostUid: "host2", status: "open", game: "CUP_PONG", level: "CASUAL" }),
    );
  });

  test("a member cannot create a lobby's meta with someone else as host", async () => {
    await assertFails(
      set(ref(as("m1"), "lobbies/L3/meta"), { hostUid: "host", status: "open", game: "CUP_PONG", level: "CASUAL" }),
    );
  });

  test("the host sets the theme, a member doesn't", async () => {
    await assertSucceeds(set(ref(as("host"), `${LOBBY}/meta/theme`), "office"));
    await assertFails(set(ref(as("m1"), `${LOBBY}/meta/theme`), "office"));
  });

  test("a member cannot overwrite the meta of a lobby they are in", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/meta/status`), "closed"));
  });
});

describe("a member's own entry", () => {
  const joining = { name: "Can", avatarId: "dog", joinedAt: serverTimestamp() };

  test("a member writes their own entry", async () => {
    await assertSucceeds(set(ref(as("m2"), `${LOBBY}/members/m2`), joining));
  });

  test("a member cannot write another member's entry", async () => {
    await assertFails(set(ref(as("m2"), `${LOBBY}/members/m1`), joining));
  });

  test("a removed member cannot write their entry again", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), `${LOBBY}/removed/m1`), true);
    });
    await assertFails(set(ref(as("m1"), `${LOBBY}/members/m1`), joining));
  });

  test("nobody joins a lobby whose status is closed", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), `${LOBBY}/meta/status`), "closed");
    });
    await assertFails(set(ref(as("m2"), `${LOBBY}/members/m2`), joining));
  });

  test("nobody joins a lobby that does not exist", async () => {
    await assertFails(set(ref(as("m2"), "lobbies/nope/members/m2"), joining));
  });

  test("a name longer than 20 characters is rejected", async () => {
    await assertFails(set(ref(as("m2"), `${LOBBY}/members/m2`), { ...joining, name: "x".repeat(21) }));
  });

  test("an empty name is rejected", async () => {
    await assertFails(set(ref(as("m2"), `${LOBBY}/members/m2`), { ...joining, name: "" }));
  });

  test("joinedAt must be the server's now", async () => {
    await assertFails(set(ref(as("m2"), `${LOBBY}/members/m2`), { ...joining, joinedAt: 1 }));
  });

  test("seenAt must be the server's now, not a time of the member's choosing", async () => {
    await assertSucceeds(update(ref(as("m1"), `${LOBBY}/members/m1`), { seenAt: serverTimestamp() }));
    await assertFails(update(ref(as("m1"), `${LOBBY}/members/m1`), { seenAt: 1 }));
  });
});

describe("the actions a member sends", () => {
  const action = (uid) => ({ uid, json: "{\"Spin\":{}}" });

  test("a member sends an action carrying their own uid", async () => {
    await assertSucceeds(set(ref(as("m1"), `${LOBBY}/actions/a1`), action("m1")));
  });

  test("a member cannot send an action carrying someone else's uid", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/actions/a2`), action("host")));
  });

  test("someone who is not a member cannot send an action", async () => {
    await assertFails(set(ref(as("stranger"), `${LOBBY}/actions/a3`), action("stranger")));
  });

  test("a removed member cannot send an action", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), `${LOBBY}/removed/m1`), true);
    });
    await assertFails(set(ref(as("m1"), `${LOBBY}/actions/a4`), action("m1")));
  });

  test("an action longer than 2000 characters is rejected", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/actions/a5`), { uid: "m1", json: "x".repeat(2001) }));
  });

  test("an action that is already there cannot be overwritten", async () => {
    await assertSucceeds(set(ref(as("m1"), `${LOBBY}/actions/a6`), action("m1")));
    await assertFails(set(ref(as("m1"), `${LOBBY}/actions/a6`), action("m1")));
  });
});

describe("the chat", () => {
  const message = (overrides) => ({ uid: "m1", name: "Mert", text: "hi", at: serverTimestamp(), ...overrides });

  test("a member sends a message", async () => {
    await assertSucceeds(set(ref(as("m1"), `${LOBBY}/chat/c1`), message()));
  });

  // The rule ties a message's name to the one stored for that member, so nobody can speak as someone else.
  test("a message whose name is not the member's stored name is rejected", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/chat/c2`), message({ name: "Mehmet" })));
  });

  test("a message carrying someone else's uid is rejected", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/chat/c3`), message({ uid: "host", name: "Mehmet" })));
  });

  test("a message from a removed member is rejected", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), `${LOBBY}/removed/m1`), true);
    });
    await assertFails(set(ref(as("m1"), `${LOBBY}/chat/c4`), message()));
  });

  test("an empty message is rejected", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/chat/c5`), message({ text: "" })));
  });

  test("a message longer than 300 characters is rejected", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/chat/c6`), message({ text: "x".repeat(301) })));
  });

  test("a message's time must be the server's now", async () => {
    await assertFails(set(ref(as("m1"), `${LOBBY}/chat/c7`), message({ at: 1 })));
  });
});

describe("the pool of users' decks", () => {
  const DECK = `${LOBBY}/pool/d1`;
  /** The deck d1 already in the pool, added by [uid]. */
  const pooledBy = (uid) =>
    testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), `${LOBBY}/members/m2`), { name: "Can", avatarId: "dog", joinedAt: 2 });
      await set(ref(context.database(), DECK), { uid });
    });

  test("a member adds a deck in their own name", async () => {
    await assertSucceeds(set(ref(as("m1"), DECK), { uid: "m1" }));
  });

  test("a deck in someone else's name, or with anything else in it, is rejected", async () => {
    await assertFails(set(ref(as("m1"), DECK), { uid: "host" }));
    await assertFails(set(ref(as("m1"), DECK), { uid: "m1", name: "x" }));
    await assertFails(set(ref(as("m1"), `${LOBBY}/pool/${"x".repeat(33)}`), { uid: "m1" }));
  });

  test("someone who is not a member, or was removed, cannot add a deck", async () => {
    await assertFails(set(ref(as("stranger"), DECK), { uid: "stranger" }));
    await assertFails(set(ref(as(), DECK), { uid: "m1" }));
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), `${LOBBY}/removed/m1`), true);
    });
    await assertFails(set(ref(as("m1"), DECK), { uid: "m1" }));
  });

  test("a member takes out their own deck only", async () => {
    await pooledBy("m1");
    await assertFails(set(ref(as("m2"), DECK), null));
    await assertFails(set(ref(as("m2"), DECK), { uid: "m2" }));
    await assertSucceeds(set(ref(as("m1"), DECK), null));
  });

  test("the host takes out any deck", async () => {
    await pooledBy("m1");
    await assertSucceeds(set(ref(as("host"), DECK), null));
  });
});

describe("room codes", () => {
  const code = (hostUid) => ({ lobbyId: "L1", game: "SPIN_THE_BOTTLE", level: "CASUAL", hostName: "Mehmet", hostUid });

  test("a host claims a code for themselves", async () => {
    await assertSucceeds(set(ref(as("host"), "codes/ABC123"), code("host")));
  });

  test("a code may name a theme", async () => {
    await assertSucceeds(set(ref(as("host"), "codes/ABC124"), { ...code("host"), theme: "office" }));
  });

  test("a code cannot be claimed in someone else's name", async () => {
    await assertFails(set(ref(as("m1"), "codes/DEF456"), code("host")));
  });

  test("a code missing its fields is rejected", async () => {
    await assertFails(set(ref(as("host"), "codes/GHI789"), { lobbyId: "L1", hostUid: "host" }));
  });

  test("a member cannot take over a code the host claimed", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), "codes/JKL012"), code("host"));
    });
    await assertFails(set(ref(as("m1"), "codes/JKL012"), code("m1")));
  });

  test("the host can remove their own code", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await set(ref(context.database(), "codes/MNO345"), code("host"));
    });
    await assertSucceeds(set(ref(as("host"), "codes/MNO345"), null));
  });
});
