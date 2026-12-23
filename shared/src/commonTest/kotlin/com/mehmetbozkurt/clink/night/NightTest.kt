package com.mehmetbozkurt.clink.night

import com.mehmetbozkurt.clink.prefs.LocalStore
import com.mehmetbozkurt.clink.prefs.PrefsRepository
import com.mehmetbozkurt.clink.testing.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class NightTest {
    private val now = 1_000_000_000_000L
    private fun night(vararg counts: Pair<NightStat, Map<String, Int>>) = Night(now, counts.toMap())
    private val annDared = mapOf(NightStat.DARE to mapOf("Ann" to 1))
    private val bobPassed = mapOf(NightStat.PASS to mapOf("Bob" to 1))

    @Test
    fun countsAddUp() =
        assertEquals(Night(now, mapOf(NightStat.DARE to mapOf("Ann" to 2))), Night().plus(annDared, now).plus(annDared, now))

    @Test
    fun aNewNightStartsAfterTheGap() {
        val night = Night().plus(annDared, now)
        assertEquals(annDared + bobPassed, night.plus(bobPassed, now + NIGHT_GAP_MILLIS - 1).counts)
        assertEquals(bobPassed, night.plus(bobPassed, now + NIGHT_GAP_MILLIS).counts)
        assertEquals(1, night.titles(now + NIGHT_GAP_MILLIS - 1).size)
        assertEquals(emptyList(), night.titles(now + NIGHT_GAP_MILLIS))
    }

    @Test
    fun aTitleGoesToTheMostAndTiesShareIt() {
        assertEquals(
            listOf(NightTitle(NightStat.DARE, listOf("Ann"), 3), NightTitle(NightStat.PASS, listOf("Bob"), 2)),
            night(NightStat.DARE to mapOf("Ann" to 3, "Bob" to 1), NightStat.PASS to mapOf("Bob" to 2)).titles(now),
        )
        assertEquals(
            listOf(NightTitle(NightStat.TRUTH, listOf("Ann", "Bob"), 2)),
            night(NightStat.TRUTH to mapOf("Ann" to 2, "Bob" to 2, "Cem" to 1)).titles(now),
        )
    }

    @Test
    fun titlesKeepTheirOrder() = assertEquals(
        listOf(NightStat.DARE, NightStat.PONG_WIN),
        night(NightStat.PONG_WIN to mapOf("Ann" to 1), NightStat.DARE to mapOf("Ann" to 1)).titles(now).map { it.stat },
    )

    @Test
    fun aPickTakenBackLeavesNothing() {
        val night = night(NightStat.PICKED to mapOf("Ann" to 1)).plus(mapOf(NightStat.PICKED to mapOf("Ann" to -1)), now)
        assertEquals(emptyMap(), night.counts)
        assertEquals(emptyList(), night.titles(now))
    }

    @Test
    fun theNightAndTheHiddenCardsSurviveARestart() = runTest {
        var file: String? = """{"joinTourSeen":true}"""
        val store = object : LocalStore {
            override suspend fun read() = file
            override suspend fun write(text: String) {
                file = text
            }
        }
        val first = PrefsRepository(store)
        first.load()
        assertEquals(Night(), first.prefs.value.night)
        assertEquals(emptySet(), first.prefs.value.hiddenCards)
        first.update { it.copy(night = Night(now, annDared), hiddenCards = setOf("h1")) }

        val second = PrefsRepository(store)
        second.load()
        assertEquals(Night(now, annDared), second.prefs.value.night)
        assertEquals(setOf("h1"), second.prefs.value.hiddenCards)
    }
}
