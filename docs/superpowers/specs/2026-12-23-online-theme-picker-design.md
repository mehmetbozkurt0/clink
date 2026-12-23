# Online lobby theme picker (design)

Date: 2026-12-23. Size: small change. Approved by Mehmet 2026-12-23.

## Intent

The online lobby lets the host switch game and level between games, but its chips list only Casual, Hard and Spicy.
Theme packs can be chosen only on the screen that creates the room, and switching game drops the theme silently
(`setGame(game, meta.level)` sends no theme). Guests see only the level name. The backend (`LobbySession.setGame`,
`LobbyMeta.theme`) already carries a theme; only the lobby UI is missing it. This also prepares the deck row that
"mix decks" and "your own decks" (later Clink+ features) will extend.

## Approaches

- **A. Theme chips in the existing lobby chip row (picked).** One file, matches the lobby's current look.
- B. Open `LevelSelectScreen` from the lobby. Reuses the full screen (locks, gift picks), but adds navigation from
  inside a live room and a purchase flow mid-lobby. Rejected as more than the gap needs.

## Design

- Host: after the level chips, one chip per theme that is **open** for the host (owned or gift-picked,
  `deckAccess == Open`) and fits the current game (`Theme.availableIn`). Locked or still-pickable themes are not shown
  in the lobby (Claude's call: no purchase or pick flow inside a room; the store and the room-creation screen keep
  them).
- A level chip is selected only when no theme is played; a theme chip when it is the lobby's theme.
- A Spicy theme asks for the 18+ confirmation, like base Spicy.
- Switching game keeps the theme if it fits the new game, otherwise falls back to the same level with no theme.
- Guest: the chip shows the theme's name when a theme is played, else the level name.
- File: `ui/online/OnlineRoomScreen.kt` only.
