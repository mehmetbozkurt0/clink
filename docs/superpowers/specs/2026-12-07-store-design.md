# Store (design)

Date: 2026-12-07. Size: project (new screen, home and settings changes, a post-purchase flow, a content change).

## Intent

Clink+ and the theme packs can be bought today, but only from places a player rarely visits: a locked theme on the
level screen, a game's "see Clink+" link, or the Clink+ rows in Settings. Testers asked "where do I buy the extra
packs?". Mehmet wants one obvious store, a reason to visit it from home, and a visible reward for paying (badge, gold
profile). He also wants a Clink+ buyer to be walked straight into picking their 2 free packs, because otherwise the
picks are forgotten.

## Goals / non-goals / anti-goals

- Goals:
  - One Store screen with Clink+ on top and every theme pack below, each pack buyable, pickable or playable.
  - A store icon on home (top right, left of settings) and a Clink+ banner on home for players without Clink+.
  - For Clink+ players: a gold "★ CLINK+" badge on home (with "· N picks left" while picks remain) and a gold border
    plus the same badge on the Settings profile card.
  - Right after buying Clink+, a "Pick your 2 packs" screen.
  - Theme packs visible from the very first app start, signed in or not.
- Non-goals: new products or prices, a web store, gifting, sales or timers, changing what Clink+ includes, a light
  theme (dark only, decided 2026-11-25).
- Anti-goals:
  - Losing any existing purchase rule: win-back prices, the sign-in gate before buying, pending/failed/cancel
    notices, unlock right after purchase, restore.
  - A pushy store: no pop-ups, no banner for players who already have Clink+, no repeated nagging. The banner is one
    thin line; the badge is a reward, not an ad.
  - Showing paid card text the player has no right to (paid cards stay server-side).
  - Any drinking wording or imagery (content rule, spec 2026-11-19 §10.5).

## Constraints

- Purchases go through RevenueCat purchases-kmp 4.3.0; entitlements `plus` and `pack_<theme>`; `PLUS_PICKS = 2`.
  `paywallOffers(e, themeId, lifetime)` keeps deciding which offers are shown; `deckAccess`, `unlockAfterPurchase`,
  `purchaseGate` stay the single source of the rules.
- Prices come from the store products (localized), never hard-coded. Play prices today (Mehmet, 2026-12-07): pack
  $2.99 / 29.99 TL (win-back $1.99 / 19.99 TL), monthly $4.99 / 49.99 TL, lifetime $14.99 / 149.99 TL (win-back
  $9.99 / 99.99 TL).
- Paid card text can only be read with rights; a sample line for the store must live in theme metadata.
- Compose Multiplatform, Android only for now; strings in Turkish and English like the rest of the app.

## Approaches

### Where the store lives

- **A. One Store screen replaces today's Paywall screen (picked by Mehmet).** Every way in (home icon, home banner or
  badge, Settings Clink+ row, locked theme, a game's "see Clink+") opens the same screen; from a locked theme it opens
  with that theme's deck in front. One place to keep correct, and the player always lands in the same store.
- B. Keep the Paywall for Clink+ and add a separate packs screen. Two screens to keep in step with the purchase rules,
  and a player coming from a locked theme sees only half the offer.

### How the store looks

Three directions were shown: a poster wall (like home), stacked card decks swiped sideways, and a big Clink+ box
over a horizontal shelf. Mehmet did not want it to look like the home menu, and **picked the Clink+ box of the third
with the card decks of the second.**

### Theme packs missing on first start (found while designing)

Today the theme list exists only in the server copy of the content. The bundled `baseline.json` has no themes,
`refresh()` runs only at app start, needs a signed-in user, and applies from the next start. A new player sees no
theme packs for two or three starts, and `themePackIds` right after a purchase in the first session finds no packs to
unlock. The store would be empty exactly when it matters.

- **Bundle a theme catalog in the app (my call).** Theme metadata plus the paid pack entries without cards ship in
  the app; the server copy overrides it when present. Themes show on first start, offline and signed out, and unlocking
  works in the first session. The content-import tool writes the bundled file from `content/paid.json`, so there is
  still one source of truth.
- Refresh content right after sign-in and apply it at once. Still nothing for guests and offline players, and it
  makes the store depend on network timing.

## Design

### Store screen (replaces `PaywallScreen`; route keeps `themeId: String?`)

Top to bottom: back arrow, title "The store", the Clink+ box, a "Theme packs" tape, the deck pager, "Restore
purchases" at the bottom.

**Clink+ box**

| Player | Box |
|---|---|
| No Clink+ (incl. expired) | Acid border, "CLINK+", benefits (every Spicy card, pick 2 theme packs, new cards first), primary "Lifetime · price", secondary "Monthly · price". Offers and win-back prices come from `paywallOffers` as today (the box uses the call without a theme). |
| Clink+ monthly | Gold border, "CLINK+ ✓", "You have Clink+ (monthly)", "N picks left — choose any pack below" when picks remain, secondary "Upgrade to lifetime · price". |
| Clink+ lifetime | Gold border, "CLINK+ ✓", "Lifetime — everything Spicy is yours", and either "N picks left…" or "Picks used: Office, Night 2AM". |

**Theme packs:** a horizontal pager, one deck per theme, page dots under it. A deck is three stacked, slightly tilted
cards in theme colours; the top paper card shows the theme name and its sample line. Under the deck: "Name · N
cards" and one button:

| Pack state (`deckAccess` / entitlements) | Button |
|---|---|
| Not owned, no picks left | "Get it · price" (`paywallOffers` called per theme: a lapsed player sees the win-back price on themes they had picked, the normal price on the rest) |
| Not owned, Clink+ with picks left | "Pick this pack (free)" (uses a pick) |
| Owned (bought or picked) | "OWNED" badge on the top card, button "Play it" |

- Opened from a locked theme: the pager starts on that theme.
- "Play it": opens the game list (my call; a theme spans several games, so there is no single game to jump to).
- Buying keeps today's flow: sign-in gate for guests, purchase, `unlockAfterPurchase`, notices for pending, failed and
  cancelled-monthly. A pick keeps today's flow: `picks.add` then `content.unlock(themePackIds)`; picking asks for a
  short confirmation since a pick can't be undone (my call).
- Buying Clink+ opens the pick screen (below) only when Clink+ was just switched on (not on a monthly → lifetime
  upgrade, which shows today's cancel-monthly notice and stays) and picks remain. If the unlock comes back pending,
  the pending notice shows and the pick screen does not open; the badge and the store keep the reminder (my call).
- When the old Paywall closed itself after a purchase (`onDone` when it is the current entry), the store stays open
  instead and shows the new state, except after a Clink+ purchase, which goes to the pick screen.

### Home (`WelcomeScreen`)

- Top right: store icon, then the existing settings icon. Opens the store.
- No Clink+: a thin banner under the slogan, "CLINK+ All Spicy + 2 packs ›", opens the store.
- Clink+: no banner; a small gold "★ CLINK+" badge in its place. While picks remain it reads "★ CLINK+ · N picks
  left" and opens the store; without picks left it is not a button.

### Settings

- Profile card for Clink+ players: gold border and the "★ CLINK+" badge under the name. Nothing changes for others.
- Existing Clink+ rows and "Restore purchases" stay; the "get Clink+" row opens the store.

### Pick screen (new route, after buying Clink+)

- Title "Pick your 2 packs", one line: "Clink+ is yours. Choose 2 theme packs to unlock — they stay with your Clink+."
- The same deck pager, without prices or owned packs as choices (owned decks show "OWNED", no button). Button
  "Pick this pack (1/2)", then "(2/2)".
- After the last pick, "Later" or system back: back to **where the store was opened from** (the game in progress,
  the level screen, Settings, home), not always home (Mehmet, 2026-12-07). The badge and the store keep the reminder.
- Also reachable later only through the store (no separate entry).

### Content

- New theme field `sample: { tr, en }`, one line from that theme's cards that is safe to show to anyone. Claude
  drafts the six lines from `content/paid.json` (no drinking wording, nothing revealing), Mehmet reviews them
  (Mehmet, 2026-12-07). The import fails if a theme lacks it.
- Card count shown under a deck: the import writes each theme's card count into the theme document (`cardCount`) so
  the app need not read paid cards (my call).
- Bundled catalog: content-import also writes a bundled file (e.g. `files/content/catalog.json`) with themes and the
  paid pack entries without cards. `ContentRepository` uses it when the cache has no themes; the server copy wins once
  downloaded. Writing the catalog is its own run mode that needs no admin key and pushes nothing (my call).
- On a very first start with no cache, cards unlocked in that session play but are not saved; the next start
  downloads them (my call: enough for the goal, avoids a bigger `ContentRepository` change).

## My calls (for Mehmet to check)

1. Bundle the theme catalog in the app, generated by content-import.
2. New theme fields `sample` and `cardCount`.
3. "Play it" opens the game list.
4. A confirmation before using a pick.
5. After buying a pack the store stays open and shows "OWNED".
6. The home badge is a button only while picks remain.
7. Pending unlock after buying Clink+: notice only, no pick screen; monthly → lifetime upgrade: no pick screen.
8. Catalog generation is a separate content-import mode with no Firestore push.
9. First-session unlocks without a cache are not saved.

## Out of scope

- Changing the win-back offer (today: a lapsed monthly player gets discounted lifetime and discounted picked packs).
  Mehmet is weighing a discounted subscription instead; that is a separate change. The store shows whatever
  `paywallOffers` returns, so it needs no change when that rule changes.

## Left to the builder

- Exact sizes, colours of each theme's deck cards, tilt angles and the pager's peek of the next deck.
- The store icon (a bag in the existing icon style).
- Wording of the confirmation and notices, in both languages.
- How the new pick route is wired in `ClinkNavHost` and what happens on system back from it (same as "Later").
- Whether the catalog file name and loading code live in `ContentRepository` or a small helper.
