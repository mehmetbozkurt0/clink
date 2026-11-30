# Automated tests for the Realtime Database rules — Design

**Date:** 2026-11-30
**Size:** a small change (one new test project, no production code touched)

## Intent and why

`firebase/database.rules.json` is the only thing standing between a member of a lobby and the fields the host trusts. It was hardened on 2026-11-27 (commit `7710156`, "stop a member from forging the fields the host trusts") and it has **no automated test at all** — the ledger of deferred online work has said so since. Every change to it has been reasoned about and then deployed.

Rules are code with no compiler and no type checker: a stray `||`, a renamed path, a missing `newData.exists()` and the lobby is open to anyone who can guess an id. This design adds the one thing that can catch that — a suite that runs the real rules against the real emulator.

## Goals

- The rules are exercised by the Firebase Emulator, not by reading them.
- The suite proves a **denial** as well as an allowance, so a misconfigured run that quietly ignores the rules cannot pass.
- It covers the properties the hardening commit was for: who may read a lobby, who may write what inside it, and that a member cannot forge another member's or the host's fields.
- One command runs it.

## Non-goals

- The Firestore rules (`firebase/firestore.rules`). Same technique, separate work; this is about the RTDB rules Mehmet named.
- Testing the app's own online code — `LobbySessionTest` and `HostRefereeTest` already do that. This is about what the *server* permits, not what the client does.
- Running in CI. There is no CI in this repo yet.
- Changing the rules. If the suite finds a hole, that is a finding to report, not something to fix inside this work.

## Anti-goals

- No second test culture. The suite must be one command and one dependency, not a parallel JavaScript stack with its own runner, config and plugins.
- No test that passes because the emulator was not actually enforcing the rules. That is worse than no test.

## Constraints

- Node 24 and npm 11 are installed, the Firebase CLI is 15.37, and Java 23 is present (the emulator needs a JVM).
- The database emulator's jar is **not** in the local emulator cache yet; the first run downloads it, so the first run needs the network.
- `firebase.json` already points `database.rules` at `firebase/database.rules.json`; the emulator reads the same file the project deploys.
- The repo has no Node tooling of any kind today. Whatever this adds is the whole of it.

## Approaches considered

- **A — `@firebase/rules-unit-testing` with Node's own test runner (chosen).** The library is Google's, and it is the only way to drive the emulator as an arbitrary user. Node 24 ships `node:test`, so the suite needs no Jest, no Vitest, no config — one dependency and a runner that is already on the machine. Run through `firebase emulators:exec`, which starts the emulator, runs the command and shuts it down.
- **B — Jest or Vitest alongside it.** What most Firebase examples show. Rejected: a second dependency tree and a config file to maintain for a suite of a few dozen assertions, in a repo whose tests are otherwise Kotlin.
- **C — Drive the emulator's REST API from a Kotlin test.** Keeps everything in one language and in the existing Gradle suite. Rejected: the auth part is the hard part — every test needs a signed token for a specific uid, which the library does in one call and which would be hand-rolled here.

## The design

A small Node project at `firebase/rules-test/`, next to the rules it tests:

- `package.json` with exactly one dependency, `@firebase/rules-unit-testing`, and the `firebase` package it needs beside it; one script that runs `firebase emulators:exec --only database`.
- `database.rules.test.js` — the suite, grouped by the question each part answers.
- `node_modules/` git-ignored.

The suite builds a testing environment pointed at `firebase/database.rules.json`, and for each case asks for a context as a specific uid (or as nobody) and asserts that a read or a write is allowed or denied.

**The denial proof.** The first test asserts that an unauthenticated read of a lobby is **denied**. If the emulator ever runs without these rules, it permits everything and that test fails — so a green suite means the rules were really in force. This is stated as a test, not as a comment.

**What it covers,** in the order the rules are written:

- `codes/$code` — only the host may create one, only the host may change or remove their own, and the required fields must be present.
- `lobbies/$lobbyId` — readable by the host and by members, by nobody else; writable only by the host.
- `lobbies/$lobbyId/meta` — creatable once by the host, not replaceable afterwards by a member.
- `members/$uid` — a member may write only their own entry; not after being removed; not when the lobby is closed; the name's length is enforced; `seenAt` must be the server's "now".
- `actions` and `chat` — a member may only write entries carrying their own uid, cannot write as someone else, and the length limits hold; chat's name must match the name stored for that member, which is the forging the hardening commit closed.

**Builder's call, with the reason:** the suite uses a fixed fake project id (`clink-rules-test`) and never touches the real project. Nothing in it reads `local.properties`, service account keys or anything else that could point it at production.

## Left to the builder

- The exact grouping of the tests and their names, within the areas listed above.
- How the lobby fixtures are seeded (`withSecurityRulesDisabled` is the library's way).
- Whether the npm script lives in `firebase/rules-test/package.json` alone or is also mentioned in the repo's docs; the README note is worth a line either way.
