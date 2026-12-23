package com.mehmetbozkurt.clink.ui.purchase

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.Deck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.purchase.DeckAccess
import com.mehmetbozkurt.clink.purchase.deckAccess
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.teaser_end_body
import com.mehmetbozkurt.clink.resources.teaser_end_keep
import com.mehmetbozkurt.clink.resources.teaser_end_see
import com.mehmetbozkurt.clink.resources.teaser_end_title
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import org.jetbrains.compose.resources.stringResource

/**
 * In the free Spicy preview (base Spicy without Clink+), offers Clink+ each time one of the game's main [decks] has run
 * through its fixed cards and starts over (spec 2026-12-01-clink-plus). "Keep playing" closes it and the same cards
 * come round again. One-phone games only.
 */
@Composable
fun TeaserEndOffer(choices: List<DeckChoice>, decks: List<Deck>, onSeePlus: () -> Unit) {
    val entitlements by LocalAppContainer.current.entitlements.collectAsState()
    // Only a single base deck can be the preview; a mix needs Clink+ (spec 2026-12-23-deck-mix).
    val single = choices.singleOrNull()
    val teaser = single != null && single.theme == null && deckAccess(single.level, null, entitlements) == DeckAccess.Teaser
    val now = decks.map { it.exhausted }
    // Whether each deck was used up when last seen; one that was and no longer is has just started over.
    var seen by remember { mutableStateOf(now) }
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(now) {
        if (teaser && seen.size == now.size && seen.indices.any { seen[it] && !now[it] }) show = true
        seen = now
    }

    if (show) {
        PosterDialog(
            title = stringResource(Res.string.teaser_end_title),
            body = stringResource(Res.string.teaser_end_body),
            confirmText = stringResource(Res.string.teaser_end_see),
            cancelText = stringResource(Res.string.teaser_end_keep),
            onConfirm = {
                show = false
                onSeePlus()
            },
            onDismiss = { show = false },
        )
    }
}
