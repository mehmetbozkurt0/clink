# TEST_SPEC.md — live (two-device) flows

Manual spec. These four flows cannot be covered by unit tests or the emulator: they need two
real phones, a real Firebase project and a real network drop. Nothing here is automated.

## Setup

- Devices: phone A (host) and phone B (guest), both on the release-signed build
  (`sha256` in `hosting/public/.well-known/assetlinks.json`), both signed in or playing as guests.
- Backend: the live Firebase project, rules as in `firebase/database.rules.json`.
- Invite links need `clink-game.com` bound in Firebase Hosting (done: DNS points at Firebase and
  the `hosting-site=clink-3b585` TXT record is in place) and
  `https://clink-game.com/.well-known/assetlinks.json` served as `application/json`
  (headers rule in `firebase.json`).
- Run group 3 on mobile data, not on the home/office Wi-Fi: that network's filter answers
  `clink-game.com` with a "Web Page Blocked — Category: high-risk" page. Android verifies App Links
  by fetching `assetlinks.json` over the live network, so on that Wi-Fi verification fails for
  reasons that have nothing to do with the app.
- Have a stopwatch for group 1.

## Targets

| What | Where |
| --- | --- |
| Host timeout (60 s) | `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/online/LobbyModel.kt` (`HOST_TIMEOUT_MILLIS`, `MEMBER_HEARTBEAT_MILLIS`, `hostStatus`) |
| Guest view of host loss | `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/ui/online/OnlineRoomScreen.kt` |
| Spicy 18+ gate | `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/ui/components/AdultConfirmDialog.kt`, `.../ui/online/JoinScreen.kt:257`, `.../ui/online/OnlineRoomScreen.kt:161` |
| Invite link | `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/online/RoomCode.kt` (`inviteLink`, `codeFromLink`), `androidApp/src/main/AndroidManifest.xml:28` |
| Bottle with absent players | `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/online/LobbySession.kt` |

---

## Group 1 — host goes offline (60 s)

1. A hosts a lobby, B joins, game starts. → Both show the same round, B's presence dot acid.
2. Put A in airplane mode mid-round, start the stopwatch. → B keeps the last state, no crash.
3. At ~15 s on B. → Host still counted as present (within `HOST_TIMEOUT_MILLIS`).
4. At ~65 s on B. → B shows "host gone" and is offered the way out of the lobby.
5. Turn A's network back on before 60 s (repeat from step 2). → B never shows "host gone";
   play continues without a rejoin.
6. Turn A's network back on after B saw "host gone". → No duplicate seat for A, no ghost round;
   state matches what B shows.

## Group 2 — Spicy 18+ confirmation

1. A hosts a lobby at level Spicy; B joins by typed code. → B gets the 18+ dialog
   (`adult_title` / `adult_body` / `adult_yes`) before the seat is taken.
2. B dismisses the dialog. → B does not join; no seat appears on A.
3. B confirms. → B joins and sees the lobby.
4. A hosts at a non-Spicy level, B joins. → No dialog.
5. A switches the level to Spicy while B is already in the room. → B gets the dialog in the room;
   dismissing it takes B out, confirming keeps B in.
6. B confirms, leaves, rejoins the same Spicy lobby. → Dialog shown again (consent is per session).
7. A (host) at Spicy. → Host sees no dialog in the room (host already confirmed at creation).

## Group 3 — real invite link (needs the domain live)

1. A hosts, taps invite, shares the link. → Link reads `https://clink-game.com/join/<CODE>`.
2. Open the link on B with the app installed. → App opens straight on the lobby, code filled in,
   no browser and no chooser (App Links verified).
3. Open the same link on B with the app uninstalled. → `hosting/public/join/index.html` opens and
   shows the code plus the store link.
4. Tap the same link on B while already in that lobby. → Seat kept, no leave-and-rejoin.
5. Open `https://clink-game.com/join/BADCOD` on B. → Join screen with an invalid-code message,
   no crash.
6. On B: `adb shell pm get-app-links com.mehmetbozkurt.clink`. → `clink-game.com: verified`.

## Group 4 — Spin the Bottle, three players online

1. A hosts, B and C join, Spin the Bottle, game starts. → All three in the circle on every phone.
2. Tap the bottle on the phone whose turn it is. → Same spin and same target on all three.
3. Tap the bottle on a phone whose turn it is not. → Nothing happens.
4. C puts the phone in airplane mode; wait ~20 s (three missed heartbeats). → C's seat greys out on
   A and B and C is no longer picked as a target.
5. Keep spinning with A and B. → Targets only ever A or B, no empty seat, no stuck round.
6. C comes back. → C's seat lights up again and C is pickable again, with no restart.

---

## Group 5 — invite link with an invalid code (unit)

Target: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/online/RoomCodeTest.kt`. No mocks, no emulator.

`fun codeFromLink(url: String): String?` (`.../online/RoomCode.kt`): a valid code comes back normalized, an invalid
one as written, an empty one or a foreign link as null.

1. `https://clink-game.com/join/BADCOD` → `"BADCOD"`
2. `https://clink-game.com/join/abc/?utm=x` → `"abc"`
3. `https://clink-game.com/join/` → `null`
4. `https://clink-game.com/join/?utm=x` → `null`

Run: `./gradlew :shared:testAndroidHostTest --tests 'com.mehmetbozkurt.clink.online.RoomCodeTest' -q`

---

## Group 6 — four home posters (unit + one manual check)

Target: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/game/FeaturedGamesTest.kt`. No mocks, no emulator.

`object FeaturedGames { val ids: List<GameId> }` (`.../game/FeaturedGames.kt`) now lists four games. The existing
test `threeDistinctRealGames` asserts 3 and fails; replace it.

1. `fourDistinctRealGames`: `FeaturedGames.ids.distinct().size` → `4`; `GameId.entries.containsAll(FeaturedGames.ids)` → `true`
2. `featuredOrder`: `FeaturedGames.ids` → `[TRUTH_OR_DARE, SPIN_THE_BOTTLE, CUP_PONG, MOST_LIKELY_TO]`

Run: `./gradlew :shared:testAndroidHostTest --tests 'com.mehmetbozkurt.clink.game.FeaturedGamesTest' -q`

Manual (one phone, signed in, profile set, Play tour seen):

3. Tap each of the four home posters. → That game's mode screen opens; back returns to home.
4. Double-tap a poster quickly. → One mode screen, not two.

---

## Group 7 — Never Have I Ever (unit + manual)

Target: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/game/neverhaveiever/NeverHaveIEverReducerTest.kt` (new).
No mocks, no emulator. Build the library like `MostLikelyReducerTest`:
`Pack(id, type, level, Access.FREE, ids.map { Card(it, mapOf("en" to it)) })`, `Random(0)`.

Under test (`.../game/neverhaveiever/NeverHaveIEver.kt`, `NeverHaveIEverReducer.kt`):
- `fun initialNeverHaveIEverState(level: Level, library: ContentLibrary, random: Random): NeverHaveIEverState`
- `data class NeverHaveIEverState(val level: Level, val deck: Deck, val cardId: String?)`
- `object NeverHaveIEverReducer : Reducer<NeverHaveIEverState, NeverAction>`, action `NeverAction.Next`

1. Library with `NEVER_HAVE_I_EVER`/CASUAL `n1, n2, n3`; initial at CASUAL → `cardId` in `{n1,n2,n3}`.
2. Same; initial + `Next` ×2 → the three shown ids are all different.
3. Same; initial + `Next` ×3 → the fourth id differs from the third (deck refills without a repeat).
4. Library with only a TRUTH pack; initial at CASUAL → `cardId == null`; after `Next` → state unchanged.
5. Library with `NEVER_HAVE_I_EVER` only at HARD; initial at CASUAL → `cardId == null` (levels don't mix).

Run: `./gradlew :shared:testAndroidHostTest --tests 'com.mehmetbozkurt.clink.game.neverhaveiever.*' -q`

Then the existing content tests (they now also cover the new type in `baseline.json`):
`./gradlew :shared:testAndroidHostTest --tests 'com.mehmetbozkurt.clink.content.*' -q`

Manual (one phone, signed in):

6. Game list → "Never Have I Ever" → mode screen: Online greyed out; One phone → level screen (no names screen).
7. Pick Casual → a card; tap the card → next card; tap "Next card" → next card.
8. Spicy → 18+ dialog first, as for every game.
9. ✕ or system back → end-game dialog → Game Over; "Play again" → a new card at the same level.

---

## Group 8 — unknown content and one-phone games online (manual)

No unit target: the pack mapping lives inside `FirestoreContentRemote.packs()` (needs Firestore), and the online guard
inside `LobbySession.startGame` / `OnlineRoomScreen` (needs RTDB). Don't write to the live project for these.

Under test:
- `FirestoreContentRemote.packs(): List<Pack>` — a pack whose `type`, `level` or `access` is unknown is skipped.
- `LobbySession.startGame(players: List<String>? = null): Boolean` — false when `!meta.game.playsOnline`.
- `OnlineRoomScreen` `playing` — false when the session's game doesn't play online (room stays a lobby).

1. After `./gradlew :tools:content-import:run`, start the app twice, signed in →
   `adb shell run-as com.mehmetbozkurt.clink cat files/content-cache.json` holds `NEVER_HAVE_I_EVER` packs, and
   "Ben Hiç…" shows cards.
2. (Firebase emulator only) A `packs/x` document with `"type": "FUTURE_TYPE"` → the cache still fills with every other
   pack.

---

Delete this file once all eight groups pass.
