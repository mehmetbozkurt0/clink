# Realtime Database rules tests Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `firebase/database.rules.json` is exercised by the Firebase Emulator, so a change that opens a lobby to a stranger fails a test instead of being deployed.

**Architecture:** One small Node project beside the rules, using `@firebase/rules-unit-testing` and Node's own test runner, started by `firebase emulators:exec --only database`. No production code changes.

**Tech Stack:** Node 24 (`node:test`), `@firebase/rules-unit-testing` 6, Firebase CLI 15.37, Java 23 for the emulator.

**Spec:** `docs/superpowers/specs/2026-11-30-rtdb-rules-tests-design.md`

## Global Constraints

- One dependency for the suite itself: `@firebase/rules-unit-testing`, with `firebase` beside it as the peer it needs. No Jest, no Vitest, no config file.
- The suite runs against `firebase/database.rules.json` — the same file the project deploys. It never reads `local.properties`, a service account key, or anything pointing at the real project.
- Fixed fake project id: `clink-rules-test`.
- The first run downloads the database emulator jar, so it needs the network once.
- The rules are **not** changed by this work. A hole the suite finds is reported, not fixed here.
- `firebase/rules-test/node_modules/` is git-ignored.
- No commits by the executor: Mehmet commits. Report a commit message instead.

## Review Focus

1. **A run that silently ignores the rules.** If the emulator starts without them it permits everything and every assertion passes — the suite would then be worse than nothing. — Task 1's denial test.
2. **A member writing another member's entry**, the thing the 2026-11-27 hardening was for. — Task 2.
3. **Chat with a forged name** — the rules tie a message's `name` to the one stored for that member, and that tie is easy to lose in an edit. — Task 3.
4. **A removed member** who still has the lobby open on their phone and keeps sending. — Tasks 2 and 3.
5. **A closed lobby** still accepting joins. — Task 2.

---

### Task 1: The harness, and proof the rules are in force

**Files:**
- Create: `firebase/rules-test/package.json`
- Create: `firebase/rules-test/database.rules.test.js`
- Modify: `.gitignore`

**Interfaces:**
- Produces: `npm test` inside `firebase/rules-test/`, which is `firebase emulators:exec --only database --project clink-rules-test "node --test"` run from the repo root.
- Produces: the suite's shared setup — `initializeTestEnvironment` with `database.rules` read from `firebase/database.rules.json`, a helper for a context as a given uid and one as an unauthenticated visitor, and a helper that seeds a lobby through `withSecurityRulesDisabled`.

- [ ] **Step 1: Write `package.json`** with `@firebase/rules-unit-testing` and `firebase` as dependencies, `"type": "module"`, and the test script above.

- [ ] **Step 2: Install** — `npm install` in `firebase/rules-test/`. Expected: a lockfile and `node_modules`; the network is needed here.

- [ ] **Step 3: Add `firebase/rules-test/node_modules/` to `.gitignore`.** The lockfile is committed.

- [ ] **Step 4: Write the first two tests** — the setup plus the proof:

```js
test("a stranger cannot read a lobby", async () => {
  await assertFails(get(ref(unauthenticated.database(), "lobbies/L1")));
});
test("the host can read their own lobby", async () => {
  await assertSucceeds(get(ref(asUser("host").database(), "lobbies/L1")));
});
```

- [ ] **Step 5: Run** `npm test` in `firebase/rules-test/`
Expected: 2 passing. The first downloads the emulator jar, so allow for that. **If the denial test passes but you suspect the rules were not loaded, break them on purpose for one run** (a local edit to `.read`, reverted at once) and confirm the suite turns red; say in the report whether that was done (Review Focus 1).

- [ ] **Step 6: Report** what was added and the commit message `test: run the database rules against the emulator`. Do not commit.

### Task 2: Lobbies, meta and members

**Files:**
- Modify: `firebase/rules-test/database.rules.test.js`

**Interfaces:**
- Consumes: Task 1's setup helpers.
- Produces: nothing new; later tasks add to the same file.

- [ ] **Step 1: Write the tests,** one assertion each, named for what they decide:

```js
// lobbies/$lobbyId
"a member can read the lobby they are in"
"someone who is not a member cannot read the lobby"
"only the host can write the lobby's state"       // a member's write to lobbies/L1/state fails
// meta
"the host can create the meta once"
"a member cannot overwrite the meta"               // Review Focus 2's sibling
// members/$uid
"a member can write their own entry"
"a member cannot write another member's entry"     // Review Focus 2
"a removed member cannot write their entry again"  // Review Focus 4
"nobody can join a lobby whose status is closed"   // Review Focus 5
"a name longer than 20 characters is rejected"
"seenAt must be the server's now, not a number of the member's choosing"
```

- [ ] **Step 2: Run** `npm test`
Expected: all green. A failure here is a finding about the rules — report it, do not change them.

- [ ] **Step 3: Report** the commit message `test: cover the lobby, meta and member rules`. Do not commit.

### Task 3: Actions and chat

**Files:**
- Modify: `firebase/rules-test/database.rules.test.js`

**Interfaces:**
- Consumes: Task 1's setup helpers.

- [ ] **Step 1: Write the tests:**

```js
// actions
"a member can send an action carrying their own uid"
"a member cannot send an action carrying someone else's uid"   // Review Focus 2
"a non-member cannot send an action"
"an action's json longer than 2000 characters is rejected"
"an existing action cannot be overwritten"
// chat
"a member can send a chat message"
"a message whose name is not the member's stored name is rejected"  // Review Focus 3
"a message from a removed member is rejected"                       // Review Focus 4
"an empty message and one over 300 characters are both rejected"
```

- [ ] **Step 2: Run** `npm test`
Expected: all green, and the suite is the whole file. Same rule as Task 2: a failure is a finding.

- [ ] **Step 3: Note how to run it** in `docs/online-setup.md` — one line, next to whatever that file already says about the rules.

- [ ] **Step 4: Report** the rulings, anything not verified, and the commit message `test: cover the action and chat rules`. Do not commit.
