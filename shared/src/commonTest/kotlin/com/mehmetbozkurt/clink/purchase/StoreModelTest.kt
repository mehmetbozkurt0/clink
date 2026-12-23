package com.mehmetbozkurt.clink.purchase

import com.mehmetbozkurt.clink.account.AuthUser
import com.mehmetbozkurt.clink.testing.plus
import com.mehmetbozkurt.clink.testing.theme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoreModelTest {
    private val none = Entitlements.NONE
    private fun owns(vararg themes: String) = none.copy(ownedThemes = themes.toSet())
    private fun lapsed(vararg picks: String) = none.copy(plusExpired = true, picks = picks.toList())
    private val themes = listOf("office", "couples", "night2am")
    private val all = themes.toSet()

    private val monthly = "clink_plus_monthly"
    private val lifetime = "clink_plus_lifetime"
    private val winBack = "clink_plus_monthly_winback"

    @Test
    fun offersForAPlayerWithoutPlus() {
        assertEquals(listOf(monthly, lifetime), paywallOffers(none, null))
        assertEquals(listOf(monthly, lifetime, "pack_office"), paywallOffers(none, "office"))
        assertEquals(listOf(monthly, lifetime), paywallOffers(owns("office"), "office"))
    }

    @Test
    fun offersForSomeoneWhoHadPlus() {
        assertEquals(listOf(winBack, lifetime), paywallOffers(lapsed(), null))
        val e = lapsed("office", "couples").copy(ownedThemes = setOf("couples"))
        assertEquals(listOf(winBack, lifetime, "pack_office_winback"), paywallOffers(e, null))
        assertEquals(listOf(winBack, lifetime, "pack_night2am"), paywallOffers(lapsed("office"), "night2am"))
        assertEquals(listOf(winBack, lifetime, "pack_office_winback"), paywallOffers(lapsed("office"), "office"))
    }

    @Test
    fun offersWithPlus() {
        assertEquals(listOf(lifetime), paywallOffers(plus(), null))
        assertEquals(listOf(lifetime, "pack_office"), paywallOffers(plus(), "office"))
        assertEquals(emptyList(), paywallOffers(plus(), null, lifetime = true))
        assertEquals(listOf("pack_office"), paywallOffers(plus(), "office", lifetime = true))
    }

    @Test
    fun whatAProductGrants() {
        assertEquals(listOf("plus", "plus", "pack_office"), listOf(monthly, winBack, "pack_office_winback").map(::entitlementOf))
        assertEquals("office", themeOf("pack_office"))
        assertNull(themeOf(lifetime))
    }

    private fun button(e: Entitlements, theme: String) = deckButton(e, theme, lifetime = false)

    @Test
    fun theButtonUnderATheme() {
        assertEquals(DeckButton.Buy("pack_office"), button(none, "office"))
        assertEquals(DeckButton.Owned, button(owns("office"), "office"))
        assertEquals(DeckButton.Pick, button(plus(), "office"))
        assertEquals(DeckButton.Owned, button(plus("office"), "office"))
        assertEquals(DeckButton.Buy("pack_night2am"), button(plus("office", "couples"), "night2am"))
        assertEquals(DeckButton.Buy("pack_office_winback"), button(lapsed("office"), "office"))
        assertEquals(DeckButton.Buy("pack_couples"), button(lapsed("office"), "couples"))
        // The theme was bought after it was picked, so the pick is free again.
        assertEquals(DeckButton.Pick, button(plus("office", owned = setOf("office")), "couples"))
    }

    @Test
    fun homeShowsTheBadgeOnlyWithPlus() {
        assertEquals(HomePlus.Banner, homePlus(none, themes))
        assertEquals(HomePlus.Banner, homePlus(lapsed("office"), themes))
        assertEquals(HomePlus.Badge(1), homePlus(plus("office"), themes))
        assertEquals(HomePlus.Badge(0), homePlus(plus("a", "b"), themes))
        assertEquals(HomePlus.Badge(0), homePlus(plus(owned = all), themes))
    }

    @Test
    fun thePickScreenOpensAfterBuyingPlus() {
        fun opens(product: String, e: Entitlements, had: Boolean = false, result: UnlockResult = UnlockResult.Unlocked) =
            opensPickScreen(product, had, result, e, themes)
        assertTrue(opens(monthly, none))
        assertFalse(opens(lifetime, plus(), had = true))
        assertFalse(opens(lifetime, plus(), result = UnlockResult.Pending))
        assertFalse(opens("pack_office", owns("office")))
        assertFalse(opens(winBack, plus("a", "b")))
        assertFalse(opens(monthly, owns(*themes.toTypedArray())))
    }

    @Test
    fun theStoreDotMeansSomethingNewOrAFreePick() {
        val ab = listOf("a", "b")
        val abc = listOf("a", "b", "c")
        assertTrue(storeDot(none, ab, emptySet()))
        assertFalse(storeDot(none, ab, ab.toSet()))
        assertTrue(storeDot(none, abc, ab.toSet()))
        assertTrue(storeDot(plus(), ab, ab.toSet()))
        assertFalse(storeDot(plus("a", "b"), abc, abc.toSet()))
        assertFalse(storeDot(plus("a", owned = setOf("b", "c")), abc, abc.toSet()))
    }

    @Test
    fun guestsSignInBeforeBuying() {
        assertEquals(PurchaseGate.SignIn, purchaseGate(null))
        assertEquals(PurchaseGate.SignIn, purchaseGate(AuthUser("u", isAnonymous = true, googleName = null)))
        assertEquals(PurchaseGate.Buy, purchaseGate(AuthUser("u", isAnonymous = false, googleName = "A")))
    }
}
