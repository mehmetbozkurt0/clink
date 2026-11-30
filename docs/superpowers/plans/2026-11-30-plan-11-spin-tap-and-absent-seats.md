# Spin the Bottle: tap to spin, absent players leave the circle — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A spin can no longer land on a player whose phone has dropped, the circle closes the gap they leave with a small animation, and tapping the bottle spins it next to the flick.

**Architecture:** `SpinState` gains `absentSeats`, which the host alone fills from the lobby's presence set in the pass that already runs on every presence change. The reducer draws its stop angle over the present players only, and `BottleCircle` lays out and draws the same present circle, so the stored angle and the drawn angle describe one geometry. The tap is a second way into the existing spin path, not a second spin path.

**Tech Stack:** Kotlin 2.4, Compose Multiplatform 1.12.

**Spec:** `docs/superpowers/specs/2026-11-30-spin-tap-and-absent-seats-design.md`

## Global Constraints

- The rules stay pure and deterministic: the host picks, every phone replays the same spin and lands on the same player.
- Local play must not change in behaviour: `absentSeats` stays empty there.
- The flick stays exactly as it is — same gesture, same velocity tracking, same `flickToSpin` curve.
- Animation tempo, as named constants in `BottleCircle.kt`: the leaving name fades over **180 ms**, then the remaining names move over **380 ms**, decelerating, no overshoot. A returning player is the reverse: the gap opens first, then the name fades in.
- When one player or none is present, the circle falls back to every seat, exactly as today.
- The bottle does not move when the circle re-lays out; it only animates on a new spin.
- No commits by the executor: Mehmet commits. Report a commit message per task instead.
- Test runner: `.\gradlew :shared:testAndroidHostTest` (add `--tests "<fully.qualified.Class>"` for one class). The `scratchpad\suite.ps1` the older plans used is gone with its scratchpad; use Gradle directly. APK: `.\gradlew :androidApp:assembleDebug`.

## Review Focus

1. **The stored angle and the drawn angle must agree.** The host saves `lastAngle` in the present circle's terms; `BottleCircle` draws that same circle. If the two disagree by one sector, the bottle points at the wrong name — the worst failure here, and silent. — Task 1.
2. **A member must not lay out the circle from its own view of who is online.** Only the host's published `absentSeats` may move a name, or two phones show the bottle pointing at different people. — Task 2.
3. **A tap must never be a dead tap.** Every drawn speed has to clear `MIN_FLICK_DP_PER_SECOND`, or the bottle sometimes ignores a tap for no visible reason. — Task 3.
4. **A tap must not ride along with a flick,** and must do nothing when it is not your turn — the same `flickEnabled` guard as the drag. — Task 3.
5. **Someone dropping mid-spin** must not change who the host picked: the animation finishes on the chosen name, and the highlight simply goes when the round closes. — Task 3's emulator check.

---

### Task 1: The present circle and the pick

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/BottleCircle.kt:38-50` (next to `playerAngleDegrees` and `sectorAt`)
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/SpinTheBottle.kt` (`SpinState`, `stopAngle`)
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/SpinTheBottleReducer.kt:26-33` (`spin`)
- Test: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/BottleCircleTest.kt`
- Test: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/SpinTheBottleReducerTest.kt`

**Interfaces:**
- Produces: `fun presentSeats(playerCount: Int, absentSeats: Set<Int>): List<Int>` in `BottleCircle.kt` — the seats on the circle in seat order, falling back to every seat when fewer than two would remain. The reducer and Task 3's circle both read the circle through it, which is what keeps the two geometries identical.
- Produces: `SpinState.absentSeats: Set<Int>` (new field, default `emptySet()`, in full seat-index terms like `spinner` and `lastTarget`).

- [ ] **Step 1: Write the failing geometry tests** in `BottleCircleTest`

```kotlin
@Test fun presentSeatsKeepSeatOrder() = assertEquals(listOf(0, 2, 4), presentSeats(5, setOf(1, 3)))
@Test fun noAbsentSeatsIsEverySeat() = assertEquals(listOf(0, 1, 2, 3), presentSeats(4, emptySet()))
@Test fun oneSeatLeftFallsBackToEveryone() = assertEquals(listOf(0, 1, 2, 3), presentSeats(4, setOf(0, 1, 2)))
@Test fun everySeatAbsentFallsBackToEveryone() = assertEquals(listOf(0, 1), presentSeats(2, setOf(0, 1)))
// Review Focus 1: the angle the host stores maps back to the seat the circle draws there.
@Test fun presentSectorCentresMapBackToTheirSeat() {
    val absent = setOf(1, 4)
    val seats = presentSeats(6, absent)
    for ((k, seat) in seats.withIndex()) {
        assertEquals(seat, seats[sectorAt(playerAngleDegrees(k, seats.size), seats.size)])
    }
}
```

- [ ] **Step 2: Write the failing reducer tests** in `SpinTheBottleReducerTest`

```kotlin
@Test fun spinNeverLandsOnAnAbsentSeat() {
    // 500 spins, 5 players, seats 1 and 3 absent: every lastTarget is 0, 2 or 4.
}
@Test fun spinWithOneSeatLeftStillLandsOnSelf() {
    // 4 players, seats 1, 2, 3 absent: the fallback circle is in use, so a spin behaves as it does today.
}
@Test fun absentSeatsDoNotMoveTheSpinner() {
    // Answered after a spin still hands the spin to the answerer, whatever absentSeats holds.
}
```

- [ ] **Step 3: Run** `.\gradlew :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.game.spinthebottle.*"`
Expected: FAIL — `presentSeats` and `absentSeats` unresolved.

- [ ] **Step 4: Add `absentSeats` and `presentSeats`, and draw the pick over the present circle.**
`presentSeats` returns `(0 until playerCount).filter { it !in absentSeats }`, or every seat when that list has fewer than two entries. In `SpinTheBottleReducer.spin`, the sector count is `presentSeats(players.size, state.absentSeats).size` and the target is that list's entry at `sectorAt(angle, count)`. The angle draw itself (`random.nextInt(STOP_ANGLE_STEPS) / 10f`) does not change — it must stay the first and only draw from `random` in `spin`, so existing seeded tests keep their values. `SpinState.stopAngle()`'s fallback for states with no `lastAngle` uses the present circle too: the target's index among `presentSeats`, over that list's size.

- [ ] **Step 5: Run** `.\gradlew :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.game.spinthebottle.*"`
Expected: PASS, including every existing test in both classes unchanged.

- [ ] **Step 6: Report** what changed and the commit message `feat: pick the bottle's target from the players who are there`. Do not commit.

### Task 2: The host fills the absent seats

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/online/HostReferee.kt:96-104` (`skipOffline`)
- Test: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/online/HostRefereeTest.kt`

**Interfaces:**
- Consumes: `SpinState.absentSeats` from Task 1.
- Produces: no new API. `HostReferee.skipOffline(session, online, random)` keeps its signature and now also brings `spin.absentSeats` in line with `online` before it skips, so the published state carries the circle every phone must draw (Review Focus 2).

- [ ] **Step 1: Write the failing tests** in `HostRefereeTest`

```kotlin
@Test fun spinAbsentSeatsFollowPresence() {
    val s = start(GameId.SPIN_THE_BOTTLE, a, b, c)
    assertEquals(setOf(1), assertNotNull(HostReferee.skipOffline(s, setOf("a", "c"), random)).spin!!.absentSeats)
}
@Test fun spinAbsentSeatsClearWhenEveryoneIsBack() {
    // skipOffline with everyone online leaves absentSeats empty, starting from a state where it was setOf(1).
}
@Test fun spinAbsentSeatsBumpTheSequence() {
    // Presence alone is a change worth publishing: seq goes up when only absentSeats moved.
}
@Test fun spinTheHostNeverPicksAnAbsentSeat() {
    // 4 players, "d" offline: skipOffline, then 50 Spin actions through apply() — no lastTarget is seat 3.
}
// Review Focus 2: a member only ever sees the host's set, so it has to survive the wire.
@Test fun spinAbsentSeatsSurviveTheWire() {
    // decodeSession(encodeSession(s)).spin!!.absentSeats still holds setOf(1).
}
```

- [ ] **Step 2: Run** `.\gradlew :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.online.HostRefereeTest"`
Expected: FAIL — `absentSeats` is always empty.

- [ ] **Step 3: Sync the absent seats at the top of `skipOffline`.**
Before the skipping loop, compute the seats whose uid is not in `online` and, when the session has a `spin` whose `absentSeats` differ, carry on from the state with the new set. The existing `takeIf { it != session }?.copy(seq = session.seq + 1)` then publishes it, so a presence change alone reaches every phone. The guard `if (session.playerUids.none { it in online }) return null` stays first: with nobody online there is nothing to publish.

- [ ] **Step 4: Run** `.\gradlew :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.online.*"`
Expected: PASS, including `spinOfflineSpinnerIsSkipped`, `spinOfflineAnswererIsMovedOn` and every `LobbySessionTest` unchanged.

- [ ] **Step 5: Report** what changed and the commit message `feat: publish who is missing from the bottle's circle`. Do not commit.

### Task 3: The circle, the animation and the tap

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/BottleCircle.kt:34-124` (the constants, the composable, `Sectors`)
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/SpinTheBottleScreen.kt:129-137` (the call site)
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/ui/online/OnlineGames.kt:252-264` (the call site)
- Test: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/game/spinthebottle/BottleCircleTest.kt`

**Interfaces:**
- Consumes: `presentSeats` and `SpinState.absentSeats` from Task 1, published by Task 2.
- Produces: `fun tapSpeed(random: Random): Float` in `BottleCircle.kt` — a speed drawn uniformly in `MIN_FLICK_DP_PER_SECOND..MAX_FLICK_DP_PER_SECOND`.
- Produces: `BottleCircle(..., absentSeats: Set<Int> = emptySet(), onTap: () -> Unit, ...)`.

  **Refinement of the design doc:** the doc had the tap report through `onFlick` with a drawn speed. A separate `onTap` is used instead, because the online call site needs no speed at all — it only sends `OnlineAction.Spin` and the host fixes the duration — so routing it through `onFlick` would mean inventing a speed for a value nobody reads. The local call site draws the speed with `tapSpeed(container.random)` and goes through the same `flick(...)` path, which is what the doc asked for.

- [ ] **Step 1: Write the failing tap tests** in `BottleCircleTest`

```kotlin
// Review Focus 3: a tap is never a dead tap.
@Test fun tapSpeedAlwaysSpins() {
    val r = Random(11)
    repeat(500) {
        val speed = tapSpeed(r)
        assertTrue(speed in MIN_FLICK_DP_PER_SECOND..MAX_FLICK_DP_PER_SECOND, "$speed")
        assertNotNull(flickToSpin(speed))
    }
}
@Test fun tapSpeedVaries() {
    val r = Random(11)
    assertTrue(List(20) { tapSpeed(r) }.distinct().size > 1)
}
```

- [ ] **Step 2: Run** `.\gradlew :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.game.spinthebottle.BottleCircleTest"`
Expected: FAIL — `tapSpeed` unresolved.

- [ ] **Step 3: Add `tapSpeed(random)`** in `BottleCircle.kt`, next to `flickToSpin`.

- [ ] **Step 4: Lay out the present circle in `BottleCircle`.**
Add `absentSeats: Set<Int> = emptySet()`. The chips, the sector wedges and the dividers all work off `presentSeats(players.size, absentSeats)`: a chip's angle is `playerAngleDegrees(itsIndexInThatList, thatList.size)`, `Sectors` gets that list's size as its `count`, and the spinner and answerer tints are found by their index in that list (no tint when the seat is absent). Absent players are not drawn. The `compact = players.size > 8` rule follows the drawn count, not the seat count.

- [ ] **Step 5: Animate the change** with the two constants from the Global Constraints, `SEAT_FADE_MILLIS = 180` and `SEAT_MOVE_MILLIS = 380`. Each drawn chip animates its own angle and its own alpha. When the drawn set shrinks, the alpha runs first and the angle animation waits `SEAT_FADE_MILLIS`; when it grows, the angle runs first and the entering chip's alpha waits `SEAT_MOVE_MILLIS`. Decelerating easing, no overshoot. The bottle's `rotation` is untouched — it stays a parameter the caller animates on a spin.

- [ ] **Step 6: Accept the tap.** On the same centre `Box` that holds the drag, add a second `pointerInput` with `detectTapGestures(onTap = { onTap() })`, under the same `flickEnabled` early return as the drag (Review Focus 4). A drag must not also raise a tap — `detectTapGestures` already consumes only taps, so keep the two detectors in separate `pointerInput` modifiers rather than one block.

- [ ] **Step 7: Wire both call sites.**
`SpinTheBottleScreen`: `absentSeats` is `state.absentSeats` (always empty locally, passed anyway so the two screens read alike) and `onTap = { flick(tapSpeed(container.random)) }`.
`OnlineSpinTheBottle`: `absentSeats = state.absentSeats`, and `onTap` does what `onFlick` does without the threshold check — set `awaitingSpin = true` and `send(OnlineAction.Spin(SpinAction.Spin))`.

- [ ] **Step 8: Run** `.\gradlew :shared:testAndroidHostTest` then `.\gradlew :androidApp:assembleDebug`
Expected: every test green, `BUILD SUCCESSFUL`, APK built.

- [ ] **Step 9: Emulator check** (`emulator-5554`): in a local game, tapping the bottle spins it and the spins differ in length; the flick still throws as before. Then, with a second client in an online lobby, kill the member's connection and watch the circle: the name fades, the rest close the gap, and the spin that follows cannot land on it; bring it back and the gap opens again. Drop a player while the bottle is mid-spin and confirm the animation still finishes on the name the host picked (Review Focus 5).

- [ ] **Step 10: Report** the rulings, anything not verified, and the commit message `feat: tap the bottle to spin it, and drop absent players from the circle`. Do not commit.
