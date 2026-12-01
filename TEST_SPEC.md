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

## Group 3 — Paid content download and ContentStore (Task 3)

Targets:
- `content/ContentRepository.kt`: `current(): ParsedContent`, `refresh()`, `fetchPaid(packIds: Collection<String>): Map<String, List<Card>>`
- `content/ContentStore.kt`: `ContentStore.create(repo, entitlements: StateFlow<Entitlements>, scope): ContentStore`,
  `library: StateFlow<ContentLibrary>`, `unlock(packIds: Collection<String>)`

Mocks: extend the existing `FakeCache` / `FakeRemote` in `ContentRepositoryTest` (FakeRemote gets configurable
`themes` and a `paid: Map<String, List<Card>>`; `packCards(id)` throws for ids not in it). `ContentStore` tests use
`runTest` with `backgroundScope` and a `MutableStateFlow<Entitlements>`. New test: `content/ContentStoreTest.kt`.
Cards always have `tr` and `en`.

Cases:
1. Cache v1 with PLUS pack `truth-spicy` (no cards); `fetchPaid(["truth-spicy"])` with remote paid `{truth-spicy: [c1, c2]}` → returns that map; cache now has `truth-spicy` with `[c1, c2]`.
2. `fetchPaid(["a", "b"])` where only `a` is in `paid` → returns only `a`; no exception.
3. `fetchPaid(["a"])` where `paid[a]` has a card without `en` → returns empty map; cache unchanged.
4. `fetchPaid` with no valid cache → returns the fetched cards, writes nothing.
5. Cache v1 with PLUS `truth-spicy` holding `[c1]`; remote v2 lists `truth-spicy` without cards → after `refresh()`, cache v2 `truth-spicy` still has `[c1]`.
6. Same as 5 but remote v2 no longer lists `truth-spicy` → it is gone from the cache.
7. `refresh()` stores `remote.themes()` in the cache; `current().themes` returns them.
8. `current()` with no cache → bundled packs, empty themes.
9. `ContentStore` with cache holding FREE `[f1]` and PLUS `truth-spicy` `[s1]`, entitlements NONE → `library.value.cardIds(TRUTH, SPICY)` is empty (FREE pack is CASUAL) and `cardIds(TRUTH, CASUAL)` = `[f1]`; switch to `plus=true` → `cardIds(TRUTH, SPICY)` = `[s1]`.
10. `ContentStore` with PLUS pack lacking cards and remote paid holding them; switch entitlements to plus → after `advanceUntilIdle()`, `library.value.cardIds(TRUTH, SPICY)` contains the fetched ids.
11. `unlock(["x"])` when remote denies `x` → `library.value` unchanged, no exception.
