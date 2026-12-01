package com.mehmetbozkurt.clink.purchase

import com.mehmetbozkurt.clink.account.AuthService
import com.mehmetbozkurt.clink.content.ContentStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

enum class UnlockResult { Unlocked, Pending }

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
    repeat(tries) { attempt ->
        val claims = try {
            auth.refreshClaims()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptySet()
        }
        if (entitlement in claims) {
            content.unlock(packIds)
            return UnlockResult.Unlocked
        }
        if (attempt < tries - 1) delay(waitMillis)
    }
    return UnlockResult.Pending
}
