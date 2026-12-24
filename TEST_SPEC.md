# Test spec: terms, reporting and blocking (spec 2026-12-24-ugc-safety)

## Group 1: common unit tests (`shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/`)

Run: `./gradlew :shared:testDebugUnitTest --tests "*PlayerReportsTest" --tests "*HostRefereeTest" --tests "*LocalPrefsTest" --quiet`
(use the project's existing unit test task if its name differs)

Targets
- `online/PlayerReports.kt`: `fun List<ChatMessage>.without(blocked: Set<String>): List<ChatMessage>`
- `online/HostReferee.kt`: `OnlineAction.AskQuestion` sets `SessionState.spinAskerUid`, `spinAnswererUid`
- `prefs/LocalPrefs.kt`: `LocalPrefs.termsAccepted: Boolean`, `LocalPrefs.blockedPlayers: Set<String>`

No mocks; `ChatMessage(id, uid, name, text, at)`.

1. `without(emptySet())` on messages from a, b -> the same list.
2. `without(setOf("a"))` on messages a, b, a -> only b's message.
3. Asking phase, asker seat 0, answerer seat 1, `playerUids = [u0, u1]`; u0 sends `AskQuestion("q")` -> `spinQuestion = "q"`, `spinAskerUid = u0`, `spinAnswererUid = u1`.
4. After case 3, u1 sends `AnswerQuestion("a")` -> `spinAnswer = "a"`, both uids unchanged.
5. A session JSON without the two uid fields decodes -> both null.
6. A prefs file without the new fields loads -> `termsAccepted = false`, `blockedPlayers` empty.
7. `update { copy(termsAccepted = true, blockedPlayers = setOf("a")) }`, then `load()` in a new repository on the same store -> both values are back.

## Group 2: Firestore rules (`firebase/rules-test/firestore.rules.test.js`)

Run: `npm test --prefix firebase/rules-test` (local emulators). Collection `playerReports/{id}`, valid document:
`{reporter: <own uid>, reported: "bob", name: "Bob", text: "hi"}`. An admin has a document in `admins/{uid}`.

1. Signed-in user creates a valid report -> allowed.
2. Anonymous guest creates a valid report -> allowed.
3. Signed out -> denied.
4. `reporter` is someone else -> denied.
5. `reported` is the reporter -> denied.
6. An extra field -> denied.
7. A missing field (`text`) -> denied.
8. `text` empty -> allowed; 300 characters -> allowed; 301 -> denied.
9. `name` of 21 characters -> denied.
10. The reporter reads and deletes their own report, and queries `where reporter == uid` -> allowed.
11. The reported player, or another user, reads or deletes it -> denied; lists the collection -> denied.
12. An admin lists the collection and deletes a report -> allowed.
13. Anyone updates a report -> denied.
