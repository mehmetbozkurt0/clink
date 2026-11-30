# clink-game.com — Design

**Date:** 2026-11-30
**Size:** a small change (four static pages, no build step, no new dependency — the work is the writing more than the code)

## Intent and why

`clink-game.com` is bought and the app already points at it: `RoomCode.INVITE_PREFIX` is `https://clink-game.com/join/`, and the manifest verifies that host for app links. What is there today is a holding page — a logo, two sentences in Turkish and English, "coming soon" — plus the `/join/<code>` page and `assetlinks.json`.

Two things are now needed. The site has to **send people to the app**, which is what a domain on a poster, a message or a Play listing is for. And Play Console will ask for a **privacy policy URL** and, because Clink lets people create an account, a **web-accessible way to request data deletion** — the Data safety form has a field for it. Neither can live inside the app.

## Goals

- Someone landing on `clink-game.com` understands in one look what Clink is and can get it.
- A stable `/privacy` URL, written from what the code actually does.
- A stable `/delete-data` URL explaining how to delete an account, in the app and for someone who cannot open it.
- `/join/<code>` keeps working exactly as it does now.
- The download button becomes a real Play link on release day by changing one value.

## Non-goals

- A blog, a press kit, screenshots gallery, newsletter, or analytics of any kind.
- Anything that needs a build step, a framework or a dependency. These are hand-written HTML files served by Firebase Hosting.
- Setting up the custom domain in the Firebase console, or the Play listing itself. Those are Mehmet's console work, not files in this repo.
- Legal review. The privacy text is a faithful description of the code, not a lawyer's document.

## Anti-goals

- No claim the site cannot stand behind: no "we never collect anything", no promised deletion schedule that nothing in the code performs.
- No cookie banner, because there will be nothing to consent to: no analytics, no third-party scripts, no fonts loaded from elsewhere.
- The pages must not go stale against the app. Anything that would need updating on every UI change — screenshots, feature lists — stays out.

## Constraints

- Firebase Hosting, `hosting/public`, with the existing rewrite `/join/** → /join/index.html` and the `assetlinks.json` content-type header. Both stay.
- `assetlinks.json` carries the app's signing fingerprint; the file is not touched by this work.
- English is what loads; Türkçe is offered and the browser's own language is never read. This follows `docs/superpowers/specs/2026-11-30-english-first-language-design.md`, which closed that question for the app and the site together.
- The site is static: the language switcher is a few lines of inline JavaScript, and the page must read correctly with JavaScript off (both languages present, English shown by CSS).

## Approaches considered

**Page structure.** One sensible way, so no alternatives are offered: separate `/`, `/privacy`, `/delete-data`, beside the existing `/join/<code>`. Play Console wants stable, separate URLs for the policy and the deletion request; anchors into one long page (`/#privacy`) are fragile and bury a legal document inside a marketing page.

**The landing page's look** (shown as live mockups on 2026-11-30, Mehmet picked A):

- **A — The poster wall (chosen).** The app's own home screen: the brick wall, the wordmark, the game posters taped up. The site and the app read as one thing, the four games are legible at a glance, and it is built from art the app already ships.
- **B — Phone first.** A sentence and a button beside a real app screen. Answers "what does this look like" before the Play page does, but adds a screenshot that has to be renewed on every UI change.
- **C — One line.** Wordmark, a sentence, a button. Fastest to read and free to maintain, but says nothing about the games and leaves all the persuading to Play.

**The language switcher.** Both languages live in every page, and a small script shows one. Rejected: separate files per language (two copies of every text to keep in step) and reading `navigator.language` (the side door the app just closed).

## The design

### The pages

| Path | What it is |
|---|---|
| `/` | The poster wall: wordmark, one line of what Clink is, the four game posters, the download button, and a footer with the two other pages. |
| `/privacy` | What is collected, where it is kept, who can see it, how long it stays, and how to get rid of it. |
| `/delete-data` | How to delete a Clink account: the in-app path, step by step, and what to do instead if the app cannot be opened. |
| `/join/<code>` | Unchanged in behaviour; restyled only as far as the shared look requires. |

### The shared look

One stylesheet shared by every page, carrying the app's palette (`--wall #1C1C1F`, `--paper #F4EFE3`, `--acid #C6FF00`, `--pink #FF2E88`, `--muted #A8A49A`) and its poster feel: the dark wall, the acid wordmark with its pink full stop, taped labels. The legal pages use the same shell but plain, readable body text — a privacy policy set in poster type is unreadable.

The game posters on the landing page come from the app's own drawables, exported as static images; no new artwork is drawn.

### The download button

A single value — one constant in the page, named so it is obvious — holds the Play URL. While it is empty the button renders as a disabled "Coming soon on Google Play"; once it has a URL the same button becomes the real link. Release day is a one-value edit, and nothing else on the site knows about Play.

### The language switcher

Each page carries both languages in its markup, every element tagged with the language it belongs to. English is shown by default in CSS, so a reader with JavaScript off sees a correct English page. The switcher swaps which language is shown and remembers the choice in `localStorage`; it never reads `navigator.language`.

### What `/privacy` says

Written from the code, not from a template. The facts it states, each of which is checkable in this repo:

- **Signing in** uses a Google account through Firebase Authentication. Firebase holds the account identifier and what Google returns for it; Clink itself stores no password.
- **A profile** is a display name and one of twelve preset avatars, at `users/{uid}` in Firestore (`Profile.kt` — there is deliberately no photo).
- **Playing online** writes to Realtime Database for the life of the lobby: the room code with the host's name and id, each member's name, avatar, join time and last-seen time, the moves of the game, and chat messages.
- **Guests** join without an account, through anonymous authentication; their name and avatar are not kept on the device after the app closes.
- **Nothing else.** No analytics, no crash reporting, no advertising, no third-party trackers — the project has no such dependency (checkable in `gradle/libs.versions.toml`).
- **How long it stays:** profile data until the account is deleted; lobby data until the lobby is closed. There is no automatic cleanup job yet, and the page must not imply one.
- **Deleting:** in the app, which removes the profile document and the Firebase user; and a contact route for anyone who cannot.

**Builder's call, with the reason:** the page says plainly that Clink is not aimed at children under 13 and that the Spicy level is for adults, because the app already gates Spicy behind an 18+ prompt and a policy that said nothing about it would contradict the app.

### What `/delete-data` says

The in-app path first, as steps someone can follow: Settings → the profile card → delete, confirming by signing in with Google again (the app re-authenticates before deleting, `DeleteAccount.kt`). Then what deletion removes: the profile and the sign-in itself. Then the fallback for someone who no longer has the app — write to the contact address with the account's email, and the account is deleted by hand.

**Mehmet's to answer, deferred on 2026-11-30:** the contact address. It is the one thing on these pages that cannot be read out of the code, and a personal address published on a website gets scraped. The pages are built with a single contact constant so it can be filled in or changed in one place.

**Builder's call, with the reason:** while that constant is empty the fallback paragraph is simply not rendered — the page shows the in-app steps, which are complete and true on their own, rather than a sentence pointing at a blank. It must be filled before the Play submission, since the Data safety form asks for exactly this route.

## Left to the builder

- Whether the shared styles live in one `site.css` or are inlined per page; one file is the obvious choice once there are four pages.
- How the posters are exported from the app's drawables and at what size.
- The exact wording of both languages, within what this document says the pages state.
- How the language switcher is marked up (`[data-lang]` attributes and a `:root[data-lang]` rule, or an equivalent), as long as JavaScript-off shows English.
