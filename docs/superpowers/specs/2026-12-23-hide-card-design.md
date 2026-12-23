# Hide a card (design)

Date: 2026-12-23. Size: small change across the games, online host, prefs and Settings. Second of the four Clink+
features (after deck mix). Status: approved by Mehmet (2026-12-23).

## Intent

Clink+ needs reasons to buy beyond packs. The host, who holds the phone and runs the night, should be able to throw out
a card the group dislikes and never see it again.

## Goals / non-goals / anti-goals

- Goals: hide a question or penalty card during a game; a new card of the same type replaces it at once (Mehmet); it
  stays hidden in every game and mix; hidden cards can be brought back one by one.
- Non-goals: syncing the list to the account, hiding by guests, favourites, reporting cards.
- Anti-goals: an empty deck because of hiding; one accidental tap losing a card for good; free play changing.

## Rules

Mehmet decided rule 2. The others were proposed to him on 2026-12-23 and he raised no objection.

1. Clink+ only. The button is shown to everyone; without Clink+ it opens a short offer leading to the store.
2. A hidden card is replaced at once by another card of the same type. The turn, the picked players and the scores
   stay. In an online Most Likely To vote, the new prompt starts with empty votes.
3. Hiding asks for confirmation, and the dialog says the card can be brought back in Settings.
4. The last card of a running deck can't be hidden: the button isn't shown.
5. If the hidden list would empty a deck at the start of a game, that deck ignores the list.
6. The list is kept on this phone only.
7. When Clink+ ends, hidden cards are played again but the list is kept, and applies again if Clink+ comes back.
8. Online, only the host sees the button, on every card, also when it is someone else's turn or the host is watching.

## Approaches

- **A. Filter where decks are built, and swap the card in the running game (chosen by Claude).** Every game builds its
  decks through `ContentLibrary.cardIds(type, decks)`, so one filter there covers all five games, mixes and online.
- B. Skip hidden cards on each draw. Every reducer would need the list, and it would have to travel online.
- C. Remove hidden cards from the library altogether. A hidden card still on screen, and the Settings list, would lose
  their text.

## Design

- `LocalPrefs.hiddenCards: Set<String>` (card ids).
- `ContentLibrary` takes the active hidden ids. `cardIds(type, decks)` leaves them out, or ignores them when nothing
  would be left. Text lookup still finds hidden cards. `ContentStore` passes the ids only while Clink+ is active.
- `Deck.without(id)` drops a card from the running deck. Each game state gets a pure "replace the card on screen"
  step built on it.
- Online: a host-only `LobbySession` call applies the same step and publishes the new state. Members send nothing
  new, so guests on older versions simply see the next card, and no database rule changes.
- Card posters get a small 🚫 button in the top right corner. It isn't on Spin the Bottle's typed questions, which
  aren't cards.
- Settings, Clink+ section: a "Hidden cards (N)" row opens a list of card texts, each with "Bring back". Cards whose
  text isn't on the phone (e.g. paid cards after Clink+ ended) aren't listed but stay saved.
- A card brought back returns from the next game on.
- The store's Clink+ box gets a "Hide cards you don't like" line.
- New text in en, tr, de, it and fr.

## Left to the builder

- Names, exact button size and spacing, and the wording of the new text.
