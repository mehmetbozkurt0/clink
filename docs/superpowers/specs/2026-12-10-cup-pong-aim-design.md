# Cup Pong: aim-and-release with 3 cups (design)

Date: 2026-12-10. Size: small change (input + cup layout). Replaces the flick of spec 2026-11-26-cup-pong-easier §7.

## Intent

Closed-test players all say Cup Pong is too hard. Mehmet (2026-12-10): it must not be a demanding game; throw by
drawing a line (like Score Hero), 3 cups instead of the current 6.

## Goals / non-goals / anti-goals

- Goal: anyone hits most throws aimed at a cup's middle; misses feel like luck, not clumsiness.
- Non-goals: penalty cards, match flow, matchups, cup-in animation, online lobby logic.
- Anti-goal: a throw that never misses (no game) or that depends on flick speed again.

## Approaches

- **A. Target ring (picked by Mehmet).** Drag toward the cups; a ring on the table follows the finger; release throws
  at the ring with a small random spread.
- B. Slingshot with a half-path preview. More skill; power still has to be judged.
- C. Score Hero swipe without preview. Closest to the reference; distance still has to be judged.

## Design

- **Aim:** while the finger is down, its point is cast onto the cup-top plane (z = cup height, so a finger on a cup's
  mouth aims at that cup; casting onto the table put that aim ~20 units behind the back row); a ring (radius 7.5, half again a cup, so it never looks like a sure hit; Acid)
  is drawn there, 80dp above the fingertip (Mehmet: the finger hid it; you aim with the ring), plus a dashed line
  from the ball. Hint: "Move the ring onto a cup and let go" / "Halkayı bardağa getir, bırak". Releasing with the ring past the middle of the table throws;
  releasing nearer than that, off the table or above the horizon cancels (my call: an accidental tap does nothing).
- **Spread:** the landing target is the ring's centre moved by a uniform random point in a disk of radius
  `AIM_SPREAD = 6` table units (measured: 55-60% of throws aimed at a cup centre go in with all cups standing, 47-53% at the last cup; kept on purpose). One constant to tune.
- **Throw:** the target becomes the existing `ThrowInput(yaw, speed)`: yaw from the direction, speed the one whose free
  flight lands at that distance (searched within the existing speed band). Physics, rims and the deterministic
  simulation stay; online play keeps sending `ThrowInput`, so the random spread happens on the thrower's phone only.
- **Cups:** 3 per player in a triangle, two at the back (x ±5.2, y 228) and one in front (x 0, y 219).
- **Texts:** hint "Drag to a cup and let go" / "Bardağa sürükle, bırak"; game list line "1v1 · Aim and throw" /
  "1'e 1 · Nişan al, at".
- Local and online Cup Pong screens both use the new aim.

## Known limit

- A v5 and a v6 phone in the same online Cup Pong game disagree on cups; forced update (v7 on) settles this.

## Left to the builder

- Ring look, dashed line style, how far "past the middle" is exactly.
