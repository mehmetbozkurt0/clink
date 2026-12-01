package com.mehmetbozkurt.clink.ui.purchase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.purchase.Products
import com.mehmetbozkurt.clink.purchase.PurchaseGate
import com.mehmetbozkurt.clink.purchase.PurchaseResult
import com.mehmetbozkurt.clink.purchase.StoreProduct
import com.mehmetbozkurt.clink.purchase.UnlockResult
import com.mehmetbozkurt.clink.purchase.entitlementOf
import com.mehmetbozkurt.clink.purchase.isWinBack
import com.mehmetbozkurt.clink.purchase.paywallOffers
import com.mehmetbozkurt.clink.purchase.purchaseGate
import com.mehmetbozkurt.clink.purchase.themeOf
import com.mehmetbozkurt.clink.purchase.unlockAfterPurchase
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.resources.plus_benefit_new
import com.mehmetbozkurt.clink.resources.plus_benefit_picks
import com.mehmetbozkurt.clink.resources.plus_benefit_spicy
import com.mehmetbozkurt.clink.resources.plus_best_value
import com.mehmetbozkurt.clink.resources.plus_cancel_monthly
import com.mehmetbozkurt.clink.resources.plus_failed
import com.mehmetbozkurt.clink.resources.plus_lifetime
import com.mehmetbozkurt.clink.resources.plus_loading
import com.mehmetbozkurt.clink.resources.plus_monthly
import com.mehmetbozkurt.clink.resources.plus_pack_only
import com.mehmetbozkurt.clink.resources.plus_pending
import com.mehmetbozkurt.clink.resources.plus_title
import com.mehmetbozkurt.clink.resources.plus_unavailable
import com.mehmetbozkurt.clink.resources.plus_unlocking
import com.mehmetbozkurt.clink.resources.plus_winback
import com.mehmetbozkurt.clink.ui.components.Poster
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.components.TapeLabel
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What the screen tells the user after a purchase attempt. */
private enum class Notice { PENDING, FAILED, CANCEL_MONTHLY }

/**
 * The Clink+ screen (spec 2026-12-01-clink-plus): what Clink+ gives and the products [paywallOffers] picks, with the
 * store's prices. [themeId] is the locked theme it was opened from, if any. A guest or signed-out user goes to
 * [onSignIn] first. After a purchase the cards are unlocked at once when the rights arrive in time ([onDone]).
 */
@Composable
fun PaywallScreen(themeId: String?, onSignIn: () -> Unit, onDone: () -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val user by container.auth.user.collectAsState()
    val entitlements by container.entitlements.collectAsState()
    val customer by container.billing.customer.collectAsState()
    val library by container.content.library.collectAsState()

    val offers = paywallOffers(entitlements, themeId, customer.lifetime)
    var products by remember { mutableStateOf<List<StoreProduct>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Notice?>(null) }

    LaunchedEffect(offers) {
        products = try {
            container.billing.products(offers)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun buy(productId: String) {
        if (busy) return
        if (purchaseGate(user) == PurchaseGate.SignIn) return onSignIn()
        busy = true
        val wasMonthly = entitlements.plus && !customer.lifetime
        scope.launch {
            try {
                when (container.billing.purchase(productId)) {
                    PurchaseResult.DONE -> {
                        val theme = themeOf(productId)
                        val packIds = theme?.let(container.content::themePackIds) ?: container.content.plusPackIds()
                        val result = unlockAfterPurchase(container.auth, entitlementOf(productId), container.content, packIds)
                        notice = when {
                            result == UnlockResult.Pending -> Notice.PENDING
                            wasMonthly && productId.startsWith(Products.PLUS_LIFETIME) -> Notice.CANCEL_MONTHLY
                            else -> null
                        }
                        if (notice == null) onDone()
                    }
                    PurchaseResult.CANCELLED -> Unit
                    PurchaseResult.FAILED -> notice = Notice.FAILED
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notice = Notice.FAILED
            } finally {
                busy = false
            }
        }
    }

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
        ScreenTitle(stringResource(Res.string.plus_title))
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (entitlements.isWinBack) TapeLabel(stringResource(Res.string.plus_winback))
            if (offers.any { it.startsWith("clink_plus") }) {
                Poster(modifier = Modifier.fillMaxWidth(), rotation = -1f) {
                    listOf(Res.string.plus_benefit_spicy, Res.string.plus_benefit_picks, Res.string.plus_benefit_new).forEach {
                        Text(
                            text = "✓  " + stringResource(it),
                            color = ClinkColors.Ink,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
            val loaded = products
            when {
                loaded == null -> Muted(stringResource(Res.string.plus_loading))
                loaded.isEmpty() -> Muted(stringResource(Res.string.plus_unavailable))
                else -> loaded.forEach { product ->
                    val themeName = themeOf(product.id)?.let { id -> library.themes.firstOrNull { it.id == id } }?.name
                        ?.let { it[Locale.current.language] ?: it["en"] ?: it.values.firstOrNull() }
                    val text = when {
                        product.id == Products.PLUS_MONTHLY -> stringResource(Res.string.plus_monthly, product.price)
                        product.id.startsWith(Products.PLUS_LIFETIME) -> stringResource(Res.string.plus_lifetime, product.price)
                        else -> stringResource(Res.string.plus_pack_only, themeName ?: themeOf(product.id).orEmpty(), product.price)
                    }
                    if (product.id.startsWith(Products.PLUS_LIFETIME)) {
                        TapeLabel(stringResource(Res.string.plus_best_value))
                        PrimaryButton(text = text, enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { buy(product.id) })
                    } else {
                        SecondaryButton(text = text, enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { buy(product.id) })
                    }
                }
            }
            if (busy) Muted(stringResource(Res.string.plus_unlocking))
        }
    }

    notice?.let { shown ->
        PosterDialog(
            title = stringResource(
                when (shown) {
                    Notice.PENDING -> Res.string.plus_pending
                    Notice.FAILED -> Res.string.plus_failed
                    Notice.CANCEL_MONTHLY -> Res.string.plus_cancel_monthly
                },
            ),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            onConfirm = {
                notice = null
                if (shown != Notice.FAILED) onDone()
            },
            onDismiss = {
                notice = null
                if (shown != Notice.FAILED) onDone()
            },
        )
    }
}

@Composable
private fun Muted(text: String) = Text(text = text, color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
