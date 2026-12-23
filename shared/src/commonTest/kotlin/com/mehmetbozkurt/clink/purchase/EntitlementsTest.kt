package com.mehmetbozkurt.clink.purchase

import com.mehmetbozkurt.clink.content.Access
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.testing.customDeck
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.plus
import com.mehmetbozkurt.clink.testing.theme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntitlementsTest {
    private val none = Entitlements.NONE
    private fun owns(vararg themes: String) = none.copy(ownedThemes = themes.toSet())
    private fun lapsed(vararg picks: String) = none.copy(plusExpired = true, picks = picks.toList())

    private val free = pack("f", CardType.TRUTH, "f1")
    private val spicy = pack("s", CardType.TRUTH, "s1", access = Access.PLUS)
    private val officePack = pack("o", CardType.TRUTH, "o1", access = Access.THEME, theme = "office")
    private val office = theme("office", level = Level.HARD)

    @Test
    fun whatUnlocksAPack() {
        assertTrue(none.unlocks(free))
        assertFalse(none.unlocks(spicy))
        assertTrue(plus().unlocks(spicy))
        assertFalse(lapsed("office").unlocks(officePack))
        assertTrue(plus("office").unlocks(officePack))
        assertTrue(owns("office").unlocks(officePack))
        assertEquals(listOf(free), none.playablePacks(listOf(free, spicy)))
    }

    @Test
    fun picksLeft() {
        assertEquals(2, plus().picksLeft)
        assertEquals(0, plus("a", "b").picksLeft)
        assertEquals(1, plus("a", "b", owned = setOf("a")).picksLeft)
        assertEquals(0, none.picksLeft)
        assertEquals(listOf("b"), plus("a", "b", owned = setOf("b")).freedPicks)
    }

    @Test
    fun onlyANewThemeCanBePicked() {
        assertFalse(plus(owned = setOf("a")).canPick("a"))
        assertFalse(plus("a", "b").canPick("c"))
        assertFalse(plus("a").canPick("a"))
        assertTrue(plus("a").canPick("c"))
    }

    @Test
    fun winBackIsForThoseWhoHadPlus() {
        assertTrue(lapsed().isWinBack)
        assertFalse(none.isWinBack)
        assertFalse(plus().copy(plusExpired = true).isWinBack)
    }

    @Test
    fun deckAccess() {
        assertEquals(DeckAccess.Open, deckAccess(Level.CASUAL, null, none))
        assertEquals(DeckAccess.Teaser, deckAccess(Level.SPICY, null, none))
        assertEquals(DeckAccess.Open, deckAccess(Level.SPICY, null, plus()))
        assertEquals(DeckAccess.Locked, deckAccess(Level.HARD, office, none))
        assertEquals(DeckAccess.Pickable, deckAccess(Level.HARD, office, plus()))
        assertEquals(DeckAccess.Open, deckAccess(Level.HARD, office, plus("office")))
        assertEquals(DeckAccess.Open, deckAccess(Level.HARD, office, owns("office")))
        assertEquals(DeckAccess.Locked, deckAccess(Level.HARD, office, lapsed("office")))
    }

    // Mixes and own decks

    private val casual = DeckChoice(Level.CASUAL)
    private val hard = DeckChoice(Level.HARD)
    private val full = DeckChoice(Level.SPICY)
    private val spicyOffice = DeckChoice(Level.SPICY, "office")
    private val own = customDeck("a", CardType.TRUTH).choice

    @Test
    fun aSingleDeckPlaysAsItIs() = assertEquals(listOf(full), none.cleanDecks(listOf(full)))

    @Test
    fun aMixKeepsWhatIsOpen() {
        assertEquals(listOf(hard, spicyOffice), plus("office").cleanDecks(listOf(hard, spicyOffice)))
        assertEquals(listOf(hard), lapsed("office").cleanDecks(listOf(spicyOffice, hard, full)))
        assertEquals(listOf(casual), none.cleanDecks(listOf(casual, hard)))
        assertEquals(listOf(full), none.cleanDecks(listOf(full, spicyOffice)))
    }

    @Test
    fun ownDecksNeedPlus() {
        assertTrue(plus().isOpen(own))
        assertFalse(none.isOpen(own))
        assertEquals(listOf(casual), none.cleanDecks(listOf(own, casual)))
        assertEquals(listOf(own, casual), plus().cleanDecks(listOf(own, casual)))
        assertEquals(listOf(true, false), listOf(plus(), none).map { it.canMix && it.canWriteDecks })
    }

    @Test
    fun aRoomsDeckIsOpenToEveryHost() {
        assertEquals(listOf(own), none.cleanDecks(listOf(own), setOf(own)))
        assertEquals(listOf(own), none.cleanDecks(listOf(spicyOffice, own), setOf(own)))
        assertEquals(listOf(full), none.cleanDecks(listOf(spicyOffice, own)))
    }
}
