package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.testing.FakeCache
import com.mehmetbozkurt.clink.testing.FakeRemote
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.theme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** Paid packs in [ContentRepository]: downloading their cards and the bundled catalog. */
class PaidContentTest {
    private val free = pack("free", CardType.TRUTH, "f1")
    private fun paid(id: String, vararg cards: String) = pack(id, CardType.TRUTH, *cards, level = Level.SPICY, access = Access.PLUS)
    private fun cards(vararg ids: String) = pack("x", CardType.TRUTH, *ids).cards
    private fun cache(vararg packs: Pack, themes: List<Theme> = emptyList(), version: Int = 1) =
        FakeCache(ContentRepository.encode(CachedContent(version, packs.toList(), themes)))
    private fun FakeCache.packs() = ContentRepository.decode(text!!).packs
    private fun repo(cache: FakeCache, remote: FakeRemote = FakeRemote(), catalog: suspend () -> ParsedContent = { ParsedContent(emptyList(), emptyList()) }) =
        ContentRepository(cache, remote, { listOf(free) }, catalog)

    @Test
    fun fetchedCardsAreReturnedAndCached() = runTest {
        val cache = cache(free, paid("s"))
        val repo = repo(cache, FakeRemote(paid = mapOf("s" to cards("c1", "c2"))))
        assertEquals(mapOf("s" to cards("c1", "c2")), repo.fetchPaid(listOf("s", "refused")))
        assertEquals(cards("c1", "c2"), cache.packs().single { it.id == "s" }.cards)
    }

    @Test
    fun cardsMissingALanguageAreNotTaken() = runTest {
        val cache = cache(free, paid("s"))
        val before = cache.text
        assertEquals(emptyMap(), repo(cache, FakeRemote(paid = mapOf("s" to listOf(Card("c", mapOf("tr" to "x")))))).fetchPaid(listOf("s")))
        assertEquals(before, cache.text)
    }

    @Test
    fun withoutACacheTheCardsStillArrive() = runTest {
        val cache = FakeCache()
        assertEquals(setOf("s"), repo(cache, FakeRemote(paid = mapOf("s" to cards("c1")))).fetchPaid(listOf("s")).keys)
        assertNull(cache.text)
    }

    @Test
    fun aPackTheServerDroppedLeavesTheCache() = runTest {
        val cache = cache(free, paid("s", "c1"))
        repo(cache, FakeRemote(2, listOf(free))).refresh()
        assertEquals(listOf("free"), cache.packs().map { it.id })
    }

    @Test
    fun refreshStoresTheThemes() = runTest {
        val cache = cache(free)
        val repo = repo(cache, FakeRemote(2, listOf(free), listOf(theme("office"))))
        repo.refresh()
        assertEquals(listOf(theme("office")), repo.current().themes)
    }

    // The bundled catalog

    private val office = theme("office", sample = mapOf("tr" to "s", "en" to "s"), cardCount = 30)
    private val officePack = pack("truth-office", CardType.TRUTH, access = Access.THEME, theme = "office")
    private val catalog: suspend () -> ParsedContent = { ParsedContent(listOf(officePack), listOf(office)) }

    @Test
    fun theCatalogFillsInMissingThemes() = runTest {
        for (cache in listOf(FakeCache(), cache(free))) {
            val content = repo(cache, catalog = catalog).current()
            assertEquals(listOf(free, officePack), content.packs)
            assertEquals(listOf(office), content.themes)
        }
    }

    @Test
    fun aDownloadedPackIsNotReplacedByTheCatalogs() = runTest {
        val downloaded = officePack.copy(cards = cards("c1"))
        assertEquals(listOf(free, downloaded), repo(cache(free, downloaded), catalog = catalog).current().packs)
    }

    @Test
    fun theServersThemeWinsFieldByField() = runTest {
        val bare = repo(cache(free, themes = listOf(theme("office"))), catalog = catalog).current()
        assertEquals(listOf(office), bare.themes)
        assertEquals(listOf(free), bare.packs)
        val full = theme("office", sample = mapOf("en" to "x"), cardCount = 5)
        assertEquals(listOf(full), repo(cache(free, themes = listOf(full)), catalog = catalog).current().themes)
    }

    @Test
    fun aBrokenCatalogIsIgnored() = runTest {
        assertEquals(ParsedContent(listOf(free), emptyList()), repo(FakeCache(), catalog = { error("broken") }).current())
    }
}
