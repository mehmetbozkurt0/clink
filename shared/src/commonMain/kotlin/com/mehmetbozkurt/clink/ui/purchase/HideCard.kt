package com.mehmetbozkurt.clink.ui.purchase

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.purchase.canHide
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.hide_card_body
import com.mehmetbozkurt.clink.resources.hide_card_confirm
import com.mehmetbozkurt.clink.resources.hide_card_offer_body
import com.mehmetbozkurt.clink.resources.hide_card_offer_title
import com.mehmetbozkurt.clink.resources.hide_card_title
import com.mehmetbozkurt.clink.resources.teaser_end_keep
import com.mehmetbozkurt.clink.resources.teaser_end_see
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * What a card's hide button does (spec 2026-12-23-hide-card): asks first, then saves the card as hidden and calls
 * [onHide] to take it out of the running game. Without Clink+ it offers the store instead.
 */
@Composable
fun rememberHideCard(onSeePlus: () -> Unit, onHide: (String) -> Unit): (String) -> Unit {
    val container = LocalAppContainer.current
    val entitlements by container.entitlements.collectAsState()
    val scope = rememberCoroutineScope()
    var asked by remember { mutableStateOf<String?>(null) }

    asked?.let { cardId ->
        if (entitlements.canHide) {
            PosterDialog(
                title = stringResource(Res.string.hide_card_title),
                body = stringResource(Res.string.hide_card_body),
                confirmText = stringResource(Res.string.hide_card_confirm),
                cancelText = stringResource(Res.string.cancel),
                onConfirm = {
                    asked = null
                    scope.launch { container.prefs.update { it.copy(hiddenCards = it.hiddenCards + cardId) } }
                    onHide(cardId)
                },
                onDismiss = { asked = null },
            )
        } else {
            PosterDialog(
                title = stringResource(Res.string.hide_card_offer_title),
                body = stringResource(Res.string.hide_card_offer_body),
                confirmText = stringResource(Res.string.teaser_end_see),
                cancelText = stringResource(Res.string.teaser_end_keep),
                onConfirm = {
                    asked = null
                    onSeePlus()
                },
                onDismiss = { asked = null },
            )
        }
    }
    return { asked = it }
}
