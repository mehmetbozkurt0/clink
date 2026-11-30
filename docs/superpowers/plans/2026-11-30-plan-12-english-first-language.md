# English first, other languages optional — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Clink opens in English whatever the phone is set to, and Türkçe is there to pick in settings.

**Architecture:** The pin — one offered language held in place — is replaced by a default: `AppLanguage.DEFAULT` is the language the app uses when nothing has been chosen, and `offered` grows back to English and Türkçe. The platform class writes the default in only when no choice is stored, so a choice already made is never overwritten.

**Tech Stack:** Kotlin 2.4, Compose Multiplatform 1.12, Android per-app locales (`LocaleManager`, API 33+) with a preference file below that.

**Spec:** `docs/superpowers/specs/2026-11-30-english-first-language-design.md`

## Global Constraints

- `AppLanguage.SYSTEM` stays in the enum as a *state* ("nothing stored"), and is never offered.
- The phone's language must not reach the app through any path, including a first start with nothing stored.
- A stored choice of Türkçe survives every later start; the default is written only into an empty slot.
- Nothing new is translated; `language_system` stays in the resources although nothing offers it.
- The website is not part of this plan — the same rule reaches it through the site's own design.
- No commits by the executor: Mehmet commits. Report a commit message instead.
- Test runner: `.\gradlew :shared:testAndroidHostTest` (`--offline`, which this sandbox needs); APK: `.\gradlew :androidApp:assembleDebug --offline`.

## Review Focus

1. **A phone set to Turkish, first ever start.** English, not Turkish — the case the whole change exists for, and the one no unit test can reach because it lives in `LocaleManager`. — Task 2's device check.
2. **Türkçe chosen, then the app restarted.** It stays Turkish; the default must not be written over a stored choice. — Task 2.
3. **Android 12 and below**, where the first frame is built in `wrap` before any of our code runs: a first start there must also be English. — Task 2's device check (an emulator below API 33).
4. **`current()` returning `SYSTEM`** — nothing stored yet — must not leave the settings row with no option marked. — Task 3.
5. **A language added to `offered` later** must need no change to the default or to settings; the row builds itself from the list. — Task 1's test over `offered`.

---

### Task 1: The default replaces the pin

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/prefs/AppLanguage.kt`
- Test: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/prefs/AppLanguageTest.kt`

**Interfaces:**
- Produces: `AppLanguage.DEFAULT: AppLanguage` (= `ENGLISH`), the language used when nothing is stored.
- Produces: `AppLanguage.offered: List<AppLanguage>` = `listOf(ENGLISH, TURKISH)`.
- Removes: `pinned` and `pinnedIn`. Tasks 2 and 3 are their only callers.

- [ ] **Step 1: Rewrite the offer tests** in `AppLanguageTest`, replacing `oneOfferedLanguageIsPinned`, `aRealChoicePinsNothing` and `followingThePhoneIsNotAPin`, which test a mechanism that is going away. Keep `tagsRoundTrip`, `regionIsIgnored` and `unknownIsSystem` as they are.

```kotlin
@Test fun englishIsTheDefault() = assertEquals(AppLanguage.ENGLISH, AppLanguage.DEFAULT)
@Test fun bothLanguagesAreOffered() = assertEquals(listOf(AppLanguage.ENGLISH, AppLanguage.TURKISH), AppLanguage.offered)
// Review Focus 5: settings builds itself from the list, so the list is what a new language joins.
@Test fun followingThePhoneIsNeverOffered() = assertFalse(AppLanguage.SYSTEM in AppLanguage.offered)
@Test fun theDefaultIsOffered() = assertTrue(AppLanguage.DEFAULT in AppLanguage.offered)
```

- [ ] **Step 2: Run** `.\gradlew :shared:testAndroidHostTest --tests "com.mehmetbozkurt.clink.prefs.AppLanguageTest" --offline`
Expected: FAIL — `DEFAULT` unresolved.

- [ ] **Step 3: Add `DEFAULT`, widen `offered`, delete `pinned` and `pinnedIn`,** and replace the comment block that records the 2026-11-27 "English only" decision with what the new rule is and why `SYSTEM` is not offered. The build will not compile until Tasks 2 and 3 drop their calls; that is expected and they follow immediately.

- [ ] **Step 4: Report** the commit message `feat: make English the default and offer Türkçe again`. Do not commit. (One commit covers all three tasks: the code does not compile in between.)

### Task 2: The platform writes the default only into an empty slot

**Files:**
- Modify: `androidApp/src/main/kotlin/com/mehmetbozkurt/clink/AndroidLanguageSetting.kt:38-70`
- Modify: `androidApp/src/main/kotlin/com/mehmetbozkurt/clink/MainActivity.kt:27`

**Interfaces:**
- Consumes: `AppLanguage.DEFAULT` from Task 1.
- Produces: `AndroidLanguageSetting.applyDefaultLanguage()`, replacing `applyPinnedLanguage()`; `MainActivity` calls the new name.

- [ ] **Step 1: Replace `applyPinnedLanguage` with `applyDefaultLanguage`.** On API 33+ it sets `DEFAULT` **only when `applicationLocales.isEmpty`**, which is the one state that means "nothing chosen"; anything stored is left alone (Review Focus 2). Below API 33 it does nothing, because `wrap` has already built the first frame.

- [ ] **Step 2: Point `wrap` at the default.** The tag it uses becomes the saved tag, falling back to `DEFAULT.tag` when nothing is saved — so a first start below API 33 is English too (Review Focus 3). The branch that resets `Locale` to the phone's language goes: nothing stored no longer means the phone's language.

- [ ] **Step 3: Rename the call in `MainActivity`** to `applyDefaultLanguage()`.

- [ ] **Step 4: Run** `.\gradlew :shared:testAndroidHostTest --offline` then `.\gradlew :androidApp:assembleDebug --offline`
Expected: every test green, `BUILD SUCCESSFUL`. (`AppLanguage`'s own tests are Task 1's; this step proves nothing else broke and that the app module compiles without `pinned`.)

- [ ] **Step 5: Device check** — the three cases no unit test can reach:
  1. A phone or emulator with its language set to Turkish, app data cleared: the app opens in **English** (Review Focus 1).
  2. Pick **Türkçe** in settings, force-stop, reopen: still Turkish (Review Focus 2).
  3. The same first-start check on an emulator **below API 33**, if one is available; if not, say so rather than claiming it (Review Focus 3).

### Task 3: Settings offers the choice again

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/ui/settings/SettingsScreen.kt:118-135`

**Interfaces:**
- Consumes: `AppLanguage.offered` and `AppLanguage.DEFAULT` from Task 1.
- Produces: no new API.

- [ ] **Step 1: Drop the `AppLanguage.pinned == null` guard** and its comment, so the language row is always shown. The `when` over the label keeps its `SYSTEM` branch — the enum still has the entry, even though `offered` never contains it.

- [ ] **Step 2: Mark the right chip when nothing is stored.** `container.language.current()` is `SYSTEM` until the default has been written, so the chip compares against `language.takeIf { it != AppLanguage.SYSTEM } ?: AppLanguage.DEFAULT` rather than against `language` directly (Review Focus 4). One expression, named or inlined as the implementer prefers.

- [ ] **Step 3: Run** `.\gradlew :shared:testAndroidHostTest --offline` then `.\gradlew :androidApp:assembleDebug --offline`
Expected: every test green, `BUILD SUCCESSFUL`.

- [ ] **Step 4: Device check** — settings shows **English** and **Türkçe**, the app's current language is the one marked, and tapping Türkçe changes the app at once.

- [ ] **Step 5: Report** the rulings, anything not verified, and the single commit message from Task 1. The executor does not commit.
