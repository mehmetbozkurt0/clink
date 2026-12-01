# TEST_SPEC — Clink+ (plan: docs/superpowers/plans/2026-12-01-clink-plus.md)

Run: `.\gradlew.bat :shared:testAndroidHostTest --tests "<class>" --quiet`

## Group 1 — Content model (Task 1)

Targets:
- `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/content/ContentLibrary.kt`:
  `ContentLibrary(packs: List<Pack>, themes: List<Theme> = emptyList())`,
  `cardIds(type: CardType, level: Level, theme: String? = null): List<String>`
- `content/ContentParser.kt`: `parseContent(json: String): ParsedContent`, `parse(json: String): List<Pack>`
- `content/FirestoreContentRemote.kt`: `internal fun packOrNull(id, type, level, access, cards, theme: String? = null): Pack?`
- `game/DeckNeeds.kt`: `GameId.needs()`, `GameId.mainTypes()`, `Theme.availableIn(game: GameId)`

Mocks: none (pure). Tests go in `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/content/` (existing
`ContentLibraryTest`, `ContentParserTest`, `FirestorePackTest`) and a new `game/DeckNeedsTest.kt`.

Cases:
1. `cardIds(TRUTH, SPICY)` with base pack `[t1]` and theme pack (theme="office") `[o1]` → `[t1]`.
2. `cardIds(TRUTH, SPICY, "office")` with the same packs → `[o1]`.
3. `Theme(types=[PENALTY]).availableIn(SPIN_THE_BOTTLE)` → true; `availableIn(CUP_PONG)` → true; `availableIn(TRUTH_OR_DARE)` → false.
4. `Theme(types=[TRUTH, DARE, PENALTY]).availableIn(TRUTH_OR_DARE)` → true; `availableIn(MOST_LIKELY_TO)` → false.
5. `GameId.entries.all { it.mainTypes().all { t -> t in it.needs() } }` → true.
6. `parseContent` of a version-1 file with no `themes` key → `themes` empty, packs parsed, pack `theme` null.
7. `parseContent` with `themes=[office]` and a pack `theme="office"` → pack.theme == "office".
8. `parseContent` with `themes=[office]` and a pack `theme="ghost"` → throws `IllegalArgumentException`.
9. `parseContent` with no `themes` and a pack `theme="ghost"` → succeeds (remote metadata arrives separately).
10. `packOrNull(access="THEME", theme="office")` → pack with `access == THEME`, `theme == "office"`; `access="PLUS"` → `PLUS`; `access="GOLD"` → null.

## Group 2 — Entitlements (Task 2)

Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/purchase/Entitlements.kt`:
`Entitlements(plus, plusExpired, ownedThemes, picks)`, `Entitlements.NONE`, `unlocks(pack: Pack): Boolean`,
`playablePacks(packs: List<Pack>): List<Pack>`, `picksLeft: Int`, `canPick(themeId: String): Boolean`,
`freedPicks: List<String>`, `isWinBack: Boolean`, `deckAccess(level: Level, theme: Theme?, e: Entitlements): DeckAccess`.

Mocks: none (pure). New test: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/purchase/EntitlementsTest.kt`.

Cases:
1. `NONE.unlocks(FREE pack)` → true; `NONE.unlocks(PLUS pack)` → false; `plus=true` → `unlocks(PLUS pack)` true.
2. THEME pack theme="office": picks=[office], plus=false → false; plus=true → true; ownedThemes={office}, plus=false → true.
3. `playablePacks` with plus=false over [FREE pack, PLUS pack with cards] → only the FREE pack.
4. `picksLeft`: plus, picks=[] → 2; picks=[a,b] → 0; picks=[a,b], owned={a} → 1; plus=false → 0.
5. `canPick("a")` with plus, picks=[], owned={a} → false; picks=[a,b] → `canPick("c")` false; picks=[a] → `canPick("a")` false, `canPick("c")` true.
6. `freedPicks`: picks=[a,b], owned={b} → [b].
7. `isWinBack`: plus=false, plusExpired=true → true; plus=false, plusExpired=false → false; plus=true, plusExpired=true → false.
8. `deckAccess(CASUAL, null, NONE)` → Open; `(SPICY, null, NONE)` → Teaser; `(SPICY, null, plus)` → Open.
9. `deckAccess(HARD, office, NONE)` → Locked; with plus and picks=[] → Pickable; with plus and picks=[office] → Open; owned={office} → Open; plus=false, picks=[office] → Locked.
