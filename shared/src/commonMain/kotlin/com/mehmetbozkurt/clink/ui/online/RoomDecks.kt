package com.mehmetbozkurt.clink.ui.online

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.DeckStatus
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.online.LobbySession
import com.mehmetbozkurt.clink.online.Member
import com.mehmetbozkurt.clink.online.POOL_MAX
import com.mehmetbozkurt.clink.online.PoolDeck
import com.mehmetbozkurt.clink.purchase.canWriteDecks
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cd_pool_remove
import com.mehmetbozkurt.clink.resources.ic_close
import com.mehmetbozkurt.clink.resources.own_deck_needs
import com.mehmetbozkurt.clink.resources.pool_add
import com.mehmetbozkurt.clink.resources.pool_by
import com.mehmetbozkurt.clink.resources.pool_none
import com.mehmetbozkurt.clink.resources.pool_title
import com.mehmetbozkurt.clink.ui.components.LevelTag
import com.mehmetbozkurt.clink.ui.components.WallChip
import com.mehmetbozkurt.clink.ui.decks.label
import com.mehmetbozkurt.clink.ui.settings.raisedRow
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import com.mehmetbozkurt.clink.ui.theme.color
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The room's pool of approved user decks (spec 2026-12-23-custom-decks). The host taps one to play it ([onPick], null
 * for members); a Clink+ user adds their own here. Hidden while there is nothing in it and nothing to add.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomDecks(
    session: LobbySession,
    pool: List<PoolDeck>,
    game: GameId,
    chosen: List<DeckChoice>,
    members: List<Member>,
    onPick: ((DeckChoice) -> Unit)?,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val entitlements by container.entitlements.collectAsState()
    val ownDecks by container.customDecks.decks.collectAsState()
    var adding by remember { mutableStateOf(false) }
    if (pool.isEmpty() && !entitlements.canWriteDecks) return

    Text(
        text = stringResource(Res.string.pool_title).toUpperCase(Locale.current),
        color = ClinkColors.Muted,
        style = MaterialTheme.typography.labelLarge,
    )
    pool.forEach { entry ->
        PoolRow(
            entry = entry,
            addedBy = members.firstOrNull { it.uid == entry.uid }?.name,
            missing = entry.deck.missingFor(game).map { "${it.label()} ${entry.deck.count(it)}/${CustomDeck.MIN_CARDS}" },
            selected = entry.deck.choice in chosen,
            onPick = onPick?.let { pick -> { pick(entry.deck.choice) } },
            onRemove = if (session.isHost || entry.uid == session.me.uid) ({ scope.launch { session.removeDeck(entry) } }) else null,
        )
    }
    if (entitlements.canWriteDecks && pool.size < POOL_MAX) {
        val ready = ownDecks.filter { own -> own.status == DeckStatus.APPROVED && pool.none { it.deck.id == own.id } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WallChip("＋ " + stringResource(Res.string.pool_add), selected = adding, compact = true, role = Role.Button) { adding = !adding }
            if (adding) {
                ready.forEach { deck ->
                    WallChip(deck.name, selected = true, color = deck.level.color(), compact = true, role = Role.Button) {
                        adding = false
                        scope.launch { session.addDeck(deck.id) }
                    }
                }
            }
        }
        if (adding && ready.isEmpty()) {
            Text(stringResource(Res.string.pool_none), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PoolRow(
    entry: PoolDeck,
    addedBy: String?,
    missing: List<String>,
    selected: Boolean,
    onPick: (() -> Unit)?,
    onRemove: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(2.dp, if (selected) ClinkColors.Acid else Color.Transparent, shape)
            .then(if (onPick != null && missing.isEmpty()) Modifier.clickable(role = Role.Button, onClick = onPick) else Modifier)
            .raisedRow(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LevelTag(entry.deck.level, mixed = false)
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.deck.name, color = ClinkColors.Paper, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            if (addedBy != null) Text(stringResource(Res.string.pool_by, addedBy), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
            if (missing.isNotEmpty()) {
                Text(stringResource(Res.string.own_deck_needs, missing.joinToString()), color = ClinkColors.Amber, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (onRemove != null) {
            Box(modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = onRemove), contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(Res.drawable.ic_close),
                    contentDescription = stringResource(Res.string.cd_pool_remove),
                    modifier = Modifier.size(18.dp),
                    tint = ClinkColors.Muted,
                )
            }
        }
    }
}
