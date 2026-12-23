package com.mehmetbozkurt.clink.purchase

import com.mehmetbozkurt.clink.content.Access
import com.mehmetbozkurt.clink.content.CachedContent
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentRepository
import com.mehmetbozkurt.clink.content.ContentStore
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.testing.FakeCache
import com.mehmetbozkurt.clink.testing.FakeClaims
import com.mehmetbozkurt.clink.testing.FakeRemote
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** From the store's answer to playable cards: [EntitlementsSource], unlocking after a purchase, and restoring. */
class UnlockTest {
    private val spicy = pack("truth-spicy", CardType.TRUTH, "s1", level = Level.SPICY, access = Access.PLUS)
    private val rights = MutableStateFlow(Entitlements.NONE)

    /** A phone that knows the Spicy pack but has none of its cards yet, unless [downloaded]. */
    private suspend fun TestScope.store(remote: FakeRemote, downloaded: Boolean = false): ContentStore {
        val packs = listOf(pack("free", CardType.TRUTH, "f1"), if (downloaded) spicy else spicy.copy(cards = emptyList()))
        val cache = FakeCache(ContentRepository.encode(CachedContent(1, packs)))
        return ContentStore.create(ContentRepository(cache, remote, { emptyList() }), rights, backgroundScope)
    }

    private fun served() = FakeRemote(paid = mapOf(spicy.id to spicy.cards))
    private fun ContentStore.spicyIds() = library.value.cardIds(CardType.TRUTH, Level.SPICY)

    @Test
    fun rightsComeFromTheStoreAndThePicks() {
        val bought = EntitlementsSource.entitlementsOf(CustomerInfo(setOf("plus", "pack_office"), emptySet()), emptyList())
        assertEquals(plus(owned = setOf("office")), bought)
        val lapsed = EntitlementsSource.entitlementsOf(CustomerInfo(emptySet(), setOf("plus")), listOf("couples"))
        assertEquals(Entitlements(plus = false, plusExpired = true, ownedThemes = emptySet(), picks = listOf("couples")), lapsed)
    }

    @Test
    fun aPickBoughtLaterIsFreedOnce() = runTest {
        val freed = mutableListOf<List<String>>()
        val picks = object : PicksRepository {
            override val picks = MutableStateFlow(listOf("office"))
            override suspend fun add(themeId: String) = Unit
            override suspend fun clearFreed(freed: List<String>) {
                record(freed)
                picks.value -= freed.toSet()
            }
            private fun record(ids: List<String>) {
                freed += ids
            }
        }
        EntitlementsSource(FakeBilling(CustomerInfo(setOf("pack_office"), emptySet())), picks, backgroundScope)
        runCurrent()
        assertEquals(listOf(listOf("office")), freed.toList())
    }

    @Test
    fun aPurchaseWaitsForTheServersRights() = runTest {
        rights.value = plus()
        for (auth in listOf(FakeClaims(emptySet(), emptySet(), setOf("plus")), FakeClaims(null, setOf("plus")))) {
            val remote = FakeRemote()
            val store = store(remote)
            runCurrent()
            remote.paid = served().paid
            assertEquals(UnlockResult.Unlocked, unlockAfterPurchase(auth, "plus", store, listOf(spicy.id)))
            runCurrent()
            assertEquals(listOf("s1"), store.spicyIds())
        }
    }

    @Test
    fun rightsThatNeverComeArePending() = runTest {
        val remote = served()
        val auth = FakeClaims(emptySet())
        assertEquals(UnlockResult.Pending, unlockAfterPurchase(auth, "plus", store(remote), listOf(spicy.id), tries = 4))
        assertEquals(4, auth.refreshes)
        assertEquals(emptyList(), remote.packCardsCalls)
    }

    @Test
    fun theFakeStoreGrantsWhatWasBought() = runTest {
        suspend fun after(product: String) = FakeBilling().also { it.purchase(product) }.customer.value
        assertEquals(setOf("pack_office"), after("pack_office_winback").active)
        assertEquals(setOf("plus") to true, after("clink_plus_lifetime").let { it.active to it.lifetime })
        assertFalse(after("clink_plus_monthly").lifetime)
        assertEquals(listOf("a", "b"), FakeBilling().products(listOf("a", "b")).map { it.id })
        val winBack = FakeBilling().products(listOf("clink_plus_monthly_winback")).single()
        assertNotNull(winBack.introPrice)
        assertEquals(2, winBack.introCycles)
    }

    // Restoring

    private class Restoring(private val reachable: Boolean, vararg active: String) :
        Billing by FakeBilling(CustomerInfo(active.toSet(), emptySet())) {
        override suspend fun restore() = reachable
    }

    @Test
    fun restoreNeedsTheStoreAndSomethingToRestore() = runTest {
        val auth = FakeClaims(emptySet())
        assertEquals(RestoreResult.Failed, restorePurchases(Restoring(false, "plus"), auth, store(served())))
        assertEquals(RestoreResult.Restored, restorePurchases(Restoring(true), auth, store(served())))
        assertEquals(0, auth.refreshes)
    }

    @Test
    fun restoreWaitsForEveryRight() = runTest {
        val both = Restoring(true, "plus", "pack_x")
        val auth = FakeClaims(setOf("plus"), setOf("plus", "pack_x"))
        assertEquals(RestoreResult.Restored, restorePurchases(both, auth, store(served())))
        assertEquals(2, auth.refreshes)
        assertEquals(RestoreResult.Restored, restorePurchases(Restoring(true, "plus"), FakeClaims(null, setOf("plus")), store(served())))
        val never = FakeClaims(emptySet())
        assertEquals(RestoreResult.Pending, restorePurchases(both, never, store(served())))
        assertEquals(6, never.refreshes)
    }

    // The server refuses the cards when the store reports the purchase, and allows them once the claims are there.
    @Test
    fun restoreDownloadsWhatWasRefusedBefore() = runTest {
        val remote = FakeRemote()
        val store = store(remote)
        rights.value = plus()
        runCurrent()
        assertEquals(emptyList(), store.spicyIds())
        val auth = FakeClaims(setOf("plus"), onRefresh = { remote.paid = served().paid })
        assertEquals(RestoreResult.Restored, restorePurchases(Restoring(true, "plus"), auth, store))
        runCurrent()
        assertEquals(1, auth.refreshes)
        assertEquals(listOf("s1"), store.spicyIds())
    }

    @Test
    fun cardsAlreadyHereAreNotDownloadedAgain() = runTest {
        val remote = served()
        val store = store(remote, downloaded = true)
        store.unlockMissing(plus())
        assertEquals(emptyList(), remote.packCardsCalls)
    }
}
