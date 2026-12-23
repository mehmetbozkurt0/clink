package com.mehmetbozkurt.clink.content

/**
 * One deck a game draws from (spec 2026-12-23-deck-mix): a base [level], or the theme pack [theme] (then [level] is
 * the theme's level). A game plays a non-empty list of them; a single deck is a list of one.
 */
data class DeckChoice(val level: Level, val theme: String? = null) {
    /** For navigation and the lobby: the level name, or "LEVEL:themeId". Never collides, a level name has no ':'. */
    val key: String get() = if (theme == null) level.name else "${level.name}:$theme"

    companion object {
        /** Null for a key whose level this app doesn't know. */
        fun fromKey(key: String): DeckChoice? {
            val level = Level.entries.firstOrNull { it.name == key.substringBefore(':') } ?: return null
            return DeckChoice(level, key.substringAfter(':', "").ifEmpty { null })
        }
    }
}

/** The strongest level in the list: labels, colours and the 18+ check go by it. */
fun List<DeckChoice>.displayLevel(): Level = maxOf { it.level }

val List<DeckChoice>.isMix: Boolean get() = size > 1

fun List<DeckChoice>.keys(): List<String> = map { it.key }

fun decksFromKeys(keys: List<String>): List<DeckChoice> = keys.mapNotNull { DeckChoice.fromKey(it) }
