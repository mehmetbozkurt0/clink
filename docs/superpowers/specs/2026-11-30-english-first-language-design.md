# English first, other languages optional — Design

**Date:** 2026-11-30
**Size:** a small change (one enum, one platform class, one settings row, plus the same rule on the website)

## Intent and why

Clink is going out in English. Today that is enforced by holding the app in the one language it offers: `AppLanguage.offered` is `listOf(ENGLISH)`, `pinned` is `ENGLISH`, the settings row disappears, and `AndroidLanguageSetting` forces English at every start. It works, but it is all-or-nothing — the Turkish translations are complete and sitting in the app unreachable.

Mehmet (2026-11-30): the app should **open in English whatever the phone is set to**, and Turkish — and whatever comes later — should be **there to choose in settings**. The website follows the same rule: English is what loads, other languages are offered.

This replaces the 2026-11-27 decision recorded in `AppLanguage.kt` ("the first release is English only").

## Goals

- A phone set to Turkish, or to anything else, opens Clink in English the first time.
- Settings offers English and Türkçe; picking one changes the app at once and is remembered.
- Adding a language later means adding it to one list, with no change to how the default works.
- The website loads in English and offers the same choice.

## Non-goals

- Translating anything new. Turkish is already complete; no other language is being added now.
- Changing how Android stores the choice (per-app locale on 13+, a small preference file below).
- A language picker anywhere but settings, or a first-run language question.

## Anti-goals

- The phone's language must not come back in through a side door, including for someone who has never opened settings.
- Someone who has chosen Türkçe must not be put back into English by a later start, an update, or the default being applied again.

## Constraints

- `AppLanguage.SYSTEM` stays in the enum: `fromTag` returns it for an unknown or absent tag, which is how "nothing stored" is expressed. It is a state, not an offer.
- On Android 13+ "nothing stored" means an empty `applicationLocales`, and an empty list means *follow the phone*. English therefore has to be written in, not merely assumed.
- Below Android 13 the first frame is built in `AndroidLanguageSetting.wrap` before any of our code runs, so the default has to be known there too.

## Approaches considered

- **A — Offer `SYSTEM`, `TURKISH`, `ENGLISH` and make English the default.** The familiar three-way list. Rejected: "Follow the phone" is exactly the behaviour being removed, and anyone who picks it is back to a Turkish phone opening a Turkish app. Offering it as a choice contradicts the intent.
- **B — Offer `ENGLISH` and `TURKISH`, English as the default (chosen).** Two real languages, no way back to the phone's. The default is applied once, when nothing has been chosen, and never again.
- **C — Keep the pin and add a hidden override.** Smallest diff, but it keeps one mechanism doing two jobs and leaves Turkish unreachable in practice. Rejected: it is the thing being fixed.

## The design

### The app

`AppLanguage.offered` becomes `listOf(ENGLISH, TURKISH)`. `pinned` and `pinnedIn` go: the pin existed only to hold the app in a single offered language, and there is now a choice. In their place, a single `DEFAULT = ENGLISH` — the language the app uses when nothing has been chosen.

`AndroidLanguageSetting.applyPinnedLanguage` becomes `applyDefaultLanguage`: on Android 13+ it sets the app's locale to `DEFAULT` **only when `applicationLocales` is empty**, so it writes English in on a first start and never touches a choice that is already there. Below Android 13, `wrap` reads the saved tag and falls back to `DEFAULT` instead of to the phone's language.

`SettingsScreen` shows the language row again — the `AppLanguage.pinned == null` guard goes with the pin — with one option per entry in `offered`. A `current()` of `SYSTEM` (nothing stored yet, before the default has been written) shows as English, since that is what the app is in.

**Builder's call, with the reason:** the "Follow the phone" string (`language_system`) stays in the resources rather than being deleted. It costs nothing, and a future language list that wants it back needs no new translation.

### The website

The same rule, one page at a time: the page loads in English, and a switcher offers Türkçe. The choice is remembered in the browser and the page never reads the browser's own language — a Turkish browser opening the site gets English, exactly as a Turkish phone opening the app does. Both languages stay in the page's source, so neither is hidden from search engines.

This settles the language question from the site conversation: the earlier "default from `navigator.language`" idea is dropped, because it is the same side door the app is closing.

## Left to the builder

- Whether `DEFAULT` is a constant on the companion or a property; only the name matters.
- How `SettingsScreen` marks the selected option when `current()` is `SYSTEM`.
- The switcher's shape on the website (a link pair, a small select) — the site's own design doc decides, this one only fixes which language wins.
