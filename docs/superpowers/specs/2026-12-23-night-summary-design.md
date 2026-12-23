# Night summary (design)

Date: 2026-12-23. Third of the four Clink+ features (after hide a card). Status: rules and image sharing approved by
Mehmet in chat (2026-12-23).

## Intent

Give the group a funny, shareable end to the night, and the phone holder a reason to have Clink+. The shared picture
carries the Clink name, so it also advertises the app.

## Goals / non-goals / anti-goals

- Goals: one summary for the whole night across games; shared as a picture.
- Non-goals: history of past nights, per-game reports, guests opening the summary online.
- Anti-goals: storing questions or answers; naming someone for something they didn't do.

## Rules

1. A night is every game with less than 8 hours since the last counted event. After 8 quiet hours a new night starts.
2. Titles, in this order, each only when someone has at least one: most dares done, most passes (took the penalty
   instead: Truth or Dare and Spin the Bottle), most truths answered, most picked in Most Likely To, most Cup Pong wins.
3. A tie names everyone in it.
4. Never Have I Ever gives no title: the app isn't told who did it.
5. The game over screen has a "Night summary" button once there is a title. Online, the host has it in the lobby.
6. Without Clink+ the first title is open and the rest hide their names; the button goes to the store instead of sharing.
7. Only names and counts are kept, on this phone only.

## Approaches

- **A. Compare the game state before and after each action (chosen by Claude).** One pure function per game serves the
  one-phone games and the online host alike; reducers and the online state don't change.
- B. Count inside each game's state. It would change what is published online and still need merging across games.
- C. Share as plain text. Works at once, but Mehmet chose the picture.

## Design

- `night/Night.kt`: the counts, the 8-hour rule, the titles, and `nightCounts(before, after)` for each game.
- `night/NightLog.kt`: adds counts to `LocalPrefs.night`.
- Online, the host counts what the referee accepted. A turn skipped because the player went offline isn't counted.
- People are matched by name, so two players with the same name share their counts.
- `ui/night/NightSummaryScreen.kt`: the card and the button. The card is captured as a picture with Compose's graphics
  layer and handed to Android's share sheet through a `FileProvider`.
- New text in en, tr, de, it and fr; one more line in the store's Clink+ box.
