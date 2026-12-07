# Win-back as a discounted subscription (design)

Date: 2026-12-07. Size: small change (replaces one win-back offer; updates spec 2026-12-01-clink-plus §6).

## Intent

A player whose monthly Clink+ ran out is offered a cheap way back. Until now that was a discounted lifetime
($9.99). Mehmet (2026-12-07): someone who left a subscription is more likely to take a small step back into one, so
the offer becomes **the monthly plan at $1.99 / 19.99 TL for the first 2 months**, then the normal $4.99 / 49.99 TL.

## Goals / non-goals / anti-goals

- Goal: a lapsed Clink+ player sees "Monthly · $1.99 for 2 months, then $4.99" as the main Clink+ button and the
  normal lifetime ($14.99) as the second (Mehmet, 2026-12-07). Discounted picked packs ($1.99) stay as they are.
- Non-goals: changing who counts as win-back (`isWinBack = !plus && plusExpired`, so lifetime owners never do),
  pack prices, Play's own Play-Store-side win-back campaigns.
- Anti-goal: the discount reaching anyone else. A new player must never be charged $1.99.

## Approaches

- **A. Keep discounted lifetime** (spec 2026-12-01). Rejected by Mehmet.
- **B. Discounted subscription offer (picked by Mehmet).** One Play offer on `clink_plus_monthly`, chosen by the app.
- C. Both discounted subscription and discounted lifetime. Two discounts on one screen; Mehmet chose normal lifetime.

## Design

- **Play Console (Mehmet):** on `clink_plus_monthly`'s base plan, a new offer: eligibility "Developer determined",
  phase 1 = discounted recurring payment, 2 × 1 month at $1.99 / 19.99 TL; tags `winback` and `rc-ignore-offer`.
  `rc-ignore-offer` stops RevenueCat from picking it as the default offer for everyone (developer-determined offers
  are always eligible on Play's side).
- **App product id:** `Products.PLUS_MONTHLY_WINBACK = "clink_plus_monthly_winback"`, an app-only id. `Billing`
  maps it to `clink_plus_monthly`'s subscription option tagged `winback`. `entitlementOf` already maps any
  `clink_plus*` id to `plus`.
- **Offers:** `paywallOffers` win-back branch returns `[PLUS_MONTHLY_WINBACK, PLUS_LIFETIME] + discounted picked
  packs`. `PLUS_LIFETIME_WINBACK` is dropped from the code (the Play product stays, unused).
- **Prices:** `StoreProduct` gains `introPrice: String? = null` and `introCycles: Int? = null`. The store's Clink+
  box shows the monthly win-back as the primary button: "Monthly · %1$s for %2$d months, then %3$s"; lifetime
  normal price as the secondary button.
- **Buying:** the win-back id buys that subscription option. Plain `PLUS_MONTHLY` buys the base plan explicitly (not
  RevenueCat's default option), so no offer can slip in even if a tag is forgotten (my call).
- **Offer missing** (not set up yet, or Play hides it): the win-back id falls back to the plain base plan with no
  intro price, shown as "Monthly · $4.99" (my call: the player can still come back).
- Pick screen: a returning player keeps their old picks (`picks` survive the lapse), so it opens only if picks are
  left, as today.

## Left to the builder

- Exact wording in Turkish.
- `FakeBilling` sample prices for the new id.
