package com.mehmetbozkurt.clink.ui.decks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.purchase.canWriteDecks
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.own_deck_cards
import com.mehmetbozkurt.clink.resources.own_deck_empty
import com.mehmetbozkurt.clink.resources.own_deck_locked
import com.mehmetbozkurt.clink.resources.own_deck_max
import com.mehmetbozkurt.clink.resources.own_deck_new
import com.mehmetbozkurt.clink.resources.own_decks
import com.mehmetbozkurt.clink.resources.teaser_end_see
import com.mehmetbozkurt.clink.ui.components.LevelTag
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.screens.ChoiceCard
import com.mehmetbozkurt.clink.ui.screens.PosterTilts
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import org.jetbrains.compose.resources.stringResource

/** The user's own decks (spec 2026-12-23-custom-decks). Without Clink+ they can still be opened to read or delete. */
@Composable
fun MyDecksScreen(onOpen: (String?) -> Unit, onSeePlus: () -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val decks by container.customDecks.decks.collectAsState()
    val entitlements by container.entitlements.collectAsState()
    val full = decks.size >= CustomDeck.MAX_DECKS

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
        ScreenTitle(stringResource(Res.string.own_decks))
        val note = when {
            !entitlements.canWriteDecks && decks.isNotEmpty() -> Res.string.own_deck_locked
            decks.isEmpty() -> Res.string.own_deck_empty
            full -> Res.string.own_deck_max
            else -> null
        }
        if (note != null) Text(stringResource(note), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyLarge)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(decks, key = { _, deck -> deck.id }) { index, deck ->
                ChoiceCard(onClick = { onOpen(deck.id) }, rotation = PosterTilts[index % PosterTilts.size]) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelTag(deck.level)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(Res.string.own_deck_cards, deck.cards.size), color = ClinkColors.Ink, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(deck.name, color = ClinkColors.Ink, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                    Text(deck.status.label(), color = ClinkColors.InkMuted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (entitlements.canWriteDecks) {
            PrimaryButton(stringResource(Res.string.own_deck_new), onClick = { onOpen(null) }, modifier = Modifier.fillMaxWidth(), enabled = !full)
        } else {
            PrimaryButton(stringResource(Res.string.teaser_end_see), onClick = onSeePlus, modifier = Modifier.fillMaxWidth())
        }
    }
}
