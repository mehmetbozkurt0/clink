# clink-game.com Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `clink-game.com` sends people to the app and carries the two pages Play Console will ask for — a privacy policy and a data-deletion route.

**Architecture:** Four hand-written static pages under `hosting/public`, sharing one stylesheet and one script. The script does two things only: it switches the language and it turns the download button into a link once the Play URL constant is filled. No build step, no dependency, no network call.

**Tech Stack:** Plain HTML, CSS and a few lines of JavaScript, served by Firebase Hosting.

**Spec:** `docs/superpowers/specs/2026-11-30-website-design.md`

## Global Constraints

- English is what loads; Türkçe is offered; `navigator.language` is never read (`docs/superpowers/specs/2026-11-30-english-first-language-design.md`).
- Both languages live in every page's markup, and English is shown by CSS, so a reader with JavaScript off gets a correct English page.
- No analytics, no third-party scripts, no web fonts, no cookie banner — there must be nothing to consent to.
- The palette is the app's: `--wall #1C1C1F`, `--paper #F4EFE3`, `--acid #C6FF00`, `--pink #FF2E88`, `--muted #A8A49A`.
- `hosting/public/.well-known/assetlinks.json` and the `firebase.json` rewrite/header block are not touched.
- The privacy text states only what this repo does; no promised deletion schedule, because no cleanup job exists yet.
- The contact address is empty for now (Mehmet, 2026-11-30): while it is empty the deletion fallback paragraph is not rendered at all.
- No commits by the executor: Mehmet commits. Report a commit message instead.
- **These pages have no automated tests.** There is no web test harness in this repo and adding one is out of proportion to four static files, so every task ends in named browser checks. Say what was checked and what was not; do not report a check as done if it was not run.

## Review Focus

1. **JavaScript off or failing.** The switcher is the only script on the site; if it never runs, the page must still read as a correct English page, not a blank or a double-language one. — Task 1.
2. **The download button while the Play URL is empty** must not look clickable and must not navigate anywhere. — Task 1.
3. **`/join/<code>` must keep showing the code.** Invite links are the main reason anyone types this domain, and the page reads the code out of the path. — Task 4.
4. **Phone width (360 px).** Most visitors arrive by tapping an invite link on a phone; the poster wall must not force horizontal scrolling. — Task 1 and Task 4.
5. **The language choice must survive navigation.** Pick Türkçe on `/`, follow the Privacy link: still Turkish, or the switcher is a toy. — Task 2.

---

### Task 1: The shared shell and the landing page

**Files:**
- Create: `hosting/public/site.css`
- Create: `hosting/public/site.js`
- Create: `hosting/public/img/wall.jpg` (copied from `shared/src/commonMain/composeResources/drawable/tex_wall.jpg`, 43 KB)
- Modify: `hosting/public/index.html` (replaced)

**Interfaces:**
- Produces: `site.css` — the palette as custom properties on `:root`, the wall background, the wordmark, the poster cards, the footer, and the rule that hides every element whose `[data-lang]` does not match the document's current language.
- Produces: `site.js` — on load, applies the language stored in `localStorage` under `clink-lang` (nothing stored ⇒ English), wires the switcher, and, if `PLAY_URL` is a non-empty string, turns `#download` into a link to it.
- Produces: `PLAY_URL` as a single named constant at the top of `site.js`, empty string for now. Release day is an edit of that one line.
- The other three pages include the same two files and follow the same markup rules.

- [ ] **Step 1: Write `site.css`.** English is shown by default: `[data-lang="tr"] { display: none }`, and `:root[lang="tr"]` flips which of the two is hidden. The document starts as `<html lang="en">`, so with no script the English elements are the visible ones (Review Focus 1).

- [ ] **Step 2: Write `site.js`** with `PLAY_URL = ""`, the `clink-lang` read/write, and the download wiring. It must never read `navigator.language`.

- [ ] **Step 3: Copy the wall texture** to `hosting/public/img/wall.jpg`. Nothing is redrawn; it is the app's own texture.

- [ ] **Step 4: Write `index.html`:** the wordmark (`clink` in acid, the full stop in pink), one line of what Clink is, the four game posters as taped cards, the download button, the language switcher, and a footer linking `/privacy` and `/delete-data`. Each poster's artwork is the app's vector drawable converted to inline SVG — `android:pathData` becomes the `d` of a `<path>`, `strokeColor`/`strokeWidth` become `stroke`/`stroke-width`; the sources are `poster_tod.xml`, `poster_spin.xml`, `poster_pong.xml`, `poster_mostlikely.xml`, each with its own `viewBox` from the drawable's `viewportWidth`/`viewportHeight`. The titles are text, not part of the artwork.

- [ ] **Step 5: Serve the site locally.** Write a throwaway static server in the scratchpad (not in the repo) that serves `hosting/public` and maps `/join/<anything>` to `/join/index.html`, the one rewrite `firebase.json` declares. Open `http://localhost:<port>/` in the browser pane.

- [ ] **Step 6: Browser checks** on the landing page, each reported by name:
  - It loads in English with nothing stored.
  - The switcher turns the page Turkish, and a reload keeps it Turkish.
  - With JavaScript disabled the page is correct English, with no Turkish text showing (Review Focus 1).
  - The download button reads "Coming soon on Google Play", is visibly disabled and goes nowhere (Review Focus 2).
  - At 360 px wide there is no horizontal scrolling (Review Focus 4).

- [ ] **Step 7: Report** what changed and the commit message `feat: build the clink-game.com landing page`. Do not commit.

### Task 2: The privacy page

**Files:**
- Create: `hosting/public/privacy/index.html`

**Interfaces:**
- Consumes: `site.css` and `site.js` from Task 1, and the same `[data-lang]` markup rule.
- Produces: a stable `/privacy` URL — the one Play Console's Data safety form is given.

- [ ] **Step 1: Write the page,** in both languages, stating exactly the facts the spec lists and nothing more: Google sign-in through Firebase Authentication; a profile of display name and one preset avatar at `users/{uid}`; lobby data in Realtime Database for the life of the lobby (room code with host name and id, each member's name, avatar, join and last-seen time, the game's moves, chat messages); guests joining anonymously with nothing kept on the device; no analytics, crash reporting, advertising or third-party trackers; profile data kept until the account is deleted and lobby data until the lobby is closed, **with no claim of an automatic cleanup**; and how to delete, linking `/delete-data`. It also says Clink is not aimed at children under 13 and that the Spicy level is for adults.

- [ ] **Step 2: Browser checks:** the page loads in English; the switcher works; **a language chosen on `/` is still in force here after following the footer link** (Review Focus 5); the body text is readable at 360 px.

- [ ] **Step 3: Report** the commit message `feat: add the privacy page`. Do not commit.

### Task 3: The data-deletion page

**Files:**
- Create: `hosting/public/delete-data/index.html`

**Interfaces:**
- Consumes: `site.css` and `site.js` from Task 1.
- Produces: a stable `/delete-data` URL, and a single contact constant, empty for now.

- [ ] **Step 1: Write the page,** in both languages: the in-app steps (Settings → the profile card → delete, then confirming by signing in with Google again, which is what `DeleteAccount.kt` requires before it removes anything), what deletion removes (the profile document and the Firebase sign-in), and the fallback for someone who no longer has the app. The fallback paragraph is rendered **only when the contact constant is non-empty**; while it is empty the page shows the in-app steps alone (Global Constraints).

- [ ] **Step 2: Browser checks:** the page loads in English; the switcher works; with the contact constant empty there is no blank, dangling or placeholder sentence anywhere on the page.

- [ ] **Step 3: Report** the commit message `feat: add the data deletion page`. Do not commit.

### Task 4: The join page and the whole-site pass

**Files:**
- Modify: `hosting/public/join/index.html`

**Interfaces:**
- Consumes: `site.css` and `site.js` from Task 1.
- Produces: nothing new. The page's behaviour is unchanged; only its styling moves onto the shared sheet.

- [ ] **Step 1: Move the join page onto the shared look,** keeping its script exactly as it is — it reads the last path segment, keeps only A–Z and 0–9, cuts to six characters and shows it. That script is what makes an invite link useful and is not being rewritten.

- [ ] **Step 2: Browser checks** against the local server:
  - `/join/7F9XRB` shows `7F9XRB` (Review Focus 3).
  - `/join/` with no code shows the placeholder rather than an error.
  - The page is readable at 360 px (Review Focus 4).

- [ ] **Step 3: Whole-site pass:** every footer link resolves, `/privacy` and `/delete-data` are reachable by typing them, the language choice holds across all four pages, and `.well-known/assetlinks.json` is served unchanged with its JSON content type.

- [ ] **Step 4: Report** the rulings, anything not verified, and the commit message `feat: put the join page on the shared site look`. Do not commit. State plainly that the site was checked locally and **not** against the real `clink-game.com`, which needs the Firebase console work that is outside this plan.
