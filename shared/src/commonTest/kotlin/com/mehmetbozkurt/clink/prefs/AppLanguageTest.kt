package com.mehmetbozkurt.clink.prefs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLanguageTest {
    @Test
    fun tagsRoundTrip() = AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromTag(it.tag)) }

    @Test
    fun regionIsIgnored() = assertEquals(AppLanguage.TURKISH, AppLanguage.fromTag("tr-TR"))

    @Test
    fun unknownIsSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("es"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
    }

    @Test
    fun englishIsTheDefault() = assertEquals(AppLanguage.ENGLISH, AppLanguage.DEFAULT)

    @Test
    fun allLanguagesAreOffered() = assertEquals(listOf(AppLanguage.ENGLISH, AppLanguage.TURKISH, AppLanguage.GERMAN, AppLanguage.ITALIAN, AppLanguage.FRENCH), AppLanguage.offered)

    /** The phone's language is a state the app starts from, never something to choose. */
    @Test
    fun followingThePhoneIsNeverOffered() = assertFalse(AppLanguage.SYSTEM in AppLanguage.offered)

    /** Settings builds its choices from [AppLanguage.offered], so the default has to be one of them. */
    @Test
    fun theDefaultIsOffered() = assertTrue(AppLanguage.DEFAULT in AppLanguage.offered)
}
