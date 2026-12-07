package com.mehmetbozkurt.clink.purchase

/**
 * The products the Clink+ screen offers, in display order (spec 2026-12-01-clink-plus). [themeId] is the locked
 * theme the screen was opened from, if any; [lifetime] is whether the user's Clink+ is the lifetime one.
 * - Win-back (Clink+ ran out): discounted monthly, normal lifetime, then the discounted price of a previously picked
 *   theme — the one
 *   given, or every earlier pick not bought since. A theme that wasn't a pick keeps its normal price.
 * - Active monthly Clink+: lifetime as an upgrade, plus the given theme.
 * - Active lifetime Clink+: only the given theme.
 * - Everyone else: monthly, lifetime, then the given theme.
 * A theme the user already owns is never offered.
 */
fun paywallOffers(e: Entitlements, themeId: String?, lifetime: Boolean = false): List<String> {
    val theme = themeId?.takeUnless { it in e.ownedThemes }
    return when {
        e.isWinBack -> {
            val packs = if (theme != null) {
                listOf(if (theme in e.picks) Products.packWinBack(theme) else Products.pack(theme))
            } else {
                e.picks.filter { it !in e.ownedThemes }.map(Products::packWinBack)
            }
            listOf(Products.PLUS_MONTHLY_WINBACK, Products.PLUS_LIFETIME) + packs
        }
        e.plus -> listOfNotNull(Products.PLUS_LIFETIME.takeUnless { lifetime }, theme?.let(Products::pack))
        else -> listOfNotNull(Products.PLUS_MONTHLY, Products.PLUS_LIFETIME, theme?.let(Products::pack))
    }
}

/** The entitlement a product grants: `plus` for any Clink+ product, `pack_<id>` for a theme. */
fun entitlementOf(productId: String): String =
    if (productId.startsWith("clink_plus")) EntitlementIds.PLUS else productId.removeSuffix("_winback")

/** The theme id a pack product sells, or null for a Clink+ product. */
fun themeOf(productId: String): String? =
    entitlementOf(productId).takeIf { it.startsWith(EntitlementIds.PACK_PREFIX) }?.removePrefix(EntitlementIds.PACK_PREFIX)
