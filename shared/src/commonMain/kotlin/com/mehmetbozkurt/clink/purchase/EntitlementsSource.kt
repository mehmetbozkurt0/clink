package com.mehmetbozkurt.clink.purchase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The user's [Entitlements], live: Clink+ and bought themes from the store, picks from Firestore. When a picked theme
 * was bought on its own since, the pick is removed so it can be used again (Mehmet, 2026-12-01).
 */
class EntitlementsSource(billing: Billing, private val picks: PicksRepository, scope: CoroutineScope) {

    val entitlements: StateFlow<Entitlements> = combine(billing.customer, picks.picks, ::entitlementsOf)
        .stateIn(scope, SharingStarted.Eagerly, entitlementsOf(billing.customer.value, picks.picks.value))

    init {
        scope.launch {
            entitlements.collect { e ->
                val freed = e.freedPicks
                if (freed.isNotEmpty()) {
                    try {
                        picks.clearFreed(freed)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Tried again on the next change; until then the freed pick simply doesn't count.
                    }
                }
            }
        }
    }

    companion object {
        fun entitlementsOf(customer: CustomerInfo, picks: List<String>) = Entitlements(
            plus = EntitlementIds.PLUS in customer.active,
            plusExpired = EntitlementIds.PLUS in customer.expired,
            ownedThemes = customer.active.filter { it.startsWith(EntitlementIds.PACK_PREFIX) }
                .map { it.removePrefix(EntitlementIds.PACK_PREFIX) }.toSet(),
            picks = picks,
        )
    }
}
