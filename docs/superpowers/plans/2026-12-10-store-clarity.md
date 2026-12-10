# Store and Settings Clarity Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Players understand Clink+ gift packs and restore, find the store from home, and see a clear wait after buying.

**Architecture:** Copy and UI changes in the existing store, pick-packs, home and settings composables; one small pure
function decides the home store dot; local prefs remember which themes the store has shown.

**Tech Stack:** Compose Multiplatform, compose resources (en/tr).

**Spec:** `docs/superpowers/specs/2026-12-10-store-clarity-design.md`

## Global Constraints

- CLAUDE.md: no tests written or run during implementation; Claude never commits. Build check:
  `./gradlew :androidApp:assembleDebug -q`.
- Code ids stay `picks` / `pick*`; only user-facing text says "gift pack / hediye paket".
- Dark only; colors from `ClinkColors`.

## Review Focus

1. Lifetime owner with both gifts used → no dot, slots show both pack names, no "choose" text.
2. Guest (not signed in) → slots and gift row shown; buying still sends to sign-in.
3. Purchase cancelled in Play → overlay never shows (only after `PurchaseResult.DONE`, until unlock ends).
4. New theme added on the server → dot reappears once; opening the store clears it.
5. Long Turkish pack names in slots → ellipsize, no layout break on small screens.

---

### Task 1: Gift-pack wording, Clink+ box slots, restore row, unlock overlay

**Files:** `ui/purchase/StoreScreen.kt`, `ui/purchase/ThemeDeckPager.kt` (`rememberPackPicker` dialog),
`ui/purchase/PickPacksScreen.kt`, `values/strings.xml`, `values-tr/strings.xml`

- [ ] **Step 1:** Rewrite pick copy (en/tr) to gift packs: `store_pick_free` → "Unlock as a gift (%1$d left)" /
  "Hediye olarak aç (%1$d kaldı)" (takes picks left); `pick_title` "Unlock %1$s as one of your gift packs?" /
  "%1$s hediye paketin olarak açılsın mı?"; `pick_body` "You can't change it later. %1$d gift left after this." style;
  `pick_confirm` "Unlock it" / "Aç"; `plus_benefit_picks`, `theme_pickable`, `store_picks_left`, `store_picks_used`,
  `pick_packs_*`, `home_plus_*`, `settings_plus_picks` likewise.
- [ ] **Step 2:** `PlusBox`: benefits (Spicy, new features), gift row text `plus_gift_row`, a `GiftSlots(names: List<String>, total = PLUS_PICKS)` row of two dashed Gold slots (filled = pack name, one line ellipsized); `plus_gift_monthly_note` under the monthly button.
- [ ] **Step 3:** `RestoreRow(enabled, onClick)` boxed row with hint `restore_hint` ("Switched phones, or a pack you bought isn't showing?"); replaces the bare restore text in the store.
- [ ] **Step 4:** `unlocking` state set after `PurchaseResult.DONE` until the unlock and navigation finish; a full-screen
  overlay (spinner, `unlock_title`, `unlock_body`) drawn above the store. Remove the bare `plus_unlocking` line.

### Task 2: Settings rows and home store entry

**Files:** `ui/settings/SettingsScreen.kt`, `ui/screens/WelcomeScreen.kt`, `ui/navigation/ClinkNavHost.kt`,
`prefs/LocalPrefs.kt`, `purchase/StoreModel.kt`, strings, `TEST_SPEC.md`

**Interfaces:**
- `LocalPrefs.storeSeenThemes: Set<String> = emptySet()`.
- `fun storeDot(e: Entitlements, themeIds: List<String>, seen: Set<String>): Boolean` — true when a theme is pickable
  (`e.canPick`) or any of `themeIds` is not in `seen`.

- [ ] **Step 1:** `LinkRow` becomes a raised box (WallRaised, 12dp radius, Paper text, `›` on the right); restore uses
  `RestoreRow` style with the hint; add a "Store" row in the Clink+ section (`onStore`).
- [ ] **Step 2:** `storeDot` in `StoreModel.kt`; StoreScreen saves the current theme ids into `storeSeenThemes` on open.
- [ ] **Step 3:** Home: store icon gets a "Store" label (`home_store`) and a Pink dot when `storeDot(...)`.
- [ ] **Step 4:** Build check; TEST_SPEC group S5 for `storeDot`.
- [ ] **Step 5:** Proposed commit: `feat: explain Clink+ gift packs and make the store easier to find`
