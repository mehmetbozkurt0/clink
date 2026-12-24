# Terms, reporting and blocking (design)

Date: 2026-12-24. Size: small change across online play, deck writing, the admin screen and Settings. Status: approved
by Mehmet (2026-12-24).

## Intent

Google Play's User Generated Content policy asks for accepted terms before anyone writes something others see, and an
in-app way to report and block content and users. Clink only had the report button on cards of users' decks.

## Rules

1. The terms are accepted once per phone, before creating a room, joining one (guests too) and writing a deck. Saying no
   goes back; one-phone play never asks.
2. A flag on another player's chat message, on their row in the room and on their typed Spin the Bottle question or
   answer opens a menu: Report, Block.
3. A report holds the reporter, the reported player's uid and name, and the text. Admins see it on the approvals screen
   and close it. Accounts are disabled by hand in the Firebase console.
4. Blocking is kept on this phone and hides that player's chat messages, in later rooms too. Typed questions and answers
   stay visible, or the game would stall. The flag in the room unblocks.
5. Deleting an account deletes the reports it sent.

## Approaches

- **A. In-app menu and a Firestore collection read by admins (chosen).** Reuses the deck report flow.
- B. Reporting by email: not in-app, so it doesn't meet the policy.
- C. A word filter: wrong too often in five languages, and it doesn't replace reporting.

## Non-goals

Closing accounts from the app (needs server code), blocking someone from joining, checking that a reported text was
really sent (the admin judges).
