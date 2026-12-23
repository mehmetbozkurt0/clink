package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.theme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThemeContentTest {
    private val library = ContentLibrary(
        listOf(
            pack("base", CardType.TRUTH, "t1", level = Level.SPICY),
            pack("office", CardType.TRUTH, "o1", level = Level.SPICY, access = Access.THEME, theme = "office"),
        ),
    )

    @Test
    fun baseAndThemeCardsStayApart() {
        assertEquals(listOf("t1"), library.cardIds(CardType.TRUTH, Level.SPICY))
        assertEquals(listOf("o1"), library.cardIds(CardType.TRUTH, Level.SPICY, "office"))
    }

    @Test
    fun onlyCardsOfPaidPacksArePaid() {
        assertTrue(library.isPaid("o1"))
        assertFalse(library.isPaid("t1"))
        assertFalse(library.isPaid("unknown"))
    }

    @Test
    fun cardTextIsEveryLanguage() {
        assertEquals(mapOf("tr" to "o1 tr", "en" to "o1"), library.cardText("o1"))
        assertNull(library.cardText("unknown"))
    }

    private fun file(packTheme: String?, vararg themes: String): String {
        val theme = packTheme?.let { ""","theme":"$it"""" }.orEmpty()
        val list = themes.joinToString { """{"id":"$it","name":{},"description":{},"icon":"i","level":"CASUAL","types":["TRUTH"]}""" }
        val themesField = if (themes.isEmpty()) "" else ""","themes":[$list]"""
        return """{"version":1,"packs":[{"id":"p","type":"TRUTH","level":"CASUAL","access":"THEME","cards":[]$theme}]$themesField}"""
    }

    @Test
    fun aFileWithoutThemesStillParses() {
        val content = ContentParser.parseContent(file(packTheme = null))
        assertEquals(emptyList(), content.themes)
        assertNull(content.packs.single().theme)
        assertEquals("ghost", ContentParser.parseContent(file("ghost")).packs.single().theme)
    }

    @Test
    fun aPackNamesOnlyAThemeOfItsFile() {
        assertEquals("office", ContentParser.parseContent(file("office", "office")).packs.single().theme)
        assertFailsWith<IllegalArgumentException> { ContentParser.parseContent(file("ghost", "office")) }
    }

    @Test
    fun paidPacksAreReadFromFirestore() {
        val themed = packOrNull("p", "TRUTH", "CASUAL", "THEME", emptyList(), "office")
        assertEquals(Access.THEME to "office", themed?.access to themed?.theme)
        assertEquals(Access.PLUS, packOrNull("p", "TRUTH", "CASUAL", "PLUS", emptyList())?.access)
        assertNull(packOrNull("p", "TRUTH", "CASUAL", "GOLD", emptyList()))
    }
}
