package com.mehmetbozkurt.clink.prefs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppLanguageTest {
    @Test
    fun tagsRoundTrip() = AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromTag(it.tag)) }

    @Test
    fun regionIsIgnored() = assertEquals(AppLanguage.TURKISH, AppLanguage.fromTag("tr-TR"))

    @Test
    fun unknownIsSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("de"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
    }

    @Test
    fun oneOfferedLanguageIsPinned() =
        assertEquals(AppLanguage.ENGLISH, AppLanguage.pinnedIn(listOf(AppLanguage.ENGLISH)))

    @Test
    fun aRealChoicePinsNothing() =
        assertEquals(null, AppLanguage.pinnedIn(listOf(AppLanguage.SYSTEM, AppLanguage.TURKISH, AppLanguage.ENGLISH)))

    /** Following the phone is not a language to hold the app in, so it never pins. */
    @Test
    fun followingThePhoneIsNotAPin() =
        assertEquals(null, AppLanguage.pinnedIn(listOf(AppLanguage.SYSTEM)))

    /** The app offers something, whatever it is; an empty list would leave settings with nothing and pin nothing. */
    @Test
    fun theAppOffersAtLeastOneLanguage() = assertTrue(AppLanguage.offered.isNotEmpty())
}
