package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.prefs.LocalPrefs
import com.mehmetbozkurt.clink.purchase.Entitlements
import com.mehmetbozkurt.clink.testing.FakeCache
import com.mehmetbozkurt.clink.testing.FakeRemote
import com.mehmetbozkurt.clink.testing.customDeck
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.plus
import com.mehmetbozkurt.clink.testing.theme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class ContentStoreTest {
    private val free = pack("free", CardType.TRUTH, "f1")
    private val hard = pack("hard", CardType.TRUTH, "h1", "h2", level = Level.HARD)
    private val spicy = pack("truth-spicy", CardType.TRUTH, "s1", level = Level.SPICY, access = Access.PLUS)
    private val rights = MutableStateFlow(Entitlements.NONE)
    private val prefs = MutableStateFlow(LocalPrefs())
    private val own = MutableStateFlow(emptyList<CustomDeck>())

    private suspend fun TestScope.store(remote: FakeRemote, vararg packs: Pack) = ContentStore.create(
        ContentRepository(FakeCache(ContentRepository.encode(CachedContent(1, packs.toList()))), remote, { emptyList() }),
        rights, backgroundScope, prefs = prefs, customDecks = own,
    ).also { runCurrent() }

    private fun ContentStore.truths(vararg decks: DeckChoice) = library.value.cardIds(CardType.TRUTH, decks.toList())
    private fun ContentStore.truths(level: Level) = library.value.cardIds(CardType.TRUTH, level)

    @Test
    fun plusCardsPlayOnlyWithPlus() = runTest {
        val store = store(FakeRemote(), free, spicy)
        assertEquals(emptyList(), store.truths(Level.SPICY))
        assertEquals(listOf("f1"), store.truths(Level.CASUAL))
        rights.value = plus()
        runCurrent()
        assertEquals(listOf("s1"), store.truths(Level.SPICY))
    }

    @Test
    fun newRightsDownloadTheMissingCards() = runTest {
        val store = store(FakeRemote(paid = mapOf("truth-spicy" to spicy.cards)), free, spicy.copy(cards = emptyList()))
        rights.value = plus()
        runCurrent()
        assertEquals(listOf("s1"), store.truths(Level.SPICY))
    }

    @Test
    fun aRefusedDownloadChangesNothing() = runTest {
        val store = store(FakeRemote(), free)
        val before = store.library.value
        store.unlock(listOf("x"))
        runCurrent()
        assertEquals(before, store.library.value)
    }

    @Test
    fun packIdsByWhatUnlocksThem() = runTest {
        val truth = pack("truth-office", CardType.TRUTH, access = Access.THEME, theme = "office")
        val dare = pack("dare-office", CardType.DARE, access = Access.THEME, theme = "office")
        val store = store(FakeRemote(), free, spicy, truth, dare)
        assertEquals(listOf("truth-office", "dare-office"), store.themePackIds("office"))
        assertEquals(emptyList(), store.themePackIds("ghost"))
        assertEquals(listOf("truth-spicy"), store.plusPackIds())
    }

    @Test
    fun cardsStayHiddenOnlyWhilePlusIsActive() = runTest {
        rights.value = plus()
        prefs.value = LocalPrefs(hiddenCards = setOf("h1"))
        val store = store(FakeRemote(), hard)
        val choice = DeckChoice(Level.HARD)
        assertEquals(listOf("h2"), store.truths(choice))
        rights.value = Entitlements.NONE
        runCurrent()
        assertEquals(listOf("h1", "h2"), store.truths(choice))
        rights.value = plus()
        runCurrent()
        assertEquals(listOf("h2"), store.truths(choice))
    }

    @Test
    fun ownDecksPlayOnlyWithPlus() = runTest {
        val deck = customDeck("a", CardType.TRUTH)
        rights.value = plus()
        val store = store(FakeRemote(), hard)
        own.value = listOf(deck)
        runCurrent()
        assertEquals(deck.cards.map { it.id }, store.truths(deck.choice))
        rights.value = Entitlements.NONE
        runCurrent()
        assertNull(store.library.value.cardText(deck.cards.first().id))
        rights.value = plus()
        own.value = emptyList()
        runCurrent()
        assertNull(store.library.value.cardText(deck.cards.first().id))
    }
}
