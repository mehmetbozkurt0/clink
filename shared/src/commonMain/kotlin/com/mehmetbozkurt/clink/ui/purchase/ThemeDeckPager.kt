package com.mehmetbozkurt.clink.ui.purchase

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.Theme
import com.mehmetbozkurt.clink.purchase.DeckButton
import com.mehmetbozkurt.clink.purchase.picksLeft
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.resources.pick_body
import com.mehmetbozkurt.clink.resources.pick_confirm
import com.mehmetbozkurt.clink.resources.pick_failed
import com.mehmetbozkurt.clink.resources.pick_title
import com.mehmetbozkurt.clink.resources.plus_unavailable
import com.mehmetbozkurt.clink.resources.store_cards
import com.mehmetbozkurt.clink.resources.store_get_it
import com.mehmetbozkurt.clink.resources.store_owned
import com.mehmetbozkurt.clink.resources.store_play_it
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The colours of the two cards behind each deck's top card, by theme position. */
private val DeckColors = listOf(
    ClinkColors.Pink to ClinkColors.Acid,
    ClinkColors.Amber to ClinkColors.Pink,
    ClinkColors.Acid to ClinkColors.Amber,
)

internal fun Map<String, String>.localized(): String = this[Locale.current.language] ?: this["en"] ?: values.firstOrNull().orEmpty()

/**
 * The theme packs as swipeable card decks (spec 2026-12-07-store), shared by the store and the pick screen. Each page
 * is a stack of tilted cards whose top card shows the theme's name and sample line, then "Name · N cards" and the
 * button [button] decides (an owned deck has "Play it" only with [onPlay]). [prices] maps a product id to its store price; a price still loading leaves "Get it" disabled;
 * one the store didn't return once [pricesLoaded] says the store can't be reached.
 */
@Composable
fun ThemeDeckPager(
    themes: List<Theme>,
    startThemeId: String?,
    prices: Map<String, String>,
    pricesLoaded: Boolean,
    button: (Theme) -> DeckButton?,
    onBuy: (String) -> Unit,
    onPick: (Theme) -> Unit,
    onPlay: (() -> Unit)?,
    pickLabel: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (themes.isEmpty()) return
    val start = themes.indexOfFirst { it.id == startThemeId }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { themes.size }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 32.dp),
            pageSpacing = 16.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val theme = themes[page]
            val action = button(theme)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Deck(theme, colors = DeckColors[page % DeckColors.size], owned = action == DeckButton.Owned)
                Text(
                    text = stringResource(Res.string.store_cards, theme.name.localized(), theme.cardCount),
                    color = ClinkColors.Paper,
                    style = MaterialTheme.typography.titleMedium,
                )
                when (action) {
                    is DeckButton.Buy -> {
                        val price = prices[action.productId]
                        if (price == null && pricesLoaded) {
                            Text(stringResource(Res.string.plus_unavailable), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            PrimaryButton(
                                text = stringResource(Res.string.store_get_it, price ?: "…"),
                                enabled = enabled && price != null,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onBuy(action.productId) },
                            )
                        }
                    }
                    DeckButton.Pick -> PrimaryButton(text = pickLabel, enabled = enabled, modifier = Modifier.fillMaxWidth(), onClick = { onPick(theme) })
                    DeckButton.Owned -> if (onPlay != null) {
                        SecondaryButton(
                            text = stringResource(Res.string.store_play_it),
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onPlay,
                        )
                    }
                    null -> Unit
                }
            }
        }
        Row(modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(themes.size) { index ->
                Box(
                    Modifier.size(7.dp).background(
                        if (index == pager.currentPage) ClinkColors.Paper else ClinkColors.Muted.copy(alpha = 0.4f),
                        CircleShape,
                    ),
                )
            }
        }
    }
}

@Composable
private fun Deck(theme: Theme, colors: Pair<Color, Color>, owned: Boolean) {
    val shape = RoundedCornerShape(10.dp)
    Box(modifier = Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Box(Modifier.fillMaxSize().offset(x = (-10).dp).rotate(-8f).background(colors.first, shape).border(2.dp, ClinkColors.Ink, shape))
        Box(Modifier.fillMaxSize().rotate(-3f).background(colors.second, shape).border(2.dp, ClinkColors.Ink, shape))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = 6.dp)
                .rotate(3f)
                .background(ClinkColors.Paper, shape)
                .border(2.dp, ClinkColors.Ink, shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = theme.name.localized().uppercase(),
                    color = ClinkColors.Ink,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                )
                if (owned) {
                    Text(
                        text = stringResource(Res.string.store_owned),
                        color = ClinkColors.Ink,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.background(ClinkColors.Acid, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            val sample = theme.sample.localized()
            if (sample.isNotEmpty()) {
                Text(text = "“$sample”", color = ClinkColors.InkMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * Using a Clink+ pick, with the confirmation (picks are permanent) and the failure notice; the same flow as the level
 * screen. Returns the function that starts it for a theme; [onPicked] runs once its cards are unlocked.
 */
@Composable
internal fun rememberPackPicker(busy: (Boolean) -> Unit, onPicked: (Theme) -> Unit = {}): (Theme) -> Unit {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val entitlements by container.entitlements.collectAsState()
    var asking by remember { mutableStateOf<Theme?>(null) }
    var failed by remember { mutableStateOf(false) }

    asking?.let { theme ->
        PosterDialog(
            title = stringResource(Res.string.pick_title, theme.name.localized()),
            body = stringResource(Res.string.pick_body, entitlements.picksLeft),
            confirmText = stringResource(Res.string.pick_confirm),
            cancelText = stringResource(Res.string.cancel),
            onConfirm = {
                asking = null
                busy(true)
                scope.launch {
                    try {
                        container.picks.add(theme.id)
                        // The rules let a picked theme's cards be read at once; no need to wait for the picks to echo back.
                        container.content.unlock(container.content.themePackIds(theme.id))
                        onPicked(theme)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        busy(false)
                    }
                }
            },
            onDismiss = { asking = null },
        )
    }
    if (failed) {
        PosterDialog(
            title = stringResource(Res.string.pick_failed),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            onConfirm = { failed = false },
            onDismiss = { failed = false },
        )
    }
    return { theme -> asking = theme }
}
