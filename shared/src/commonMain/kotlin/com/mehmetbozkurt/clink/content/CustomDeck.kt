package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.mainTypes
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** One card a user wrote (spec 2026-12-23-custom-decks). */
@Serializable
data class CustomCard(val id: String, val type: CardType, val text: String)

/**
 * Whether a deck may be played online (spec 2026-12-23-custom-decks, stage 2). On one phone every deck plays at once.
 * The owner writes [PRIVATE] and [PENDING], only an admin [APPROVED] and [REJECTED].
 */
@Serializable
enum class DeckStatus { PRIVATE, PENDING, APPROVED, REJECTED }

/** A deck a Clink+ user wrote: one deck for every game, each card with its own type. */
@Serializable
data class CustomDeck(
    val id: String,
    val name: String,
    val level: Level,
    val cards: List<CustomCard>,
    val status: DeckStatus = DeckStatus.PRIVATE,
) {

    fun count(type: CardType): Int = cards.count { it.type == type }

    /** The main card types of [game] this deck has too few cards of; empty when it can be played. */
    fun missingFor(game: GameId): Set<CardType> = game.mainTypes().filter { count(it) < MIN_CARDS }.toSet()

    /** What the owner's changes are saved as: a deck that was sent for online play has to be read again. */
    fun changed(): CustomDeck = copy(
        status = if (status == DeckStatus.PENDING || status == DeckStatus.APPROVED) DeckStatus.PENDING else DeckStatus.PRIVATE,
    )

    val choice: DeckChoice get() = DeckChoice(level, THEME_PREFIX + id)

    /** The deck as packs of its own theme id, so games, mixes and hiding treat it like any theme pack. */
    fun packs(): List<Pack> = cards.groupBy { it.type }.map { (type, cards) ->
        Pack(
            id = "$THEME_PREFIX${id}_${type.name}",
            type = type,
            level = level,
            access = Access.PLUS,
            cards = cards.map { Card(it.id, mapOf("en" to it.text)) },
            theme = THEME_PREFIX + id,
        )
    }

    companion object {
        const val MAX_DECKS = 20
        const val MAX_CARDS = 100
        const val MAX_NAME = 30
        const val MAX_TEXT = 140

        /** A deck plays its own cards of a type only from this many on; below it the level's cards join in. */
        const val MIN_CARDS = 5

        /** No theme in the catalog starts like this. */
        const val THEME_PREFIX = "own_"

        /** An id for a new deck or card. */
        fun newId(random: Random): String = List(16) { ID_CHARS[random.nextInt(ID_CHARS.length)] }.joinToString("")

        private const val ID_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789"
    }
}

/** Whether this choice is a deck the user wrote. */
val DeckChoice.isCustom: Boolean get() = theme?.startsWith(CustomDeck.THEME_PREFIX) == true
