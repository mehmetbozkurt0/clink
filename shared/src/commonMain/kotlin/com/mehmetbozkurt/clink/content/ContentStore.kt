package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.purchase.Entitlements
import com.mehmetbozkurt.clink.purchase.playablePacks
import com.mehmetbozkurt.clink.purchase.unlocks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The cards this user can play right now (spec 2026-12-01-clink-plus). [library] holds only packs [Entitlements]
 * unlock, so a lapsed Clink+ never plays cards still cached on the phone. When the rights change, the cards of
 * newly unlocked paid packs are downloaded and added at once; the rest of the content still changes only on the next
 * start.
 */
class ContentStore private constructor(
    private val repo: ContentRepository,
    initial: ParsedContent,
    private val entitlements: StateFlow<Entitlements>,
    scope: CoroutineScope,
) {
    private val content = MutableStateFlow(initial)

    val library: StateFlow<ContentLibrary> = combine(content, entitlements) { c, e -> build(c, e) }
        .stateIn(scope, SharingStarted.Eagerly, build(initial, entitlements.value))

    init {
        scope.launch {
            entitlements.collect { unlockMissing(it) }
        }
    }

    /** The ids of every pack Clink+ unlocks (full Spicy), downloaded or not. */
    fun plusPackIds(): List<String> = content.value.packs.filter { it.access == Access.PLUS }.map { it.id }

    /** The ids of every pack of [themeId], downloaded or not. */
    fun themePackIds(themeId: String): List<String> = content.value.packs.filter { it.theme == themeId }.map { it.id }

    /** Downloads the paid packs [e] unlocks whose cards aren't on the phone yet. */
    suspend fun unlockMissing(e: Entitlements = entitlements.value) {
        val missing = content.value.packs.filter { it.access != Access.FREE && it.cards.isEmpty() && e.unlocks(it) }
        if (missing.isNotEmpty()) unlock(missing.map { it.id })
    }

    /** Downloads the cards of [packIds] (paid packs the user may now read) and adds them to [library]. */
    suspend fun unlock(packIds: Collection<String>) {
        val fetched = repo.fetchPaid(packIds)
        if (fetched.isEmpty()) return
        content.update { c -> c.copy(packs = c.packs.map { pack -> fetched[pack.id]?.let { pack.copy(cards = it) } ?: pack }) }
    }

    companion object {
        /** [initial] replaces what [repo] holds (the unlocked build brings all its cards with it). */
        suspend fun create(
            repo: ContentRepository,
            entitlements: StateFlow<Entitlements>,
            scope: CoroutineScope,
            initial: ParsedContent? = null,
        ): ContentStore = ContentStore(repo, initial ?: repo.current(), entitlements, scope)

        private fun build(c: ParsedContent, e: Entitlements) = ContentLibrary(e.playablePacks(c.packs), c.themes)
    }
}
