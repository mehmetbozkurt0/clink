package com.mehmetbozkurt.clink.content

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContentRepositoryTest {
    private fun pack(cardId: String, tr: String = "Soru", en: String? = "Question") = Pack(
        "p-$cardId", CardType.TRUTH, Level.CASUAL, Access.FREE,
        listOf(Card(cardId, buildMap { put("tr", tr); if (en != null) put("en", en) })),
    )

    private val bundled = listOf(pack("bundled-1"))

    private class FakeCache(var text: String? = null) : ContentCache {
        override suspend fun read(): String? = text
        override suspend fun write(text: String) {
            this.text = text
        }
    }

    private class FakeRemote(
        val version: Int,
        val packs: List<Pack>,
        val fail: Boolean = false,
        val paid: Map<String, List<Card>> = emptyMap(),
    ) : ContentRemote {
        var packsCalls = 0
        val packCardsCalls = mutableListOf<String>()
        override suspend fun version(): Int = if (fail) error("offline") else version
        override suspend fun packs(): List<Pack> {
            packsCalls++
            return packs
        }
        override suspend fun themes(): List<Theme> = emptyList()
        override suspend fun packCards(packId: String): List<Card> {
            packCardsCalls += packId
            return paid[packId] ?: error("permission denied")
        }
    }

    private fun repository(cache: ContentCache, remote: ContentRemote = FakeRemote(0, emptyList())) =
        ContentRepository(cache, remote, bundled = { bundled })

    private fun cached(version: Int, vararg packs: Pack) = ContentRepository.encode(CachedContent(version, packs.toList()))

    @Test
    fun firstStartUsesBundled() = runTest {
        assertEquals(listOf("bundled-1"), repository(FakeCache()).load().cardIds(CardType.TRUTH, Level.CASUAL))
    }

    @Test
    fun validCacheWinsOverBundled() = runTest {
        val cache = FakeCache(cached(3, pack("cached-1")))
        assertEquals(listOf("cached-1"), repository(cache).load().cardIds(CardType.TRUTH, Level.CASUAL))
    }

    @Test
    fun brokenCacheFallsBackToBundled() = runTest {
        val cache = FakeCache(cached(3, pack("blank", tr = " ")))
        assertEquals(listOf("bundled-1"), repository(cache).load().cardIds(CardType.TRUTH, Level.CASUAL))
    }

    @Test
    fun unreadableCacheFallsBackToBundled() = runTest {
        assertEquals(listOf("bundled-1"), repository(FakeCache("{not json")).load().cardIds(CardType.TRUTH, Level.CASUAL))
    }

    @Test
    fun refreshStoresNewerRemoteContent() = runTest {
        val cache = FakeCache(cached(1, pack("old")))
        repository(cache, FakeRemote(2, listOf(pack("new")))).refresh()
        assertEquals(CachedContent(2, listOf(pack("new"))), ContentRepository.decode(cache.text!!))
    }

    // The version can go down when the Firebase project is recreated; phones must not keep stale content forever.
    @Test
    fun refreshTakesAResetRemoteVersion() = runTest {
        val cache = FakeCache(cached(5, pack("old")))
        repository(cache, FakeRemote(1, listOf(pack("new")))).refresh()
        assertEquals(CachedContent(1, listOf(pack("new"))), ContentRepository.decode(cache.text!!))
    }

    @Test
    fun refreshSkipsSameVersion() = runTest {
        val remote = FakeRemote(2, listOf(pack("new")))
        repository(FakeCache(cached(2, pack("old"))), remote).refresh()
        assertEquals(0, remote.packsCalls)
    }

    @Test
    fun refreshIgnoresInvalidRemote() = runTest {
        val cache = FakeCache(cached(1, pack("old")))
        repository(cache, FakeRemote(2, listOf(pack("blank", tr = "")))).refresh()
        assertEquals(1, ContentRepository.decode(cache.text!!).version)
    }

    @Test
    fun refreshIgnoresRemoteMissingALanguage() = runTest {
        val cache = FakeCache(cached(1, pack("old")))
        repository(cache, FakeRemote(2, listOf(pack("tr-only", en = null)))).refresh()
        assertEquals(1, ContentRepository.decode(cache.text!!).version)
    }

    @Test
    fun refreshSurvivesRemoteFailure() = runTest {
        val cache = FakeCache(cached(1, pack("old")))
        repository(cache, FakeRemote(2, listOf(pack("new")), fail = true)).refresh()
        assertEquals(1, ContentRepository.decode(cache.text!!).version)
    }

    @Test
    fun refreshIgnoresEmptyRemote() = runTest {
        val cache = FakeCache()
        repository(cache, FakeRemote(2, emptyList())).refresh()
        assertNull(cache.text)
    }

    // Paid cards already on the phone

    private fun card(text: String, en: String? = "Question") =
        Card("c1", buildMap { put("tr", text); if (en != null) put("en", en) })

    private fun spicy(vararg cards: Card) = Pack("truth-spicy", CardType.TRUTH, Level.SPICY, Access.PLUS, cards.toList())

    /** The spicy pack in the cache after refreshing [cache] from [remote], checking the new version was stored. */
    private suspend fun refreshedSpicy(cache: FakeCache, remote: FakeRemote): Pack {
        repository(cache, remote).refresh()
        val content = ContentRepository.decode(cache.text!!)
        assertEquals(remote.version, content.version)
        return content.packs.single { it.id == "truth-spicy" }
    }

    @Test
    fun refreshUpdatesDownloadedPaidCards() = runTest {
        val remote = FakeRemote(2, listOf(pack("free"), spicy()), paid = mapOf("truth-spicy" to listOf(card("new"))))
        assertEquals(spicy(card("new")), refreshedSpicy(FakeCache(cached(1, pack("free"), spicy(card("old")))), remote))
    }

    @Test
    fun refreshKeepsPaidCardsWhenTheNewOnesAreBroken() = runTest {
        val remote = FakeRemote(2, listOf(pack("free"), spicy()), paid = mapOf("truth-spicy" to listOf(card("new", en = null))))
        assertEquals(spicy(card("old")), refreshedSpicy(FakeCache(cached(1, pack("free"), spicy(card("old")))), remote))
        assertEquals(listOf("truth-spicy"), remote.packCardsCalls)
    }

    @Test
    fun refreshKeepsPaidCardsItMayNoLongerRead() = runTest {
        val remote = FakeRemote(2, listOf(pack("free"), spicy()))
        assertEquals(spicy(card("old")), refreshedSpicy(FakeCache(cached(1, pack("free"), spicy(card("old")))), remote))
        assertEquals(listOf("truth-spicy"), remote.packCardsCalls)
    }

    @Test
    fun refreshDoesNotDownloadPaidCardsThePhoneNeverHad() = runTest {
        val remote = FakeRemote(2, listOf(pack("free"), spicy()), paid = mapOf("truth-spicy" to listOf(card("new"))))
        assertEquals(spicy(), refreshedSpicy(FakeCache(cached(1, pack("free"), spicy())), remote))
        assertEquals(emptyList(), remote.packCardsCalls)
    }

    @Test
    fun refreshTakesThePackCardsOfAPackThatBecameFree() = runTest {
        val nowFree = spicy(card("free")).copy(access = Access.FREE)
        val remote = FakeRemote(2, listOf(pack("free"), nowFree), paid = mapOf("truth-spicy" to listOf(card("paid"))))
        assertEquals(nowFree, refreshedSpicy(FakeCache(cached(1, pack("free"), spicy(card("old")))), remote))
        assertEquals(emptyList(), remote.packCardsCalls)
    }

    @Test
    fun refreshLeavesPaidCardsAloneOnTheSameVersion() = runTest {
        val remote = FakeRemote(2, listOf(pack("free"), spicy()), paid = mapOf("truth-spicy" to listOf(card("new"))))
        assertEquals(spicy(card("old")), refreshedSpicy(FakeCache(cached(2, pack("free"), spicy(card("old")))), remote))
        assertEquals(emptyList(), remote.packCardsCalls)
    }
}
