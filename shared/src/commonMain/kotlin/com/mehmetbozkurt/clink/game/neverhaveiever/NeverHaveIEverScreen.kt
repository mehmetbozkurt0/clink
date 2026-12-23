package com.mehmetbozkurt.clink.game.neverhaveiever

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.done_button
import com.mehmetbozkurt.clink.resources.game_never
import com.mehmetbozkurt.clink.resources.never_next
import com.mehmetbozkurt.clink.resources.never_no_cards
import com.mehmetbozkurt.clink.ui.components.CardTop
import com.mehmetbozkurt.clink.ui.components.EndGameDialog
import com.mehmetbozkurt.clink.ui.components.LevelTag
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SlapPoster
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.components.cardTextStyle
import com.mehmetbozkurt.clink.ui.components.rememberPhaseTapGuard
import com.mehmetbozkurt.clink.ui.purchase.rememberHideCard
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import com.mehmetbozkurt.clink.ui.purchase.TeaserEndOffer
import org.jetbrains.compose.resources.stringResource

/** One card in the middle; tapping it or "Next card" draws the next (spec 2026-12-01-never-have-i-ever). */
@Composable
fun NeverHaveIEverScreen(decks: List<DeckChoice>, onEnd: () -> Unit, onSeePlus: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val viewModel = viewModel { NeverHaveIEverViewModel(decks, container.library, container.random) }
    val state by viewModel.state.collectAsState()
    TeaserEndOffer(decks, listOf(state.deck), onSeePlus)
    var confirmEnd by remember { mutableStateOf(false) }
    // Keyed on the deck, not the card: with a one-card level the card id never changes, but the deck does.
    val tapGuard = rememberPhaseTapGuard(state.deck)
    val hide = rememberHideCard(onSeePlus) { viewModel.onAction(NeverAction.Hide(it)) }

    fun next() = tapGuard { viewModel.onAction(NeverAction.Next) }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = { confirmEnd = true },
    )

    ScreenColumn {
        TopBar(navigation = TopBarNav.Close, onNavigate = { confirmEnd = true }, title = stringResource(Res.string.game_never))
        val cardId = state.cardId
        if (cardId == null) {
            Spacer(Modifier.weight(1f))
            Text(text = stringResource(Res.string.never_no_cards), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            PrimaryButton(text = stringResource(Res.string.done_button), onClick = onEnd, modifier = Modifier.fillMaxWidth())
        } else {
            // The card sits in the middle of the free space; a long one scrolls.
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    SlapPoster(
                        key = state.deck,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = ::next),
                        rotation = 1f,
                    ) {
                        CardTop(onHide = state.hideableCard()?.let { id -> { tapGuard { hide(id) } } }) { LevelTag(state.level) }
                        Text(
                            text = container.library.text(cardId, Locale.current.language),
                            modifier = Modifier.padding(top = 16.dp),
                            color = ClinkColors.Ink,
                            style = cardTextStyle(),
                        )
                    }
                }
            }
            PrimaryButton(text = stringResource(Res.string.never_next), onClick = ::next, modifier = Modifier.fillMaxWidth())
        }
    }

    if (confirmEnd) {
        EndGameDialog(onConfirm = { confirmEnd = false; onEnd() }, onDismiss = { confirmEnd = false })
    }
}
