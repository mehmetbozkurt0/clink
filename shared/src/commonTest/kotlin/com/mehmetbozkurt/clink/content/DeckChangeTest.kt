package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.testing.deckOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [Deck] running out, and losing a hidden card. */
class DeckChangeTest {
    private fun Deck.draws(count: Int) = (1..count).fold(this) { deck, _ -> deck.draw(Random(1))!!.second }

    @Test
    fun aDeckIsExhaustedOnceEveryCardWasDrawn() {
        assertFalse(deckOf().exhausted)
        assertEquals(listOf(false, true, false), listOf(0, 1).map { deckOf("a").draws(it).exhausted } + deckOf("a", "b").draws(3).exhausted)
        assertFalse(deckOf("a", "b", "c").draws(2).exhausted)
        assertTrue(deckOf("a", "b", "c").draws(3).exhausted)
        assertEquals(2, deckOf("a", "b", "c").draws(4).remaining.size)
    }

    @Test
    fun aHiddenCardLeavesTheDeck() = assertEquals(
        Deck(listOf("a", "c"), listOf("c"), "a"),
        Deck(listOf("a", "b", "c"), listOf("b", "c"), "a").without("b"),
    )

    @Test
    fun theOnlyCardStays() {
        assertFalse(deckOf("a").canDrop("a"))
        assertEquals(deckOf("a"), deckOf("a").without("a"))
        assertTrue(deckOf("a", "b").canDrop("a"))
    }
}
