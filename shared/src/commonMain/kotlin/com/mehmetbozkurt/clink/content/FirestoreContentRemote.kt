package com.mehmetbozkurt.clink.content

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.Source
import dev.gitlive.firebase.firestore.firestore
import kotlinx.serialization.Serializable

/**
 * Reads `meta/content`, `packs/{id}`, `themes/{id}` and `packCards/{id}` as written by tools/content-import (reads
 * need a signed-in user). All reads go to the server: Firestore's own cache could hand back a partial set of packs
 * when the connection drops.
 */
class FirestoreContentRemote(private val db: FirebaseFirestore = Firebase.firestore) : ContentRemote {

    override suspend fun version(): Int =
        db.collection("meta").document("content").get(Source.SERVER).get<Long?>("version")?.toInt() ?: 0

    /**
     * A pack whose type, level or access this version doesn't know (added for a newer game) is skipped, so the rest
     * of the content still arrives instead of the whole download failing.
     */
    override suspend fun packs(): List<Pack> =
        db.collection("packs").get(Source.SERVER).documents.mapNotNull { doc ->
            val fields = doc.data<PackDocument>()
            packOrNull(doc.id, fields.type, fields.level, fields.access, fields.cards, fields.theme)
        }

    /** Like [packs], a theme this version can't read (unknown level or card type) is skipped. */
    override suspend fun themes(): List<Theme> =
        db.collection("themes").get(Source.SERVER).documents.mapNotNull { doc ->
            val fields = doc.data<ThemeDocument>()
            Theme(
                id = doc.id,
                name = fields.name,
                description = fields.description,
                icon = fields.icon,
                level = enumOrNull<Level>(fields.level) ?: return@mapNotNull null,
                types = fields.types.map { enumOrNull<CardType>(it) ?: return@mapNotNull null },
                sample = fields.sample,
                cardCount = fields.cardCount.toInt(),
            )
        }

    override suspend fun packCards(packId: String): List<Card> =
        db.collection("packCards").document(packId).get(Source.SERVER).get<List<Card>>("cards")

    @Serializable
    private class ThemeDocument(
        val name: Map<String, String>,
        val description: Map<String, String>,
        val icon: String,
        val level: String,
        val types: List<String>,
        val sample: Map<String, String> = emptyMap(),
        val cardCount: Long = 0,
    )

    /** A pack document: the pack's fields without its id, which is the document id. Enums stay text until checked. */
    @Serializable
    private class PackDocument(
        val type: String,
        val level: String,
        val access: String,
        val cards: List<Card> = emptyList(),
        val theme: String? = null,
    )
}

/** The pack, or null when this version doesn't know its [type], [level] or [access]. */
internal fun packOrNull(
    id: String,
    type: String,
    level: String,
    access: String,
    cards: List<Card>,
    theme: String? = null,
): Pack? = Pack(
    id,
    enumOrNull<CardType>(type) ?: return null,
    enumOrNull<Level>(level) ?: return null,
    enumOrNull<Access>(access) ?: return null,
    cards,
    theme,
)

private inline fun <reified E : Enum<E>> enumOrNull(raw: String): E? = enumValues<E>().firstOrNull { it.name == raw }
