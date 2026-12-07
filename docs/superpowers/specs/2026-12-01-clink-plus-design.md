# Clink+ and theme packs (design)

Date: 2026-12-01. Size: project (purchases, locks, new content model, Firestore rules, online changes, store setup).

## Intent

Clink goes to the Play Store and should earn money while looking like a finished, professional app. Mehmet has never
published an app or set up purchases, so the design favours the path with the least server work and the fewest ways
to get billing wrong. An iOS version is planned later, so purchases must not be Android-only in their design.

## Goals / non-goals / anti-goals

- Goals:
  - Casual and Hard stay fully free in every game.
  - Spicy shows a fixed free teaser; the rest of Spicy needs Clink+.
  - Theme packs (e.g. "2 AM", "Office", "Couples") can be bought one by one, and Clink+ gives two free picks.
  - Clink+ is sold monthly or lifetime. No yearly plan (Mehmet: people who play once a month won't pay yearly).
  - Paid cards are protected server-side, not only hidden in the UI.
- Non-goals (this project): custom decks, adding your own questions (future Clink+ features), ads, selling Spicy on
  its own, real theme-pack card text (written in the content step), iOS build, prices (set in Play Console).
- Anti-goals:
  - Leaving or reopening the Spicy teaser must never reveal different cards.
  - A paid card's text in the APK or readable by a user who has no right to it.
  - A user losing a purchase (reinstall, new phone).
  - Any drinking wording (content rule 3 still applies to all new text, including store and paywall copy).

## Approaches

- **A. RevenueCat + its Firebase extension (picked):** RevenueCat verifies Play purchases, tracks renewals,
  cancellations and refunds, and its Firebase extension writes the user's active entitlements to Firebase (custom
  claims), which Firestore rules read. No server code of our own. Kotlin Multiplatform SDK, so iOS later reuses it.
  Free up to $2.5k monthly revenue, then 1%.
- B. Play Billing + our own Cloud Functions: we verify purchases and track subscription states ourselves. Much more
  code, and subscription edge cases are easy to get wrong for a first app.
- C. Client-only checks: no verification; paid cards readable by anyone. Not professional; rejected.

Mehmet picked A (2026-12-01), also because of the planned iOS version.

## Business rules (decided by Mehmet, 2026-12-01)

1. **Free:** all Casual and Hard cards; a fixed Spicy teaser in each game (about 15 cards per game).
2. **Teaser is fixed:** always the same cards. Only those cards ship to the phone as free content, so re-entering the
   level can never show others. Card order may still be shuffled.
3. **Clink+** (monthly subscription or lifetime one-time purchase) unlocks:
   - all Spicy cards,
   - **two theme-pack picks**. A pick is permanent and can't be swapped; the user is told this before confirming.
     A pack the user already owns can't be picked. If a picked pack is later bought as a single pack (e.g. at the
     win-back price), that pick is **freed** and can be used on another theme (Mehmet, 2026-12-01).
   - future Clink+ features (out of scope here).
4. **Monthly ends → everything Clink+ gave is locked again:** full Spicy and both picked packs. Lifetime keeps them
   forever.
5. **Single theme packs:** each theme pack is a one-time purchase, owned forever, independent of Clink+.
6. **Win-back:** a user whose Clink+ ended sees their previously picked packs offered at a discount as single
   purchases, and a discounted lifetime Clink+ for Spicy.
7. **Spicy is not sold alone.** Monthly Clink+ is the cheap way in.
8. **Pricing:** lifetime should be about 3× monthly (Claude's proposal, Mehmet to confirm in Play Console), otherwise
   nobody buys monthly. Example only: 79 TL monthly, 229 TL lifetime, 49 TL per pack.
9. **One choice per game:** the player picks either a level or one theme pack, never a mix.

## Design

### Store products and entitlements

Play Console products (ids are final, prices are not):

| Product id | Kind | Grants entitlement |
|---|---|---|
| `clink_plus_monthly` | auto-renewing subscription, 1 month | `plus` |
| `clink_plus_lifetime` | one-time (non-consumable) | `plus` |
| `clink_plus_lifetime_winback` | one-time, discounted | `plus` |

> Replaced 2026-12-07: win-back now offers monthly at a discount for 2 months instead of this product (spec 2026-12-07-winback-subscription).

| `pack_<themeId>` | one-time, per theme | `pack_<themeId>` |
| `pack_<themeId>_winback` | one-time, discounted, per theme | `pack_<themeId>` |

The discount uses separate win-back product ids, not Play's one-time-product offers. Separate ids are simple and
behave the same on iOS later. The app decides who sees a win-back offer. Someone tricking the app into showing it only
gets the discount, never free content.

In RevenueCat, the "default" offering holds monthly and lifetime, and each theme has its own offering. The app reads
prices from RevenueCat/Play and never hard-codes them.

### Identity

- RevenueCat app user id = Firebase uid. The app calls `logIn(uid)` after sign-in and `logOut` on sign-out.
- **Buying needs a Google account.** An anonymous guest who taps buy gets the existing sign-in screen first.
  Playing already needs an account, except joining online rooms (`AccountGate`), so this rarely adds a step.
- Settings gets a **"Restore purchases"** row (RevenueCat `restorePurchases`).
- **iOS later:** Sign in with Apple will be added; App Store rules effectively require it when Google sign-in is
  offered. Nothing here may assume Google specifically. The rule is "a non-anonymous Firebase account", and purchases
  hang only on the Firebase uid. A user who later uses Google on Android and Apple on iOS gets two uids and doesn't
  share purchases unless the accounts are linked. Linking and keeping Google sign-in on iOS are left to the iOS
  project (Mehmet, 2026-12-01).

### Content model

`Access` grows from `{ FREE }` to `{ FREE, PLUS, THEME }`:

- `FREE`: everyone. All Casual and Hard packs, plus the Spicy teaser packs (e.g. `truth-spicy-teaser`).
- `PLUS`: the full Spicy packs. Readable with the `plus` entitlement.
- `THEME`: theme-pack cards. Readable with `pack_<themeId>`, or with `plus` when the theme is one of the user's picks.

`Pack` gets an optional `theme: String?`. A **theme** is a new public document with its id, name and short
description in TR/EN, an icon id and one `level` for its tone. A theme is made of several packs, one per card type,
all with the theme's level (the import tool checks this). A SPICY theme gets the existing 18+ dialog and the Spicy
tag. (Claude's call: one level per theme keeps `Level` meaningful everywhere it's used today.)

**Teaser packs are per card type, not per game** (Claude's call): `Pack` has no game, and games share packs of the
same type. Spin the Bottle and Cup Pong draw only PENALTY cards (corrected while planning). So "about 15 per game"
means teaser packs of TRUTH 8, DARE 7, MOST_LIKELY 15, NEVER_HAVE_I_EVER 15 and PENALTY 10. Spicy PENALTY has a
teaser too, or Spicy would be fully free in Spin the Bottle and Cup Pong.

A theme appears in a game's level screen only if it has **every card type that game needs**:

- Truth or Dare: TRUTH, DARE and PENALTY
- Spin the Bottle and Cup Pong: PENALTY
- Most Likely To: MOST_LIKELY and PENALTY
- Never Have I Ever: NEVER_HAVE_I_EVER

`docs/content-format.md` gets the new access values, the theme document and this rule.

### Where cards live (security)

- `baseline.json` (bundled in the APK) holds **only FREE packs**. Paid card text never ships in the APK.
- Firestore:
  - `packs/{packId}`: pack metadata (type, level, access, theme, card count) for every pack, plus `cards` **only for
    FREE packs**. Readable by any signed-in user, as today.
  - `packCards/{packId}`: `{ cards }` for PLUS and THEME packs. The rules allow a read only when the user is entitled
    (custom claims from the RevenueCat extension, plus a `get()` on the picks doc for picked themes).
  - `themes/{themeId}`: public theme metadata.
  - `plusPicks/{uid}`: `{ themeIds: [..] }`. The owner may create it or add to it only while holding `plus`, with at
    most 2 entries, every entry an existing theme the user doesn't own (`pack_<id>`). An existing entry may be
    removed only when the user holds `pack_<id>` for it (the freed pick). Otherwise entries never change. The client
    can't delete the doc, so no one can "reset" their picks.
- `tools/content-import` writes paid cards to `packCards` and free cards inline, and validates theme completeness.
- The local content cache may hold paid cards the user once had. The app checks entitlements before offering a deck,
  so lapsed content shows as locked. A rooted phone could read its own cache; that's accepted.

### Content loading

- Today: on start, the app downloads all packs if the content version changed and uses them from the next start.
- New: after the pack list, the app also downloads `packCards` for every paid pack the user is entitled to.
- **Right after a purchase or a pick**, the app refreshes the ID token, which carries the new claims, then downloads
  that pack's cards and adds them to the current library at once. The user just paid and plays now. This is the only
  exception to "cards change only on next start", and it only adds cards.
- The RevenueCat extension updates claims shortly after purchase, not instantly. The app retries the token refresh
  for a short while and shows a "Unlocking…" state. If it times out: "Purchase received, open again in a moment."

### Screens and flows

**Level screen** (one-phone and host flows):

```
Pick a level
  [ Casual ]
  [ Hard ]
  [ Spicy · 15 free cards ]   (Clink+ users: just "Spicy")
  ── Theme packs ──
  [ 2 AM 🔒 ]
  [ Office ✓ ]
  [ Couples 🔒 ]
```

- Spicy keeps its 18+ confirmation. Without Clink+ it plays the teaser.
- **End of teaser:** when a main teaser deck runs out, a Clink+ offer appears. Declining reshuffles the same
  teaser. The main deck is TRUTH or DARE in Truth or Dare, MOST_LIKELY in Most Likely To, NEVER_HAVE_I_EVER in Never
  Have I Ever, and PENALTY in Spin the Bottle and Cup Pong.
- **Tapping a locked theme:**
  - Clink+ user with picks left: "Use one of your 2 picks on Office? Picks are permanent."
  - Everyone else: the paywall for that pack.

**Paywall** (one screen, opened from three places: a locked theme, the teaser end, Settings → Clink+):

- Top: what Clink+ gives (all Spicy cards, 2 theme packs of your choice, future features).
- Options: Monthly, Lifetime (marked as best value). Opened from a theme, it also shows "Buy only {pack}".
- **Win-back users** see the win-back products instead. A win-back user is someone whose `plus` entitlement has
  expired, according to RevenueCat customer info (Claude's call), whether or not they made picks. They see:
  - the discounted single price for their previously picked packs,
  - discounted lifetime Clink+.
- A monthly subscriber who buys lifetime gets a note to cancel monthly in Play (Play doesn't do this automatically).
- Visual style follows the existing dark graffiti look. Mockups get shown to Mehmet during implementation.

**Settings:**

- a "Clink+" row showing the status (Monthly, Lifetime, or Get Clink+), the picks used, and a "Manage subscription"
  link to Play's subscription page,
- the "Restore purchases" row.

### Online play

- **The host's rights cover the room.** The host already draws the cards; a guest without the pack still sees them.
- Today guests get a card **id** and look up its text in their own library. Guests may not have paid cards, so for
  PLUS/THEME decks the lobby also carries the drawn card's text (TR+EN). Guests use their local text first, then the
  lobby text.
- Lobby `level: Level` becomes a deck choice (a level or a theme id). `CodeInfo`, the RTDB rules and the rules tests
  in `firebase/rules-test` change with it.

### Account deletion

`DeleteAccount` also calls RevenueCat `logOut`. Known gap, accepted for now:

- The `plusPicks/{uid}` doc (uid plus up to two theme ids) can't be deleted by the client, by design.
- The RevenueCat customer and the extension's Firestore data also stay.

This needs a Cloud Function or a manual step. The delete-data web page must say purchase records are kept as Play
requires for billing; Mehmet confirms the wording.

### Firebase plan

The RevenueCat Firebase extension runs Cloud Functions, which needs the Blaze plan. The project is already on Blaze
with a budget alert (Mehmet, 2026-12-01).

### Setup guide

`docs/clink-plus-setup.md`, step by step for someone doing this the first time, like `firebase-setup.md`:

1. Play Console products and the license testers list.
2. The Google Cloud service account that RevenueCat needs (its JSON key stays out of git, in `secrets/`).
3. The RevenueCat project, entitlements and offerings.
4. (Blaze and the budget alert: already done.)
5. Installing the RevenueCat extension with custom claims on.
6. Publishing the new Firestore rules.
7. Test purchases on the internal track.

## Dependencies and order

- Billing only works for an app uploaded to a Play testing track. The Play Console account, release signing and a
  first internal-test upload are a **separate step that comes first** (the Play Store prep project). It isn't done yet.
  So the billing code is built behind an interface with a fake. Real store and RevenueCat wiring and test purchases
  are the last steps of the plan, once the internal track exists.
- The content step (real theme cards, the 15-card teasers, more base cards) comes after this project. Until then,
  three placeholder themes ship with sample cards: 2 AM, Office, Couples.

## Left to the builder

- The exact Firestore rule expressions and the claim name the extension sets (check the extension docs at build
  time).
- RevenueCat KMP SDK wiring in `AppContainer`, behind an interface so tests can fake it.
- How the paid-pack download fits `ContentRepository` and `FileContentCache`, keeping today's "never throws, keep
  what we have" behaviour.
- The split of the 15 teaser cards per game across card types (e.g. Truth 8 + Dare 7), decided when writing content.
- Whether the purchase state shown in the UI comes from the RevenueCat SDK's customer info (fast) while Firestore
  reads rely on claims (secure). Expected: yes, both.
