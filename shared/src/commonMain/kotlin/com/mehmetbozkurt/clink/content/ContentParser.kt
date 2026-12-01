package com.mehmetbozkurt.clink.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A content file's packs and themes. */
data class ParsedContent(val packs: List<Pack>, val themes: List<Theme>)

/** Reads the content file format described in docs/content-format.md. */
object ContentParser {
    private const val SUPPORTED_VERSION = 1

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private class ContentFile(val version: Int, val packs: List<Pack>, val themes: List<Theme> = emptyList())

    fun parse(json: String): List<Pack> = parseContent(json).packs

    /** Like [parse], with the file's themes. A pack may name a theme only if the file lists it (or lists none). */
    fun parseContent(json: String): ParsedContent {
        val file = this.json.decodeFromString<ContentFile>(json)
        require(file.version == SUPPORTED_VERSION) { "Unsupported content format version: ${file.version}" }
        validate(file.packs)
        if (file.themes.isNotEmpty()) {
            val known = file.themes.map { it.id }.toSet()
            file.packs.forEach { pack ->
                require(pack.theme == null || pack.theme in known) { "Pack ${pack.id} names unknown theme ${pack.theme}" }
            }
        }
        return ParsedContent(file.packs, file.themes)
    }

    /** Throws if a card has no text or a blank one: it would show an empty card or crash when drawn. */
    fun validate(packs: List<Pack>) {
        packs.flatMap { it.cards }.forEach { card ->
            require(card.text.isNotEmpty() && card.text.values.none { it.isBlank() }) {
                "Card ${card.id} has no text or an empty text"
            }
        }
    }
}
