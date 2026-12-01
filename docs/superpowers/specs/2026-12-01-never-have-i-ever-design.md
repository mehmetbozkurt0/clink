# Never Have I Ever (design)

Date: 2026-12-01. Size: small change (a fifth, very simple game).

## Intent

A quick fifth game with a well-known party format. A card is drawn from the middle and shows a "Never have I ever …"
line; whoever has done it reacts at the table in their own way. Mehmet wants it as simple as possible: the app only
deals cards.

## Goals / non-goals / anti-goals

- Goal: one phone, pick a level, tap through cards; end the game like the other games do.
- Non-goal: online play (Mehmet, 2026-12-01: not for this game), player names, marking who did it, counters,
  penalties, a home poster (the wall stays at four).
- Anti-goal: any drinking wording or imagery anywhere (spec 2026-11-19 §10.5, content rule 3). The app never says
  who drinks or that anyone drinks.

## Approaches

- **A. Its own minimal game, Truth-or-Dare style (picked):** one deck, one card on screen, a "next" action. Small,
  self-contained, no impact on other games.
- B. A mode of Most Likely To: drags in voting and penalties this game does not use and ties two games together.
- C. Skip the mode screen as well (game list → level): needs a separate branch from the game list and the home
  posters, and the greyed-out "Online" option already tells the player this is a one-phone game.

## Design

- **Game:** `GameId.NEVER_HAVE_I_EVER`, `playsOnline = false`, `needsNames = false`. Listed in the game list
  automatically; not in `FeaturedGames`.
- **Flow:** Mode → One phone → Level → cards. A game with `needsNames = false` goes from the mode screen straight to
  `LevelRoute(game, emptyList())`. Spicy keeps its 18+ confirmation, as on every level screen.
- **Game screen:** a card with the level tag and the line; tapping the card or "Next card" draws the next one. The
  deck reshuffles when it runs out (`Deck` already does this). The ✕ / system back opens the usual end-game dialog,
  then Game Over; "Play again" restarts at the same level. A level with no cards shows a "no cards at this level yet"
  notice with a Done button, like Most Likely To.
- **Content:** a new card type `NEVER_HAVE_I_EVER`; three sample cards per level, Turkish and English, ids
  `never-<level>-NNN`. Each card is the whole line, starting with "Ben hiç" / "Never have I ever", no player names.
  Mehmet writes the real cards later. `docs/content-format.md` gets the rule.
- **Art:** a placeholder icon and illustration (a raised hand) in the existing style until real art arrives. The
  home-poster art falls back to the illustration, since this game has no poster.

## Known gaps, deliberately left for the next step (Mehmet, 2026-12-01)

- Pushing the new card type to Firestore stops app versions that don't know it from getting content updates (they
  keep their cached cards, no crash).
- The online code (`HostReferee`, `OnlineRoomScreen`) needs a branch per game; this game's branch only throws, since
  it can never reach a lobby.
