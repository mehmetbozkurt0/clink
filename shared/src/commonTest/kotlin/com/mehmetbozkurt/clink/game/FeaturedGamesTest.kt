package com.mehmetbozkurt.clink.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeaturedGamesTest {
    @Test
    fun fourDistinctRealGames() {
        assertEquals(4, FeaturedGames.ids.distinct().size)
        assertTrue(GameId.entries.containsAll(FeaturedGames.ids))
    }

    @Test
    fun featuredOrder() = assertEquals(
        listOf(GameId.TRUTH_OR_DARE, GameId.SPIN_THE_BOTTLE, GameId.CUP_PONG, GameId.MOST_LIKELY_TO),
        FeaturedGames.ids,
    )
}
