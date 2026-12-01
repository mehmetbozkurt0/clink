package com.mehmetbozkurt.clink.game.neverhaveiever

import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.Deck
import com.mehmetbozkurt.clink.content.Level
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
}

/** [theme] null plays the base [level]; otherwise that theme's cards. */
fun initialNeverHaveIEverState(level: Level, library: ContentLibrary, random: Random, theme: String? = null): NeverHaveIEverState {
    val deck = Deck.of(library.cardIds(CardType.NEVER_HAVE_I_EVER, level, theme))
    val drawn = deck.draw(random)
    return NeverHaveIEverState(level = level, deck = drawn?.second ?: deck, cardId = drawn?.first)
}
