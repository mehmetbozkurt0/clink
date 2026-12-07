import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.cloud.FirestoreClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import kotlin.system.exitProcess

/**
 * Pushes the repo's content (the single source of truth, see docs/content-format.md) to Firestore. The free file is
 * the one bundled in the app; the paid file (full Spicy and theme packs) never ships in the app. Every pack goes to
 * `packs/{id}` (paid ones without their cards), paid cards to `packCards/{id}`, themes to `themes/{id}`; documents no
 * longer in the files are deleted, and `meta/content.version` goes up by one so the app knows to download again.
 * Run with `./gradlew :tools:content-import:run` (runs the content tests first).
 */
fun main(args: Array<String>) {
    val freeFile = File(args.getOrElse(0) { "shared/src/commonMain/composeResources/files/content/baseline.json" })
    val keyFile = File(args.getOrElse(1) { "secrets/firebase-admin.json" })
    val paidFile = File(args.getOrElse(2) { "content/paid.json" })
    if (!keyFile.exists()) fail("Admin key not found at ${keyFile.path} (see docs/firebase-setup.md, step 6).")

    val docs = try {
        contentDocs(freeFile.readText(), paidFile.readText())
    } catch (e: IllegalArgumentException) {
        fail("Content check failed, nothing is pushed: ${e.message}")
    }
    if (docs.packs.isEmpty()) fail("No packs in ${freeFile.path}; nothing is pushed or deleted.")

    val options = FirebaseOptions.builder().setCredentials(keyFile.inputStream().use { GoogleCredentials.fromStream(it) }).build()
    FirebaseApp.initializeApp(options)
    val db = FirestoreClient.getFirestore()

    val meta = db.collection("meta").document("content")
    val version = (meta.get().get().getLong("version") ?: 0L) + 1

    val batch = db.batch()
    val report = listOf("packs" to docs.packs, "packCards" to docs.packCards, "themes" to docs.themes).map { (name, local) ->
        val collection = db.collection(name)
        val plan = importPlan(local.keys, collection.listDocuments().map { it.id }.toSet())
        local.filterKeys { it in plan.upsert }.forEach { (id, doc) -> batch.set(collection.document(id), doc) }
        plan.delete.forEach { batch.delete(collection.document(it)) }
        "$name: ${plan.upsert.size} pushed, ${plan.delete.size} deleted"
    }
    batch.set(meta, mapOf("version" to version))
    batch.commit().get()

    println("${report.joinToString("; ")}. Content version is now $version.")
}

/** The Firestore documents of the free and paid content files, by id. */
data class ContentDocs(
    val packs: Map<String, Map<String, Any?>>,
    val packCards: Map<String, Map<String, Any?>>,
    val themes: Map<String, Map<String, Any?>>,
)

/**
 * Checks both files (throws [IllegalArgumentException] naming the first problem) and builds the documents:
 * - the free file holds only FREE packs without a theme;
 * - the paid file holds PLUS packs (no theme) and THEME packs naming one of its themes;
 * - a theme pack has its theme's level, and a theme's `types` are exactly its packs' types;
 * - every theme has a `sample` line in Turkish and English; its document also gets `cardCount`, its packs' cards;
 * - pack ids and card ids are unique across both files.
 */
fun contentDocs(freeJson: String, paidJson: String): ContentDocs {
    val free = Json.parseToJsonElement(freeJson).jsonObject
    val paid = Json.parseToJsonElement(paidJson).jsonObject
    val freePacks = free.getValue("packs").jsonArray.map { it.jsonObject }
    val paidPacks = paid.getValue("packs").jsonArray.map { it.jsonObject }
    val themes = paid["themes"]?.jsonArray?.map { it.jsonObject }.orEmpty()
    val themesById = themes.associateBy { it.text("id") }

    freePacks.forEach { pack ->
        require(pack.text("access") == "FREE" && "theme" !in pack) { "Free file: pack ${pack.text("id")} must be FREE with no theme" }
    }
    paidPacks.forEach { pack ->
        val id = pack.text("id")
        when (pack.text("access")) {
            "PLUS" -> require("theme" !in pack) { "Paid file: PLUS pack $id must not name a theme" }
            "THEME" -> {
                val theme = requireNotNull(themesById[pack["theme"]?.jsonPrimitive?.content]) { "Paid file: pack $id names an unknown theme" }
                require(pack.text("level") == theme.text("level")) { "Paid file: pack $id must have its theme's level ${theme.text("level")}" }
            }
            else -> throw IllegalArgumentException("Paid file: pack $id must be PLUS or THEME")
        }
    }
    themes.forEach { theme ->
        val id = theme.text("id")
        val declared = theme.getValue("types").jsonArray.map { it.jsonPrimitive.content }.toSet()
        val actual = paidPacks.filter { it["theme"]?.jsonPrimitive?.content == id }.map { it.text("type") }.toSet()
        require(declared == actual) { "Theme $id lists types $declared but its packs cover $actual" }
        val sample = theme["sample"]?.jsonObject
        require(listOf("tr", "en").all { !sample?.get(it)?.jsonPrimitive?.content.isNullOrBlank() }) {
            "Theme $id needs a sample in tr and en"
        }
    }
    val allPacks = freePacks + paidPacks
    val packIds = allPacks.map { it.text("id") }
    require(packIds.size == packIds.toSet().size) { "A pack id is used twice" }
    val cardIds = allPacks.flatMap { pack -> pack["cards"]?.jsonArray.orEmpty().map { it.jsonObject.text("id") } }
    require(cardIds.size == cardIds.toSet().size) { "A card id is used twice" }

    return ContentDocs(
        packs = freePacks.associate { it.text("id") to it.document() } +
            paidPacks.associate { it.text("id") to it.document(drop = setOf("cards")) },
        packCards = paidPacks.associate { it.text("id") to mapOf("cards" to toFirestore(it.getValue("cards"))) },
        themes = themes.associate { theme ->
            val id = theme.text("id")
            val cardCount = paidPacks.filter { it["theme"]?.jsonPrimitive?.content == id }.sumOf { it["cards"]?.jsonArray?.size ?: 0 }
            id to theme.document() + ("cardCount" to cardCount.toLong())
        },
    )
}

private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

/** Every field except `id` (the document id) and [drop]. */
private fun JsonObject.document(drop: Set<String> = emptySet()): Map<String, Any?> =
    filterKeys { it != "id" && it !in drop }.mapValues { toFirestore(it.value) }

data class ImportPlan(val upsert: Set<String>, val delete: Set<String>)

/** Every local pack is written; remote packs missing locally are deleted, unless the local set is empty (a broken read). */
fun importPlan(localPackIds: Set<String>, remotePackIds: Set<String>): ImportPlan =
    ImportPlan(upsert = localPackIds, delete = if (localPackIds.isEmpty()) emptySet() else remotePackIds - localPackIds)

/** The packs of a content file as (id, Firestore document) pairs; the document holds every pack field except `id`. */
fun readPacks(json: String): List<Pair<String, Map<String, Any?>>> =
    Json.parseToJsonElement(json).jsonObject.getValue("packs").jsonArray.map { pack ->
        val fields = pack.jsonObject
        fields.getValue("id").jsonPrimitive.content to fields.filterKeys { it != "id" }.mapValues { toFirestore(it.value) }
    }

private fun toFirestore(element: JsonElement): Any? = when (element) {
    is JsonNull -> null
    is JsonObject -> element.mapValues { toFirestore(it.value) }
    is JsonArray -> element.map { toFirestore(it) }
    is JsonPrimitive -> if (element.isString) element.content else element.booleanOrNull ?: element.longOrNull ?: element.content
}

private fun fail(message: String): Nothing {
    System.err.println(message)
    exitProcess(1)
}
