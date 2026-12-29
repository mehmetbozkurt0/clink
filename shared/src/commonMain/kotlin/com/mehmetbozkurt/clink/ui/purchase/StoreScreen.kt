package com.mehmetbozkurt.clink.ui.purchase

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.purchase.DeckButton
import com.mehmetbozkurt.clink.purchase.PLUS_PICKS
import com.mehmetbozkurt.clink.purchase.Products
import com.mehmetbozkurt.clink.purchase.PurchaseGate
import com.mehmetbozkurt.clink.purchase.PurchaseResult
import com.mehmetbozkurt.clink.purchase.StoreProduct
import com.mehmetbozkurt.clink.purchase.UnlockResult
import com.mehmetbozkurt.clink.purchase.canPick
import com.mehmetbozkurt.clink.purchase.deckButton
import com.mehmetbozkurt.clink.purchase.entitlementOf
import com.mehmetbozkurt.clink.purchase.isWinBack
import com.mehmetbozkurt.clink.purchase.opensPickScreen
import com.mehmetbozkurt.clink.purchase.paywallOffers
import com.mehmetbozkurt.clink.purchase.picksLeft
import com.mehmetbozkurt.clink.purchase.purchaseGate
import com.mehmetbozkurt.clink.purchase.themeOf
import com.mehmetbozkurt.clink.purchase.RestoreResult
import com.mehmetbozkurt.clink.purchase.StoreFront
import com.mehmetbozkurt.clink.purchase.restorePurchases
import com.mehmetbozkurt.clink.purchase.unlockAfterPurchase
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.resources.plus_benefit_hide
import com.mehmetbozkurt.clink.resources.plus_benefit_decks
import com.mehmetbozkurt.clink.resources.plus_benefit_mix
import com.mehmetbozkurt.clink.resources.plus_benefit_new
import com.mehmetbozkurt.clink.resources.plus_benefit_night
import com.mehmetbozkurt.clink.resources.plus_benefit_spicy
import com.mehmetbozkurt.clink.resources.plus_best_value
import com.mehmetbozkurt.clink.resources.plus_gift_monthly_note
import com.mehmetbozkurt.clink.resources.plus_gift_row
import com.mehmetbozkurt.clink.resources.plus_gift_slot
import com.mehmetbozkurt.clink.resources.restore_hint
import com.mehmetbozkurt.clink.resources.unlock_body
import com.mehmetbozkurt.clink.resources.unlock_title
import com.mehmetbozkurt.clink.resources.unlock_title_pack
import com.mehmetbozkurt.clink.resources.plus_cancel_monthly
import com.mehmetbozkurt.clink.resources.plus_cancel_monthly_ios
import com.mehmetbozkurt.clink.resources.plus_renews_ios
import com.mehmetbozkurt.clink.resources.privacy_link
import com.mehmetbozkurt.clink.resources.terms_link
import com.mehmetbozkurt.clink.resources.plus_failed
import com.mehmetbozkurt.clink.resources.plus_lifetime
import com.mehmetbozkurt.clink.resources.plus_loading
import com.mehmetbozkurt.clink.resources.plus_monthly
import com.mehmetbozkurt.clink.resources.plus_monthly_winback
import com.mehmetbozkurt.clink.resources.plus_pending
import com.mehmetbozkurt.clink.resources.plus_title
import com.mehmetbozkurt.clink.resources.plus_unavailable
import com.mehmetbozkurt.clink.resources.plus_winback
import com.mehmetbozkurt.clink.resources.settings_restore
import com.mehmetbozkurt.clink.resources.settings_restore_done
import com.mehmetbozkurt.clink.resources.settings_restore_failed
import com.mehmetbozkurt.clink.resources.settings_restore_pending
import com.mehmetbozkurt.clink.resources.store_picks_left
import com.mehmetbozkurt.clink.resources.store_pick_free
import com.mehmetbozkurt.clink.resources.store_plus_active
import com.mehmetbozkurt.clink.resources.store_plus_lifetime
import com.mehmetbozkurt.clink.resources.store_plus_monthly
import com.mehmetbozkurt.clink.resources.store_theme_packs
import com.mehmetbozkurt.clink.resources.store_title
import com.mehmetbozkurt.clink.resources.store_upgrade_lifetime
import com.mehmetbozkurt.clink.ui.components.PRIVACY_URL
import com.mehmetbozkurt.clink.ui.components.PageLink
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.components.TERMS_URL
import com.mehmetbozkurt.clink.ui.components.TapeLabel
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the screen tells the user after a purchase or restore. */
private enum class Notice { PENDING, FAILED, CANCEL_MONTHLY, RESTORED, RESTORE_PENDING, RESTORE_FAILED }

/**
 * The store (spec 2026-12-07-store): the Clink+ box on top and every theme pack as a swipeable deck below. Which
 * products are offered stays [paywallOffers]; prices come from the store. [themeId] is the locked theme it was opened
 * from, whose deck shows first. A guest or signed-out user goes to [onSignIn] before buying. Buying Clink+ goes on
 * to [onPickPacks] when [opensPickScreen] says so; any other purchase stays here and shows its new state.
 */
@Composable
fun StoreScreen(
    themeId: String?,
    onSignIn: () -> Unit,
    onPickPacks: () -> Unit,
    onPlay: () -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val user by container.auth.user.collectAsState()
    val entitlements by container.entitlements.collectAsState()
    val customer by container.billing.customer.collectAsState()
    val library by container.content.library.collectAsState()

    val plusOffers = paywallOffers(entitlements, null, customer.lifetime).filter { it.startsWith("clink_plus") }
    val buttons = library.themes.associate { it.id to deckButton(entitlements, it.id, customer.lifetime) }
    val productIds = plusOffers + buttons.values.filterIsInstance<DeckButton.Buy>().map { it.productId }
    var products by remember { mutableStateOf<Map<String, StoreProduct>?>(null) }
    val prices = products?.mapValues { it.value.price }
    var busy by remember { mutableStateOf(false) }
    // The product being unlocked right after the store said it was bought: a full-screen wait (spec 2026-12-10-store-clarity).
    var unlocking by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<Notice?>(null) }

    // Opening the store marks its themes as seen, which clears home's store dot for them.
    LaunchedEffect(library.themes) {
        val ids = library.themes.map { it.id }.toSet()
        if (!container.prefs.prefs.value.storeSeenThemes.containsAll(ids)) {
            container.prefs.update { it.copy(storeSeenThemes = it.storeSeenThemes + ids) }
        }
    }

    LaunchedEffect(productIds) {
        products = try {
            container.billing.products(productIds).associateBy { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun buy(productId: String) {
        if (busy) return
        if (purchaseGate(user) == PurchaseGate.SignIn) return onSignIn()
        busy = true
        val hadPlusBefore = entitlements.plus
        val wasMonthly = entitlements.plus && !customer.lifetime
        scope.launch {
            try {
                when (container.billing.purchase(productId)) {
                    PurchaseResult.DONE -> {
                        unlocking = productId
                        val theme = themeOf(productId)
                        val packIds = theme?.let(container.content::themePackIds) ?: container.content.plusPackIds()
                        val result = unlockAfterPurchase(container.auth, entitlementOf(productId), container.content, packIds)
                        notice = when {
                            result == UnlockResult.Pending -> Notice.PENDING
                            wasMonthly && productId.startsWith(Products.PLUS_LIFETIME) -> Notice.CANCEL_MONTHLY
                            else -> null
                        }
                        if (opensPickScreen(productId, hadPlusBefore, result, container.entitlements.value, library.themes.map { it.id })) onPickPacks()
                    }
                    PurchaseResult.CANCELLED -> Unit
                    PurchaseResult.FAILED -> notice = Notice.FAILED
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notice = Notice.FAILED
            } finally {
                unlocking = null
                busy = false
            }
        }
    }

    val pick = rememberPackPicker(busy = { busy = it })

    Box(Modifier.fillMaxSize()) {
    ScreenColumn {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
            ScreenTitle(stringResource(Res.string.store_title))
            PlusBox(
                plus = entitlements.plus,
                lifetime = customer.lifetime,
                winBack = entitlements.isWinBack,
                picksLeft = if (library.themes.any { entitlements.canPick(it.id) }) entitlements.picksLeft else 0,
                // Only live gift packs: one bought later no longer counts (as in picksLeft). A name not loaded yet is
                // blank, so the slot still shows as used.
                giftNames = entitlements.picks.filter { it !in entitlements.ownedThemes }.map { id ->
                    library.themes.firstOrNull { it.id == id }?.name?.localized().orEmpty()
                },
                offers = plusOffers,
                products = products,
                enabled = !busy,
                onBuy = ::buy,
            )
            if (library.themes.isNotEmpty()) {
                TapeLabel(stringResource(Res.string.store_theme_packs))
                ThemeDeckPager(
                    themes = library.themes,
                    startThemeId = themeId,
                    prices = prices.orEmpty(),
                    pricesLoaded = prices != null,
                    button = { buttons[it.id] },
                    onBuy = ::buy,
                    onPick = pick,
                    onPlay = onPlay,
                    pickLabel = stringResource(Res.string.store_pick_free, entitlements.picksLeft),
                    enabled = !busy,
                )
            }
            RestoreRow(enabled = !busy) {
                // A guest's restore would move the purchases to a user the server unlocks nothing for.
                if (purchaseGate(user) == PurchaseGate.SignIn) return@RestoreRow onSignIn()
                busy = true
                scope.launch {
                    try {
                        notice = when (restorePurchases(container.billing, container.auth, container.content)) {
                            RestoreResult.Restored -> Notice.RESTORED
                            RestoreResult.Pending -> Notice.RESTORE_PENDING
                            RestoreResult.Failed -> Notice.RESTORE_FAILED
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        notice = Notice.RESTORE_FAILED
                    } finally {
                        busy = false
                    }
                }
            }
            if (container.storeFront == StoreFront.APP_STORE) AppStoreNote()
        }
    }
    unlocking?.let { UnlockingOverlay(plus = it.startsWith("clink_plus")) }
    }

    notice?.let { shown ->
        PosterDialog(
            title = stringResource(
                when (shown) {
                    Notice.PENDING -> Res.string.plus_pending
                    Notice.FAILED -> Res.string.plus_failed
                    Notice.CANCEL_MONTHLY -> when (container.storeFront) {
                        StoreFront.GOOGLE_PLAY -> Res.string.plus_cancel_monthly
                        StoreFront.APP_STORE -> Res.string.plus_cancel_monthly_ios
                    }
                    Notice.RESTORED -> Res.string.settings_restore_done
                    Notice.RESTORE_PENDING -> Res.string.settings_restore_pending
                    Notice.RESTORE_FAILED -> Res.string.settings_restore_failed
                },
            ),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            onConfirm = { notice = null },
            onDismiss = { notice = null },
        )
    }
}

/** The Clink+ box: what it gives and its prices, or, for an owner, what they have and their picks. */
@Composable
private fun PlusBox(
    plus: Boolean,
    lifetime: Boolean,
    winBack: Boolean,
    picksLeft: Int,
    giftNames: List<String>,
    offers: List<String>,
    products: Map<String, StoreProduct>?,
    enabled: Boolean,
    onBuy: (String) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val accent = if (plus) ClinkColors.Gold else ClinkColors.Acid
    Column(
        modifier = Modifier.fillMaxWidth().background(ClinkColors.Ink, shape).border(2.dp, accent, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(if (plus) Res.string.store_plus_active else Res.string.plus_title).uppercase(),
            color = accent,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
        )
        if (plus) {
            Text(stringResource(if (lifetime) Res.string.store_plus_lifetime else Res.string.store_plus_monthly), color = ClinkColors.Paper)
            when {
                picksLeft > 0 -> Text(
                    pluralStringResource(Res.plurals.store_picks_left, picksLeft, picksLeft),
                    color = ClinkColors.Acid,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
            GiftSlots(giftNames)
        } else {
            // Before buying (or after Clink+ ran out) the slots are always empty: gifts are chosen after getting Clink+.
            if (winBack) TapeLabel(stringResource(Res.string.plus_winback))
            listOf(
                Res.string.plus_benefit_spicy,
                Res.string.plus_benefit_decks,
                Res.string.plus_benefit_mix,
                Res.string.plus_benefit_hide,
                Res.string.plus_benefit_night,
                Res.string.plus_benefit_new,
            ).forEach {
                Text(text = "✓  " + stringResource(it), color = ClinkColors.Paper, style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                text = "🎁  " + stringResource(Res.string.plus_gift_row),
                color = ClinkColors.Gold,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
            GiftSlots(emptyList())
        }
        when {
            offers.isEmpty() -> Unit
            products == null -> Muted(stringResource(Res.string.plus_loading))
            offers.none { it in products } -> Muted(stringResource(Res.string.plus_unavailable))
            offers.first() == Products.PLUS_MONTHLY_WINBACK -> {
                // Win-back: the discounted monthly first and loudest, lifetime at its normal price second.
                products[Products.PLUS_MONTHLY_WINBACK]?.let { monthly ->
                    val intro = monthly.introPrice
                    val cycles = monthly.introCycles
                    PrimaryButton(
                        text = if (intro != null && cycles != null) {
                            pluralStringResource(Res.plurals.plus_monthly_winback, cycles, intro, cycles, monthly.price)
                        } else {
                            stringResource(Res.string.plus_monthly, monthly.price)
                        },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onBuy(monthly.id) },
                    )
                }
                products[Products.PLUS_LIFETIME]?.let { lifetime ->
                    SecondaryButton(
                        text = stringResource(Res.string.plus_lifetime, lifetime.price),
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onBuy(lifetime.id) },
                    )
                }
            }
            else -> {
                // Lifetime first and loudest, monthly second (spec: primary lifetime, secondary monthly).
                offers.sortedBy { if (it.startsWith(Products.PLUS_LIFETIME)) 0 else 1 }.forEach { id ->
                    val price = products[id]?.price ?: return@forEach
                    if (id.startsWith(Products.PLUS_LIFETIME)) {
                        val text = if (plus) {
                            stringResource(Res.string.store_upgrade_lifetime, price)
                        } else {
                            stringResource(Res.string.plus_lifetime, price)
                        }
                        if (plus) {
                            SecondaryButton(text = text, enabled = enabled, modifier = Modifier.fillMaxWidth(), onClick = { onBuy(id) })
                        } else {
                            TapeLabel(stringResource(Res.string.plus_best_value))
                            PrimaryButton(text = text, enabled = enabled, modifier = Modifier.fillMaxWidth(), onClick = { onBuy(id) })
                        }
                    } else {
                        SecondaryButton(
                            text = stringResource(Res.string.plus_monthly, price),
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onBuy(id) },
                        )
                    }
                }
            }
        }
        if (!plus && products != null && offers.any { it.startsWith(Products.PLUS_MONTHLY) && it in products }) {
            Muted(stringResource(Res.string.plus_gift_monthly_note))
        }
    }
}

/** What Apple wants next to a subscription: that it renews, and links to the terms and the privacy page. */
@Composable
private fun AppStoreNote() {
    Column {
        Muted(stringResource(Res.string.plus_renews_ios))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            PageLink(stringResource(Res.string.terms_link), TERMS_URL, ClinkColors.Paper)
            PageLink(stringResource(Res.string.privacy_link), PRIVACY_URL, ClinkColors.Paper)
        }
    }
}

/** Clink+'s gift packs (code: picks) as [PLUS_PICKS] slots: the chosen pack's name, or "Gift N" while still open. */
@Composable
private fun GiftSlots(names: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(PLUS_PICKS) { index ->
            val name = names.getOrNull(index)
            val shape = RoundedCornerShape(8.dp)
            Text(
                text = name?.let { "✓ $it".trimEnd() } ?: ("🎁 " + stringResource(Res.string.plus_gift_slot, index + 1)),
                color = if (name != null) ClinkColors.Ink else ClinkColors.Gold,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (name != null) {
                            Modifier.background(ClinkColors.Gold, shape)
                        } else {
                            Modifier.drawBehind {
                                drawRoundRect(
                                    color = ClinkColors.Gold,
                                    cornerRadius = CornerRadius(8.dp.toPx()),
                                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                                )
                            }
                        },
                    )
                    .padding(vertical = 10.dp, horizontal = 6.dp),
            )
        }
    }
}

/** "Restore purchases" as a raised row that says what it's for; the store and Settings both show it. */
@Composable
internal fun RestoreRow(enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ClinkColors.WallRaised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.settings_restore),
                color = ClinkColors.Paper,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(text = "↻", color = ClinkColors.Acid, style = MaterialTheme.typography.titleMedium)
        }
        Text(text = stringResource(Res.string.restore_hint), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Covers the store while a purchase the store confirmed is being unlocked, so it doesn't look stuck or failed. */
@Composable
private fun UnlockingOverlay(plus: Boolean) {
    // Back would leave the store and cancel the unlock, so the gift-pack screen would never open: it waits instead.
    NavigationBackHandler(state = rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = {})
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClinkColors.Wall.copy(alpha = 0.96f))
            // Swallows taps so nothing behind it can be pressed.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        CircularProgressIndicator(color = ClinkColors.Acid, trackColor = ClinkColors.WallRaised, modifier = Modifier.size(52.dp))
        Text(
            text = stringResource(if (plus) Res.string.unlock_title else Res.string.unlock_title_pack),
            color = ClinkColors.Acid,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.unlock_body),
            color = ClinkColors.Paper,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
    }
}

@Composable
private fun Muted(text: String) = Text(text = text, color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
