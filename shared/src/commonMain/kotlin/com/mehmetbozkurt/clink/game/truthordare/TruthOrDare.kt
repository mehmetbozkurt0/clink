package com.mehmetbozkurt.clink.game.truthordare

import kotlinx.serialization.Serializable
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.Deck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.displayLevel

@Serializable
data class TruthOrDareState(
    val players: List<String>,
    val level: Level,
    val currentPlayer: Int,
    val phase: TodPhase,
    val truthDeck: Deck,
    val dareDeck: Deck,
    val penaltyDeck: Deck,
    val notice: TodNotice?,
)

@Serializable
sealed interface TodPhase {
    @Serializable
    data object Choosing : TodPhase
    @Serializable
    data class ShowingCard(val type: CardType, val cardId: String) : TodPhase
    @Serializable
    data class ShowingPenalty(val cardId: String) : TodPhase
}

/** Something the players should be told, e.g. the chosen level has no cards of a type. */
@Serializable
enum class TodNotice { NO_TRUTH_CARDS, NO_DARE_CARDS, NO_PENALTY_CARDS }

@Serializable
sealed interface TodAction {
    @Serializable
    data class Pick(val type: CardType) : TodAction
    @Serializable
    data object Done : TodAction
    @Serializable
    data object Refuse : TodAction
    @Serializable
    data object PenaltyDone : TodAction

    /** Takes [cardId] out of the running game; if it is on screen, another card replaces it (spec 2026-12-23-hide-card). */
    @Serializable
    data class Hide(val cardId: String) : TodAction
}

/** The card on screen if it can be hidden: a deck's only card can't. */
fun TruthOrDareState.hideableCard(): String? = when (val phase = phase) {
    TodPhase.Choosing -> null
    is TodPhase.ShowingCard -> phase.cardId.takeIf { (if (phase.type == CardType.TRUTH) truthDeck else dareDeck).canDrop(it) }
    is TodPhase.ShowingPenalty -> phase.cardId.takeIf(penaltyDeck::canDrop)
}

/** Draws from every deck in [decks]; [TruthOrDareState.level] is their strongest level. */
fun initialTruthOrDareState(players: List<String>, decks: List<DeckChoice>, library: ContentLibrary) = TruthOrDareState(
    players = players,
    level = decks.displayLevel(),
    currentPlayer = 0,
    phase = TodPhase.Choosing,
    truthDeck = Deck.of(library.cardIds(CardType.TRUTH, decks)),
    dareDeck = Deck.of(library.cardIds(CardType.DARE, decks)),
    penaltyDeck = Deck.of(library.cardIds(CardType.PENALTY, decks)),
    notice = null,
)
