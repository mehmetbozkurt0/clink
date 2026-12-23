package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.availableIn
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The real content files on disk (JVM only). */
class RealContentTest {
    private fun parse(path: String) = ContentParser.parseContent(File(path).readText())
    private val free = parse("src/commonMain/composeResources/files/content/baseline.json")
    private val paid = parse("../content/paid.json")
    private val packs = free.packs + paid.packs

    private fun cards(type: CardType) = packs.filter { it.type == type }.flatMap { it.cards }

    @Test
    fun everyTextIsInFrench() {
        val texts = packs.flatMap { it.cards }.map { it.id to it.text } +
            paid.themes.flatMap { t -> listOf(t.name, t.description, t.sample).map { t.id to it } }
        assertEquals(emptyList(), texts.filter { it.second["fr"].isNullOrBlank() }.map { it.first })
        val card = free.packs.first().cards.first()
        assertEquals(card.text["fr"], ContentLibrary(packs).text(card.id, "fr"))
    }

    @Test
    fun neverHaveIEverCardsStartTheSame() = cards(CardType.NEVER_HAVE_I_EVER).forEach {
        assertTrue(it.text.getValue("tr").startsWith("Ben hiç"), it.id)
        assertTrue(it.text.getValue("en").startsWith("Never have I ever"), it.id)
    }

    @Test
    fun mostLikelyCardsAskSomething() =
        cards(CardType.MOST_LIKELY).forEach { assertTrue('?' in it.text.getValue("en"), it.id) }

    @Test
    fun turkishAndEnglishCardsFitTheScreen() = packs.flatMap { it.cards }.forEach { card ->
        listOf("tr", "en").forEach { assertTrue(card.text.getValue(it).length <= 140, "${card.id} $it") }
    }

    @Test
    fun theFreeFileHoldsOnlyAPreviewOfSpicy() {
        assertTrue(free.packs.all { it.access == Access.FREE })
        val previews = free.packs.filter { it.id.endsWith("-spicy-teaser") }
        assertEquals(CardType.entries.size, previews.size)
        previews.forEach { assertTrue(it.cards.size in 3..15, it.id) }
    }

    @Test
    fun couplesPlaysMostLikelyTo() {
        assertTrue(paid.themes.single { it.id == "couples" }.availableIn(GameId.MOST_LIKELY_TO))
        assertTrue(paid.packs.any { it.id == "mostlikely-couples" })
    }
}
