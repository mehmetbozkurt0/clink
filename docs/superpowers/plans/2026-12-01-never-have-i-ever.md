# Never Have I Ever Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A one-phone card game: pick a level, tap through "Never have I ever …" cards, end like the other games.

**Architecture:** New package `game/neverhaveiever` (state + reducer + view model + screen, MVI like the others);
a new `CardType`; `GameId` gains the game with `playsOnline = false, needsNames = false`; navigation skips the
player screen for games that need no names.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, kotlinx.serialization.

**Spec:** `docs/superpowers/specs/2026-12-01-never-have-i-ever-design.md`

## Global Constraints

- No drinking words or imagery anywhere (content rule 3); every card in TR and EN; ≥ 3 cards per level.
- No tests during implementation (CLAUDE.md); `TEST_SPEC.md` afterwards. One commit, made by Mehmet.

## Review Focus

- Level with no cards: notice + Done, no crash.
- Rapid double tap on the card: one draw per tap (`rememberPhaseTapGuard`).
- Back / ✕: end-game dialog, never a silent exit.
- "Play again" from Game Over restarts with no players and the same level.
- Every `when (GameId)` / `when (CardType)` stays exhaustive.

---

### Task 1: Content

- [ ] `CardType.NEVER_HAVE_I_EVER`; `TruthOrDareReducer` ignores it like `PENALTY`.
- [ ] `baseline.json`: packs `never-{casual,hard,spicy}-base`, three cards each.
- [ ] `docs/content-format.md`: type list + rule for this type.

### Task 2: Game logic (`game/neverhaveiever/NeverHaveIEver.kt`, `NeverHaveIEverReducer.kt`, `NeverHaveIEverViewModel.kt`)

- `data class NeverState(level: Level, deck: Deck, cardId: String?)` — `cardId == null` means the level has no cards.
- `sealed interface NeverAction { data object Next }`.
- `fun initialNeverState(level, library, random): NeverState` draws the first card.
- `NeverHaveIEverReducer.Next` draws the next card; no cards → unchanged.

### Task 3: Screen (`NeverHaveIEverScreen(level: Level, onEnd: () -> Unit)`)

- TopBar ✕ + title; `SlapPoster` with `LevelTag` and the line, tappable; "Next card" `PrimaryButton`;
  `EndGameDialog` on ✕ / back; notice + Done when `cardId == null`.

### Task 4: Wiring

- [ ] `GameId.NEVER_HAVE_I_EVER(playsOnline = false, needsNames = false)`.
- [ ] `ScreenParts`: icon, art, posterArt (= art), meta, players, accent, title; strings TR/EN.
- [ ] Drawables `ic_game_never.xml`, `art_never.xml`.
- [ ] `Routes`: `NeverHaveIEverRoute(level)`; `ClinkNavHost`: `startGame` branch, mode → level skip, game over.
- [ ] `HostReferee`, `OnlineRoomScreen`: branch that throws (never online).

### Task 5: Verify

- [ ] Clear stale Compose resources, `:androidApp:assembleDebug`; on the emulator: game list → mode (online grey) →
      level → cards → next → ✕ → Game Over → play again.
- [ ] Commit summary + `TEST_SPEC.md`.
