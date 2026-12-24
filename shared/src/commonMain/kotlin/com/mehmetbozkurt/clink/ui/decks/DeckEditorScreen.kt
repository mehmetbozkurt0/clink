package com.mehmetbozkurt.clink.ui.decks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.CustomCard
import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.content.DeckStatus
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.purchase.canWriteDecks
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.cd_remove_card
import com.mehmetbozkurt.clink.resources.dare
import com.mehmetbozkurt.clink.resources.deck_resend_note
import com.mehmetbozkurt.clink.resources.deck_send
import com.mehmetbozkurt.clink.resources.deck_send_body
import com.mehmetbozkurt.clink.resources.deck_send_confirm
import com.mehmetbozkurt.clink.resources.delete_confirm
import com.mehmetbozkurt.clink.resources.game_mostlikely
import com.mehmetbozkurt.clink.resources.game_never
import com.mehmetbozkurt.clink.resources.ic_close
import com.mehmetbozkurt.clink.resources.own_deck_add
import com.mehmetbozkurt.clink.resources.own_deck_delete
import com.mehmetbozkurt.clink.resources.own_deck_delete_body
import com.mehmetbozkurt.clink.resources.own_deck_delete_title
import com.mehmetbozkurt.clink.resources.own_deck_discard_confirm
import com.mehmetbozkurt.clink.resources.own_deck_discard_title
import com.mehmetbozkurt.clink.resources.own_deck_locked
import com.mehmetbozkurt.clink.resources.own_deck_name_blank
import com.mehmetbozkurt.clink.resources.own_deck_name_hint
import com.mehmetbozkurt.clink.resources.own_deck_rule
import com.mehmetbozkurt.clink.resources.own_deck_save_failed
import com.mehmetbozkurt.clink.resources.own_deck_update
import com.mehmetbozkurt.clink.resources.own_hint_dare
import com.mehmetbozkurt.clink.resources.own_hint_most_likely
import com.mehmetbozkurt.clink.resources.own_hint_never
import com.mehmetbozkurt.clink.resources.own_hint_penalty
import com.mehmetbozkurt.clink.resources.own_hint_truth
import com.mehmetbozkurt.clink.resources.profile_save
import com.mehmetbozkurt.clink.resources.teaser_end_see
import com.mehmetbozkurt.clink.resources.truth
import com.mehmetbozkurt.clink.resources.type_penalty
import com.mehmetbozkurt.clink.ui.components.ClinkTextField
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.components.TermsDialog
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.components.WallChip
import com.mehmetbozkurt.clink.ui.theme.color
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.settings.raisedRow
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val DeckSaver = Saver<CustomDeck, String>(
    save = { Json.encodeToString(CustomDeck.serializer(), it) },
    restore = { Json.decodeFromString(CustomDeck.serializer(), it) },
)

/**
 * Writes a new deck ([deckId] null) or changes one (spec 2026-12-23-custom-decks). Nothing is stored until Save; the
 * draft survives an Activity recreation. Without Clink+ the deck can only be read or deleted.
 */
@Composable
fun DeckEditorScreen(deckId: String?, onSeePlus: () -> Unit, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val entitlements by container.entitlements.collectAsState()
    val canWrite = entitlements.canWriteDecks
    val prefs by container.prefs.prefs.collectAsState()
    if (canWrite && !prefs.termsAccepted) TermsDialog(onAccepted = {}, onDismiss = onDone)

    var deck by rememberSaveable(stateSaver = DeckSaver) {
        mutableStateOf(
            container.customDecks.decks.value.firstOrNull { it.id == deckId }
                ?: CustomDeck(deckId ?: CustomDeck.newId(container.random), name = "", level = Level.CASUAL, cards = emptyList()),
        )
    }
    var changed by rememberSaveable { mutableStateOf(false) }
    // A deck opens on the type of its newest card, where the writer left off.
    var type by rememberSaveable { mutableStateOf(deck.cards.lastOrNull()?.type ?: CardType.TRUTH) }
    var text by rememberSaveable { mutableStateOf("") }
    // The card whose text is in the field; null while writing a new one.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<StringResource?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSend by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val field = remember { FocusRequester() }

    fun change(next: CustomDeck) {
        deck = next
        changed = true
        error = null
    }

    /** Puts what is in the field into the deck: a new card, or the new text of the card being edited. */
    fun commitText() {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        val id = editing
        if (clean.isNotEmpty()) {
            if (id != null) {
                change(deck.copy(cards = deck.cards.map { if (it.id == id) it.copy(type = type, text = clean) else it }))
            } else {
                if (deck.cards.size >= CustomDeck.MAX_CARDS) return
                change(deck.copy(cards = deck.cards + CustomCard(CustomDeck.newId(container.random), type, clean)))
            }
        }
        text = ""
        editing = null
    }

    /** Runs [write], then leaves; stays with an error when it was refused. */
    fun finish(write: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                write()
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = Res.string.own_deck_save_failed
            } finally {
                busy = false
            }
        }
    }

    /** Saves the deck, sent for online play when [send]; stays with an error while it has no name. */
    fun save(send: Boolean) {
        // A card still in the field is meant to be in the deck.
        commitText()
        val clean = deck.copy(name = deck.name.trim())
        when {
            clean.name.isEmpty() -> error = Res.string.own_deck_name_blank
            send -> finish { container.customDecks.save(clean.copy(status = DeckStatus.PENDING)) }
            // Nothing to save, and saving would cost an approved deck its approval.
            deckId != null && !changed -> onDone()
            else -> finish { container.customDecks.save(clean.changed()) }
        }
    }

    val unsaved = canWrite && (changed || text.isNotBlank())
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = unsaved,
        onBackCompleted = { confirmLeave = true },
    )

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = { if (unsaved) confirmLeave = true else onDone() }) {
            Text("${deck.cards.size} / ${CustomDeck.MAX_CARDS}", color = ClinkColors.Acid, style = MaterialTheme.typography.labelLarge)
        }
        LazyColumn(modifier = Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                if (canWrite) {
                    ClinkTextField(deck.name, { change(deck.copy(name = it.take(CustomDeck.MAX_NAME))) }, stringResource(Res.string.own_deck_name_hint))
                } else {
                    Text(deck.name, color = ClinkColors.Paper, style = MaterialTheme.typography.headlineSmall)
                }
            }
            if (canWrite) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Level.entries.forEach { level ->
                            WallChip(level.name, selected = deck.level == level, color = level.color(), role = Role.RadioButton) {
                                change(deck.copy(level = level))
                            }
                        }
                    }
                }
            } else {
                item { Text(stringResource(Res.string.own_deck_locked), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium) }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardType.entries.forEach { t ->
                        WallChip(t.label(), selected = type == t, role = Role.RadioButton, compact = true, badge = "${deck.count(t)}") { type = t }
                    }
                }
            }
            if (canWrite) {
                item {
                    ClinkTextField(
                        value = text,
                        onChange = { text = it.take(CustomDeck.MAX_TEXT) },
                        hint = stringResource(type.hint()),
                        modifier = Modifier.focusRequester(field),
                        onImeAction = ::commitText,
                        singleLine = false,
                    )
                }
                item {
                    SecondaryButton(
                        text = stringResource(if (editing == null) Res.string.own_deck_add else Res.string.own_deck_update),
                        onClick = ::commitText,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = text.isNotBlank() && (editing != null || deck.cards.size < CustomDeck.MAX_CARDS),
                    )
                }
            }
            // The newest card first, right under the field.
            items(deck.cards.filter { it.type == type }.asReversed(), key = { it.id }) { card ->
                Row(modifier = Modifier.fillMaxWidth().raisedRow(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = card.text,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable(enabled = canWrite, role = Role.Button) {
                            commitText()
                            text = card.text
                            editing = card.id
                            // The field may be scrolled away; it can take the focus only once it is back on screen.
                            scope.launch {
                                list.scrollToItem(0)
                                withFrameNanos {}
                                runCatching { field.requestFocus() }
                            }
                        }.wrapContentHeight(Alignment.CenterVertically),
                        color = if (editing == card.id) ClinkColors.Acid else ClinkColors.Paper,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (canWrite) {
                        Box(
                            modifier = Modifier.size(48.dp).clickable(role = Role.Button) {
                                if (editing == card.id) {
                                    editing = null
                                    text = ""
                                }
                                change(deck.copy(cards = deck.cards - card))
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_close),
                                contentDescription = stringResource(Res.string.cd_remove_card),
                                modifier = Modifier.size(18.dp),
                                tint = ClinkColors.Muted,
                            )
                        }
                    }
                }
            }
            // Below the cards, so the field and its button fit above an open keyboard.
            if (canWrite) {
                item { Text(stringResource(Res.string.own_deck_rule), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium) }
                item {
                    val sent = deck.status == DeckStatus.PENDING || deck.status == DeckStatus.APPROVED
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(deck.status.label(), color = ClinkColors.Paper, style = MaterialTheme.typography.labelLarge)
                        if (sent) {
                            Text(stringResource(Res.string.deck_resend_note), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            SecondaryButton(
                                text = stringResource(Res.string.deck_send),
                                onClick = { confirmSend = true },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !busy && deck.cards.isNotEmpty(),
                            )
                        }
                    }
                }
            }
            if (deckId != null) {
                item {
                    Text(
                        text = stringResource(Res.string.own_deck_delete),
                        modifier = Modifier.clickable(role = Role.Button) { confirmDelete = true }.raisedRow(),
                        color = ClinkColors.Pink,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        error?.let { Text(stringResource(it), color = ClinkColors.Amber, style = MaterialTheme.typography.bodyMedium) }
        if (canWrite) {
            PrimaryButton(
                text = stringResource(Res.string.profile_save),
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = { save(send = false) },
            )
        } else {
            PrimaryButton(stringResource(Res.string.teaser_end_see), onClick = onSeePlus, modifier = Modifier.fillMaxWidth())
        }
    }

    if (confirmSend) {
        PosterDialog(
            title = stringResource(Res.string.deck_send),
            body = stringResource(Res.string.deck_send_body),
            confirmText = stringResource(Res.string.deck_send_confirm),
            cancelText = stringResource(Res.string.cancel),
            onConfirm = {
                confirmSend = false
                save(send = true)
            },
            onDismiss = { confirmSend = false },
        )
    }
    if (confirmDelete) {
        PosterDialog(
            title = stringResource(Res.string.own_deck_delete_title),
            body = stringResource(Res.string.own_deck_delete_body),
            confirmText = stringResource(Res.string.delete_confirm),
            cancelText = stringResource(Res.string.cancel),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                finish { container.customDecks.delete(deck.id) }
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmLeave) {
        PosterDialog(
            title = stringResource(Res.string.own_deck_discard_title),
            confirmText = stringResource(Res.string.own_deck_discard_confirm),
            cancelText = stringResource(Res.string.cancel),
            destructive = true,
            onConfirm = {
                confirmLeave = false
                onDone()
            },
            onDismiss = { confirmLeave = false },
        )
    }
}

@Composable
internal fun CardType.label(): String = stringResource(
    when (this) {
        CardType.TRUTH -> Res.string.truth
        CardType.DARE -> Res.string.dare
        CardType.PENALTY -> Res.string.type_penalty
        CardType.MOST_LIKELY -> Res.string.game_mostlikely
        CardType.NEVER_HAVE_I_EVER -> Res.string.game_never
    },
)

/** An example card, so the writer sees how a card of this type is worded. */
private fun CardType.hint(): StringResource = when (this) {
    CardType.TRUTH -> Res.string.own_hint_truth
    CardType.DARE -> Res.string.own_hint_dare
    CardType.PENALTY -> Res.string.own_hint_penalty
    CardType.MOST_LIKELY -> Res.string.own_hint_most_likely
    CardType.NEVER_HAVE_I_EVER -> Res.string.own_hint_never
}
