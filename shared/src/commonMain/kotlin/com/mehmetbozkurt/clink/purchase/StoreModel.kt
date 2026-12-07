package com.mehmetbozkurt.clink.purchase

/** The one button under a theme deck in the store (spec 2026-12-07-store). */
sealed interface DeckButton {
    /** Buy the theme with [productId] (normal or win-back price, as [paywallOffers] decides). */
    data class Buy(val productId: String) : DeckButton

    /** Use a Clink+ pick on it. */
    data object Pick : DeckButton

    /** Bought or picked: play it. */
    data object Owned : DeckButton
}

/** Null when the store has nothing to sell for [themeId]. */
fun deckButton(e: Entitlements, themeId: String, lifetime: Boolean): DeckButton? = when {
    themeId in e.ownedThemes || (e.plus && themeId in e.picks) -> DeckButton.Owned
    e.canPick(themeId) -> DeckButton.Pick
    else -> paywallOffers(e, themeId, lifetime).firstOrNull { themeOf(it) == themeId }?.let(DeckButton::Buy)
}

/** What home shows about Clink+. */
sealed interface HomePlus {
    /** No active Clink+: the thin banner that opens the store. */
    data object Banner : HomePlus

    /** Active Clink+: the gold badge, a button to the store only while [picksLeft] > 0. */
    data class Badge(val picksLeft: Int) : HomePlus
}

fun homePlus(e: Entitlements): HomePlus = if (e.plus) HomePlus.Badge(e.picksLeft) else HomePlus.Banner

/**
 * After buying [productId]: open the pick screen only when this purchase switched Clink+ on (not a monthly → lifetime
 * upgrade), its rights arrived ([UnlockResult.Unlocked]) and picks remain. [after] may not show `plus` yet right
 * after the purchase, so picks are counted as if it did.
 */
fun opensPickScreen(productId: String, hadPlusBefore: Boolean, result: UnlockResult, after: Entitlements): Boolean =
    productId.startsWith("clink_plus") && !hadPlusBefore && result == UnlockResult.Unlocked &&
        after.copy(plus = true).picksLeft > 0
