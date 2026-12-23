# Your own decks (design)

Date: 2026-12-23. Size: a project in two stages, one commit each. Last of the four Clink+ features. Mehmet chose the
deck structure (one deck for every game), the room pool without a community library, and approval for online decks.

## Intent

A group's own jokes are what no pack can sell. Writing them into the app is the strongest reason to own Clink+.

## Rules

1. Writing, changing and playing own decks needs Clink+. When it ends, decks are kept and can be read and deleted,
   not played or changed.
2. One deck serves every game: it has a name, a level and cards, and each card has a type (truth, dare, penalty, most
   likely, never have I ever).
3. A deck is playable in a game when it has at least 5 cards of each of the game's main types (`GameId.mainTypes()`).
   Otherwise the level screen shows it greyed out with the reason.
4. A deck with fewer than 5 cards of a type also uses its level's own cards of that type. In practice this is
   penalties: a deck needs none of its own.
5. Limits: 20 decks, 100 cards a deck, 140 characters a card, 30 a name.
6. A Spicy deck asks for the 18+ confirmation, like every Spicy deck.
7. Decks take part in mixes, and their cards can be hidden.
8. Decks belong to the account (Firestore) and are deleted with it.
9. On one phone a deck plays at once, without approval. Online needs approval (stage 2).

## Approaches

- **A. A deck becomes hidden packs with a theme id of its own, `own_<deck id>` (chosen by Claude).** Games, mixes, hiding
  and the lobby's paid-card texts already work with a theme id and packs, so no game changes.
- B. A separate kind of deck through every game. More code in five games for the same result.
- C. Decks only in the phone's prefs. Simpler, but lost with the phone and useless for stage 2.

## Stage 1: one phone

- `customDecks/{id}` = `{owner, name, level, cards: [{id, type, text}], status}`. `status` is always `PRIVATE` for
  now; it is there so stage 2 (and approving every deck, later) needs no migration.
- The rules allow writes only by the owner with Clink+, reads and deletes by the owner.
- Writes go to Firestore's local cache first, so saving works offline and is sent later.
- `ContentStore` adds the decks' packs to the library; `ContentLibrary.cardIds` applies rule 4. The same fallback
  covers a deck that was deleted, changed level or isn't loaded yet when a game is restored.
- Screens: "My decks" (from Settings and the level screen) and the editor. The online level screen doesn't show them.

## Stage 2: the online room pool

- `status` is `PRIVATE`, `PENDING`, `APPROVED` or `REJECTED`. The owner can only write the first two; saving a change to a
  sent deck makes it `PENDING` again. Only an admin writes the other two.
- Admins are the documents of `admins/{uid}`, added by hand in the Firebase console. (A custom claim would need an
  admin script and could clash with the RevenueCat extension's claims.)
- An admin sees sent and reported decks in Settings, with all their cards, and approves or rejects each. The decision
  is a transaction that fails when the deck changed since it was shown, so nothing unread gets approved.
- The room pool is `lobbies/{id}/pool/{deckId}` = `{uid}`: only who added which deck, never its cards. Every phone reads
  the deck itself from Firestore, whose rules hand out only approved decks. So a changed app can't bring unread cards
  into a room.
- A member with Clink+ adds their own approved decks. The host picks from the pool (also without Clink+) and can remove
  any deck; a member can remove their own.
- When a game starts, the chosen pool decks are read again; one that is no longer approved is left out. A running game
  keeps the cards it started with.
- Everyone sees a report button on a card from a pool deck. A report is `deckReports/{deckId}_{uid}`, so one per person and
  deck. It puts the deck on the admins' list; approving keeps the deck, rejecting takes it out of online play.

Not covered: Clink+ is checked by the app, not the database, when a deck is added to a room (sending it for approval is
checked by the rules).
