package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.testing.customDeck
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.theme
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CustomDeckTest {
    private val base = listOf(
        pack("t", CardType.TRUTH, "t1", level = Level.HARD),
        pack("p", CardType.PENALTY, "p1", level = Level.HARD),
        pack("pc", CardType.PENALTY, "pc1"),
    )
    private fun library(vararg decks: CustomDeck) = ContentLibrary(base).withDecks(decks.toList())

    @Test
    fun aGameNeedsFiveCardsOfItsMainTypes() {
        val deck = customDeck("a", CardType.TRUTH, CardType.DARE)
        assertEquals(emptySet(), deck.missingFor(GameId.TRUTH_OR_DARE))
        assertEquals(setOf(CardType.PENALTY), deck.missingFor(GameId.CUP_PONG))
        assertEquals(setOf(CardType.DARE), deck.copy(cards = deck.cards.dropLast(1)).missingFor(GameId.TRUTH_OR_DARE))
    }

    @Test
    fun aDeckIsAChoiceOfItsOwn() {
        val choice = customDeck("abc", CardType.TRUTH).choice
        assertEquals(DeckChoice(Level.HARD, "own_abc"), choice)
        assertEquals(choice, DeckChoice.fromKey(choice.key))
        assertTrue(choice.isCustom)
        assertFalse(DeckChoice(Level.CASUAL).isCustom)
        assertFalse(DeckChoice(Level.HARD, "office").isCustom)
    }

    @Test
    fun aDeckIsOnePackPerType() {
        val deck = customDeck("a", CardType.TRUTH, CardType.DARE, count = 2)
        val packs = deck.packs()
        assertEquals(listOf(CardType.TRUTH, CardType.DARE), packs.map { it.type })
        assertTrue(packs.all { it.access == Access.PLUS && it.theme == "own_a" && it.level == Level.HARD })
        assertEquals(deck.cards.map { it.id }, packs.flatMap { it.cards }.map { it.id })
    }

    @Test
    fun idsAreNew() {
        val random = Random(0)
        val ids = List(2) { CustomDeck.newId(random) }
        assertEquals(2, ids.toSet().size)
        assertTrue(ids.all { it.length == 16 })
    }

    @Test
    fun aDeckWithEnoughCardsPlaysAlone() {
        val deck = customDeck("a", CardType.TRUTH)
        assertEquals(deck.cards.map { it.id }, library(deck).cardIds(CardType.TRUTH, listOf(deck.choice)))
    }

    @Test
    fun theLevelFillsUpAShortDeck() {
        val deck = customDeck("a", CardType.PENALTY, count = 2)
        assertEquals(deck.cards.map { it.id } + "p1", library(deck).cardIds(CardType.PENALTY, listOf(deck.choice)))
        // A deck that is gone plays its level.
        assertEquals(listOf("t1"), library().cardIds(CardType.TRUTH, listOf(deck.choice)))
        val noPenalties = customDeck("b", CardType.TRUTH)
        assertEquals(listOf("p1"), library(noPenalties).cardIds(CardType.PENALTY, listOf(noPenalties.choice, DeckChoice(Level.HARD))))
    }

    @Test
    fun aShortThemeIsNotFilledUp() {
        val theme = pack("x", CardType.PENALTY, "x1", "x2", level = Level.HARD, access = Access.THEME, theme = "x")
        assertEquals(listOf("x1", "x2"), ContentLibrary(base + theme).cardIds(CardType.PENALTY, listOf(DeckChoice(Level.HARD, "x"))))
    }

    @Test
    fun aRoomsDeckReplacesAnOlderCopy() {
        val old = customDeck("a", CardType.TRUTH)
        val new = old.copy(cards = old.cards.map { it.copy(text = "new") })
        val library = library(old).withDecks(listOf(new))
        val id = old.cards.first().id
        assertEquals(mapOf("en" to "new"), library.cardText(id))
        assertTrue(library.isPaid(id))
        assertEquals(5, library.cardIds(CardType.TRUTH, listOf(new.choice)).size)
    }
}
