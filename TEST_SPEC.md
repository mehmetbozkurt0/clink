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
5. Cache v1 with PLUS `truth-spicy` holding `[c1]`; remote v2 lists `truth-spicy` without cards and `packCards` throws → after `refresh()`, cache v2 `truth-spicy` still has `[c1]`. (Done: `refreshKeepsPaidCardsItMayNoLongerRead`.)
6. Same as 5 but remote v2 no longer lists `truth-spicy` → it is gone from the cache.
7. `refresh()` stores `remote.themes()` in the cache; `current().themes` returns them.
8. `current()` with no cache → bundled packs, empty themes.
9. `ContentStore` with cache holding FREE `[f1]` and PLUS `truth-spicy` `[s1]`, entitlements NONE → `library.value.cardIds(TRUTH, SPICY)` is empty (FREE pack is CASUAL) and `cardIds(TRUTH, CASUAL)` = `[f1]`; switch to `plus=true` → `cardIds(TRUTH, SPICY)` = `[s1]`.
10. `ContentStore` with PLUS pack lacking cards and remote paid holding them; switch entitlements to plus → after `advanceUntilIdle()`, `library.value.cardIds(TRUTH, SPICY)` contains the fetched ids.
11. `unlock(["x"])` when remote denies `x` → `library.value` unchanged, no exception.

## Group 4 — Content files and import tool (Task 4)

Targets:
- `tools/content-import/src/main/kotlin/ContentImport.kt`: `contentDocs(freeJson: String, paidJson: String): ContentDocs`
  (`packs`, `packCards`, `themes`: `Map<String, Map<String, Any?>>`), `importPlan(local, remote)`
- `shared/src/androidHostTest/.../content/BaselineContentFileTest.kt` (existing)
- `content/paid.json`

Mocks: none. Tool tests go in `tools/content-import/src/test/kotlin/` (new `ContentDocsTest.kt`, new
`PaidContentFileTest.kt` reading `../../content/paid.json` relative to the module dir — check the working dir).
Run tool tests with `.\gradlew.bat :tools:content-import:test --quiet`.

Cases (`contentDocs` uses small inline JSON unless stated):
1. Free FREE pack `p1` + paid PLUS pack `s1` with cards → `packs` has `p1` with `cards` and `s1` without `cards`; `packCards["s1"]["cards"]` holds the cards.
2. Paid THEME pack (theme `office`, level CASUAL) + theme `office` level CASUAL types [TRUTH] → `themes["office"]` has every field except `id`.
3. Free file with a PLUS pack → throws `IllegalArgumentException`.
4. Free FREE pack with `"theme"` → throws.
5. THEME pack whose level differs from its theme's → throws.
6. THEME pack naming an unknown theme → throws.
7. Theme `types=[TRUTH, DARE]` but only a TRUTH pack → throws.
8. Same card id in free and paid → throws. Same pack id in both → throws.
9. Paid PLUS pack with `"theme"` → throws.
10. `contentDocs` over the real `baseline.json` and `content/paid.json` → does not throw.
11. `PaidContentFileTest`: every card in `content/paid.json` has TR and EN, no blank text, and no banned word (same regex as `BaselineContentFileTest.noCardMentionsDrinking`).
12. `BaselineContentFileTest`: no pack has access PLUS or THEME; every `*-spicy-teaser` pack has between 3 and 15 cards.

## Group 5 — Firestore rules (Task 5)

Target: `firebase/firestore.rules` (collections `packCards`, `themes`, `plusPicks`; claim `revenueCatEntitlements`).

Setup: new `firebase/rules-test/firestore.rules.test.js`, same style as `database.rules.test.js`
(`@firebase/rules-unit-testing`, `initializeTestEnvironment` with `firestore: { rules: readFileSync('firebase/firestore.rules') }`).
Add a script `"test:firestore": "cd ../.. && firebase emulators:exec --only firestore --project clink-rules-test \"node --test firebase/rules-test/firestore.rules.test.js\""`.
Seed with `withSecurityRulesDisabled`: `packs/truth-spicy {access:'PLUS'}`, `packs/truth-office {access:'THEME', theme:'office'}`,
`packCards/truth-spicy {cards:[]}`, `packCards/truth-office {cards:[]}`, `themes/office`, `themes/couples`, `themes/night2am`.
Users: `authenticatedContext(uid, { revenueCatEntitlements: [...], firebase: { sign_in_provider: 'google.com' } })`;
guest: `sign_in_provider: 'anonymous'`.

Cases:
1. `packCards/truth-spicy` read: no claims → denied; `['plus']` → allowed; unauthenticated → denied.
2. `packCards/truth-office` read: `['pack_office']` → allowed; `['plus']` + `plusPicks/{uid} {themeIds:['office']}` → allowed; `['plus']` + picks `[]` → denied; no claims + picks `['office']` → denied.
3. `themes/office` read signed in → allowed; any write → denied.
4. Create `plusPicks/{uid} {themeIds:['office','couples']}` with `['plus']` → allowed; `['office','couples','night2am']` → denied; without `plus` → denied; `['office','office']` → denied; `['ghost']` → denied; extra key → denied.
5. Create picks `['office']` with `['plus','pack_office']` → denied (already owned).
6. Update `['office','couples']` → `['couples']` with `['plus']` → denied; with `['plus','pack_office']` → allowed; with only `['pack_office']` (lapsed) → allowed.
7. Update `['office']` → `['office','couples']` with `['plus']` → allowed; same without `plus` → denied.
8. Update `['office','couples']` → `['night2am','couples']` with `['plus']` → denied (a pick can't be swapped).
9. Delete `plusPicks/{uid}` by owner → denied.
10. Read `plusPicks/{other}` → denied; guest create with `['plus']` → denied.

## Group 6 — Billing, picks, entitlements (Task 6)

Targets (`shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/purchase/`):
- `EntitlementsSource(billing: Billing, picks: PicksRepository, scope)`, `entitlements: StateFlow<Entitlements>`,
  `EntitlementsSource.entitlementsOf(customer: CustomerInfo, picks: List<String>): Entitlements`
- `unlockAfterPurchase(auth: AuthService, entitlement: String, content: ContentStore, packIds: List<String>, tries: Int = 6, waitMillis: Long = 1_500): UnlockResult`
- `FakeBilling(initial: CustomerInfo)`

Mocks: `FakeBilling` (real class), a `FakePicks : PicksRepository` (MutableStateFlow, records `clearFreed` calls),
a fake `AuthService` whose `refreshClaims()` returns a scripted sequence and counts calls, a `ContentStore` built
with the Group 3 fakes (or check `library` growth). Use `runTest` + `backgroundScope`; `delay` is virtual.
New tests: `purchase/EntitlementsSourceTest.kt`, `purchase/UnlockTest.kt`, `purchase/FakeBillingTest.kt`.

Cases:
1. `entitlementsOf(CustomerInfo(active={plus, pack_office}, expired={}), [])` → plus=true, ownedThemes={office}, plusExpired=false.
2. `entitlementsOf(CustomerInfo(active={}, expired={plus}), [couples])` → plus=false, plusExpired=true, picks=[couples].
3. `EntitlementsSource` with picks [office] and customer active {pack_office} → after `advanceUntilIdle()`, `FakePicks.clearFreed` was called with [office] (once, since FakePicks then drops it).
4. `unlockAfterPurchase` with claims sequence [{}, {}, {plus}] → `Unlocked`, `refreshClaims` called 3 times, the pack ids are unlocked.
5. Claims never contain the entitlement, `tries = 4` → `Pending`, `refreshClaims` called 4 times, no unlock.
6. `refreshClaims` throws on the first call then returns {plus} → `Unlocked`.
7. `FakeBilling.purchase("pack_office_winback")` → `customer.value.active` contains `pack_office`; `purchase("clink_plus_lifetime")` → active contains `plus`, `lifetime == true`; `purchase("clink_plus_monthly")` → `lifetime == false`.
8. `FakeBilling.products(["a","b"])` → two products with ids a, b in that order.

## Group 7 — Theme decks in games and online (Task 7)

Targets:
- `game/*/…kt`: `initialTruthOrDareState(players, level, library, theme: String? = null)`, `initialSpinState(…, theme)`,
  `initialCupPongState(…, theme)`, `initialMostLikelyState(…, voting, theme)`, `initialNeverHaveIEverState(level, library, random, theme)`
- `content/ContentLibrary.kt`: `isPaid(cardId): Boolean`, `cardText(cardId): Map<String, String>?`
- `online/HostReferee.kt`: `start(…, theme: String? = null)`, `withPaidTexts(session: SessionState, library: ContentLibrary): SessionState`
- `online/LobbySession.kt`: `LobbyLauncher.create(host, game, level, theme)`, `LobbySession.setGame(game, level, theme)`
- `online/SessionState.kt`: `cardTexts`, `encodeSession` / `decodeSession`
- `firebase/database.rules.json` (unchanged; `theme` is an optional extra child)

Mocks: existing `FakeLobbyRepository` (now stores `theme` in meta and code info), libraries built from inline packs
(a FREE base pack and a THEME pack `office`, PLUS pack). Extend `HostRefereeTest`, `LobbySessionTest`,
`ContentLibraryTest`, the game reducer tests, and `firebase/rules-test/database.rules.test.js`.

Cases:
1. `initialTruthOrDareState(players, HARD, lib, theme="office")` → `truthDeck.all`, `dareDeck.all`, `penaltyDeck.all` hold only office ids; with `theme=null` → only base ids.
2. Same for `initialSpinState`, `initialCupPongState` (penalty deck), `initialMostLikelyState` (prompt + penalty), `initialNeverHaveIEverState`.
3. `ContentLibrary.isPaid`: FREE card → false; THEME/PLUS card → true; unknown id → false. `cardText` of a known id → its map; unknown → null.
4. `withPaidTexts` on a TOD session whose `truthDeck.last` is a THEME card and `penaltyDeck.last` a FREE card → `cardTexts` has only the THEME card, with tr and en.
5. `withPaidTexts` on a session with no paid cards drawn → `cardTexts` empty and the same instance returned.
6. `LobbySessionTest`: host `create(host, TRUTH_OR_DARE, HARD, "office")` → fake meta and code info have `theme == "office"`; `startGame()` → published session's tod decks hold office ids; after a draw of an office card, the published `cardTexts` contains it.
7. `LobbySessionTest`: `setGame(SPIN_THE_BOTTLE, CASUAL)` after a themed lobby → meta theme null.
8. `decodeSession` of a JSON written before this change (no `cardTexts`) → `cardTexts` empty, no error.
9. RTDB rules test: host creates `codes/{code}` with and without `theme` → both allowed; host updates `lobbies/{id}/meta/theme` → allowed; a member writing `meta/theme` → denied.

## Group 8 — Level screen helpers (Task 8)

Targets:
- `purchase/PurchaseGate.kt`: `purchaseGate(user: AuthUser?): PurchaseGate` (`SignIn` / `Buy`)
- `content/ContentStore.kt`: `themePackIds(themeId: String): List<String>`

Mocks: none for the gate; `ContentStore` with the Group 3 fakes (cache holding THEME packs `truth-office`,
`dare-office` without cards and a FREE pack). New test: `purchase/PurchaseGateTest.kt`; add to `ContentStoreTest`.

Cases:
1. `purchaseGate(null)` → `SignIn`.
2. `purchaseGate(AuthUser("u", isAnonymous = true, googleName = null))` → `SignIn`.
3. `purchaseGate(AuthUser("u", isAnonymous = false, googleName = "A"))` → `Buy`.
4. `themePackIds("office")` → `["truth-office", "dare-office"]` (cards not downloaded yet); `themePackIds("ghost")` → empty.

## Group 9 — Deck exhaustion (Task 9)

Target: `content/Deck.kt`: `val exhausted: Boolean` (`all.isNotEmpty() && remaining.isEmpty()`).

Mocks: none; `Random(1)`. Add to the existing `DeckTest`.

Cases:
1. `Deck.of(emptyList()).exhausted` → false.
2. `Deck.of(["a"]).exhausted` → false; after one `draw` → true; after a second `draw` (refill) → false.
3. `Deck.of(["a","b","c"])`: after 2 draws → false; after 3 → true; after 4 → false and `remaining.size == 2`.

## Group 10 — Paywall model (Task 10)

Targets (`purchase/PaywallModel.kt`): `paywallOffers(e: Entitlements, themeId: String?, lifetime: Boolean = false): List<String>`,
`entitlementOf(productId: String): String`, `themeOf(productId: String): String?`; `ContentStore.plusPackIds(): List<String>`.

Mocks: none (pure); `ContentStore` with Group 3 fakes for the last case. New test: `purchase/PaywallModelTest.kt`.

Cases:
1. `paywallOffers(NONE, null)` → `[clink_plus_monthly, clink_plus_lifetime]`.
2. `paywallOffers(NONE, "office")` → `[clink_plus_monthly, clink_plus_lifetime, pack_office]`.
3. NONE with `ownedThemes={office}`, themeId "office" → `[clink_plus_monthly, clink_plus_lifetime]`.
4. Win-back (plus=false, plusExpired=true), picks `[office, couples]`, owned `{couples}`, themeId null → `[clink_plus_monthly_winback, clink_plus_lifetime, pack_office_winback]`.
5. Win-back, picks `[office]`, themeId "night2am" → `[clink_plus_monthly_winback, clink_plus_lifetime, pack_night2am]`; themeId "office" → `[clink_plus_monthly_winback, clink_plus_lifetime, pack_office_winback]`.
6. plus=true, lifetime=false, themeId null → `[clink_plus_lifetime]`; themeId "office" → `[clink_plus_lifetime, pack_office]`.
7. plus=true, lifetime=true, themeId null → `[]`; themeId "office" → `[pack_office]`.
8. `entitlementOf("clink_plus_monthly")`, `("clink_plus_monthly_winback")` → `plus`; `("pack_office_winback")` → `pack_office`; `themeOf("pack_office")` → `office`; `themeOf("clink_plus_lifetime")` → null.
9. `plusPackIds()` with cache packs PLUS `truth-spicy`, FREE `truth-casual`, THEME `truth-office` → `["truth-spicy"]`.

## Group 11 — Real card content

Targets: `shared/src/commonMain/composeResources/files/content/baseline.json`, `content/paid.json`,
existing `BaselineContentFileTest`, `PaidContentFileTest`, `ContentDocsTest` (Group 4), `game/DeckNeeds.kt`.

Mocks: none. Add the new cases to `BaselineContentFileTest` and `PaidContentFileTest`.

Cases:
1. Group 4 cases 10–12 pass on the new files.
2. Every `NEVER_HAVE_I_EVER` card (both files): `tr` starts with "Ben hiç", `en` starts with "Never have I ever".
3. Every `MOST_LIKELY` card (both files): `en` ends with "?".
4. Every card text (both files, both languages) is at most 140 characters.
5. `content/paid.json` theme `couples` has `MOST_LIKELY` in `types` and a pack `mostlikely-couples` exists; parsed theme `.availableIn(MOST_LIKELY_TO)` → true.
6. Spicy teaser counts in `baseline.json`: truth 8, dare 7, penalty 10, mostlikely 15, never 15.

---

# TEST_SPEC — Store (plan: docs/superpowers/plans/2026-12-07-store.md)

Run: `.\gradlew.bat :shared:testAndroidHostTest --tests "<class>" --quiet`; content-import: `.\gradlew.bat :tools:content-import:test --quiet`

## Group S1 — Store decisions

Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/purchase/StoreModel.kt`
- `deckButton(e: Entitlements, themeId: String, lifetime: Boolean): DeckButton?`
- `homePlus(e: Entitlements, themeIds: List<String>): HomePlus`
- `opensPickScreen(productId: String, hadPlusBefore: Boolean, result: UnlockResult, after: Entitlements, themeIds: List<String>): Boolean`

Unless a case says otherwise, `themeIds = ["office", "couples", "night2am"]`.

Mocks: none (pure). New file `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/purchase/StoreModelTest.kt`.
`E(plus, expired, owned, picks)` = `Entitlements(plus, plusExpired = expired, ownedThemes = owned, picks = picks)`.

1. `deckButton(E(false,false,{},[]), "office", false)` → `Buy("pack_office")`.
2. `deckButton(E(false,false,{"office"},[]), "office", false)` → `Owned`.
3. `deckButton(E(true,false,{},[]), "office", false)` → `Pick`.
4. `deckButton(E(true,false,{},["office"]), "office", false)` → `Owned`.
5. `deckButton(E(true,false,{},["office","couples"]), "night2am", false)` → `Buy("pack_night2am")`.
6. Win-back: `deckButton(E(false,true,{},["office"]), "office", false)` → `Buy("pack_office_winback")`; same entitlements, `"couples"` → `Buy("pack_couples")`.
7. Lapsed pick is not owned: `deckButton(E(false,true,{},["office"]), "office", false)` is not `Owned`.
8. Freed pick: `deckButton(E(true,false,{"office"},["office"]), "couples", false)` → `Pick` (picksLeft = 2).
9. `homePlus(E(false,false,{},[]))` → `Banner`; `homePlus(E(false,true,{},["office"]))` → `Banner`.
10. `homePlus(E(true,false,{},["office"]))` → `Badge(1)`; `homePlus(E(true,false,{},["a","b"]))` → `Badge(0)`.
11. `opensPickScreen("clink_plus_monthly", false, Unlocked, E(false,false,{},[]))` → true (plus not echoed yet).
12. `opensPickScreen("clink_plus_lifetime", true, Unlocked, E(true,false,{},[]))` → false (upgrade).
13. `opensPickScreen("clink_plus_lifetime", false, Pending, E(true,false,{},[]))` → false.
14. `opensPickScreen("pack_office", false, Unlocked, E(false,false,{"office"},[]))` → false.
15. `opensPickScreen("clink_plus_monthly_winback", false, Unlocked, E(true,true,{},["a","b"]))` → false (no picks left).
16. Every theme already bought: `opensPickScreen("clink_plus_monthly", false, Unlocked, E(false,false,{"office","couples","night2am"},[]))` → false.
17. Every theme already bought: `homePlus(E(true,false,{"office","couples","night2am"},[]))` → `Badge(0)`.

## Group S2 — Bundled catalog in ContentRepository

Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/content/ContentRepository.kt`:
`ContentRepository(cache, remote, bundled: suspend () -> List<Pack>, catalog: suspend () -> ParsedContent)`, `suspend fun current(): ParsedContent`.

Mocks: the existing fakes in `ContentRepositoryTest.kt` (cache, remote). Add cases there.
Catalog fixture: themes `[office(sample={tr:"s",en:"s"}, cardCount=30)]`, packs `[truth-office(THEME, cards=[])]`.

1. No cache, bundled `[free1]` → packs `[free1, truth-office]`, themes `[office]` with sample and cardCount 30.
2. Valid cache with packs `[free1]` and no themes → packs `[free1, truth-office]`, themes from catalog.
3. Valid cache with packs `[free1, truth-office(cards=[c1])]`, no themes → `truth-office` keeps `[c1]` (not duplicated).
4. Valid cache with themes `[office(sample={}, cardCount=0)]` → that theme gets the catalog sample and cardCount 30; packs = cache packs only.
5. Valid cache with themes `[office(sample={en:"x"}, cardCount=5)]` → sample `{en:"x"}`, cardCount 5 (server wins).
6. Catalog loader throws → no cache gives bundled packs and empty themes; nothing throws.

## Group S3 — content-import catalog and theme checks

Target: `tools/content-import/src/main/kotlin/Catalog.kt` `catalogJson(freeJson: String, paidJson: String): String`;
`ContentImport.kt` `contentDocs(freeJson, paidJson): ContentDocs`.

Mocks: none. New file `tools/content-import/src/test/kotlin/CatalogTest.kt`; small inline JSON fixtures (one FREE pack, one PLUS pack with 2 cards, one theme `t` with a THEME pack of 3 cards and `sample` tr+en).

1. `catalogJson` → parsed `packs` holds the PLUS and THEME packs only, each with `cards == []`.
2. `catalogJson` → theme `t` has `cardCount == 3` and its `sample`.
3. `contentDocs` → `themes["t"]["cardCount"] == 3L`.
4. Theme without `sample` → `contentDocs` throws `IllegalArgumentException` naming the theme.
5. Theme with `sample.en` blank → throws.
6. `catalogJson` of the real `content/paid.json` + `baseline.json` → 3 themes, 20 packs, 0 cards in total.

## Group S4 — Win-back monthly (plan: docs/superpowers/plans/2026-12-07-winback-subscription.md)

Target: `purchase/PaywallModel.kt` `paywallOffers(e, themeId, lifetime)`; `purchase/FakeBilling.kt` `products(ids)`.
Mocks: none. Add to the existing paywallOffers test class.

1. Win-back, no picks, themeId null → `[clink_plus_monthly_winback, clink_plus_lifetime]`.
2. Active lifetime (`plus=true`, lifetime=true), themeId null → `clink_plus_monthly_winback` not in the list.
3. New player (`plus=false, plusExpired=false`) → list contains `clink_plus_monthly`, not `clink_plus_monthly_winback`.
4. `FakeBilling().products(listOf("clink_plus_monthly_winback"))` → one product with `introPrice != null` and `introCycles == 2`.

## Group U1 — Forced update (plan: docs/superpowers/plans/2026-12-10-forced-update.md)

Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/update/ForcedUpdate.kt`
`fun mustUpdate(versionCode: Int, minVersionCode: Int?): Boolean`. Mocks: none. New file `commonTest/.../update/ForcedUpdateTest.kt`.

1. `mustUpdate(6, null)` → false.
2. `mustUpdate(6, 6)` → false.
3. `mustUpdate(6, 7)` → true.
4. `mustUpdate(7, 6)` → false.
5. `mustUpdate(6, 0)` → false.

## Group S5 — Home store dot (plan: docs/superpowers/plans/2026-12-10-store-clarity.md)

Target: `purchase/StoreModel.kt` `fun storeDot(e: Entitlements, themeIds: List<String>, seen: Set<String>): Boolean`.
Mocks: none. Add to the existing StoreModel test class.

1. No Plus, themes `[a, b]`, seen `{}` → true.
2. No Plus, themes `[a, b]`, seen `{a, b}` → false.
3. No Plus, themes `[a, b, c]`, seen `{a, b}` → true.
4. Plus, picks `[]`, themes `[a, b]`, seen `{a, b}` → true (2 gift packs left).
5. Plus, picks `[a, b]`, themes `[a, b, c]`, seen `{a, b, c}` → false.
6. Plus, picks `[a]`, ownedThemes `{b, c}`, themes `[a, b, c]`, seen all → false (nothing left to pick).

## Group R1 — Restore waits for the server's rights

Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/purchase/Unlock.kt`
`suspend fun restorePurchases(billing: Billing, auth: AuthService, content: ContentStore, tries: Int = 6, waitMillis: Long = 1_500): RestoreResult`
(`Restored`, `Pending`, `Failed`), and `content/ContentStore.kt` `suspend fun unlockMissing(e: Entitlements = entitlements.value)`.
Mocks: a fake `Billing` (settable `restore()` result and `customer`), a fake `AuthService` whose `refreshClaims()` returns a
queued list of claim sets and counts its calls, a `ContentStore` over a fake `ContentRemote` that counts `packCards(id)`
calls and refuses (throws) until told otherwise. Use `runTest` (virtual time). New file `commonTest/.../purchase/RestoreTest.kt`.

1. `restore()` = false → `Failed`; `refreshClaims()` never called.
2. `restore()` = true, no active entitlements → `Restored`; `refreshClaims()` never called.
3. Active `{plus}`, claims `{plus}` on the first refresh → `Restored`, 1 refresh, the PLUS pack's cards are in `library`.
4. Active `{plus, pack_x}`, claims `{plus}` then `{plus, pack_x}` → `Restored` after 2 refreshes (all rights are awaited, not just one).
5. Active `{plus}`, claims always empty → `Pending` after exactly `tries` refreshes.
6. First refresh throws, second returns `{plus}` → `Restored`.
7. The remote refuses the cards when the entitlements change, and allows them once the claims arrive → after `Restored` the cards are in `library`.
8. Every unlocked pack already has its cards → `unlockMissing()` makes no `packCards` call.

## Group L1 — French card texts

Targets: `content/paid.json`, `shared/src/commonMain/composeResources/files/content/baseline.json`
(read with `parseContent(json: String): ParsedContent` from `content/ContentParser.kt`).

Mocks: none (read the files from disk). New test: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/content/FrenchContentTest.kt`.

Cases:
1. `baseline.json` parsed → every card text map has a non-blank `"fr"` (795 texts).
2. `paid.json` parsed → every card and every theme `name`/`description`/`sample` has a non-blank `"fr"` (1226 texts).
3. `ContentLibrary.text(cardId: String, language = "fr")` for a baseline card id → the French string, not the English fallback.

## Group M1 — Deck mix model (plan: docs/superpowers/plans/2026-12-23-deck-mix.md, Task 1)

Targets:
- `content/DeckChoice.kt`: `data class DeckChoice(level: Level, theme: String? = null)`, `val key: String`,
  `DeckChoice.fromKey(key: String): DeckChoice?`, `List<DeckChoice>.displayLevel(): Level`, `List<DeckChoice>.isMix`,
  `List<DeckChoice>.keys()`, `decksFromKeys(keys: List<String>): List<DeckChoice>`
- `content/ContentLibrary.kt`: `cardIds(type: CardType, decks: List<DeckChoice>): List<String>`
- `purchase/Entitlements.kt`: `Entitlements.isOpen(choice: DeckChoice)`, `Entitlements.cleanDecks(decks: List<DeckChoice>)`, `Entitlements.canMix`

Mocks: none (pure). New tests: `commonTest/.../content/DeckChoiceTest.kt`, cases 7–11 in existing `purchase/` tests or a new `purchase/CleanDecksTest.kt`.

Cases:
1. `DeckChoice(HARD).key` → `"HARD"`; `DeckChoice(SPICY, "office").key` → `"SPICY:office"`.
2. `fromKey("SPICY:office")` → `DeckChoice(SPICY, "office")`; `fromKey("HARD")` → `DeckChoice(HARD)`; `fromKey("GOLD")` → null.
3. `decksFromKeys(listOf("HARD", "GOLD", "CASUAL:2am"))` → `[DeckChoice(HARD), DeckChoice(CASUAL, "2am")]`.
4. `listOf(DeckChoice(CASUAL), DeckChoice(HARD, "office"), DeckChoice(CASUAL)).displayLevel()` → `HARD`.
5. Library with base HARD TRUTH `[h1, h2]` and theme "office" HARD TRUTH `[o1]`: `cardIds(TRUTH, [HARD, HARD:office])` → `[h1, h2, o1]`.
6. Same library: `cardIds(TRUTH, [HARD, HARD])` → `[h1, h2]` (no duplicates).
7. `cleanDecks([SPICY])` with `Entitlements.NONE` → `[SPICY]` (single deck unchanged, preview stays).
8. With `plus=true, picks=["office"]`: `cleanDecks([HARD, SPICY:office])` → unchanged.
9. With `plus=false, plusExpired=true, picks=["office"]`: `cleanDecks([SPICY:office, HARD, SPICY])` → `[HARD]`.
10. With `NONE`: `cleanDecks([CASUAL, HARD])` → `[CASUAL]`; `cleanDecks([SPICY, SPICY:office])` → `[SPICY]` (strongest base).
11. `NONE.canMix` → false; `plus=true` → true.

## Group M2 — Games with deck lists (Task 2)

Targets: `initialTruthOrDareState(players, decks, library)`, `initialSpinState(players, decks, library)`,
`initialCupPongState(players, decks, library)`, `initialMostLikelyState(players, decks, library, random, voting)`,
`initialNeverHaveIEverState(decks, library, random)`.

Mocks: `ContentLibrary` built from in-memory packs, `Random(0)`. Add to the existing `*ReducerTest.kt` files.

Cases:
1. Truth or Dare with `[CASUAL, HARD]` → `level == HARD`, truth deck holds the ids of both levels' TRUTH packs.
2. Most Likely with `[HARD, HARD:x]` where theme x has no PENALTY pack → penalty deck holds HARD's penalty ids.
3. Spin with `[CASUAL]` → same state as before the change for CASUAL (penalty deck = CASUAL penalties, `level == CASUAL`).
4. Never Have I Ever with `[CASUAL, SPICY]` → `level == SPICY`, deck holds both.

## Group M3 — Online lobby deck list (Task 3)

Targets: `LobbyLauncher.create(host, game, decks)`, `LobbySession.setGame(game, decks)`, `LobbySession.startGame()`,
`LobbyLauncher(..., entitlements: () -> Entitlements)`, `HostReferee.start(game, decks, ...)`, `SessionState.mixed`.

Mocks: existing `FakeLobbyRepository`, `LobbySessionTest.launcher(...)` (add an `entitlements` argument).

Cases:
1. `create(host, TOD, [HARD, HARD:office])` → meta `decks` both, `level == HARD`, `theme == null`.
2. `create(host, TOD, [SPICY:office])` → meta `theme == "office"`, `level == SPICY`.
3. `LobbyMeta(...)` built without `decks` (old host) → `decks == [DeckChoice(level, theme)]`.
4. Host with `Entitlements.NONE`, lobby decks `[CASUAL, HARD]`, `startGame()` → meta decks `[CASUAL]`, session `mixed == false`.
5. Host with `plus=true`, decks `[CASUAL, HARD]`, `startGame()` → session `mixed == true`, `level == HARD`.
6. `setGame(TOD, emptyList())` → meta unchanged.
7. `decodeSession` of a JSON with an extra unknown field and no `mixed` → `mixed == false` (old/new compatibility).

## Group H1 — Hidden cards: deck, library, store (hide card)

Targets: `Deck.canDrop(id): Boolean`, `Deck.without(id): Deck`, `ContentLibrary(packs, themes, hidden)`,
`ContentStore.create(repo, entitlements, scope, initial, prefs)`, `LocalPrefs.hiddenCards: Set<String>`,
`hiddenCardTexts(prefs, library, language)` in `ui/settings/HiddenCardsScreen.kt`.

Mocks: in-memory packs, a fake `LocalStore`, `MutableStateFlow` for entitlements and prefs. Add to `content/DeckTest.kt`,
`content/ContentLibraryTest.kt`, `prefs/PrefsRepositoryTest.kt`.

Cases:
1. `Deck(all=[a,b,c], remaining=[b,c], last=a).without("b")` → `all=[a,c]`, `remaining=[c]`, `last=a`.
2. `Deck.of([a]).without("a")` → unchanged; `canDrop("a")` → false; `Deck.of([a,b]).canDrop("a")` → true.
3. Library with base HARD TRUTH `[h1,h2]`, `hidden={h1}`: `cardIds(TRUTH, [HARD])` → `[h2]`; `text("h1", "en")` still works.
4. Same library, `hidden={h1,h2}` → `[h1,h2]` (hiding never empties a deck).
5. Prefs JSON without `hiddenCards` loads as an empty set; `update` with `{h1}`, then a new repository's `load()` → `{h1}`.
6. Store with `plus=true`, prefs `hiddenCards={h1}` → `library.value.cardIds(TRUTH, [HARD])` has no `h1`; entitlements to
   `plus=false` → `h1` is back; `plus=true` again → `h1` is gone again.
7. `hiddenCardTexts` with `hiddenCards=[h1, unknown, h2]` → `[h2, h1]` with their texts, `unknown` left out.

## Group H2 — Hide action in the games (hide card)

Targets: `TodAction.Hide`, `SpinAction.Hide`, `MlAction.Hide`, `CpAction.Hide`, `NeverAction.Hide` (all `(cardId: String)`),
and `hideableCard(): String?` on each game state.

Mocks: `Random(0)`, states built directly. Add to the existing `*ReducerTest.kt` files.

Cases:
1. ToD `ShowingCard(TRUTH, t1)`, truth deck `[t1,t2]`, `Hide(t1)` → `ShowingCard(TRUTH, t2)`, `t1` not in `truthDeck.all`,
   same `currentPlayer`.
2. ToD `ShowingPenalty(p1)`, penalty deck `[p1,p2]`, `Hide(p1)` → `ShowingPenalty(p2)`, same `currentPlayer`.
3. ToD `ShowingCard(TRUTH, t2)`, `Hide(t1)` (not on screen) → same phase, `t1` not in `truthDeck.all`.
4. ToD with the only truth card on screen → `hideableCard()` null; in `Choosing` → null.
5. Spin `ShowingPenalty(answerer=1, p1)`, `Hide(p1)` → `ShowingPenalty(1, p2)`; in `Asking` `hideableCard()` → null.
6. Most Likely `ShowingPrompt(m1)`, `Hide(m1)` → `ShowingPrompt` of another id, `picks` unchanged.
7. Most Likely `Voting(m1, [1, null, 0])`, `Hide(m1)` → `Voting` of another id with every vote null.
8. Most Likely `ShowingPenalty(picked=[1], m1, p1, counts)`, `Hide(p1)` → penalty `p2`, same `picked`, `promptId`, `counts`, `picks`.
9. Cup Pong `MatchOver(0, 1, p1)`, `Hide(p1)` → `MatchOver(0, 1, p2)`; with `penaltyCardId=null` `hideableCard()` → null.
10. Never Have I Ever on `n1` of `[n1,n2]`, `Hide(n1)` → `cardId == n2`, `n1` not in `deck.all`.

## Group H3 — Hiding online (hide card)

Targets: `HostReferee.hideCard(session, cardId, random): SessionState?`, `HostReferee.apply(...)`, `HostReferee.withPaidTexts(...)`,
`LobbySession.hideCard(cardId)`.

Mocks: existing `FakeLobbyRepository` and the session helpers in `HostRefereeTest.kt` / `LobbySessionTest.kt`.

Cases:
1. ToD session, another player's turn, `ShowingCard(TRUTH, t1)`: `hideCard(t1)` → new truth card, `seq + 1`.
2. `hideCard("unknown")` → null.
3. `apply(session, currentPlayerUid, OnlineAction.Tod(TodAction.Hide(t1)))` → null; same for `Spin(Hide)` and `MostLikely(Hide)`,
   also when the sender is the host.
4. Replacement card is paid → `withPaidTexts` holds the new card's text.
5. `LobbySession.hideCard` on the host publishes the new session; on a member nothing is published or sent.

## Group N1 — Night counts and titles (night summary)

Targets, `night/Night.kt`: `Night(lastPlayedAt, counts)`, `Night.plus(more: NightCounts, now: Long): Night`,
`Night.titles(now: Long): List<NightTitle>`, `NIGHT_GAP_MILLIS`. `prefs/LocalPrefs.kt`: `LocalPrefs.night`.

Mocks: none (pure); a fake `LocalStore` for case 8. New file `commonTest/.../night/NightTest.kt`.

Cases:
1. `Night().plus({DARE:{Ann:1}}, now)` twice → `{DARE:{Ann:2}}`, `lastPlayedAt == now`.
2. `plus` at `lastPlayedAt + NIGHT_GAP_MILLIS - 1` keeps the old counts; at `+ NIGHT_GAP_MILLIS` only the new ones remain.
3. `titles` at `lastPlayedAt + NIGHT_GAP_MILLIS` → empty; one millisecond earlier → the titles.
4. `{DARE:{Ann:3, Bob:1}, PASS:{Bob:2}}` → `[DARE [Ann] 3, PASS [Bob] 2]`.
5. `{TRUTH:{Ann:2, Bob:2, Cem:1}}` → one title with names `[Ann, Bob]`, count 2.
6. Counts given in the order PONG_WIN, DARE → titles in the order DARE, PONG_WIN.
7. `{PICKED:{Ann:1}}` plus `{PICKED:{Ann:-1}}` → no counts, no titles.
8. Prefs JSON without `night` loads as `Night()`; an updated night is the same after a new repository's `load()`.

## Group N2 — What each game adds (night summary)

Targets: `nightCounts(before, after)` for `TruthOrDareState`, `SpinState`, `MostLikelyState`, `CupPongState`.

Mocks: `Random(0)`, states built directly, `after` from the real reducers.

Cases:
1. ToD `ShowingCard(DARE)` + `Done` → `{DARE:{current player:1}}`; `ShowingCard(TRUTH)` + `Done` → `TRUTH`.
2. ToD `ShowingCard` + `Refuse` → `{PASS:{current player:1}}`, also with an empty penalty deck.
3. ToD `Pick`, `PenaltyDone` and `Hide` → empty.
4. Spin `Asking` + `Refuse` → `{PASS:{answerer:1}}`, also with an empty penalty deck; `Answered` → empty.
5. Most Likely `Pick(1)` → `{PICKED:{player 1:1}}`; then `WrongPerson` → `{PICKED:{player 1:-1}}`; `Pass` → empty.
6. Most Likely online, last vote ties seats 0 and 1 → both get 1.
7. Cup Pong, the throw that ends the match → `{PONG_WIN:{winner:1}}`; any earlier throw and `Hide` on the match-over card → empty.

## Group N3 — Night counts online (night summary)

Targets: `LobbyLauncher(..., onNight: (NightCounts) -> Unit)`, `LobbySession.send(action)`.

Mocks: existing `FakeLobbyRepository` and `LobbySessionTest.launcher(...)` with a list collecting `onNight`.

Cases:
1. Host plays ToD, a member's `Done` on a dare arrives → that member's name gets `DARE` 1.
2. The current player goes offline on a card (turn skipped) → nothing counted.
3. Most Likely: everyone still present has voted and the last other voter goes offline → the picked player gets `PICKED` 1, once.
4. On a member's phone `onNight` is never called.

## Group D1 — Custom deck model (own decks)

Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/content/CustomDeck.kt`.
Signatures: `CustomDeck(id, name, level, cards: List<CustomCard>)`, `count(type)`, `missingFor(game): Set<CardType>`,
`choice: DeckChoice`, `packs(): List<Pack>`, `CustomDeck.newId(random)`, `DeckChoice.isCustom`.

Mocks: none.

Cases:
1. 5 truths, 5 dares, no penalties → `missingFor(TRUTH_OR_DARE)` empty; `missingFor(CUP_PONG)` = `{PENALTY}`.
2. 5 truths, 4 dares → `missingFor(TRUTH_OR_DARE)` = `{DARE}`.
3. `choice` of id `abc`, level HARD → `DeckChoice(HARD, "own_abc")`, `isCustom` true, and `DeckChoice.fromKey(choice.key)` equals it.
4. `DeckChoice(CASUAL)` and `DeckChoice(HARD, "office")` → `isCustom` false.
5. `packs()` of 2 truths and 1 dare → 2 packs, both `Access.PLUS`, theme `own_<id>`, the deck's level, cards in order.
6. `newId(Random(0))` twice from one `Random` → two different ids of 16 characters.

## Group D2 — Own decks in the library and rights

Targets: `ContentLibrary.cardIds(type, decks)`, `ContentStore.create(..., customDecks: StateFlow<List<CustomDeck>>)`,
`Entitlements.isOpen`, `cleanDecks`, `canWriteDecks`.

Mocks: base packs per level, the existing fake `ContentRepository` parts, `MutableStateFlow` for rights and decks.

Cases:
1. Own deck with 5 truths → only its 5 truths, no base truths.
2. Own deck with 2 penalties → its 2 plus the base penalties of its level; no other level's.
3. Own deck that isn't in the library → the base cards of its level.
4. A theme pack with 2 penalties → only its 2 (the fallback is for own decks only).
5. Mix of an own deck without penalties and its own base level → base penalties, each once.
6. Store with Clink+: a deck added to the flow → its cards are in `library`; removed → gone.
7. Store without Clink+ → own cards are not in `library`.
8. `isOpen(own choice)`: with Clink+ true, without false.
9. `cleanDecks([own, CASUAL])` without Clink+ → `[CASUAL]`; with Clink+ → unchanged.

## Group D3 — Account deletion with decks

Target: `deleteAccount(auth, profiles, deleteDecks, reauth)` in `account/DeleteAccount.kt`.

Mocks: existing `FakeAuth` and `FakeProfiles` of `DeleteAccountTest`, a recording `deleteDecks`.

Cases:
1. Reauth `DONE` → `deleteDecks` called once with the uid, before the profile is deleted; result `DELETED`.
2. Reauth `CANCELLED` → `deleteDecks` not called.
3. `deleteDecks` throws → `FAILED`, profile and user still there.

## Group D4 — Firestore rules for `customDecks`

Target: `firebase/firestore.rules`, `match /customDecks/{deckId}`. New file `firebase/rules-test/firestore.rules.test.js`.

Mocks: Firestore emulator, `authenticatedContext(uid, { revenueCatEntitlements: ["plus"] })`; a guest has
`firebase: { sign_in_provider: "anonymous" }`. Valid deck: `{owner: uid, name, level: "CASUAL", cards: [], status: "PRIVATE"}`.

Cases:
1. Signed out: read and create → denied.
2. Clink+ user creates a valid own deck → allowed.
3. Without Clink+, or as a guest → create denied.
4. Create with another user's `owner` → denied.
5. Name of 0 or 31 characters, level `X`, 101 cards, status `APPROVED`, an extra field, a missing field → each denied.
6. Owner lists with `where owner == uid` → allowed; listing without the filter, or reading another user's deck → denied.
7. Owner without Clink+: read and delete allowed, update denied.
8. Clink+ user updates or deletes another user's deck → denied.

## P. Custom decks online (spec 2026-12-23-custom-decks, stage 2)

### P1. Model — `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/content/DeckReviewTest.kt`
`CustomDeck.changed(): CustomDeck`, `reviewQueue(pending: List<CustomDeck>, reports: Map<String, Set<String>>, reportedDecks: List<CustomDeck>): List<ReviewItem>`, `ContentLibrary.withDecks(decks: List<CustomDeck>): ContentLibrary`, `Entitlements.cleanDecks(decks: List<DeckChoice>, pool: Set<DeckChoice>): List<DeckChoice>`. No mocks.
1. `changed()` on APPROVED and on PENDING -> PENDING; on PRIVATE and on REJECTED -> PRIVATE.
2. `reviewQueue([a PENDING], {b: {c1}}, [b APPROVED])` -> b with reported {c1}, then a with none.
3. A reported deck that is PENDING and in `pending` -> listed once, with its reported cards.
4. A reported deck that is REJECTED -> not listed.
5. `withDecks([d])` -> cards of d are found by `cardText` and `isPaid`; a library that already has an older d uses the new one's texts.
6. `Entitlements.NONE.cleanDecks([pool deck], setOf(pool deck))` -> kept; with an empty pool -> base deck of its level.

### P2. Lobby — `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/online/LobbyPoolTest.kt`
`LobbyLauncher(..., loadDeck: suspend (String) -> CustomDeck?)`, `LobbySession.pool`, `addDeck(deckId)`, `removeDeck(entry)`, `setGame`, `startGame`. Uses `FakeLobbyRepository`.
1. A member's `addDeck` -> the deck is in the `pool` of host and member.
2. An entry whose `loadDeck` returns null or throws -> not in `pool`; the others are.
3. Member removes someone else's deck -> stays; host removes it -> gone.
4. The chosen deck is removed -> `meta.decks` = base deck of its level; in a mix only that deck leaves.
5. `startGame` with a pool deck, host without Clink+ -> cards from that deck, their texts in `cardTexts`.
6. The deck loses its approval between choosing and `startGame` -> the game plays the base deck of the level.
7. The deck is removed while a game runs -> the running game still sends that deck's texts.

### P3. Firestore rules — `firebase/rules-test/firestore.rules.test.js` (Firestore emulator)
Tokens: owner with `firebase.sign_in_provider: google.com` and `revenueCatEntitlements: ['plus']`; other user; anonymous; admin with a document in `admins`.
1. Owner creates PRIVATE and PENDING -> allowed; APPROVED or REJECTED -> denied. Without `plus` or as a guest -> denied.
2. Owner updates an APPROVED deck keeping APPROVED -> denied; with PENDING -> allowed.
3. `get` by another user or a guest: APPROVED -> allowed; PRIVATE, PENDING, REJECTED -> denied.
4. `list` by another user, also filtered by APPROVED -> denied; by the owner filtered by owner -> allowed; by an admin filtered by PENDING -> allowed.
5. Admin sets only `status` to APPROVED or REJECTED -> allowed; also changes `cards` -> denied; a non-admin sets APPROVED -> denied.
6. `admins/{uid}`: own document readable, others' not; any write -> denied, an admin's too.
7. Report `{deckId}_{uid}` on an APPROVED deck, also by a guest -> allowed; on a PENDING deck, with another `reporter`, another id or an extra field -> denied.
8. Reports: `list` by an admin or by the reporter filtered by reporter -> allowed; by others -> denied. Delete by admin or reporter -> allowed.

### P4. Database rules — add to `firebase/rules-test/database.rules.test.js`
Path `lobbies/{id}/pool/{deckId}` = `{uid}`.
1. Member adds an entry with their own uid -> allowed; with another uid, an extra field, or as a non-member or removed member -> denied.
2. Member deletes their own entry -> allowed; another's, or overwrites another's -> denied.
3. Host deletes any entry -> allowed.
