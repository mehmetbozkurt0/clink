package com.mehmetbozkurt.clink.purchase

import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.PurchasesConfiguration
import com.revenuecat.purchases.kmp.PurchasesDelegate
import com.revenuecat.purchases.kmp.ktx.awaitCustomerInfo
import com.revenuecat.purchases.kmp.ktx.awaitGetProducts
import com.revenuecat.purchases.kmp.ktx.awaitLogIn
import com.revenuecat.purchases.kmp.ktx.awaitLogOut
import com.revenuecat.purchases.kmp.ktx.awaitPurchase
import com.revenuecat.purchases.kmp.ktx.awaitRestore
import com.revenuecat.purchases.kmp.models.PurchasesError
import com.revenuecat.purchases.kmp.models.PurchasesTransactionException
import com.revenuecat.purchases.kmp.models.StoreTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.revenuecat.purchases.kmp.models.CustomerInfo as RcCustomerInfo
import com.revenuecat.purchases.kmp.models.StoreProduct as RcStoreProduct

/**
 * Google Play through RevenueCat. The RevenueCat user is the Firebase uid ([logIn]); RevenueCat's Firebase extension
 * copies the active entitlements into that user's ID token, where the Firestore rules read them.
 */
class RevenueCatBilling(apiKey: String) : Billing {
    private val purchases: Purchases
    private val _customer = MutableStateFlow(CustomerInfo.EMPTY)
    override val customer: StateFlow<CustomerInfo> = _customer.asStateFlow()

    /** Products already fetched, by our product id, so a purchase doesn't ask the store again. */
    private val known = mutableMapOf<String, RcStoreProduct>()

    init {
        if (!Purchases.isConfigured) Purchases.configure(PurchasesConfiguration(apiKey))
        purchases = Purchases.sharedInstance
        purchases.delegate = object : PurchasesDelegate {
            override fun onCustomerInfoUpdated(customerInfo: RcCustomerInfo) {
                _customer.value = customerInfo.toCustomerInfo()
            }

            override fun onPurchasePromoProduct(
                product: RcStoreProduct,
                startPurchase: (onError: (PurchasesError, Boolean) -> Unit, onSuccess: (StoreTransaction, RcCustomerInfo) -> Unit) -> Unit,
            ) = Unit
        }
    }

    override suspend fun logIn(uid: String) {
        if (purchases.appUserID == uid) {
            _customer.value = purchases.awaitCustomerInfo().toCustomerInfo()
            return
        }
        _customer.value = purchases.awaitLogIn(uid).customerInfo.toCustomerInfo()
    }

    override suspend fun logOut() {
        // RevenueCat refuses to log out a user it made up itself; then there is nobody to log out.
        if (!purchases.isAnonymous) purchases.awaitLogOut()
        _customer.value = CustomerInfo.EMPTY
    }

    override suspend fun products(ids: List<String>): List<StoreProduct> {
        val found = try {
            purchases.awaitGetProducts(ids)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return emptyList()
        }
        return ids.mapNotNull { id ->
            // Google subscriptions come back as "<productId>:<basePlanId>".
            val product = found.firstOrNull { it.id == id || it.id.startsWith("$id:") } ?: return@mapNotNull null
            known[id] = product
            StoreProduct(id, product.price.formatted)
        }
    }

    override suspend fun purchase(productId: String): PurchaseResult {
        val product = known[productId] ?: run {
            products(listOf(productId))
            known[productId]
        } ?: return PurchaseResult.FAILED
        return try {
            _customer.value = purchases.awaitPurchase(product).customerInfo.toCustomerInfo()
            PurchaseResult.DONE
        } catch (e: CancellationException) {
            throw e
        } catch (e: PurchasesTransactionException) {
            if (e.userCancelled) PurchaseResult.CANCELLED else PurchaseResult.FAILED
        } catch (_: Exception) {
            PurchaseResult.FAILED
        }
    }

    override suspend fun restore(): Boolean = try {
        _customer.value = purchases.awaitRestore().toCustomerInfo()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
}

/** Clink+ that never expires is the lifetime purchase; the monthly plan always has an expiry date. */
private fun RcCustomerInfo.toCustomerInfo(): CustomerInfo {
    val active = entitlements.active.keys
    return CustomerInfo(
        active = active,
        expired = entitlements.all.keys - active,
        lifetime = entitlements.active[EntitlementIds.PLUS]?.let { it.expirationDateMillis == null } ?: false,
    )
}
