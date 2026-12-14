package com.mehmetbozkurt.clink.content

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/**
 * Which cards the app uses (spec §6.3): the content downloaded last time if it is valid, otherwise the set bundled
 * in the app. [refresh] downloads newer content in the background for the **next** start, so cards never change in
 * the middle of a session. The one exception is [fetchPaid]: cards the user just got the right to are added at once.
 */
class ContentRepository(
    private val cache: ContentCache,
    private val remote: ContentRemote,
    private val bundled: suspend () -> List<Pack>,
    private val catalog: suspend () -> ParsedContent = { ParsedContent(emptyList(), emptyList()) },
) {
    suspend fun load(): ContentLibrary = current().let { ContentLibrary(it.packs, it.themes) }

    /** All packs (paid ones possibly without cards) and themes this start uses, before any entitlement check. */
    suspend fun current(): ParsedContent {
        val cached = validCache()
        val known = try {
            catalog()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ParsedContent(emptyList(), emptyList())
        }
        if (cached != null && cached.themes.isNotEmpty()) {
            // Server themes win; a field the server copy doesn't have yet comes from the bundled catalog.
            val bundledThemes = known.themes.associateBy { it.id }
            val themes = cached.themes.map { theme ->
                val local = bundledThemes[theme.id] ?: return@map theme
                theme.copy(
                    sample = theme.sample.ifEmpty { local.sample },
                    cardCount = theme.cardCount.takeIf { it > 0 } ?: local.cardCount,
                )
            }
            return ParsedContent(cached.packs, themes)
        }
        // No themes yet (first start, or a cache from before themes): the bundled catalog fills them in.
        val packs = cached?.packs ?: bundled()
        val ids = packs.map { it.id }.toSet()
        return ParsedContent(packs + known.packs.filter { it.id !in ids }, known.themes)
    }

    /**
     * Never throws: no connection, no permission or broken remote content all leave the cache as it was. A paid pack
     * whose cards were downloaded before gets them again, as they may have changed; if that fails it keeps the old ones.
     */
    suspend fun refresh() {
        try {
            val remoteVersion = remote.version()
            val old = validCache()
            // Any other version means new content: it can also go down, e.g. after the Firebase project is recreated.
            if (remoteVersion == old?.version) return
            val downloaded = old?.packs.orEmpty().filter { it.access != Access.FREE && it.cards.isNotEmpty() }.associateBy { it.id }
            val remotePacks = remote.packs()
            if (!isUsable(remotePacks)) return
            val themes = remote.themes()
            // A pack that has become free brings its own cards.
            val owned = remotePacks.filter { it.access != Access.FREE && it.cards.isEmpty() && it.id in downloaded }.map { it.id }
            val updated = downloadCards(owned)
            val packs = remotePacks.map { pack ->
                if (pack.id in owned) pack.copy(cards = updated[pack.id] ?: downloaded.getValue(pack.id).cards) else pack
            }
            cache.write(encode(CachedContent(remoteVersion, packs, themes)))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep what we have; the next start tries again.
        }
    }

    /**
     * Downloads the cards of the paid packs [packIds] and stores them in the cache. Never throws: a pack the user may
     * not read yet, or a failed download, is left out. Returns the cards that arrived, by pack id.
     */
    suspend fun fetchPaid(packIds: Collection<String>): Map<String, List<Card>> {
        val fetched = downloadCards(packIds)
        if (fetched.isEmpty()) return fetched
        val old = validCache() ?: return fetched
        val packs = old.packs.map { pack -> fetched[pack.id]?.let { pack.copy(cards = it) } ?: pack }
        try {
            cache.write(encode(old.copy(packs = packs)))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The cards still play this session; the next start downloads them again.
        }
        return fetched
    }

    /** The cards of the paid packs [packIds] from the server, by pack id; a pack that can't be read is left out. */
    private suspend fun downloadCards(packIds: Collection<String>): Map<String, List<Card>> = packIds.mapNotNull { id ->
        try {
            remote.packCards(id).takeIf { it.isNotEmpty() && cardsUsable(it) }?.let { id to it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }.toMap()

    private suspend fun validCache(): CachedContent? = try {
        cache.read()?.let(::decode)?.takeIf { isUsable(it.packs) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(content: CachedContent): String = json.encodeToString(CachedContent.serializer(), content)
        fun decode(text: String): CachedContent = json.decodeFromString(CachedContent.serializer(), text)

        /** The same checks as the bundled file, plus every card in Turkish and English (docs/content-format.md). */
        private fun isUsable(packs: List<Pack>): Boolean = packs.isNotEmpty() && cardsUsable(packs.flatMap { it.cards })

        private fun cardsUsable(cards: List<Card>): Boolean =
            cards.all { card ->
                card.text.isNotEmpty() && card.text.values.none { it.isBlank() } && card.text.keys.containsAll(listOf("tr", "en"))
            }
    }
}
