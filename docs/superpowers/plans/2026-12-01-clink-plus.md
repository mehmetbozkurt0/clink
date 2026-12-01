# Clink+ and Theme Packs Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Clink+ (monthly or lifetime), single theme packs, a fixed free Spicy teaser, with paid cards protected by
Firestore rules.

**Architecture:**
- Pure models (`Access`, `Theme`, `Entitlements`) decide what is playable.
- A `ContentStore` keeps one playable `ContentLibrary` in a `StateFlow`, rebuilt when entitlements change.
- Purchases go through a `Billing` interface: a fake until the Play internal track exists, then RevenueCat.
- Theme decks ride along today's `level` as an extra `theme: String?` everywhere a level travels (routes, game
  states, lobby).

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, GitLive Firebase (Auth/Firestore/RTDB), RevenueCat
`purchases-kmp`, RevenueCat Firebase extension, Firebase Admin (content import).

**Spec:** `docs/superpowers/specs/2026-12-01-clink-plus-design.md`

## Global Constraints

- CLAUDE.md:
  - Claude never commits. Each task ends with a summary and a Conventional Commits message, then **stops until
    Mehmet confirms the commit**.
  - No tests during implementation. Each task lists its `TEST_SPEC.md` cases; append them to `TEST_SPEC.md` after
    the commit summary. Manual checks go to chat as numbered steps.
- Product ids (final): `clink_plus_monthly`, `clink_plus_lifetime`, `clink_plus_lifetime_winback`,
  `pack_<themeId>`, `pack_<themeId>_winback`.
- Entitlement ids: `plus`, `pack_<themeId>`.
- Paid card text never goes into `baseline.json` or the APK.
- No hard-coded prices. Prices come from the store.
- All user-facing text exists in EN (`values/strings.xml`) and TR (`values-tr/strings.xml`). No drinking words
  (content rule 3).
- Buying needs a non-anonymous Firebase account. Never check "is Google" (Apple sign-in comes later).
- Keys: the RevenueCat public SDK key and any service-account JSON stay out of git (`secrets/` or
  `local.properties`). **Ask Mehmet before committing any key-like value.**
- **Spec correction (found while planning):** Spin the Bottle and Cup Pong draw only PENALTY cards, not
  TRUTH/DARE/PENALTY. The "needs" per game are:
  - Truth or Dare: TRUTH, DARE, PENALTY
  - Spin the Bottle: PENALTY
  - Cup Pong: PENALTY
  - Most Likely To: MOST_LIKELY, PENALTY
  - Never Have I Ever: NEVER_HAVE_I_EVER

  The teaser's "main deck" (the one whose end shows the offer) is:
  - Truth or Dare: TRUTH or DARE
  - Most Likely To: MOST_LIKELY
  - Never Have I Ever: NEVER_HAVE_I_EVER
  - Spin the Bottle and Cup Pong: PENALTY

  Spicy PENALTY therefore also gets a teaser (10 cards), not "all free". Task 1 updates the spec to match.

## Review Focus

1. **Lapsed Clink+ with cached paid cards:** Spicy must show the teaser only. Locked themes must not start. (Task 2
   test: `playablePacks` drops PLUS/THEME packs when `plus = false`, even when their cards are present.)
2. **Purchase succeeds but the claims haven't arrived yet:** "Unlocking…" retries, then the "open again in a moment"
   message. No crash and no double charge. (Task 6 test: `unlockAfterPurchase` with a fake token that gets the claim
   on the 3rd refresh gives `Unlocked`; one that never gets it gives `Pending`.)
3. **Online guest without the pack, host playing a theme:** the guest sees the card text, never the "card missing"
   text. (Task 7 test: `HostReferee` publishes `cardTexts` for every drawn THEME/PLUS card id.)
4. **Picks race / reset:**
   - A third pick is refused.
   - Removing a pick is allowed only when the user owns that pack.
   - Picking an owned pack is refused.

   (Task 5 rules tests; Task 2 `canPick` tests.)
5. **Anonymous guest taps buy:** they go to sign-in first, never to a purchase with an anonymous uid. (Task 8 test:
   `purchaseGate(user)` returns `SignIn` for anonymous or null users.)

---

### Task 1: Content model, themes and library filtering

**Files:**
- Modify: `shared/.../content/ContentModel.kt`, `ContentLibrary.kt`, `ContentParser.kt`, `FirestoreContentRemote.kt`
  (`packOrNull` signature), `docs/content-format.md`, `docs/superpowers/specs/2026-12-01-clink-plus-design.md`
  (game needs, teaser main deck).
- Create: `shared/.../game/DeckNeeds.kt`

**Interfaces (produces):**
- `enum class Access { FREE, PLUS, THEME }`
- `Pack(id, type, level, access, cards, theme: String? = null)`. A pack with `cards.isEmpty()` means "metadata
  only, not downloaded".
- `@Serializable data class Theme(id: String, name: Map<String,String>, description: Map<String,String>,
  icon: String, level: Level, types: List<CardType>)`
- `ContentLibrary(packs: List<Pack>, themes: List<Theme> = emptyList())`, with:
  - `cardIds(type: CardType, level: Level, theme: String? = null)`: with `theme == null` only packs with
    `theme == null`; otherwise only that theme's packs.
  - `themes: List<Theme>`
- `fun GameId.needs(): Set<CardType>` and `fun GameId.mainTypes(): Set<CardType>` (values: Global Constraints).
- `fun Theme.availableIn(game: GameId): Boolean = types.containsAll(game.needs())`
- `ContentParser.parse` reads an optional `themes` array (default empty). The file format version stays 1.

- [ ] **Step 1:** Implement the types and functions above. Keep `ContentParser.validate` and add one check: every
  pack with a `theme` names a theme in the file's `themes`, or the list is empty (remote metadata comes separately).
- [ ] **Step 2:** Update `docs/content-format.md`:
  - access values FREE/PLUS/THEME
  - `theme` on packs and the `themes` array
  - teaser packs (`<type>-spicy-teaser`, FREE)
  - full Spicy is PLUS
  - paid cards live only in `content/paid.json` (Task 4)
- [ ] **Step 3:** Update the spec's needs/main-deck lines to the corrected table above.
- [ ] **Step 4:** Build: `.\gradlew.bat :shared:compileAndroidMain` → BUILD SUCCESSFUL. Every `when (Access)` stays
  exhaustive.
- [ ] **Step 5:** Stop. Summary and commit message: `feat: add theme packs and paid access levels to the content model`

**TEST_SPEC cases:**
- 1.1 `cardIds(TRUTH, SPICY)` with one base and one theme pack → only the base pack's ids.
- 1.2 `cardIds(TRUTH, SPICY, "office")` → only office's ids.
- 1.3 `Theme(types=[PENALTY]).availableIn(SPIN_THE_BOTTLE)` → true; `.availableIn(TRUTH_OR_DARE)` → false.
- 1.4 `parse` of a file without `themes` → `themes` is empty.
- 1.5 `parse` with a pack naming an unknown theme while `themes` is non-empty → throws.
- 1.6 `packOrNull(access="THEME")` → a pack; `access="GOLD"` → null.

---

### Task 2: Entitlements (pure)

**Files:** Create `shared/.../purchase/Entitlements.kt`

**Interfaces (produces):**
- `data class Entitlements(val plus: Boolean, val plusExpired: Boolean, val ownedThemes: Set<String>,
  val picks: List<String>)` with `companion val NONE`
- `fun Entitlements.unlocks(pack: Pack): Boolean`:
  - FREE → true
  - PLUS → `plus`
  - THEME → `pack.theme in ownedThemes || (plus && pack.theme in picks)`
- `fun Entitlements.playablePacks(packs: List<Pack>): List<Pack>`
- `val Entitlements.picksLeft: Int`: `2 - picks.count { it !in ownedThemes }` when `plus`, else 0
- `fun Entitlements.canPick(themeId: String): Boolean`: `plus && picksLeft > 0 && themeId !in ownedThemes &&
  themeId !in picks`
- `val Entitlements.freedPicks: List<String>`: picks that are also in `ownedThemes`
- `val Entitlements.isWinBack: Boolean`: `!plus && plusExpired`
- `sealed interface DeckAccess { Open; Teaser; Pickable; Locked }` and
  `fun deckAccess(level: Level, theme: Theme?, e: Entitlements): DeckAccess`:
  - CASUAL/HARD base → Open
  - SPICY base → Open if `plus`, else Teaser
  - a theme the user has → Open
  - `canPick` → Pickable
  - otherwise → Locked

- [ ] **Step 1:** Implement.
- [ ] **Step 2:** Build (as in Task 1).
- [ ] **Step 3:** Stop. Commit message: `feat: add the entitlement rules for Clink+ and theme packs`

**TEST_SPEC cases:**
- 2.1 `unlocks` truth table: FREE with NONE → true; PLUS with plus=false → false; THEME picked but plus=false →
  false; THEME owned with plus=false → true.
- 2.2 `picksLeft`: plus, picks=[a,b], owned={a} → 1 (freed pick).
- 2.3 `canPick("a")` when "a" is owned → false; with picks=[a,b] and none owned → false for "c".
- 2.4 `deckAccess(SPICY, null, NONE)` → Teaser; with plus → Open.
- 2.5 `isWinBack`: plus=false, plusExpired=true → true; a never-subscribed user → false.
- 2.6 `playablePacks` with cached PLUS cards and plus=false → the PLUS pack is dropped (Review Focus 1).

---

### Task 3: Remote paid content and `ContentStore`

**Files:**
- Modify: `content/ContentRemote.kt`, `FirestoreContentRemote.kt`, `ContentCache.kt` (`CachedContent` gets
  `themes: List<Theme> = emptyList()`), `ContentRepository.kt`, `AppContainer.kt`, `App.kt`,
  `online/LobbySession.kt` (`LobbyLauncher` takes `library: () -> ContentLibrary`).
- Create: `content/ContentStore.kt`

**Interfaces:**
- Consumes: `Entitlements.playablePacks` (Task 2), `Theme` (Task 1).
- Produces:
  - `ContentRemote` gains `suspend fun themes(): List<Theme>` and `suspend fun packCards(packId: String):
    List<Card>`. The latter throws when access is denied.
  - `ContentRepository` gains `suspend fun fetchPaid(packIds: Collection<String>)`. It downloads `packCards` for
    those ids, fills the cached packs' cards, writes the cache, and never throws (a denied id is skipped).
  - `class ContentStore(repo: ContentRepository, entitlements: StateFlow<Entitlements>, scope: CoroutineScope)`
    with:
    - `val library: StateFlow<ContentLibrary>`, built as `ContentLibrary(e.playablePacks(all), themes)` and
      rebuilt when entitlements change
    - `suspend fun unlock(packIds: Collection<String>)`, which calls `fetchPaid` and then rebuilds at once (the
      only mid-session change)
  - `AppContainer`:
    - `val content: ContentStore` replaces the `library` constructor param
    - `val library: ContentLibrary get() = content.library.value`, so existing call sites stay
- `refresh()` now also stores `themes()` and the paid packs' metadata (empty `cards`). On a version change, a pack
  that had downloaded cards keeps them if its id still exists.
- Until Task 6, `App.kt` passes `MutableStateFlow(Entitlements.NONE)`.

- [ ] **Step 1:** Implement. The `FirestoreContentRemote.packCards` read uses `Source.SERVER`, like the other
  reads.
- [ ] **Step 2:** Build. Run the app on a phone: free games play as before (manual).
- [ ] **Step 3:** Stop. Commit message: `feat: download paid cards for entitled packs and keep a playable library`

**TEST_SPEC cases** (with fake `ContentRemote` and `ContentCache`, like `ContentRepositoryTest`):
- 3.1 `fetchPaid(["truth-spicy"])` with a remote returning 2 cards → cache holds those cards in that pack.
- 3.2 `fetchPaid` where the remote throws for one id → the others are stored, no exception.
- 3.3 `refresh` with a new version keeps already downloaded paid cards of packs still present.
- 3.4 `ContentStore` with entitlements switching plus false→true → `library.value.cardIds(TRUTH, SPICY)` grows.

---

### Task 4: Content files and the import tool

**Files:**
- Modify: `shared/src/commonMain/composeResources/files/content/baseline.json`,
  `tools/content-import/src/main/kotlin/ContentImport.kt`, its tests
- Create: `content/paid.json` (repo root, not bundled)

**Interfaces:**
- `baseline.json`:
  - all CASUAL/HARD packs (FREE)
  - teaser packs `truth-spicy-teaser` (8), `dare-spicy-teaser` (7), `penalty-spicy-teaser` (10),
    `most-spicy-teaser` (15), `never-spicy-teaser` (15), all FREE, using today's sample spicy cards plus new
    samples
  - the `themes` array for three placeholder themes:
    - `night2am`, level HARD, types: all five
    - `office`, level CASUAL, types: all five
    - `couples`, level SPICY, types: TRUTH, DARE, PENALTY, NEVER_HAVE_I_EVER
- `content/paid.json`:
  - full Spicy packs (`<type>-spicy`, PLUS)
  - theme packs (`<type>-<themeId>`, THEME, `theme` set), 3 sample cards each, TR+EN
- The import tool reads both files and writes:
  - `packs/{id}`: metadata; `cards` only for FREE
  - `packCards/{id}`: `{cards}` for PLUS/THEME
  - `themes/{id}`
  - deletions mirrored for all three collections
- New import checks: every theme pack's level equals its theme's level; a theme's `types` equals the set of its
  packs' types; no PLUS/THEME pack in `baseline.json`.

- [ ] **Step 1:** Implement.
- [ ] **Step 2:** Run the existing content tests that the import runs first:
  `.\gradlew.bat :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.content.*" --quiet` → passes. (These
  are existing tests; adjust only the counts the new teaser packs change.)
- [ ] **Step 3:** Stop. Commit message: `feat: split free and paid content and import themes and paid cards`

**TEST_SPEC cases:**
- 4.1 `importPlan` includes `packCards` and `themes` deletions for ids no longer present.
- 4.2 The import check fails when a theme pack's level differs from its theme's level.
- 4.3 `BaselineContentFileTest`: no pack in `baseline.json` has access PLUS or THEME.
- 4.4 `BaselineContentFileTest`: each `*-spicy-teaser` pack has the exact sizes listed above.

---

### Task 5: Firestore rules

**Files:**
- Modify: `firebase/firestore.rules`
- Create: `firebase/rules-test/firestore.rules.test.js` (written in the test session, not now)

**Rules (claim name `revenueCatEntitlements`, a list; confirm in the extension docs when installing, Task 11):**
- `themes/{id}`: read if signed in; no writes.
- `packCards/{packId}`: read if signed in and one of:
  - `get(packs/{packId}).access == 'PLUS'` and the claims contain `plus`
  - access is `THEME` and (the claims contain `'pack_' + theme`, or the claims contain `plus` and theme is in
    `get(plusPicks/{uid}).themeIds`)

  No writes.
- `plusPicks/{uid}`: read by its owner. Create/update by its owner only, when all of these hold:
  - `themeIds` is a list of size ≤ 2, and each entry exists in `themes`
  - every entry added since `resource` requires the `plus` claim and that `'pack_'+id` is not in the claims
  - every entry removed since `resource` requires `'pack_'+id` in the claims
  - no other keys

  Delete: never.
- **Guests:** any `isAnonymous` user (`request.auth.token.firebase.sign_in_provider == 'anonymous'`) cannot write
  `plusPicks`.

- [ ] **Step 1:** Write the rules.
- [ ] **Step 2:** Stop. Commit message: `feat: protect paid cards and Clink+ picks with Firestore rules`. Remind
  Mehmet the rules are published from the console in Task 11, not now.

**TEST_SPEC cases** (Firestore emulator, `@firebase/rules-unit-testing`, same setup as `database.rules.test.js`):
- 5.1 A user without claims reads `packCards/truth-spicy` → denied; with `plus` → allowed.
- 5.2 A THEME card read with `pack_office` → allowed; with `plus` + picks [office] → allowed; with `plus` +
  picks [] → denied.
- 5.3 Create picks [a,b] with plus → allowed; [a,b,c] → denied; without plus → denied.
- 5.4 Update [a,b]→[b] without `pack_a` → denied; with `pack_a` → allowed.
- 5.5 Delete picks → denied.
- 5.6 Add an owned pack (`pack_a` claim) to picks → denied.

---

### Task 6: Billing interface, fake, picks repository, entitlements source

**Files:** Create in `shared/.../purchase/`: `Billing.kt`, `FakeBilling.kt`, `PicksRepository.kt`,
`FirestorePicksRepository.kt`, `EntitlementsSource.kt`, `Unlock.kt`. Modify `AppContainer.kt`, `App.kt`,
`account/AuthService.kt` and `FirebaseAuthService.kt` (`suspend fun refreshClaims(): Set<String>`, which
force-refreshes the ID token and returns the `revenueCatEntitlements` claim).

**Interfaces (produces):**
- `data class StoreProduct(val id: String, val price: String)`. `price` is the formatted store price.
- `data class CustomerInfo(val active: Set<String>, val expired: Set<String>)` (entitlement ids)
- `interface Billing` with:
  - `val customer: StateFlow<CustomerInfo>`
  - `suspend fun logIn(uid: String)`
  - `suspend fun logOut()`
  - `suspend fun products(ids: List<String>): List<StoreProduct>`
  - `suspend fun purchase(productId: String): PurchaseResult`, where `enum PurchaseResult { DONE, CANCELLED,
    FAILED }`
  - `suspend fun restore(): Boolean`
- `FakeBilling`: an in-memory catalog with fixed sample prices, so the UI is usable before Play exists. Used until
  Task 11, behind `BuildConfig`-free selection in `App.kt` (a `Platform.billing` property, `FakeBilling()` for
  now).
- `interface PicksRepository`:
  - `val picks: StateFlow<List<String>>`
  - `suspend fun add(themeId)`
  - `suspend fun clearFreed(freed: List<String>)`
- `EntitlementsSource(billing, picks, scope): StateFlow<Entitlements>` maps:
  - `plus = "plus" in active`
  - `plusExpired = "plus" in expired`
  - `ownedThemes` = the active ids starting with `pack_`, prefix removed

  Whenever `freedPicks` is non-empty, it calls `picks.clearFreed`.
- `suspend fun unlockAfterPurchase(auth: AuthService, entitlement: String, content: ContentStore, packIds:
  List<String>, tries: Int = 6, waitMillis: Long = 1500): UnlockResult`, where `enum UnlockResult { Unlocked,
  Pending }`. It loops `refreshClaims()` until `entitlement` is in the claims, then calls `content.unlock(packIds)`.
- `App.kt`:
  - `logIn(uid)` when a non-anonymous user appears
  - `logOut()` on sign-out
  - entitlements go into `ContentStore`

- [ ] **Step 1:** Implement.
- [ ] **Step 2:** Build and run: everything still plays free as before.
- [ ] **Step 3:** Stop. Commit message: `feat: add the billing interface, picks and live entitlements`

**TEST_SPEC cases:**
- 6.1 `EntitlementsSource` with active {plus, pack_office} → plus=true, ownedThemes={office}.
- 6.2 With picks [office] and owned {office} → `clearFreed(["office"])` is called once.
- 6.3 `unlockAfterPurchase` where the fake `refreshClaims` returns the claim on the 3rd call → Unlocked, and
  `content.unlock` is called with the pack ids.
- 6.4 Never returns the claim → Pending after `tries` attempts, and `unlock` is not called.

---

### Task 7: Theme decks in games and online play

**Files:**
- Modify:
  - `ui/navigation/Routes.kt`: add `theme: String? = null` to `TruthOrDareRoute`, `SpinTheBottleRoute`,
    `MostLikelyRoute`, `NeverHaveIEverRoute`, `CupPongSetupRoute`, `CupPongRoute`, `GameOverRoute`
  - each game's state, its `initial…State(…, theme: String? = null)` and its ViewModel
  - `online/LobbyModel.kt` (`LobbyMeta.theme`, `CodeInfo.theme`), `SessionState.kt`, `HostReferee.kt`,
    `LobbySession.kt`, `RtdbLobbyRepository.kt`
  - `ui/online/OnlineGames.kt:144`
  - `firebase/database.rules.json` (no change needed unless validation lists fields: `codes` `.validate` keeps
    working since `theme` is optional)

**Interfaces:**
- Consumes: `ContentLibrary.cardIds(type, level, theme)` (Task 1).
- Produces:
  - `SessionState.cardTexts: Map<String, Map<String,String>> = emptyMap()`. The host fills it with the TR/EN text
    of every drawn card whose pack is PLUS or THEME (`ContentLibrary.isPaid(cardId): Boolean` and
    `cardText(cardId): Map<String,String>` are added to `ContentLibrary`).
  - The guest lookup becomes: `library.textOrNull(id, lang) ?: session.cardTexts[id]?.let { it[lang] ?: it["en"] }
    ?: card_missing`.
  - `LobbySession.create/setGame(game, level, theme: String?)`.

- [ ] **Step 1:** Thread `theme` through everything. A theme deck's `level` is the theme's level, so `LevelTag`,
  the 18+ check and Game Over work unchanged.
- [ ] **Step 2:** Build. Manual: a local game with level only behaves as before.
- [ ] **Step 3:** Stop. Commit message: `feat: let games and online rooms play theme decks`

**TEST_SPEC cases:**
- 7.1 `initialTruthOrDareState(players, HARD, lib, theme="office")` → decks contain only office ids.
- 7.2 `HostReferee` start with a THEME deck → the published `cardTexts` contains every card id shown so far
  (Review Focus 3).
- 7.3 With a FREE deck → `cardTexts` is empty.
- 7.4 `decodeSession` of an old JSON without `cardTexts`/`theme` → defaults, no error.
- 7.5 RTDB rules test: a `codes/{code}` write with and without `theme` → both allowed.

---

### Task 8: Level screen — themes, locks, picks, sign-in gate

**Files:** Modify `ui/screens/LevelSelectScreen.kt`, `ui/navigation/ClinkNavHost.kt`, `Routes.kt`
(`PaywallRoute(themeId: String? = null)`), strings. Create `purchase/PurchaseGate.kt`.

**Interfaces:**
- Consumes: `deckAccess`, `Theme.availableIn`, `ContentStore.library`, `EntitlementsSource`, `PicksRepository.add`,
  `unlockAfterPurchase`.
- Produces:
  - `LevelSelectScreen(game: GameId, onChoice: (Level, String?) -> Unit, onPaywall: (String?) -> Unit, onBack)`
  - `fun purchaseGate(user: AuthUser?): PurchaseGate`, where `sealed PurchaseGate { SignIn; Buy }`
- Layout (spec sketch):
  - Casual, Hard, Spicy (subtitle "Free preview" / "Ücretsiz önizleme" when Teaser)
  - a "Theme packs" / "Tema paketleri" label
  - one `ChoiceCard` per theme with `availableIn(game)`, showing a lock icon when Locked or Pickable and ✓ when
    Open
- Tap behaviour:
  - SPICY: keeps the 18+ dialog, then plays the teaser or the full deck.
  - Pickable: a dialog. EN "Use one of your 2 picks on {name}? Picks are permanent." / TR "{name} için 2 seçim
    hakkından birini kullanmak ister misin? Seçimler kalıcıdır." with Confirm/Cancel. Confirm calls `picks.add`,
    then `content.unlock(theme's pack ids)` (no claim wait: the rule reads `plusPicks`), then plays.
  - Locked: `onPaywall(themeId)`.
  - A SPICY theme also asks 18+ first.

- [ ] **Step 1:** Implement.
- [ ] **Step 2:** Build. Manual with `FakeBilling`: themes show locked; with fake `plus`, picking works and the count
  drops.
- [ ] **Step 3:** Stop. Commit message: `feat: show theme packs and locks on the level screen`

**TEST_SPEC cases:**
- 8.1 `purchaseGate(null)` and anonymous → SignIn; Google user → Buy (Review Focus 5).

---

### Task 9: Teaser end offer

**Files:** Modify `content/Deck.kt` (add `val exhausted: Boolean get() = all.isNotEmpty() && remaining.isEmpty()`),
the TruthOrDare, MostLikely, NeverHaveIEver, SpinTheBottle and CupPong screens (one-phone only), and strings.

- **Rule:** in a one-phone game, when the deck is SPICY base, `deckAccess` is Teaser, and a deck of `game.mainTypes()`
  becomes `exhausted` after a draw, the next tap shows a bottom sheet instead of the next card:
  - EN "That's the free Spicy preview. Get every Spicy card with Clink+." / TR "Ücretsiz Spicy önizlemesi bu kadar.
    Tüm Spicy kartları Clink+ ile açılır."
  - Buttons: "See Clink+" / "Clink+'a bak" opens `PaywallRoute()`. "Keep playing" / "Devam et" closes the sheet,
    and the deck refills with the same cards (today's `Deck` behaviour).
  - Shown once per refill, not on every card.
- Online hosts don't get the sheet (spec leaves it; keep it simple).

- [ ] **Step 1:** Implement.
- [ ] **Step 2:** Build. Manual: play the Spicy teaser to the end and see the sheet once per round.
- [ ] **Step 3:** Stop. Commit message: `feat: offer Clink+ when the Spicy preview runs out`

**TEST_SPEC cases:**
- 9.1 `Deck.of([a]).draw(r)` → the second deck has `exhausted == true`; `Deck.of([])` → `exhausted == false`.

---

### Task 10: Paywall and the settings rows

**Files:**
- Create: `ui/purchase/PaywallScreen.kt`, `purchase/PaywallModel.kt`
- Modify: `ui/settings/SettingsScreen.kt`, `SettingsModel.kt`, `ClinkNavHost.kt`, strings

**Interfaces:**
- `fun paywallOffers(e: Entitlements, themeId: String?): List<String>`. It returns product ids in display order:
  - normal user: `clink_plus_monthly`, `clink_plus_lifetime`, then `pack_<themeId>` if a theme was given
  - win-back user (`isWinBack`): `clink_plus_lifetime_winback`, then `pack_<id>_winback` for the theme given, or
    else for each previous pick still not owned (picks stay in `plusPicks` after a lapse)
- `PaywallScreen(themeId: String?, onDone, onBack)`:
  - benefits list: EN "Every Spicy card", "2 theme packs of your choice", "New features first" / TR "Tüm Spicy
    kartları", "Seçtiğin 2 tema paketi", "Yeni özellikler önce sende"
  - one button per offer, using the store price; lifetime is tagged "Best value" / "En avantajlı"
  - buying first passes `purchaseGate` (SignIn route), then `billing.purchase`, then `unlockAfterPurchase`
  - Pending shows EN "Purchase received. Open Clink again in a moment." / TR "Satın alma alındı. Birazdan Clink'i
    tekrar aç."
  - when an active monthly user buys lifetime, show EN "Cancel your monthly plan in Google Play so it doesn't
    renew." / TR "Aylık planın yenilenmesin diye Google Play'den iptal et."
- Settings:
  - a "Clink+" row: status Monthly / Lifetime / "Get Clink+", plus "Picks used: n/2". Tapping opens the paywall,
    or for subscribers opens `https://play.google.com/store/account/subscriptions?package=com.mehmetbozkurt.clink`.
    Lifetime vs monthly comes from `CustomerInfo` (Task 6 adds `val lifetime: Boolean` if needed; decide while
    implementing).
  - "Restore purchases" / "Satın alımları geri yükle" calls `billing.restore()` and shows a toast with the result.

- [ ] **Step 1:** Implement in the existing dark graffiti style. Show Mehmet a screenshot of the paywall before
  moving on.
- [ ] **Step 2:** Stop. Commit message: `feat: add the Clink+ paywall, win-back offers and settings rows`

**TEST_SPEC cases:**
- 10.1 `paywallOffers(NONE, null)` → [monthly, lifetime].
- 10.2 `paywallOffers(NONE, "office")` → [monthly, lifetime, pack_office].
- 10.3 Win-back with picks [office, couples] and owned {couples}, themeId null → [lifetime_winback,
  pack_office_winback].

---

### Task 11: RevenueCat for real, account deletion, setup guide

**Prerequisite:** the Play Store prep project is done (app on the internal track). Don't start this task before.

**Files:**
- Create: `shared/.../purchase/RevenueCatBilling.kt`, `docs/clink-plus-setup.md`
- Modify:
  - `gradle/libs.versions.toml` (add `com.revenuecat.purchases:purchases-kmp-core`, latest stable; check the
    RevenueCat KMP docs)
  - `shared/build.gradle.kts`, the Android `Platform` (configure with the public SDK key from `local.properties`
    → `BuildConfig`), `account/DeleteAccount.kt` (call `billing.logOut()` after sign-out)
  - `hosting/public/delete-data/index.html` (EN+TR line saying purchase records are kept as Google Play requires
    for billing; **Mehmet approves the wording**)

**Interfaces:** `RevenueCatBilling : Billing`:
- products map to RevenueCat store products by id
- `customer` comes from the customer-info listener (`entitlements.active` / all minus active = expired)

**Setup guide (`docs/clink-plus-setup.md`, in Turkish like `firebase-setup.md`, step by step for a first-timer):**
1. Play Console: create the products and the subscription with ids from Global Constraints, set prices (lifetime ≈
   3× monthly), and add the license testers.
2. Google Cloud service account with Play access, JSON key into `secrets/` (never git), uploaded to RevenueCat.
3. RevenueCat: project, Android app, entitlements `plus` and `pack_<id>`, products attached, a "default" offering.
4. Firebase: install the RevenueCat extension with custom claims on, and note the claim name. If it isn't
   `revenueCatEntitlements`, update `firestore.rules` and `refreshClaims`.
5. Publish `firestore.rules`.
6. Run `.\gradlew.bat :tools:content-import:run`.
7. Test purchases with a license tester on the internal track: monthly, lifetime, single pack, restore, cancel
   (test subscriptions renew every few minutes).

- [ ] **Step 1:** Implement and write the guide.
- [ ] **Step 2:** Stop. Commit message: `feat: connect Clink+ to RevenueCat and add the store setup guide`. Mehmet
  follows the guide; the manual checks go to chat.

**TEST_SPEC cases:**
- 11.1 `deleteAccount` with a fake billing → `logOut` is called after `signOut` on success, and not called on
  CANCELLED.

**Manual checks (chat, not TEST_SPEC):**
- Buy monthly → Spicy full and 2 picks.
- Pick → the pack opens.
- Wait for the test renewal to lapse → locked, and win-back offers appear.
- Buy a picked pack at the win-back price → the pick is freed.
- Restore on a second phone.
- Host with a theme online, guest without it → the guest sees the cards.
