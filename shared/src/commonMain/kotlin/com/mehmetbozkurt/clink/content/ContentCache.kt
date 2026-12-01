package com.mehmetbozkurt.clink.content

import kotlinx.serialization.Serializable

/**
 * Content downloaded from Firestore, kept on the phone; [version] is Firestore's `meta/content.version`. Paid packs
 * the user has no right to (yet) are here without their cards.
 */
@Serializable
data class CachedContent(val version: Int, val packs: List<Pack>, val themes: List<Theme> = emptyList())

/** Where the downloaded content is stored on the phone, as text (the platform only reads and writes a file). */
interface ContentCache {
    suspend fun read(): String?
    suspend fun write(text: String)
}
