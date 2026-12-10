# Forced update (design)

Date: 2026-12-10. Size: small change. Approved by Mehmet 2026-12-10.

## Intent

Testers forget to update (feedback after v5). From v6 on, Mehmet can make an old build unusable until it is updated,
the way other apps open Play's update page on launch.

## Goals / non-goals / anti-goals

- Goal: Mehmet raises one number in Firestore; every build below it shows Play's update page on launch and cannot be
  played until updated.
- Non-goal: forcing v5 or older (their code has no check; only builds from v6 on can be forced). Optional "update
  available" nudges.
- Anti-goal: locking out a player who is offline or when the check can't run.

## Approaches

- A. Play In-App Updates alone (immediate). Which build is forced can only be set through the Play Developer API
  (update priority), not the Console. Rejected.
- B. Firestore number alone, with a store link. Player has to find the app in Play themselves. Rejected.
- **C. Both (picked):** Firestore decides who must update; Play's immediate update page does the update.

## Design

- Firestore `meta/app.minVersionCode` (number), edited by hand in Firebase Console.
- On launch the app reads it; if the installed `versionCode` is lower, it starts Play In-App Updates (immediate).
- If the player backs out, or Play can't show it: a blocking screen, "New version required" + "Update" button. The
  button retries the Play update; if that fails, it opens the app's Play Store page.
- Field missing, read fails or no internet → no check, the game opens normally (my call).

## Left to the builder

- Wording (tr/en), how the version code reaches common code, Firestore rules for `meta/app` (read for all).
