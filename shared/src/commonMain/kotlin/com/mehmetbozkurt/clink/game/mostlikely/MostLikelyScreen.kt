package com.mehmetbozkurt.clink.game.mostlikely

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.night.nightCounts
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.done_button
import com.mehmetbozkurt.clink.resources.game_mostlikely
import com.mehmetbozkurt.clink.resources.ml_chip
import com.mehmetbozkurt.clink.resources.ml_instruction
import com.mehmetbozkurt.clink.resources.ml_no_penalty
import com.mehmetbozkurt.clink.resources.ml_no_prompts
import com.mehmetbozkurt.clink.resources.ml_pass
import com.mehmetbozkurt.clink.resources.ml_summary_title
import com.mehmetbozkurt.clink.resources.ml_who
import com.mehmetbozkurt.clink.resources.ml_wrong_person
import com.mehmetbozkurt.clink.resources.penalty_done
import com.mehmetbozkurt.clink.resources.penalty_title
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.ui.components.CardTop
import com.mehmetbozkurt.clink.ui.components.EndGameDialog
import com.mehmetbozkurt.clink.ui.components.LevelTag
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.DeckPoster
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.components.cardTextStyle
import com.mehmetbozkurt.clink.ui.components.rememberPhaseTapGuard
import com.mehmetbozkurt.clink.ui.purchase.rememberHideCard
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import com.mehmetbozkurt.clink.ui.purchase.TeaserEndOffer
import org.jetbrains.compose.resources.stringResource

/**
 * "Kim Daha Çok?" on one phone (spec 2026-11-25 §7): a prompt, everyone points at once, the phone holder taps the
 * most-pointed name, and that player takes a penalty. The counters on the chips are the running tally, and the
 * game ends on a summary of who was picked most.
 */
@Composable
fun MostLikelyScreen(players: List<String>, decks: List<DeckChoice>, onEnd: () -> Unit, onSeePlus: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val viewModel = viewModel { MostLikelyViewModel(players, decks, container.library, container.random) }
    val state by viewModel.state.collectAsState()
    TeaserEndOffer(decks, listOf(state.promptDeck), onSeePlus)
    val haptics = LocalHapticFeedback.current
    var confirmEnd by remember { mutableStateOf(false) }
    val tapGuard = rememberPhaseTapGuard(state.phase)
    val hide = rememberHideCard(onSeePlus) { viewModel.onAction(MlAction.Hide(it)) }

    fun act(action: MlAction) = tapGuard {
        val before = viewModel.state.value
        viewModel.onAction(action)
        container.night.record(nightCounts(before, viewModel.state.value))
        if (action is MlAction.Pick) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = { confirmEnd = true },
    )

    ScreenColumn {
        TopBar(
            navigation = TopBarNav.Close,
            onNavigate = { confirmEnd = true },
            title = stringResource(Res.string.game_mostlikely),
        )
        when (val phase = state.phase) {
            MlPhase.NoPrompts -> Notice(stringResource(Res.string.ml_no_prompts), onDone = onEnd)
            // One branch for both, so the deck stays on screen and the penalty is dealt from it like a question
            // (spec 2026-12-10-ml-deck).
            is MlPhase.ShowingPrompt, is MlPhase.ShowingPenalty -> Round(
                level = state.level,
                card = when (phase) {
                    is MlPhase.ShowingPrompt -> DeckCard.Question(phase, container.library.text(phase.cardId, Locale.current.language))
                    else -> (phase as MlPhase.ShowingPenalty).let { penalty ->
                        DeckCard.Penalty(
                            key = penalty,
                            names = penalty.picked.map { state.players[it] },
                            text = penalty.cardId?.let { container.library.text(it, Locale.current.language) },
                        )
                    }
                },
                players = state.players,
                picks = state.picks,
                onPick = { act(MlAction.Pick(it)) },
                onPass = { act(MlAction.Pass) },
                onDone = { act(MlAction.PenaltyDone) },
                onWrongPerson = { act(MlAction.WrongPerson) },
                onHide = state.hideableCard()?.let { id -> { tapGuard { hide(id) } } },
            )
            // Only an online session votes, and this screen is the one-phone one (spec 2026-11-26 §7).
            is MlPhase.Voting -> error("the one-phone game does not vote")
            MlPhase.Summary -> Summary(state.players, state.picks, onDone = onEnd)
        }
    }

    if (confirmEnd) {
        EndGameDialog(
            onConfirm = {
                confirmEnd = false
                // Nothing to show when nobody has been picked yet, and the summary is already the last screen.
                if (state.hasPicks && state.phase != MlPhase.Summary) viewModel.onAction(MlAction.End) else onEnd()
            },
            onDismiss = { confirmEnd = false },
        )
    }
}

/** The card on top of the deck: a question, or the penalty for who was picked. [key] tells one deal from the next. */
private sealed interface DeckCard {
    val key: Any

    data class Question(override val key: Any, val text: String) : DeckCard

    /** [text] is null when there are no penalty cards. */
    data class Penalty(override val key: Any, val names: List<String>, val text: String?) : DeckCard
}

@Composable
private fun ColumnScope.Round(
    level: Level,
    card: DeckCard,
    players: List<String>,
    picks: List<Int>,
    onPick: (Int) -> Unit,
    onPass: () -> Unit,
    onDone: () -> Unit,
    onWrongPerson: () -> Unit,
    onHide: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp),
        // Pinned to the top, not centred: the controls below change between question and penalty, and a centred deck
        // would jump while it deals.
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.Top),
    ) {
        DeckPoster(item = card, modifier = Modifier.fillMaxWidth()) { shown ->
            CardTop(onHide) { LevelTag(level) }
            when (shown) {
                is DeckCard.Question -> Text(text = shown.text, modifier = Modifier.padding(top = 14.dp), color = ClinkColors.Ink, style = cardTextStyle())
                is DeckCard.Penalty -> {
                    // One name on a phone; an online tie puts several here (spec 2026-11-26 §6).
                    Text(
                        text = shown.names.joinToString(" · ") { it.toUpperCase(Locale.current) },
                        modifier = Modifier.padding(top = 14.dp),
                        color = ClinkColors.Pink,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(Res.string.penalty_title).toUpperCase(Locale.current),
                        modifier = Modifier.padding(top = 6.dp),
                        color = ClinkColors.Ink,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = shown.text ?: stringResource(Res.string.ml_no_penalty),
                        modifier = Modifier.padding(top = 8.dp),
                        color = if (shown.text != null) ClinkColors.Ink else ClinkColors.InkMuted,
                        style = if (shown.text != null) cardTextStyle() else MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
        if (card is DeckCard.Question) {
            Text(
                text = stringResource(Res.string.ml_instruction),
                color = ClinkColors.Muted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    if (card is DeckCard.Question) {
        // The names live outside the scrolling area: with twelve players the prompt gives way, never the chips.
        Text(
            text = stringResource(Res.string.ml_who),
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
            color = ClinkColors.Acid,
            style = MaterialTheme.typography.titleMedium,
        )
        VoteGrid(players = players, counts = picks, onPick = onPick)
        TextAction(stringResource(Res.string.ml_pass), onPass)
    } else {
        PrimaryButton(text = stringResource(Res.string.penalty_done), onClick = onDone, modifier = Modifier.fillMaxWidth())
        TextAction(stringResource(Res.string.ml_wrong_person), onWrongPerson)
    }
}

@Composable
private fun ColumnScope.Summary(players: List<String>, picks: List<Int>, onDone: () -> Unit) {
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(Res.string.ml_summary_title).toUpperCase(Locale.current),
            color = ClinkColors.Acid,
            style = MaterialTheme.typography.displaySmall,
        )
        players.indices
            .filter { picks.getOrElse(it) { 0 } > 0 }
            // Most picked first; players level on count keep the order they were set up in.
            .sortedByDescending { picks[it] }
            .forEach { index ->
                Text(
                    text = stringResource(Res.string.ml_chip, players[index], picks[index]),
                    color = ClinkColors.Paper,
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
    }
    PrimaryButton(text = stringResource(Res.string.done_button), onClick = onDone, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ColumnScope.Notice(text: String, onDone: () -> Unit) {
    Spacer(Modifier.weight(1f))
    Text(text = text, color = ClinkColors.Muted, style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.weight(1f))
    PrimaryButton(text = stringResource(Res.string.done_button), onClick = onDone, modifier = Modifier.fillMaxWidth())
}

/** A quiet escape under the main button: readable, but never the thing the eye lands on first. */
@Composable
private fun TextAction(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .wrapContentHeight(Alignment.CenterVertically),
        textAlign = TextAlign.Center,
        color = ClinkColors.Muted,
        style = MaterialTheme.typography.bodyMedium,
    )
}
