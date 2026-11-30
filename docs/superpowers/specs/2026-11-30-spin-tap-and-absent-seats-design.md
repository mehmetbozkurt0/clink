# Spin the Bottle: tap to spin, and absent players leave the circle — Design

**Date:** 2026-11-30
**Size:** a small change (two behaviours, one game, no new subsystem)

## Intent and why

Two complaints about Spin the Bottle, both from real play:

1. **The bottle can point at someone who is not there.** Online, the wheel keeps a seat for every player in the session, online or not. The stop angle is drawn over all of those seats, so it can land on a player whose phone has dropped. `HostReferee.skipOnce` then closes the round as "answered" — the right call, since neither side can finish it — and the spin is wasted. Mehmet lived with this on 2026-11-27; with the real card content in, a wasted spin now costs a real card.
2. **A flick is the only way to spin.** Someone who doesn't swipe hard enough gets nothing. A tap is the obvious second way in, and it costs almost nothing because the flick's curve already exists.

## Goals

- A spin never lands on a player who is offline, as long as at least one other player is present.
- A player who drops leaves the circle, and the remaining names close the gap with a small, smooth movement. Coming back puts them back.
- Tapping the bottle spins it, with a random strength, next to the flick.
- The flick stays exactly as it is.
- Local play is unaffected in behaviour: everyone is always present there.

## Non-goals

- Changing who spins next, the penalty flow, or the typed question and answer.
- Changing how long the host waits before calling someone offline (the ~15 s heartbeat and `MEMBER_TIMEOUT_MILLIS` stay as they are).
- A spin-strength control, a preview of where the bottle will stop, or any aim assist.

## Anti-goals

- The circle must not re-arrange while a round is open, so nobody watches their name slide away mid-question.
- The animation must not read as a flourish. If it draws attention to itself, it is wrong.
- The rules must stay pure and deterministic: every phone replays the host's spin and lands on the same player.

## Constraints

- `SpinState` is serialized and published by the host; every field added to it is replayed on all phones.
- Only the host runs the reducers (`HostReferee`), and it is pure so it can move to a server later.
- `BottleCircle` is shared by the local screen (`SpinTheBottleScreen`) and the online one (`OnlineGames.OnlineSpinTheBottle`). One component, two call sites.
- Online, the spin's *duration* is already a fixed constant (`OnlineSpin`), not derived from the flick; only local play maps strength to length.

## Approaches considered

For the offline seat:

- **A — Drop absent players from the circle (chosen).** The wheel lays out only the players who are present, so the sector that could waste a spin does not exist. It is the honest version: the bottle can only point at someone who can answer. The cost is a visible re-layout, which is why the names animate. Mehmet picked this over B on 2026-11-30 and asked for the animation.
- **B — Keep every seat, re-draw the stop angle.** The host would draw angles until one fell in a present player's sector. No layout movement at all, slightly less code. Rejected: the bottle still visibly points into the gap where an absent player sits, which is the confusing part.
- **C — Say "X is gone, spin again".** Honest but makes the spinner spin twice; as annoying as the wasted round it replaces. Rejected.

For the tap:

- **A — Random strength (chosen).** The tap draws a speed in the accepted flick range and goes through the same code path as a flick. Every tap spins for a different length, and there is no second spin path to keep in step.
- **B — Fixed medium strength.** Predictable but identical every time; noticeable within three rounds. Rejected.

Animation tempo: **sequential** (chosen on 2026-11-30 from a live prototype) — the leaving name fades over ~180 ms, then the remaining names close the gap over ~380 ms. The alternative, fading and closing together in one 380 ms movement, read as too quick to see who had gone.

## The design

### Absent seats in the state

`SpinState` gains `absentSeats: Set<Int>` (default empty), in full seat-index terms, so it means the same thing as `spinner` and `lastTarget`.

The host is the only writer. The pass that already runs on every new state and on every presence change — `LobbySession.update` → `HostReferee.skipOffline` — sets `absentSeats` from the session's online set before it does its skipping. Presence already nudges that pass (`present.collect { update(current) }`), so a drop or a return reaches every phone without new plumbing. Local play never sets it, so the set stays empty and nothing changes.

### The pick

`SpinTheBottleReducer.spin()` draws its angle over the **present** circle: the number of sectors is `players.size - absentSeats.size`, and the sector it lands in maps back to the real seat through the present players in seat order. `landedOnSelf` keeps its current meaning.

`sectorAt(angle, count)` stays as it is — it is already a pure function of a count — and the mapping from the present index back to the seat lives next to it, so `BottleCircle` and the reducer agree on the layout by construction. This is the piece that must be tested hardest: the angle the host stores and the angle the circle draws have to describe the same geometry, or the bottle points at the wrong name.

**Builder's call, with the reason:** when one player or none is present, the circle falls back to every seat, exactly as today. With a single sector the spin always lands on self, which is the existing "landed on self, spin again" path, and the room is effectively waiting for someone to come back anyway.

### The bottle after a re-layout

`lastAngle` is in the present circle's terms at the moment of the spin. If presence changes afterwards, the stored angle no longer describes the circle on screen.

**Builder's call, with the reason:** the bottle does not move when the circle re-lays out; it only ever animates on a new spin. A presence change closes any open round in the same pass (`skipOnce`), so the phase is `ReadyToSpin` and no name is highlighted — the bottle is pointing at nothing in particular, and moving it would invent a meaning it does not have. The same goes for the stale angle restored after a configuration change.

### The circle

`BottleCircle` gains `absentSeats: Set<Int>` (default empty). Present players are laid out by their index among the present ones; absent players are not drawn.

The movement, per the chosen tempo: the leaving name fades (and shrinks very slightly) over ~180 ms, then every remaining name animates to its new angle over ~380 ms with a decelerating easing. A returning player is the same in reverse: the gap opens, then the name fades in. Both numbers are named constants in `BottleCircle`.

### The tap

`BottleCircle` accepts a tap on the bottle, under the same `flickEnabled` guard as the flick, and reports it through the existing `onFlick` with a speed drawn uniformly between `MIN_FLICK_DP_PER_SECOND` and `MAX_FLICK_DP_PER_SECOND`. Both call sites therefore need no new branch: locally the speed becomes a spin length through `flickToSpin`, and online it just has to clear the threshold before `OnlineAction.Spin` goes out.

**Builder's call, with the reason:** the random speed comes from the app container's `random`, like every other draw in the app, rather than `Random.Default`. The tap's gesture detector is separate from the drag detector so the flick's velocity tracking is untouched.

## Left to the builder

- Where exactly the present-index ↔ seat mapping lives (next to `sectorAt` in `BottleCircle.kt` is the natural home) and what it is called.
- Whether the per-name movement is a tween or a spring, as long as it matches the tempo above and does not overshoot.
- How the fade and the gap-closing are sequenced in Compose.
- The test split between the reducer (the pick never lands on an absent seat), the geometry (stored angle and drawn angle agree), and the circle.
