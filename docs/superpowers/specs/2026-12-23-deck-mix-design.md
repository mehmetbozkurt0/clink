# Deck mix (design)

Date: 2026-12-23. Size: project (deck model change through every game, navigation, online lobby and session).

## Intent

Clink+ today gives only content (all Spicy cards and two gift theme packs), so it reads as a bundle discount next to
single pack prices. Mehmet wants Clink+ to come with features too. The buyer is the person holding the phone, and
online the host: their rights cover the room. Deck mix is the first of four planned Clink+ features (then hide a card,
night summary, your own decks). A Clink+ user can play several decks at once, e.g. Hard + Spicy + Office, in one-phone
games and in online rooms.

## Goals / non-goals / anti-goals

- Goals:
  - A Clink+ user picks two or more decks for one game and the cards of all of them are drawn together.
  - Works in all five one-phone games and in the four online games.
  - Online guests on an older app version still get the right 18+ question and see every card's text.
- Non-goals: weighting decks (e.g. "more Spicy"), saving favourite mixes, mixing for non-Clink+ users, "your own decks"
  (a later project; it must fit the same deck list), buying or gift-picking from inside the online lobby.
- Anti-goals:
  - A deck the user has no right to ending up in a mix (paid card text must stay protected, as today).
  - A guest landing in Spicy content without the 18+ question.
  - Single-deck play (the only thing free users have) behaving any differently from today.
  - Any drinking wording in new copy (content rule 3).

## Business rules (Mehmet, 2026-12-23)

1. Mixing is Clink+ only. A user without Clink+ sees the mix option locked; tapping it opens the store.
2. Mixable decks: the base levels (Casual, Hard, Spicy) and the themes that are **open** for the user (owned or
   gift-picked) and fit the game (`Theme.availableIn`). At least two decks.
3. Cards of all chosen decks are pooled; a bigger deck simply comes up more often (no weighting).
4. A mix with any Spicy deck (base Spicy or a Spicy theme) asks for the 18+ confirmation, like Spicy today.
5. A mix shows the tag "MIX" in the colour of its strongest level (Casual < Hard < Spicy).
6. Online: the host's rights cover the room, as for themes today.

## Approaches

- **A. A deck list everywhere (picked by Mehmet, 2026-12-23).** One type, a deck choice that is either a base level
  or a theme; routes, the five game states, Game Over, the lobby meta and the online session carry a list of them. A
  single deck is a list of one. Bigger diff, but one code path, and "your own decks" later adds one more kind of
  choice to the same list.
- B. Keep `(level, theme)` and add an optional mix list beside it. Smaller diff, but two code paths forever and a third
  when custom decks arrive.

## Design

### Deck model

- New type, e.g. `DeckChoice`: either a base `Level` or a theme id. A theme choice's level is its theme's level.
- Every place that takes `level: Level, theme: String?` to build a game takes a non-empty `decks: List<DeckChoice>`
  instead. `ContentLibrary` gets a way to return the card ids of one card type across a list of choices (the union of
  today's `cardIds(type, level, theme)` per choice, no duplicates).
- A **display level** is derived from the list: the strongest level among its choices. Everything that uses `level`
  today only for looks or the 18+ check (`LevelTag`, `needsAdultConfirmation`, Game Over, online labels) uses the
  display level. `LevelTag` shows "MIX" when the list has more than one choice.
- The Spicy teaser and its end offer apply only to a single base-Spicy choice without Clink+, exactly as today. A mix
  is never a teaser (it needs Clink+).
- Navigation routes are serialized; the list is carried as `List<String>` keys (routes already carry
  `players: List<String>`). Key format is the builder's call, but it must never collide between a level and a theme id.

### Level screen (one phone and online room creation)

```
Pick a level
  [ Casual ] [ Hard ] [ Spicy ]
  ── Theme packs ──  ...
  [ 🔀 Mix decks ]            (locked for non-Clink+ → store)
```

- Tapping "Mix decks" (Clink+) turns the screen into selection mode: each open deck card gets a check. Locked and
  pickable themes are dimmed and do nothing on tap in selection mode (Claude's call: spending a gift pick stays a
  single-deck action outside selection mode, so `pick()` needs no second path). And a bottom button reads "Start (3 decks)", enabled at two or
  more. Back or tapping "Mix decks" again leaves selection mode.
- On start, the 18+ confirmation if any chosen deck is Spicy, then the same flow as a single choice (one-phone game, or
  online room creation).

### Online lobby

- Host chip row (from 2026-12-23-online-theme-picker): add a "🔀" chip, shown only to a Clink+ host. While it is on,
  tapping a level or theme chip toggles it in the mix; at least one stays selected. While it is off, chips behave as
  today (one choice). Turning it off keeps only the first chosen deck.
- Switching game drops the choices that don't fit the new game; if none is left, the strongest level's base deck.
- A Spicy deck added to the mix asks the host for 18+ first; guests are asked when the display level becomes Spicy, as
  today.
- Guest chip: "MIX" plus the deck names (e.g. "Hard · Office"), or the single deck's name as today.

### Online data and old app versions

- `lobbies/{id}/meta` gains a `decks` list. The host also keeps writing `level` = display level, and `theme` only when
  the list is a single theme. RTDB rules don't validate these meta fields (checked 2026-12-23), so no rule change is
  needed. `codes/{code}` stays as it is: a joiner uses only its `level` (the 18+ question), which is the display level.
- A new app reading a lobby without `decks` (old host) builds the list from `level` and `theme`.
- An old guest in a mix room: reads `level` (the strongest), so its 18+ question and labels are right; card text comes
  from its own library for free cards and from the host's `cardTexts` for paid ones (already in place). No forced
  update needed.
- `SessionState` carries the display level as today; whether it also carries the list is the builder's call (guests
  need only the label).

### Rights check

- The level screen and the lobby only offer decks the user can play (business rule 2).
- Before a game starts (one phone, online, and Game Over replay), the list is cleaned up (Claude's call; a rare edge
  case, e.g. Clink+ lapsed mid-room):
  1. Drop every choice that isn't fully open now. Gift-picked themes need Clink+, and base Spicy without Clink+ counts
     as not open, because a mix is never a teaser.
  2. Without Clink+, keep only the first choice left.
  3. If nothing is left, play the base deck of the strongest level. That is a single deck, so base Spicy without
     Clink+ plays the free preview with its end offer, exactly as today.

### Copy

New strings in all app languages (en, tr, de, it, and fr if it has landed by then): "Mix decks", "Start (%d decks)",
"MIX", and the store line for Clink+ benefits ("Mix decks in one game"). No drinking wording.

## Left to the builder

- The exact `DeckChoice` shape and route key format.
- Whether `SessionState` carries the list.
- Selection-mode visuals (check mark, spacing), following the existing graffiti look.
- Where in the store's Clink+ box the new benefit line goes.
