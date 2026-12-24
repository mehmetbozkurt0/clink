package com.mehmetbozkurt.clink.ui.decks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.ReviewItem
import com.mehmetbozkurt.clink.online.PlayerText
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.resources.own_deck_cards
import com.mehmetbozkurt.clink.resources.review_approve
import com.mehmetbozkurt.clink.resources.review_close
import com.mehmetbozkurt.clink.resources.review_empty
import com.mehmetbozkurt.clink.resources.review_failed
import com.mehmetbozkurt.clink.resources.review_player
import com.mehmetbozkurt.clink.resources.review_reject
import com.mehmetbozkurt.clink.resources.review_title
import com.mehmetbozkurt.clink.ui.components.LevelTag
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.settings.raisedRow
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Admins only: reported players (spec 2026-12-24-ugc-safety), then the decks sent for online play or reported, with every
 * card (spec 2026-12-23-custom-decks).
 */
@Composable
fun DeckReviewScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val review = container.deckReview
    val scope = rememberCoroutineScope()
    val queue by review.queue.collectAsState()
    val reports by container.playerReports.queue.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun run(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
        ScreenTitle(stringResource(Res.string.review_title))
        if (queue.isEmpty() && reports.isEmpty()) Text(stringResource(Res.string.review_empty), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyLarge)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(reports, key = { it.id }) { report -> PlayerReportCard(report.about, enabled = !busy) { run { container.playerReports.close(report.id) } } }
            items(queue, key = { it.deck.id }) { item -> ReviewCard(item, enabled = !busy) { approve -> run { review.decide(item, approve) } } }
        }
    }

    if (failed) {
        PosterDialog(
            title = stringResource(Res.string.review_failed),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            onConfirm = { failed = false },
            onDismiss = { failed = false },
        )
    }
}

/** One report. The uid can be selected and copied: accounts are disabled by hand in the Firebase console. */
@Composable
private fun PlayerReportCard(about: PlayerText, enabled: Boolean, onClose: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().raisedRow(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("⚑ ${about.name}", color = ClinkColors.Pink, style = MaterialTheme.typography.headlineSmall)
        Text(about.text ?: stringResource(Res.string.review_player), color = ClinkColors.Paper, style = MaterialTheme.typography.bodyLarge)
        SelectionContainer { Text(about.uid, color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium) }
        PrimaryButton(stringResource(Res.string.review_close), onClose, Modifier.fillMaxWidth(), enabled)
    }
}

/** One deck; the buttons come after its last card, so it is scrolled through before deciding. */
@Composable
private fun ReviewCard(item: ReviewItem, enabled: Boolean, onDecide: (approve: Boolean) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().raisedRow(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(item.deck.name, color = ClinkColors.Paper, style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LevelTag(item.deck.level, mixed = false)
            Text(stringResource(Res.string.own_deck_cards, item.deck.cards.size), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        item.deck.cards.groupBy { it.type }.forEach { (type, cards) ->
            Text(type.label(), color = ClinkColors.Acid, style = MaterialTheme.typography.labelLarge)
            cards.forEach { card ->
                val reported = card.id in item.reported
                Text(
                    text = if (reported) "⚑ ${card.text}" else card.text,
                    color = if (reported) ClinkColors.Pink else ClinkColors.Paper,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        PrimaryButton(stringResource(Res.string.review_approve), { onDecide(true) }, Modifier.fillMaxWidth(), enabled)
        SecondaryButton(stringResource(Res.string.review_reject), { onDecide(false) }, Modifier.fillMaxWidth(), enabled)
    }
}
