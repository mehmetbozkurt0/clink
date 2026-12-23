package com.mehmetbozkurt.clink.game

import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.testing.theme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeckNeedsTest {
    private val penalties = theme("a", types = listOf(CardType.PENALTY))
    private val truthOrDare = theme("b", types = listOf(CardType.TRUTH, CardType.DARE, CardType.PENALTY))

    @Test
    fun aThemeSuitsTheGamesItHasEveryTypeFor() {
        assertTrue(penalties.availableIn(GameId.SPIN_THE_BOTTLE))
        assertTrue(penalties.availableIn(GameId.CUP_PONG))
        assertFalse(penalties.availableIn(GameId.TRUTH_OR_DARE))
        assertTrue(truthOrDare.availableIn(GameId.TRUTH_OR_DARE))
        assertFalse(truthOrDare.availableIn(GameId.MOST_LIKELY_TO))
    }

    @Test
    fun aGameNeedsItsMainTypes() = assertTrue(GameId.entries.all { it.needs().containsAll(it.mainTypes()) })
}
