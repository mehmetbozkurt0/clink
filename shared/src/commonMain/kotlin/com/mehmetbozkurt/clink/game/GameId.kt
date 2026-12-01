package com.mehmetbozkurt.clink.game

import kotlinx.serialization.Serializable

/**
 * [minPlayers] is the smallest local session this game makes sense in; [playsOnline] is false while a game's online
 * rules are still missing, which keeps it out of the lobby picker and greys it out on the mode screen. [needsNames]
 * is false for a game that never shows a player, which then skips the player screen.
 */
@Serializable
enum class GameId(val minPlayers: Int = PlayerNames.MIN, val playsOnline: Boolean = true, val needsNames: Boolean = true) {
    TRUTH_OR_DARE,
    SPIN_THE_BOTTLE,
    CUP_PONG,

    /** Pointing at one of two people says nothing, so this one needs three (spec 2026-11-25 §5). */
    MOST_LIKELY_TO(minPlayers = 3),

    /** Cards from the middle and nothing else: one phone only, no names (spec 2026-12-01-never-have-i-ever). */
    NEVER_HAVE_I_EVER(playsOnline = false, needsNames = false),
}
