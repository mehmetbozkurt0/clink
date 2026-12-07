import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.system.exitProcess

private val pretty = Json { prettyPrint = true }

/**
 * Writes the theme catalog bundled in the app (spec 2026-12-07-store): every paid pack with its cards left out and
 * every theme with its `cardCount`, so theme packs show from the first start. Needs no admin key and pushes nothing.
 * Run with `./gradlew :tools:content-import:catalog` after changing `content/paid.json`.
 */
fun main(args: Array<String>) {
    val freeFile = File(args.getOrElse(0) { "shared/src/commonMain/composeResources/files/content/baseline.json" })
    val paidFile = File(args.getOrElse(1) { "content/paid.json" })
    val out = File(args.getOrElse(2) { "shared/src/commonMain/composeResources/files/content/catalog.json" })
    val text = try {
        catalogJson(freeFile.readText(), paidFile.readText())
    } catch (e: IllegalArgumentException) {
        System.err.println("Content check failed, nothing is written: ${e.message}")
        exitProcess(1)
    }
    out.writeText(text + "\n")
    println("Wrote ${out.path}.")
}

/** The catalog in the content file format (version 1); runs the same checks as the import first. */
fun catalogJson(freeJson: String, paidJson: String): String {
    val docs = contentDocs(freeJson, paidJson)
    val paid = Json.parseToJsonElement(paidJson).jsonObject
    val packs = paid.getValue("packs").jsonArray.map { pack ->
        JsonObject(pack.jsonObject + ("cards" to JsonArray(emptyList())))
    }
    val themes = paid["themes"]?.jsonArray.orEmpty().map { theme ->
        val id = theme.jsonObject.getValue("id").jsonPrimitive.content
        val count = docs.themes.getValue(id)["cardCount"] as Long
        JsonObject(theme.jsonObject + ("cardCount" to JsonPrimitive(count)))
    }
    return pretty.encodeToString(
        JsonObject.serializer(),
        JsonObject(mapOf("version" to JsonPrimitive(1), "themes" to JsonArray(themes), "packs" to JsonArray(packs))),
    )
}
