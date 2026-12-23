package com.mehmetbozkurt.clink.game.spinthebottle

import kotlinx.serialization.Serializable
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.Deck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.displayLevel

/**
 * The UI animates the bottle toward [lastAngle] (or [lastTarget]'s centre, for states from before stop angles)
 * whenever [spinCount] changes. [lastTarget] is the player whose sector [lastAngle] falls into.
 */
@Serializable
data class SpinState(
    val players: List<String>,
    val level: Level,
    val spinner: Int,
    val phase: SpinPhase,
    val penaltyDeck: Deck,
    val spinCount: Int,
    val lastTarget: Int?,
    val notice: SpinNotice?,
    val lastAngle: Float? = null,
    /** Seats whose player is not present, in full seat-index terms. Online only: the host fills it, local play never does. */
    val absentSeats: Set<Int> = emptySet(),
)

@Serializable
sealed interface SpinPhase {
    @Serializable
    data class ReadyToSpin(val landedOnSelf: Boolean) : SpinPhase
    @Serializable
    data class Asking(val asker: Int, val answerer: Int) : SpinPhase
    @Serializable
    data class ShowingPenalty(val answerer: Int, val cardId: String) : SpinPhase
}

@Serializable
enum class SpinNotice { NO_PENALTY_CARDS }

@Serializable
sealed interface SpinAction {
    @Serializable
    data object Spin : SpinAction
    @Serializable
    data object Answered : SpinAction
    @Serializable
    data object Refuse : SpinAction
    @Serializable
    data object PenaltyDone : SpinAction

    /** Takes [cardId] out of the running game; if it is on screen, another card replaces it (spec 2026-12-23-hide-card). */
    @Serializable
    data class Hide(val cardId: String) : SpinAction
}

/** The penalty on screen if it can be hidden: a deck's only card can't. */
fun SpinState.hideableCard(): String? = (phase as? SpinPhase.ShowingPenalty)?.cardId?.takeIf(penaltyDeck::canDrop)

/** Where the bottle points after the last spin; states from before stop angles point at the picked player's centre. */
fun SpinState.stopAngle(): Float? = lastAngle ?: lastTarget?.let { target ->
    val seats = presentSeats(players.size, absentSeats)
    seats.indexOf(target).takeIf { it >= 0 }?.let { playerAngleDegrees(it, seats.size) }
}

/** Draws from every deck in [decks]; [SpinState.level] is their strongest level. */
fun initialSpinState(players: List<String>, decks: List<DeckChoice>, library: ContentLibrary) = SpinState(
    players = players,
    level = decks.displayLevel(),
    spinner = 0,
    phase = SpinPhase.ReadyToSpin(landedOnSelf = false),
    penaltyDeck = Deck.of(library.cardIds(CardType.PENALTY, decks)),
    spinCount = 0,
    lastTarget = null,
    notice = null,
)
