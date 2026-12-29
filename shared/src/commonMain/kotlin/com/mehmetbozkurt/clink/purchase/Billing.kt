package com.mehmetbozkurt.clink.purchase

import kotlinx.coroutines.flow.StateFlow

/** Store product ids (spec 2026-12-01-clink-plus). Prices always come from the store, never from here. */
object Products {
    const val PLUS_MONTHLY = "clink_plus_monthly"
    const val PLUS_LIFETIME = "clink_plus_lifetime"

    /**
     * App-only id: monthly Clink+ through the Play offer tagged [WINBACK_OFFER_TAG] (spec 2026-12-07-winback-
     * subscription), for players whose Clink+ ran out. The App Store has no such offer and sells the normal price.
     */
    const val PLUS_MONTHLY_WINBACK = "clink_plus_monthly_winback"
    const val WINBACK_OFFER_TAG = "winback"

    fun pack(themeId: String) = "pack_$themeId"
    fun packWinBack(themeId: String) = "pack_${themeId}_winback"
}

/** Entitlement ids, as RevenueCat and the Firestore rules know them. */
object EntitlementIds {
    const val PLUS = "plus"
    const val PACK_PREFIX = "pack_"

    fun pack(themeId: String) = "$PACK_PREFIX$themeId"
}

/**
 * A product as the store sells it; [price] is already formatted in the user's currency. A subscription offer adds its
 * discounted [introPrice] for the first [introCycles] periods.
 */
data class StoreProduct(val id: String, val price: String, val introPrice: String? = null, val introCycles: Int? = null)

/**
 * The user's entitlement ids that are [active] now, and those they had that [expired]. [lifetime] is Clink+ for good.
 * [managementUrl] is where their subscription is managed: the store it was bought in, which can be the other phone's.
 */
data class CustomerInfo(
    val active: Set<String>,
    val expired: Set<String>,
    val lifetime: Boolean = false,
    val managementUrl: String? = null,
) {
    companion object {
        val EMPTY = CustomerInfo(emptySet(), emptySet())
    }
}

enum class PurchaseResult { DONE, CANCELLED, FAILED }

/** The store (RevenueCat on top of Google Play or the App Store). Purchases belong to the Firebase uid passed to [logIn]. */
interface Billing {
    val customer: StateFlow<CustomerInfo>
    suspend fun logIn(uid: String)
    suspend fun logOut()

    /** The products of [ids] the store knows, in the same order; unknown ids are left out. */
    suspend fun products(ids: List<String>): List<StoreProduct>
    suspend fun purchase(productId: String): PurchaseResult

    /** False when the store couldn't be reached. */
    suspend fun restore(): Boolean
}
