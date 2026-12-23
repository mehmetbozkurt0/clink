package com.mehmetbozkurt.clink.game.neverhaveiever

import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.Deck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.displayLevel
import kotlinx.serialization.Serializable
import kotlin.random.Random

/**
 * "Ben Hiç…" (spec 2026-12-01-never-have-i-ever): one card from the middle at a time, nothing else. The app keeps no
 * players and no score. [cardId] is the card on screen, null when the level has no cards at all.
 */
@Serializable
data class NeverHaveIEverState(val level: Level, val deck: Deck, val cardId: String?)

@Serializable
sealed interface NeverAction {
    /** Draw the next card. */
    @Serializable
    data object Next : NeverAction

    /** Takes [cardId] out of the running game; if it is on screen, another card replaces it (spec 2026-12-23-hide-card). */
    @Serializable
    data class Hide(val cardId: String) : NeverAction
}

/** The card on screen if it can be hidden: the deck's only card can't. */
fun NeverHaveIEverState.hideableCard(): String? = cardId?.takeIf(deck::canDrop)

/** Draws from every deck in [decks]; the state's level is their strongest level. */
fun initialNeverHaveIEverState(decks: List<DeckChoice>, library: ContentLibrary, random: Random): NeverHaveIEverState {
    val deck = Deck.of(library.cardIds(CardType.NEVER_HAVE_I_EVER, decks))
    val drawn = deck.draw(random)
    return NeverHaveIEverState(level = decks.displayLevel(), deck = drawn?.second ?: deck, cardId = drawn?.first)
}
