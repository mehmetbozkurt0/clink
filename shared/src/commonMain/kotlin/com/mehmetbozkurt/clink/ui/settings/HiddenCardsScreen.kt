package com.mehmetbozkurt.clink.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.prefs.LocalPrefs
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.hidden_cards_empty
import com.mehmetbozkurt.clink.resources.hidden_cards_restore
import com.mehmetbozkurt.clink.resources.hidden_cards_title
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The hidden cards whose text is on this phone, as id to text, last hidden first. The others stay saved. */
fun hiddenCardTexts(prefs: LocalPrefs, library: ContentLibrary, language: String): List<Pair<String, String>> =
    prefs.hiddenCards.mapNotNull { id -> library.textOrNull(id, language)?.let { id to it } }.asReversed()

/** The cards hidden on this phone, each with "Bring back" (spec 2026-12-23-hide-card). */
@Composable
fun HiddenCardsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val prefs by container.prefs.prefs.collectAsState()
    val library by container.content.library.collectAsState()
    val cards = hiddenCardTexts(prefs, library, Locale.current.language)

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
        ScreenTitle(stringResource(Res.string.hidden_cards_title))
        if (cards.isEmpty()) {
            Text(stringResource(Res.string.hidden_cards_empty), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyLarge)
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cards, key = { it.first }) { (id, text) ->
                Row(
                    modifier = Modifier.fillMaxWidth().raisedRow(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = text, modifier = Modifier.weight(1f), color = ClinkColors.Paper, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = stringResource(Res.string.hidden_cards_restore),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) {
                                scope.launch { container.prefs.update { it.copy(hiddenCards = it.hiddenCards - id) } }
                            }
                            .wrapContentHeight(Alignment.CenterVertically),
                        color = ClinkColors.Acid,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
