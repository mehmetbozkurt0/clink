import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The checks and documents built from the two content files, with small files and with the real ones. */
class ContentDocsTest {
    private fun pack(id: String, access: String, vararg cards: String, type: String = "TRUTH", level: String = "CASUAL", theme: String? = null): String {
        val list = cards.joinToString { """{"id":"$it","text":{"tr":"$it","en":"$it"}}""" }
        val themeField = theme?.let { ""","theme":"$it"""" }.orEmpty()
        return """{"id":"$id","type":"$type","level":"$level","access":"$access","cards":[$list]$themeField}"""
    }

    private fun theme(sample: String = """{"tr":"s","en":"s"}""", types: String = "\"TRUTH\"") =
        """{"id":"t","name":{},"description":{},"icon":"i","level":"CASUAL","types":[$types],"sample":$sample}"""

    private fun file(vararg packs: String, themes: String = "") = """{"version":1,"packs":[${packs.joinToString()}],"themes":[$themes]}"""

    private val free = file(pack("p1", "FREE", "f1"))
    private val spicy = pack("s1", "PLUS", "a", "b", level = "SPICY")
    private val themed = pack("t1", "THEME", "c", "d", "e", theme = "t")
    private val paid = file(spicy, themed, themes = theme())

    private fun refused(free: String, paid: String): String =
        assertFailsWith<IllegalArgumentException> { contentDocs(free, paid) }.message.orEmpty()

    @Test
    fun paidCardsStayOutOfThePublicPacks() {
        val docs = contentDocs(free, paid)
        assertTrue("cards" in docs.packs.getValue("p1"))
        assertFalse("cards" in docs.packs.getValue("s1"))
        assertEquals(2, (docs.packCards.getValue("s1")["cards"] as List<*>).size)
        assertEquals(setOf("s1", "t1"), docs.packCards.keys)
    }

    @Test
    fun aThemeDocumentCountsItsCards() {
        val doc = contentDocs(free, paid).themes.getValue("t")
        assertFalse("id" in doc)
        assertEquals("CASUAL" to listOf("TRUTH"), doc["level"] to doc["types"])
        assertEquals(3L, doc["cardCount"])
    }

    @Test
    fun theFreeFileHoldsNothingPaid() {
        refused(file(pack("p1", "PLUS", "f1")), paid)
        refused(file(pack("p1", "FREE", "f1", theme = "t")), paid)
    }

    @Test
    fun paidPacksFitTheirTheme() {
        refused(free, file(pack("t1", "THEME", "c", level = "HARD", theme = "t"), themes = theme()))
        refused(free, file(pack("t1", "THEME", "c", theme = "ghost"), themes = theme()))
        refused(free, file(themed, themes = theme(types = "\"TRUTH\",\"DARE\"")))
        refused(free, file(pack("s1", "PLUS", "a", theme = "t"), themed, themes = theme()))
    }

    @Test
    fun idsAreUsedOnce() {
        refused(free, file(pack("s1", "PLUS", "f1")))
        refused(free, file(pack("p1", "PLUS", "a")))
    }

    @Test
    fun aThemeNeedsASample() {
        assertContains(refused(free, file(themed, themes = theme(sample = "{}"))), "Theme t")
        refused(free, file(themed, themes = theme(sample = """{"tr":"s","en":" "}""")))
    }

    @Test
    fun theCatalogHasThePaidPacksWithoutCards() {
        val catalog = Json.parseToJsonElement(catalogJson(free, paid)).jsonObject
        val packs = catalog.getValue("packs").jsonArray.map { it.jsonObject }
        assertEquals(listOf("s1", "t1"), packs.map { it.getValue("id").jsonPrimitive.content })
        assertTrue(packs.all { it.getValue("cards").jsonArray.isEmpty() })
        val theme = catalog.getValue("themes").jsonArray.single().jsonObject
        assertEquals("3", theme.getValue("cardCount").jsonPrimitive.content)
        assertEquals("s", theme.getValue("sample").jsonObject.getValue("en").jsonPrimitive.content)
    }

    // The real files

    private val contentDir = File("../../shared/src/commonMain/composeResources/files/content")
    private val realFree = File(contentDir, "baseline.json").readText()
    private val realPaid = File("../../content/paid.json").readText()

    @Test
    fun theRealFilesPassTheChecks() {
        assertTrue(contentDocs(realFree, realPaid).packs.isNotEmpty())
    }

    // The app shows this file before its first download, so it has to follow every change of the paid file.
    @Test
    fun theBundledCatalogIsUpToDate() = assertEquals(
        Json.parseToJsonElement(catalogJson(realFree, realPaid)),
        Json.parseToJsonElement(File(contentDir, "catalog.json").readText()),
    )

    @Test
    fun paidCardsAreCompleteAndMentionNoDrinking() {
        // The same words as in BaselineContentFileTest.
        val banned = Regex("(?iU)\\b(drink\\w*|drunk|shots?|beers?|alcohol\\w*|içki\\w*|alkol\\w*|sarhoş\\w*|bira(yı|ya|dan|nın|lar\\w*)?)\\b")
        val cards = Json.parseToJsonElement(realPaid).jsonObject.getValue("packs").jsonArray.flatMap { it.jsonObject.getValue("cards").jsonArray }
        for (card in cards.map { it.jsonObject }) {
            val id = card.getValue("id").jsonPrimitive.content
            val texts = card.getValue("text").jsonObject.mapValues { it.value.jsonPrimitive.content }
            assertTrue(texts.keys.containsAll(setOf("tr", "en")), id)
            texts.values.forEach { text ->
                assertTrue(text.isNotBlank(), id)
                assertNull(banned.find(text), "$id: $text")
            }
        }
    }
}
