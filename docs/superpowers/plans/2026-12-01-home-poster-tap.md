# Home Poster Tap Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Four game posters on the home wall in a 2×2 cluster; tapping one opens that game's mode screen.

**Architecture:** `FeaturedGames.ids` gains Most Likely To; `HomePosters` lays out four posters and reports taps
through `onGame(GameId)`; `WelcomeScreen` passes it up; `ClinkNavHost` sends it through the same gate as PLAY and
lands on `ModeRoute(game)` instead of the game list.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, Navigation Compose.

**Spec:** `docs/superpowers/specs/2026-12-01-home-poster-tap-design.md`

## Global Constraints

- No new strings and no new art; `poster_mostlikely` already exists. `cd_home_posters` is removed from both `strings.xml`.
- Sway stays ±1°, off when `animated` is false.
- No tests during implementation (CLAUDE.md); tests go in `TEST_SPEC.md` afterwards.
- One commit for spec + plan + code, made by Mehmet.

## Review Focus

- First run (tour not seen, signed out, no profile): a poster tap must behave exactly like PLAY.
- Double tap on a poster: only one mode screen opens (`entry.ifResumed`, `gating` job).
- Small phones: all four posters fit with nothing clipped; the stamps of the top row stay visible.
- Tap area follows the tilted poster; where two posters overlap, the one drawn on top wins.
- TalkBack: four separate buttons, each reading its game.

---

### Task 1: Four posters, 2×2

**Files:** Modify `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/game/FeaturedGames.kt`,
`.../ui/screens/HomePosters.kt`, both `composeResources/values*/strings.xml`.

- [ ] `FeaturedGames.ids` = `[TRUTH_OR_DARE, SPIN_THE_BOTTLE, CUP_PONG, MOST_LIKELY_TO]`.
- [ ] `Looks`: TL Paper −6° (Pink band), TR Acid +5° (Ink band, Acid text, stamp end), BL Pink +4° (Acid band),
      BR Amber −3° (Ink band, Amber text, stamp end), sway phases 0 / 1 300 / 2 400 / 3 100 ms.
- [ ] Places (w = poster width, h = w × ASPECT): TL (0, 0), TR (1.12w, 0.06h), BL (0.04w, 1.02h), BR (1.14w, 1.08h);
      cluster 2.14w × 2.08h, centred; `w = min(maxWidth × 0.42, maxHeight / (2.08 × ASPECT + 0.1))`.
      Drop the 14 % stamp lift: the new overlap stays inside each poster's padding.

### Task 2: Tap to open

**Files:** Modify `HomePosters.kt`, `.../ui/screens/WelcomeScreen.kt`, `.../ui/navigation/ClinkNavHost.kt`.

**Interfaces:** `HomePosters(games: List<GameId>, animated: Boolean, onGame: (GameId) -> Unit, modifier: Modifier)`;
`WelcomeScreen(..., onGame: (GameId) -> Unit, ...)`.

- [ ] `GamePoster` gets `onClick`; `clickable(role = Button, no indication)` placed after the rotation layer so the hit
      area tilts with it. Remove the group `clearAndSetSemantics` label.
- [ ] `goByGate(popUpTo, game: GameId? = null)`: `PlayGate.Play` → `ModeRoute(game)` when a game is given, else `GameListRoute`.
- [ ] Welcome `onGame`: tour seen → `goByGate(game = game)`, else `PlayTourRoute(replay = false)` (same as PLAY).
- [ ] Update the "not tappable" comments.

### Task 3: Verify

- [ ] `./gradlew :androidApp:assembleDebug -q` builds; install on device/emulator; check layout, tap, back, TalkBack.
- [ ] Commit summary + message; write `TEST_SPEC.md` (note: `FeaturedGamesTest` still expects 3).
