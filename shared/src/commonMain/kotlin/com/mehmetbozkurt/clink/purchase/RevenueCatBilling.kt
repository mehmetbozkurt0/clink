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
import com.revenuecat.purchases.kmp.models.SubscriptionOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.revenuecat.purchases.kmp.models.CustomerInfo as RcCustomerInfo
import com.revenuecat.purchases.kmp.models.StoreProduct as RcStoreProduct

/**
 * Google Play or the App Store through RevenueCat. The RevenueCat user is the Firebase uid ([logIn]); RevenueCat's Firebase extension
 * copies the active entitlements into that user's ID token, where the Firestore rules read them.
 */
class RevenueCatBilling(apiKey: String) : Billing {
    private val purchases: Purchases
    private val _customer = MutableStateFlow(CustomerInfo.EMPTY)
    override val customer: StateFlow<CustomerInfo> = _customer.asStateFlow()

    /** Products already fetched, by our product id, so a purchase doesn't ask the store again. */
    private val known = mutableMapOf<String, RcStoreProduct>()

    /** The subscription option each subscription id buys: the base plan, or the tagged win-back offer. */
    private val options = mutableMapOf<String, SubscriptionOption>()

    init {
        if (!Purchases.isConfigured) Purchases.configure(PurchasesConfiguration(apiKey))
        purchases = Purchases.sharedInstance
        purchases.delegate = object : PurchasesDelegate {
            override fun onCustomerInfoUpdated(customerInfo: RcCustomerInfo) {
                // Without a signed-in user RevenueCat makes one up and gives it what this phone's store account bought.
                // The server unlocks nothing for that user, so the app must not show it as bought either.
                if (!purchases.isAnonymous) _customer.value = customerInfo.toCustomerInfo()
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
        val storeIds = ids.map { if (it == Products.PLUS_MONTHLY_WINBACK) Products.PLUS_MONTHLY else it }.distinct()
        val found = try {
            purchases.awaitGetProducts(storeIds)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return emptyList()
        }
        return ids.mapNotNull { id ->
            val storeId = if (id == Products.PLUS_MONTHLY_WINBACK) Products.PLUS_MONTHLY else id
            // Google subscriptions come back as "<productId>:<basePlanId>".
            val product = found.firstOrNull { it.id == storeId || it.id.startsWith("$storeId:") } ?: return@mapNotNull null
            known[id] = product
            // One-time products, and everything in the App Store, have no options: they sell at their one price.
            val subscription = product.subscriptionOptions ?: return@mapNotNull StoreProduct(id, product.price.formatted)
            // Plain monthly always buys the base plan, so no offer reaches players it isn't meant for. Without the
            // win-back offer in Play, the win-back id falls back to the base plan too (spec 2026-12-07-winback).
            val winBack = subscription.withTag(Products.WINBACK_OFFER_TAG).firstOrNull().takeIf { id == Products.PLUS_MONTHLY_WINBACK }
            val option = winBack ?: subscription.basePlan
            if (option != null) options[id] = option
            val intro = winBack?.pricingPhases?.firstOrNull { it.offerPaymentMode != null }
            StoreProduct(id, product.price.formatted, intro?.price?.formatted, intro?.billingCycleCount)
        }
    }

    override suspend fun purchase(productId: String): PurchaseResult {
        val product = known[productId] ?: run {
            products(listOf(productId))
            known[productId]
        } ?: return PurchaseResult.FAILED
        return try {
            val option = options[productId]
            val bought = if (option != null) purchases.awaitPurchase(option) else purchases.awaitPurchase(product)
            _customer.value = bought.customerInfo.toCustomerInfo()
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
        managementUrl = managementUrlString,
    )
}
