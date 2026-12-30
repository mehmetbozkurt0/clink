package com.mehmetbozkurt.clink

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Checks the real text files on disk (JVM only): every language is complete, and iOS texts name Apple's store. */
class IosTextsTest {
    private val files = listOf("values", "values-tr", "values-de", "values-it", "values-fr")
        .associateWith { File("src/commonMain/composeResources/$it/strings.xml").readText() }

    private fun names(xml: String) = Regex("<(?:string|plurals) name=\"([^\"]+)\"").findAll(xml).map { it.groupValues[1] }.toSet()

    private fun text(xml: String, name: String) = Regex("<string name=\"$name\">([^<]+)</string>").find(xml)?.groupValues?.get(1).orEmpty()

    @Test
    fun everyLanguageHasEveryText() {
        val english = names(files.getValue("values"))
        files.forEach { (language, xml) -> assertEquals(english, names(xml), language) }
    }

    @Test
    fun storeTextsNameTheAppStore() {
        for ((language, xml) in files) for (name in listOf("plus_cancel_monthly_ios", "plus_renews_ios", "update_required_body_ios")) {
            val text = text(xml, name)
            assertTrue(Regex("App[ -]Store").containsMatchIn(text), "$language/$name: $text")
            assertFalse("Google Play" in text, "$language/$name: $text")
        }
    }

    @Test
    fun appleTextsNameApple() {
        for ((language, xml) in files) for (name in listOf("signin_apple", "settings_signed_in_apple", "delete_body_apple", "tour_play_4_body_apple")) {
            assertTrue("Apple" in text(xml, name), "$language/$name")
        }
    }
}
