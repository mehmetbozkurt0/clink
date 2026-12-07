package com.mehmetbozkurt.clink.purchase

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An in-memory store until the app is on Google Play's internal track (plan 2026-12-01-clink-plus, Task 11). Buying
 * succeeds at once and grants the entitlement on this phone only. The Firestore rules still see no claims, so paid
 * cards stay locked; the screens around purchases can be built and tried with it.
 */
class FakeBilling(private val initial: CustomerInfo = CustomerInfo.EMPTY) : Billing {
    private val _customer = MutableStateFlow(initial)
    override val customer: StateFlow<CustomerInfo> = _customer.asStateFlow()

    override suspend fun logIn(uid: String) = Unit

    /** Back to what it started with: nothing, or everything in the unlocked build. */
    override suspend fun logOut() {
        _customer.value = initial
    }

    override suspend fun products(ids: List<String>): List<StoreProduct> = ids.map {
        if (it == Products.PLUS_MONTHLY_WINBACK) StoreProduct(it, samplePrice(Products.PLUS_MONTHLY), "₺19,99", 2) else StoreProduct(it, samplePrice(it))
    }

    override suspend fun purchase(productId: String): PurchaseResult {
        val entitlement = entitlementOf(productId)
        _customer.value = _customer.value.let {
            it.copy(
                active = it.active + entitlement,
                expired = it.expired - entitlement,
                lifetime = it.lifetime || productId.startsWith(Products.PLUS_LIFETIME),
            )
        }
        return PurchaseResult.DONE
    }

    override suspend fun restore(): Boolean = true

    private fun samplePrice(id: String): String = when {
        id == Products.PLUS_MONTHLY -> "₺79,99"
        id == Products.PLUS_LIFETIME -> "₺229,99"
        id.endsWith("_winback") -> "₺29,99"
        else -> "₺49,99"
    }
}
