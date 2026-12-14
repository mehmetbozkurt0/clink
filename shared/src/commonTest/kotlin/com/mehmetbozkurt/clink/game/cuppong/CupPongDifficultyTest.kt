package com.mehmetbozkurt.clink.game.cuppong

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** Guards the feel of aiming right at the front cup: about 55% with all cups standing, about 47% when it is the last. */
class CupPongDifficultyTest {
    private fun hitRate(remaining: Set<Int>): Float {
        val random = Random(1)
        val throws = 1000
        return (1..throws).count { simulateThrow(aimedThrow(CupPongPhysics.cups[2], random), remaining).cupHit != null } / throws.toFloat()
    }

    @Test
    fun aimingAtTheFrontCupScoresAboutHalfTheTime() {
        val rate = hitRate(CupPongPhysics.ALL_CUPS)
        assertTrue(rate in 0.45f..0.65f, "hit rate $rate")
    }

    @Test
    fun theLastCupIsStillFair() {
        val rate = hitRate(setOf(2))
        assertTrue(rate in 0.37f..0.57f, "hit rate $rate")
    }
}
