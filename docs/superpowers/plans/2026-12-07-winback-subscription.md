# Win-back Subscription Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Lapsed Clink+ players get monthly Clink+ at $1.99 for 2 months instead of a discounted lifetime.

**Architecture:** An app-only product id maps to a tagged Play subscription offer inside `RevenueCatBilling`;
`paywallOffers` swaps the offer; the store box renders the intro price.

**Tech Stack:** Kotlin Multiplatform, RevenueCat purchases-kmp 4.3.0 (`SubscriptionOptions.withTag`,
`awaitPurchase(SubscriptionOption)`), Compose Multiplatform.

**Spec:** `docs/superpowers/specs/2026-12-07-winback-subscription-design.md`

## Global Constraints

- CLAUDE.md: no tests written or run during implementation; Claude never commits. Build check:
  `./gradlew :androidApp:assembleDebug -q`.
- Offer tag `winback`; plain monthly always buys `subscriptionOptions.basePlan`.
- Prices only from the store.

## Review Focus

1. New player buys monthly → charged the base plan, never the win-back offer.
2. Lapsed player, offer not set up in Play → "Monthly · $4.99" button that still works.
3. Lapsed player → win-back monthly is the primary button, lifetime at normal price secondary.
4. Lifetime owner → never sees the win-back monthly.
5. Win-back purchase → `plus` unlocks and old picks play again.

---

### Task 1: Win-back monthly offer

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/purchase/Billing.kt` (`Products`, `StoreProduct`)
- Modify: `purchase/PaywallModel.kt`, `purchase/RevenueCatBilling.kt`, `purchase/FakeBilling.kt`
- Modify: `ui/purchase/StoreScreen.kt` (`PlusBox`), `values/strings.xml`, `values-tr/strings.xml`
- Modify: `TEST_SPEC.md` (automatable cases), `docs/superpowers/specs/2026-12-01-clink-plus-design.md` §6 (one line pointing to the new spec)

**Interfaces:**
- Produces: `Products.PLUS_MONTHLY_WINBACK = "clink_plus_monthly_winback"` (replaces `PLUS_LIFETIME_WINBACK`);
  `StoreProduct(id, price, introPrice: String? = null, introCycles: Int? = null)`;
  `paywallOffers` win-back branch → `[PLUS_MONTHLY_WINBACK, PLUS_LIFETIME] + packs`.

- [ ] **Step 1:** `Products` and `StoreProduct` as above; `paywallOffers` win-back branch and its KDoc.
- [ ] **Step 2:** `RevenueCatBilling.products`: the win-back id fetches `clink_plus_monthly` and picks `subscriptionOptions.withTag("winback").firstOrNull()`; intro = its first pricing phase with `offerPaymentMode != null` (price formatted, `billingCycleCount`); without that option, fall back to the base plan, no intro. Keep a `SubscriptionOption` per id; `purchase` buys that option via `awaitPurchase(option)`; `PLUS_MONTHLY` buys `subscriptionOptions.basePlan` (fallback: the product).
- [ ] **Step 3:** `FakeBilling`: sample price for the new id with intro `₺19,99` × 2.
- [ ] **Step 4:** `PlusBox`: win-back monthly is the primary button (`plus_monthly_winback` = "Monthly · %1$s for %2$d months, then %3$s"; plural on months), lifetime the secondary at normal price; plain monthly label when `introPrice == null`.
- [ ] **Step 5:** Build check; update TEST_SPEC (paywallOffers win-back cases); spec pointer line.
- [ ] **Step 6:** Proposed commit: `feat: offer lapsed players discounted monthly Clink+ instead of lifetime`
