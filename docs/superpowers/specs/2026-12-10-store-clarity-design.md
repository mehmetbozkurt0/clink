# Store and Settings clarity (design)

Date: 2026-12-10. Size: small change across several screens. Approved by Mehmet 2026-12-10 (option A, "hediye paket",
store label + pink dot).

## Intent

Closed-test feedback after v5: testers didn't understand what a Clink+ "pick" (seçim hakkı) is, didn't understand
"Restore purchases", found the Store and Settings plain and easy to miss, and a friend thought a purchase had failed
while Clink+ was unlocking. Goal: a player understands what Clink+ gives before buying, and knows what happens after.

## Goals / non-goals / anti-goals

- Goals: picks are renamed and shown as "gift packs"; restore says what it is for; Settings rows look tappable; the
  store is easy to find from home; a clear full-screen wait after buying.
- Non-goals: prices, products, entitlement rules, new games or packs.
- Anti-goal: promising something untrue (monthly gift packs lock when the subscription ends).

## Approaches

- **A. Gift-pack slots inside the Clink+ box (picked).** Two slots, empty "Gift 1/2" until chosen, then the pack's name.
  Useful before and after buying.
- B. A "1-2-3 how it works" strip above the store. Smaller, but useless once Clink+ is owned.

## Design

- **Wording:** "pick / seçim hakkı" → "gift pack / hediye paket" everywhere (store, confirmation dialog, pick-packs
  screen, home badge, Settings). Deck button: "Unlock as a gift (1 left)" / "Hediye olarak aç (1 kaldı)". Dialog:
  "Unlock Office as one of your gift packs? You can't change it later." Code ids stay `picks` (only copy changes).
- **Store Clink+ box:** benefits (all Spicy cards, new features first), then a gift row "2 theme packs as a gift — you
  choose them after buying Clink+" and the two slots. Monthly offer gets a small note: gift packs stay open while
  Clink+ is active (my call, avoids refund complaints). Owner view: same slots, filled or "choose" with the remaining
  count.
- **Restore:** a boxed row "Restore purchases" with a line under it: "Switched phones, or a pack you bought isn't
  showing?" In the store (bottom) and in Settings.
- **Settings:** each row becomes a raised box (WallRaised background, Paper text, chevron or state on the right),
  grouped under the existing tape labels; a "Store" row in the Clink+ section.
- **Home:** store icon gets a "Store / Mağaza" label; a pink dot on it when the player has gift packs left, or when the
  store has a theme they haven't seen yet (theme ids remembered in local prefs when the store opens) (my call).
- **After buying:** while a purchase is being unlocked, a full-screen overlay: spinner, "Unlocking Clink+…", "Your
  purchase went through. This can take a few seconds." Then the gift-pack screen (Clink+) or the store with the deck
  owned (theme pack), as today.

## Left to the builder

- Exact spacing, icon choice, the English wording of the notes.
