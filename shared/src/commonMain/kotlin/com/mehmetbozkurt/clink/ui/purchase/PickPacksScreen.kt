package com.mehmetbozkurt.clink.ui.purchase

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.purchase.DeckButton
import com.mehmetbozkurt.clink.purchase.deckButton
import com.mehmetbozkurt.clink.purchase.picksLeft
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.pick_packs_body
import com.mehmetbozkurt.clink.resources.pick_packs_button
import com.mehmetbozkurt.clink.resources.pick_packs_later
import com.mehmetbozkurt.clink.resources.pick_packs_title
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Right after buying Clink+ (spec 2026-12-07-store): the theme decks again, to spend the picks at once so they aren't
 * forgotten. Owned decks show OWNED; nothing is sold here. [onDone] runs after the last pick or on "Later"; the home
 * badge and the store keep reminding about picks left.
 */
@Composable
fun PickPacksScreen(onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val entitlements by container.entitlements.collectAsState()
    val customer by container.billing.customer.collectAsState()
    val library by container.content.library.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(0) }
    // A returning subscriber may have used a pick before; count only what's left when the screen opens.
    val total = remember { entitlements.copy(plus = true).picksLeft.coerceAtLeast(1) }
    val pick = rememberPackPicker(busy = { busy = it }, onPicked = { picked++ })

    // Done once every pick is used; picksLeft follows the picks the server echoes back.
    LaunchedEffect(picked, entitlements.picksLeft) {
        if (picked > 0 && entitlements.picksLeft == 0) onDone()
    }

    ScreenColumn {
        ScreenTitle(pluralStringResource(Res.plurals.pick_packs_title, total, total))
        Text(
            text = pluralStringResource(Res.plurals.pick_packs_body, total, total),
            color = ClinkColors.Muted,
            style = MaterialTheme.typography.bodyLarge,
        )
        ThemeDeckPager(
            themes = library.themes,
            startThemeId = null,
            prices = emptyMap(),
            pricesLoaded = true,
            button = { theme -> deckButton(entitlements, theme.id, customer.lifetime).takeIf { it !is DeckButton.Buy } },
            onBuy = {},
            onPick = pick,
            onPlay = null,
            pickLabel = stringResource(Res.string.pick_packs_button, (total - entitlements.picksLeft + 1).coerceIn(1, total), total),
            enabled = !busy,
            modifier = Modifier.weight(1f, fill = false),
        )
        SecondaryButton(text = stringResource(Res.string.pick_packs_later), onClick = onDone, enabled = !busy, modifier = Modifier.fillMaxWidth())
    }
}
