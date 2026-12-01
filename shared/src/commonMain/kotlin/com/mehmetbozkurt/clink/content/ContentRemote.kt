package com.mehmetbozkurt.clink.content

/**
 * The content on the server: a version number that goes up on every import, the packs (paid ones without their
 * cards), the themes, and the cards of one paid pack.
 */
interface ContentRemote {
    suspend fun version(): Int
    suspend fun packs(): List<Pack>
    suspend fun themes(): List<Theme>

    /** Throws when the user may not read them (the rules check their Clink+ and theme rights). */
    suspend fun packCards(packId: String): List<Card>
}
