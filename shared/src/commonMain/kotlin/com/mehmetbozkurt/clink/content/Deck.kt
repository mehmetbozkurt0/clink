package com.mehmetbozkurt.clink.content

import kotlinx.serialization.Serializable
import kotlin.random.Random

/**
 * Draws every card once in random order, then starts over.
 * The card drawn right after a refill is never the same as the one before it (unless there is only one card).
 */
@Serializable
data class Deck(val all: List<String>, val remaining: List<String>, val last: String?) {

    /** Every card has been drawn this round; the next draw starts over. */
    val exhausted: Boolean get() = all.isNotEmpty() && remaining.isEmpty()

    fun draw(random: Random): Pair<String, Deck>? {
        if (all.isEmpty()) return null
        val pool = remaining.ifEmpty { all }
        val candidates = if (remaining.isEmpty() && all.size > 1) pool.filter { it != last } else pool
        val id = candidates[random.nextInt(candidates.size)]
        val rest = pool.toMutableList().apply { remove(id) }
        return id to Deck(all, rest, id)
    }

    /** Whether taking [id] out still leaves a card to draw. */
    fun canDrop(id: String): Boolean = all.any { it != id }

    /** The deck without [id] (a hidden card, spec 2026-12-23-hide-card); unchanged when it is the only card. */
    fun without(id: String): Deck = if (canDrop(id)) copy(all = all - id, remaining = remaining - id) else this

    companion object {
        fun of(ids: List<String>): Deck = Deck(all = ids, remaining = ids, last = null)
    }
}
