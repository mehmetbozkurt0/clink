package com.mehmetbozkurt.clink.purchase

import com.mehmetbozkurt.clink.content.Access
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.Pack
import com.mehmetbozkurt.clink.content.Theme
import com.mehmetbozkurt.clink.content.displayLevel
import com.mehmetbozkurt.clink.content.isCustom

/** How many theme packs Clink+ lets a user pick (spec 2026-12-01-clink-plus, rule 3). */
const val PLUS_PICKS = 2

/**
 * What the signed-in user may play. [plus] is an active Clink+ (monthly or lifetime); [plusExpired] means they had
 * it and it ran out. [ownedThemes] are themes bought one by one (forever); [picks] are the themes chosen with
 * Clink+, kept even after it lapses so win-back offers know them.
 */
data class Entitlements(
    val plus: Boolean,
    val plusExpired: Boolean,
    val ownedThemes: Set<String>,
    val picks: List<String>,
) {
    companion object {
        val NONE = Entitlements(plus = false, plusExpired = false, ownedThemes = emptySet(), picks = emptyList())
    }
}

fun Entitlements.unlocks(pack: Pack): Boolean = when (pack.access) {
    Access.FREE -> true
    Access.PLUS -> plus
    Access.THEME -> pack.theme in ownedThemes || (plus && pack.theme in picks)
}

fun Entitlements.playablePacks(packs: List<Pack>): List<Pack> = packs.filter { unlocks(it) }

/** A pick on a theme that was bought later is freed (Mehmet, 2026-12-01), so it doesn't count. */
val Entitlements.picksLeft: Int
    get() = if (plus) (PLUS_PICKS - picks.count { it !in ownedThemes }).coerceAtLeast(0) else 0

fun Entitlements.canPick(themeId: String): Boolean =
    plus && picksLeft > 0 && themeId !in ownedThemes && themeId !in picks

/** Picks whose theme the user now owns: they are removed so the pick can be used again. */
val Entitlements.freedPicks: List<String> get() = picks.filter { it in ownedThemes }

/** Had Clink+ and lost it: sees the discounted win-back products. */
val Entitlements.isWinBack: Boolean get() = !plus && plusExpired

/** Mixing decks is a Clink+ feature (spec 2026-12-23-deck-mix). */
val Entitlements.canMix: Boolean get() = plus

/** Hiding cards is a Clink+ feature (spec 2026-12-23-hide-card). */
val Entitlements.canHide: Boolean get() = plus

/** The full night summary and sharing it are Clink+ features (spec 2026-12-23-night-summary). */
val Entitlements.canSeeNight: Boolean get() = plus

/** Writing, changing and playing own decks is a Clink+ feature (spec 2026-12-23-custom-decks). */
val Entitlements.canWriteDecks: Boolean get() = plus

/** Whether [choice] plays in full now. Base Spicy without Clink+ is only the preview, so it isn't open. */
fun Entitlements.isOpen(choice: DeckChoice): Boolean = when (val theme = choice.theme) {
    null -> choice.level != Level.SPICY || plus
    else -> theme in ownedThemes || (plus && (theme in picks || choice.isCustom))
}

/**
 * The decks a game may start with (spec 2026-12-23-deck-mix, rights check). A single deck plays as it always did,
 * preview included. A mix keeps its open decks, only the first of them without Clink+, and falls back to the base
 * deck of its strongest level when none is left. [pool] are decks from the online room, open to every host.
 */
fun Entitlements.cleanDecks(decks: List<DeckChoice>, pool: Set<DeckChoice> = emptySet()): List<DeckChoice> {
    if (decks.size <= 1) return decks
    val open = decks.filter { it in pool || isOpen(it) }.let { if (plus) it else it.take(1) }
    return open.ifEmpty { listOf(DeckChoice(decks.displayLevel())) }
}

/** How a deck choice on the level screen behaves for this user. */
sealed interface DeckAccess {
    /** Plays in full. */
    data object Open : DeckAccess

    /** Base Spicy without Clink+: the fixed free preview. */
    data object Teaser : DeckAccess

    /** A theme a Clink+ user can still pick. */
    data object Pickable : DeckAccess

    /** Needs a purchase. */
    data object Locked : DeckAccess
}

/** [theme] null is a base level. */
fun deckAccess(level: Level, theme: Theme?, e: Entitlements): DeckAccess = when {
    theme == null -> if (level == Level.SPICY && !e.plus) DeckAccess.Teaser else DeckAccess.Open
    theme.id in e.ownedThemes || (e.plus && theme.id in e.picks) -> DeckAccess.Open
    e.canPick(theme.id) -> DeckAccess.Pickable
    else -> DeckAccess.Locked
}
