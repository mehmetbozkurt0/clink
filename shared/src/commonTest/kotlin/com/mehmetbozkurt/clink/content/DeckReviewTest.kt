package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.testing.customDeck
import kotlin.test.Test
import kotlin.test.assertEquals

class DeckReviewTest {
    private fun deck(id: String, status: DeckStatus) = customDeck(id, CardType.TRUTH, status = status)

    @Test
    fun aChangedDeckIsReadAgain() {
        fun after(status: DeckStatus) = deck("a", status).changed().status
        assertEquals(DeckStatus.PENDING, after(DeckStatus.APPROVED))
        assertEquals(DeckStatus.PENDING, after(DeckStatus.PENDING))
        assertEquals(DeckStatus.PRIVATE, after(DeckStatus.PRIVATE))
        assertEquals(DeckStatus.PRIVATE, after(DeckStatus.REJECTED))
    }

    private val waiting = deck("a", DeckStatus.PENDING)
    private val reported = mapOf("b" to setOf("c1"))

    @Test
    fun reportedDecksComeFirst() {
        val b = deck("b", DeckStatus.APPROVED)
        assertEquals(listOf(ReviewItem(b, setOf("c1")), ReviewItem(waiting, emptySet())), reviewQueue(listOf(waiting), reported, listOf(b)))
    }

    @Test
    fun aDeckIsListedOnce() {
        val b = deck("b", DeckStatus.PENDING)
        assertEquals(listOf(ReviewItem(b, setOf("c1"))), reviewQueue(listOf(b), reported, listOf(b)))
    }

    @Test
    fun aRejectedDeckIsDone() =
        assertEquals(emptyList(), reviewQueue(emptyList(), reported, listOf(deck("b", DeckStatus.REJECTED))))
}
