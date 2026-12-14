package com.mehmetbozkurt.clink.purchase

import com.mehmetbozkurt.clink.account.AuthService
import com.mehmetbozkurt.clink.content.ContentStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

enum class UnlockResult { Unlocked, Pending }

enum class RestoreResult { Restored, Pending, Failed }

/**
 * After a purchase: the RevenueCat extension adds [entitlement] to the user's Firebase claims shortly after, not at
 * once. Refreshes the ID token until the claim is there, then downloads [packIds] so the user can play right away.
 * [UnlockResult.Pending] means the claim didn't arrive in time; the cards come on a later start.
 */
suspend fun unlockAfterPurchase(
    auth: AuthService,
    entitlement: String,
    content: ContentStore,
    packIds: List<String>,
    tries: Int = 6,
    waitMillis: Long = 1_500,
): UnlockResult {
    if (!awaitClaims(auth, setOf(entitlement), tries, waitMillis)) return UnlockResult.Pending
    content.unlock(packIds)
    return UnlockResult.Unlocked
}

/**
 * Restores the purchases, then, as after a purchase, waits until the user's Firebase claims hold all of them and
 * downloads the cards still missing. Without it the server refuses the cards until the old ID token runs out (up to
 * an hour). [RestoreResult.Pending] means the store knows the purchases but the server doesn't yet.
 */
suspend fun restorePurchases(
    billing: Billing,
    auth: AuthService,
    content: ContentStore,
    tries: Int = 6,
    waitMillis: Long = 1_500,
): RestoreResult {
    if (!billing.restore()) return RestoreResult.Failed
    val active = billing.customer.value.active
    if (active.isEmpty()) return RestoreResult.Restored
    if (!awaitClaims(auth, active, tries, waitMillis)) return RestoreResult.Pending
    content.unlockMissing()
    return RestoreResult.Restored
}

/** Refreshes the ID token until it holds all of [entitlements]; false when they don't arrive in [tries]. */
private suspend fun awaitClaims(auth: AuthService, entitlements: Set<String>, tries: Int, waitMillis: Long): Boolean {
    repeat(tries) { attempt ->
        val claims = try {
            auth.refreshClaims()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptySet()
        }
        if (claims.containsAll(entitlements)) return true
        if (attempt < tries - 1) delay(waitMillis)
    }
    return false
}
