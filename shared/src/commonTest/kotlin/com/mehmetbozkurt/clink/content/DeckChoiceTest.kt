package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.prefs.LocalPrefs
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.theme
import com.mehmetbozkurt.clink.ui.settings.hiddenCardTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeckChoiceTest {
    private val library = ContentLibrary(
        listOf(
            pack("h", CardType.TRUTH, "h1", "h2", level = Level.HARD),
            pack("o", CardType.TRUTH, "o1", level = Level.HARD, access = Access.THEME, theme = "office"),
        ),
    )
    private val hard = DeckChoice(Level.HARD)
    private val office = DeckChoice(Level.HARD, "office")

    @Test
    fun keysReadBack() {
        assertEquals("HARD", hard.key)
        assertEquals("SPICY:office", DeckChoice(Level.SPICY, "office").key)
        assertEquals(DeckChoice(Level.SPICY, "office"), DeckChoice.fromKey("SPICY:office"))
        assertEquals(hard, DeckChoice.fromKey("HARD"))
        assertNull(DeckChoice.fromKey("GOLD"))
    }

    @Test
    fun unknownKeysAreSkipped() =
        assertEquals(listOf(hard, DeckChoice(Level.CASUAL, "2am")), decksFromKeys(listOf("HARD", "GOLD", "CASUAL:2am")))

    @Test
    fun aMixShowsItsStrongestLevel() =
        assertEquals(Level.HARD, listOf(DeckChoice(Level.CASUAL), office, DeckChoice(Level.CASUAL)).displayLevel())

    @Test
    fun aMixHoldsEachCardOnce() {
        assertEquals(listOf("h1", "h2", "o1"), library.cardIds(CardType.TRUTH, listOf(hard, office)))
        assertEquals(listOf("h1", "h2"), library.cardIds(CardType.TRUTH, listOf(hard, hard)))
    }

    @Test
    fun hiddenCardsStayOutButKeepTheirText() {
        val packs = listOf(pack("h", CardType.TRUTH, "h1", "h2", level = Level.HARD))
        val library = ContentLibrary(packs, hidden = setOf("h1"))
        assertEquals(listOf("h2"), library.cardIds(CardType.TRUTH, listOf(hard)))
        assertEquals("h1", library.text("h1", "en"))
        // Hiding never empties a deck.
        assertEquals(listOf("h1", "h2"), ContentLibrary(packs, hidden = setOf("h1", "h2")).cardIds(CardType.TRUTH, listOf(hard)))
    }

    @Test
    fun theHiddenListIsNewestFirstWithoutUnknownCards() = assertEquals(
        listOf("h2" to "h2", "h1" to "h1"),
        hiddenCardTexts(LocalPrefs(hiddenCards = linkedSetOf("h1", "unknown", "h2")), library, "en"),
    )
}
