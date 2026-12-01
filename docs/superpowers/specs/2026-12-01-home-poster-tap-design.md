# Home posters: four games, tap to open (design)

Date: 2026-12-01. Size: small change.

## Intent

The home screen shows three featured games as taped posters that do nothing when tapped
(spec 2026-11-24-home-and-settings §4: "decoration only"). Mehmet wants two changes:

1. Tapping a poster opens that game, so a player can skip the game list.
2. Most Likely To gets a poster too, so all four games are on the wall.

This replaces the old "PLAY is the only way to the games" rule. PLAY stays the main button.

## Goals / non-goals

- Goal: all four games on the home wall; one tap on a poster leads to that game's mode screen.
- Non-goal: new poster art (`poster_mostlikely` already exists), new strings, or changes to the game list
  or mode screen.
- Anti-goal: a crowded wall where one poster covers another's tap area, or a tap that skips sign-in,
  profile setup or the first-run tour.

## Approaches (Mehmet picked A on 2026-12-01 from browser mockups)

- **A. 2×2 cluster (picked).** Two posters on top and two below, tilted and slightly overlapping. Keeps the
  wall look, all four fully visible, separate tap areas. Posters are ~10 % smaller than today's.
- B. Four posters squeezed into today's three-poster cluster. Messier, and the centre poster covers parts of
  the others, so taps land on the wrong poster.
- C. Horizontal swipe strip. Big posters and easy to grow, but only one and a half visible at a time, and
  the taped-collage look is lost.

## Design

**Wall** (`FeaturedGames.ids`, `HomePosters.kt`)
- `FeaturedGames.ids` lists all four games: Truth or Dare, Spin the Bottle, Cup Pong, Most Likely To.
- Layout as in the mockup: top left Truth or Dare (Paper, −6°), top right Spin the Bottle (Acid, +5°),
  bottom left Cup Pong (Pink, +4°), bottom right Most Likely To (Amber, −3°, Ink band, Amber accent text).
  The bottom row overlaps the top row a little; each stamp stays clear of whatever covers it.
- The size rule stays: posters shrink so all four always fit the space they get. The ±1° sway stays and
  stays off with reduce motion.

**Tap** (`HomePosters` → `WelcomeScreen` → `ClinkNavHost`)
- Each poster takes an `onGame(GameId)` callback. Screen readers hear each poster as its own button,
  labelled with the game title, instead of today's single "Games: …" line (`cd_home_posters` goes away).
- In `ClinkNavHost`, a poster tap runs the same checks as PLAY, through `entry.ifResumed` so a double tap
  can't open two screens:
  - tour seen and the gate says Play → `ModeRoute(game)`; back returns to the home screen;
  - otherwise (first run: tour, sign-in or profile setup still needed) → exactly what PLAY does today, which
    ends on the game list. **My call:** carrying the tapped game through the tour, sign-in and setup would
    mean adding a game to three routes, for a path a player only sees once.
- The "all games: 4" count stays a plain label.

## Left to the builder

- Exact offsets and the poster-width formula for the 2×2 cluster, matching the mockup on small and
  large phones.
- Tap feedback: no ripple on the tilted poster (it would draw an unrotated rectangle).
- Updating the comments that say the posters are not tappable (`HomePosters.kt`, `WelcomeScreen.kt`).
