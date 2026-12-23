package com.mehmetbozkurt.clink.ui.online

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.game.cuppong.hideableCard
import com.mehmetbozkurt.clink.game.mostlikely.hideableCard
import com.mehmetbozkurt.clink.game.spinthebottle.hideableCard
import com.mehmetbozkurt.clink.game.truthordare.hideableCard
import com.mehmetbozkurt.clink.online.PoolDeck
import com.mehmetbozkurt.clink.online.SessionState
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.resources.report_body
import com.mehmetbozkurt.clink.resources.report_confirm
import com.mehmetbozkurt.clink.resources.report_failed
import com.mehmetbozkurt.clink.resources.report_thanks
import com.mehmetbozkurt.clink.resources.report_title
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The card on screen in [this] game, if any. */
private fun SessionState.shownCard(): String? =
    tod?.hideableCard() ?: spin?.hideableCard() ?: cupPong?.hideableCard() ?: mostLikely?.hideableCard()

/**
 * What the report button of the card on screen does (spec 2026-12-23-custom-decks): asks, then reports it. Null when the
 * card isn't from one of the room's [pool] decks: only cards written by users can be reported.
 */
@Composable
internal fun rememberReportCard(game: SessionState, pool: List<PoolDeck>): (() -> Unit)? {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    // The deck and card being asked about: the game may move on while the dialog is open.
    var asked by remember { mutableStateOf<Pair<String, String>?>(null) }
    var answer by remember { mutableStateOf<StringResource?>(null) }

    asked?.let { (deckId, cardId) ->
        PosterDialog(
            title = stringResource(Res.string.report_title),
            body = stringResource(Res.string.report_body),
            confirmText = stringResource(Res.string.report_confirm),
            cancelText = stringResource(Res.string.cancel),
            onConfirm = {
                asked = null
                scope.launch {
                    answer = try {
                        container.deckReview.report(deckId, cardId)
                        Res.string.report_thanks
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        Res.string.report_failed
                    }
                }
            },
            onDismiss = { asked = null },
        )
    }
    answer?.let {
        PosterDialog(
            title = stringResource(it),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            onConfirm = { answer = null },
            onDismiss = { answer = null },
        )
    }
    val cardId = game.shownCard() ?: return null
    val deck = pool.firstOrNull { entry -> entry.deck.cards.any { it.id == cardId } }?.deck ?: return null
    return { asked = deck.id to cardId }
}
