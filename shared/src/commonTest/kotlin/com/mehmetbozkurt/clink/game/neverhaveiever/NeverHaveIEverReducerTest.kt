package com.mehmetbozkurt.clink.game.neverhaveiever

import com.mehmetbozkurt.clink.content.Access
import com.mehmetbozkurt.clink.content.Card
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.Pack
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NeverHaveIEverReducerTest {
    private val cards = listOf("n1", "n2", "n3")

    private fun pack(id: String, type: CardType, level: Level, vararg cardIds: String) =
        Pack(id, type, level, Access.FREE, cardIds.map { Card(it, mapOf("en" to it)) })

    private val casual =
        ContentLibrary(listOf(pack("n", CardType.NEVER_HAVE_I_EVER, Level.CASUAL, "n1", "n2", "n3")))

    private val truthsOnly = ContentLibrary(listOf(pack("t", CardType.TRUTH, Level.CASUAL, "t1")))

    private val hardOnly = ContentLibrary(listOf(pack("n", CardType.NEVER_HAVE_I_EVER, Level.HARD, "n1")))

    private fun start(library: ContentLibrary = casual) =
        initialNeverHaveIEverState(listOf(DeckChoice(Level.CASUAL)), library, Random(0))

    private fun NeverHaveIEverState.next() = NeverHaveIEverReducer.reduce(this, NeverAction.Next, Random(0))

    /** The ids on screen: the first card, then one after each of [taps] taps on Next. */
    private fun shown(taps: Int) = generateSequence(start()) { it.next() }.take(taps + 1).map { it.cardId }.toList()

    @Test
    fun startsWithACardOfTheLevel() = assertTrue(start().cardId in cards)

    @Test
    fun theWholeDeckShowsBeforeAnyCardRepeats() = assertEquals(3, shown(taps = 2).distinct().size)

    @Test
    fun aRefillNeverRepeatsTheCardJustShown() {
        val ids = shown(taps = 3)
        assertTrue(ids[3] in cards)
        assertNotEquals(ids[2], ids[3])
    }

    @Test
    fun aLevelWithNoCardsStaysAsItIs() {
        val state = start(truthsOnly)
        assertNull(state.cardId)
        assertEquals(state, state.next())
    }

    @Test
    fun levelsDoNotMix() = assertNull(start(hardOnly).cardId)
}
