# Forced Update Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Builds below Firestore `meta/app.minVersionCode` open Play's update page on launch and stay locked until updated.

**Architecture:** Common code reads the number and shows a blocking screen; `Platform` carries the installed version
code and an `update()` callback that MainActivity implements with Play In-App Updates (immediate), falling back to the
Play Store page.

**Tech Stack:** Compose Multiplatform, GitLive Firestore, `com.google.android.play:app-update-ktx:2.1.0`.

**Spec:** `docs/superpowers/specs/2026-12-10-forced-update-design.md`

## Global Constraints

- CLAUDE.md: no tests written or run during implementation; Claude never commits. Build check:
  `./gradlew :androidApp:assembleDebug -q`.
- Any failure (no field, no internet, read error) → no lock.

## Review Focus

1. Guest who never signed in (no Firebase user) → check still runs (rules allow `meta/app` without auth).
2. Offline launch → game opens normally, no waiting longer than the read timeout.
3. Debug / sideloaded build (Play has no update) → "Update" opens the Play Store page instead of doing nothing.
4. Player returns from the Play page without updating → blocking screen, back gesture doesn't reach the game.
5. Update downloaded but app left mid-install → on resume the immediate flow continues.

---

### Task 1: Forced update

**Files:**
- Create: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/update/ForcedUpdate.kt`,
  `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/ui/screens/ForceUpdateScreen.kt`,
  `androidApp/src/main/kotlin/com/mehmetbozkurt/clink/PlayUpdater.kt`
- Modify: `Platform.kt`, `App.kt`, `MainActivity.kt`, `gradle/libs.versions.toml`, `androidApp/build.gradle.kts`,
  `firebase/firestore.rules`, `values/strings.xml`, `values-tr/strings.xml`, `TEST_SPEC.md`

**Interfaces:**
- `fun mustUpdate(versionCode: Int, minVersionCode: Int?): Boolean` — true only when min is non-null and greater.
- `suspend fun fetchMinVersionCode(db: FirebaseFirestore = Firebase.firestore): Int?` — `meta/app` from the server,
  null on any failure, bounded by a 5 s timeout.
- `Platform(versionCode: Int, update: () -> Unit, ...)`.

- [ ] **Step 1:** `ForcedUpdate.kt` with the two functions above.
- [ ] **Step 2:** `firestore.rules`: `match /meta/app { allow read: if true; }` (Mehmet deploys the rules).
- [ ] **Step 3:** `PlayUpdater(activity)`: `start()` checks `appUpdateInfo`; if an update is available and IMMEDIATE is
  allowed, or a developer-triggered update is in progress, start the immediate flow; else open
  `market://details?id=<package>` (fallback `https://play.google.com/store/apps/details?id=`). `resume()` in `onResume`
  continues an in-progress immediate update. Launcher registered in `onCreate`.
- [ ] **Step 4:** `Platform` gains `versionCode` and `update`; MainActivity fills them.
- [ ] **Step 5:** `App.kt`: after the container loads, `fetchMinVersionCode()` once; while `mustUpdate`, show
  `ForceUpdateScreen(onUpdate = platform::update)` instead of the nav host and call `update()` once on show.
- [ ] **Step 6:** Strings `update_required_title`, `update_required_body`, `update_required_button` (en/tr).
- [ ] **Step 7:** Build check; TEST_SPEC group for `mustUpdate`.
- [ ] **Step 8:** Proposed commit: `feat: force outdated builds to update from Play`
