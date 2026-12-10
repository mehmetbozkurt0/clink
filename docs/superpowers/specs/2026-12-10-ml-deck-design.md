# Most Likely To: card deck animation (design)

Date: 2026-12-10. Size: small change. Approved by Mehmet 2026-12-10 (second demo).

## Intent

Mehmet: picking a Most Likely To card should feel like a real deck — the card goes to the back and the next one
comes forward, instead of the current small "slap".

## Goals / non-goals

- Goal: two coloured cards peek behind the question card. On a new question the old card lifts up, turns its back
  and slides behind the deck; the card behind comes forward with the new question (~0.6 s).
- Non-goals: penalty card (keeps the slap), other games (can reuse it later).

## Approaches

- A. Old card flies off and vanishes (first demo). Rejected by Mehmet.
- **B. Old card lifts and goes to the back of the deck (picked).**

## Design

- `DeckPoster(item, content)` in ui/components: keeps the previous item so the leaving card still shows its own
  text while it lifts; first half lifted on top, second half face-down (back colour) sliding under the deck.
- Used by the local Most Likely To prompt and the online voting card.
- Phone "remove animations" on → the card changes without animation (my call).

## Revision (after first test)

- The back cards were coloured strips above the card and looked wrong. They are now the same paper, a shade darker, peeking out 7 dp and 14 dp below the top card with a slight tilt, like a real deck.
- The penalty is a card of the deck: picking sends the question to the back and deals the penalty; "Done" sends the penalty to the back and deals the next question. Prompt and penalty share one screen branch (`Round` / `OnlineRound`) so the deck is never recomposed between them. The picked name (and online, the vote counts) sit on the penalty card.
