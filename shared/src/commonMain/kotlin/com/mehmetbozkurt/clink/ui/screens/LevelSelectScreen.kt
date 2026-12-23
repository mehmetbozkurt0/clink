package com.mehmetbozkurt.clink.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.Theme
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.availableIn
import com.mehmetbozkurt.clink.purchase.DeckAccess
import com.mehmetbozkurt.clink.purchase.deckAccess
import com.mehmetbozkurt.clink.purchase.picksLeft
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.level_casual_desc
import com.mehmetbozkurt.clink.resources.level_free_preview
import com.mehmetbozkurt.clink.resources.level_hard_desc
import com.mehmetbozkurt.clink.resources.level_spicy_desc
import com.mehmetbozkurt.clink.resources.level_title
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.resources.pick_body
import com.mehmetbozkurt.clink.resources.pick_confirm
import com.mehmetbozkurt.clink.resources.pick_failed
import com.mehmetbozkurt.clink.resources.pick_title
import com.mehmetbozkurt.clink.resources.theme_locked
import com.mehmetbozkurt.clink.resources.theme_packs
import com.mehmetbozkurt.clink.resources.theme_pickable
import com.mehmetbozkurt.clink.resources.theme_unlocked
import com.mehmetbozkurt.clink.ui.components.AdultConfirmDialog
import com.mehmetbozkurt.clink.ui.components.LevelTag
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.TapeLabel
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.components.needsAdultConfirmation
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The base levels, then the theme packs that fit [game] (spec 2026-12-01-clink-plus). Spicy, and a Spicy theme, ask
 * for the 18+ confirmation every time. [onChoice] gets the decks to play (one, or a Clink+ mix); a locked
 * theme goes to [onPaywall] with its id. A Clink+ user can spend a pick on a theme here.
 */
@Composable
fun LevelSelectScreen(
    game: GameId,
    onChoice: (List<DeckChoice>) -> Unit,
    onPaywall: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val entitlements by container.entitlements.collectAsState()
    val library by container.content.library.collectAsState()
    val themes = library.themes.filter { it.availableIn(game) }
    val scope = rememberCoroutineScope()

    // A choice waiting for the 18+ answer: the level and the theme (null for base Spicy).
    var askAdult by remember { mutableStateOf<Pair<Level, String?>?>(null) }
    var picking by remember { mutableStateOf<Theme?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pickFailed by remember { mutableStateOf(false) }

    fun choose(level: Level, theme: String?) {
        if (level.needsAdultConfirmation()) askAdult = level to theme else onChoice(listOf(DeckChoice(level, theme)))
    }

    fun pick(theme: Theme) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                container.picks.add(theme.id)
                // The rules let a picked theme's cards be read at once; no need to wait for the picks to echo back.
                container.content.unlock(container.content.themePackIds(theme.id))
                choose(theme.level, theme.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                pickFailed = true
            } finally {
                busy = false
            }
        }
    }

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
        ScreenTitle(stringResource(Res.string.level_title))
        // Scrolls when long descriptions, a large font or many themes don't fit.
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Level.entries.forEachIndexed { index, level ->
                val teaser = deckAccess(level, null, entitlements) == DeckAccess.Teaser
                ChoiceCard(
                    onClick = { choose(level, null) },
                    rotation = PosterTilts[index % PosterTilts.size],
                ) {
                    LevelTag(level)
                    Spacer(Modifier.height(10.dp))
                    CardLine(level.description())
                    if (teaser) CardNote(stringResource(Res.string.level_free_preview))
                }
            }
            if (themes.isNotEmpty()) {
                TapeLabel(stringResource(Res.string.theme_packs))
                themes.forEachIndexed { index, theme ->
                    val access = deckAccess(theme.level, theme, entitlements)
                    ChoiceCard(
                        enabled = !busy,
                        onClick = {
                            when (access) {
                                DeckAccess.Open, DeckAccess.Teaser -> choose(theme.level, theme.id)
                                DeckAccess.Pickable -> picking = theme
                                DeckAccess.Locked -> onPaywall(theme.id)
                            }
                        },
                        rotation = PosterTilts[(index + Level.entries.size) % PosterTilts.size],
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LevelTag(theme.level)
                            Spacer(Modifier.width(10.dp))
                            CardNote(access.label())
                        }
                        Spacer(Modifier.height(10.dp))
                        CardLine(theme.name.localized())
                        CardNote(theme.description.localized())
                    }
                }
            }
        }
    }

    askAdult?.let { (level, theme) ->
        AdultConfirmDialog(
            onConfirm = {
                askAdult = null
                onChoice(listOf(DeckChoice(level, theme)))
            },
            onDismiss = { askAdult = null },
        )
    }
    picking?.let { theme ->
        PosterDialog(
            title = stringResource(Res.string.pick_title, theme.name.localized()),
            body = stringResource(Res.string.pick_body, entitlements.picksLeft),
            confirmText = stringResource(Res.string.pick_confirm),
            cancelText = stringResource(Res.string.cancel),
            onConfirm = {
                picking = null
                pick(theme)
            },
            onDismiss = { picking = null },
        )
    }
    if (pickFailed) {
        PosterDialog(
            title = stringResource(Res.string.pick_failed),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            onConfirm = { pickFailed = false },
            onDismiss = { pickFailed = false },
        )
    }
}

@Composable
private fun CardLine(text: String) = Text(
    text = text,
    color = ClinkColors.Ink,
    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
)

@Composable
private fun CardNote(text: String) = Text(text = text, color = ClinkColors.Ink, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun DeckAccess.label(): String = stringResource(
    when (this) {
        DeckAccess.Open, DeckAccess.Teaser -> Res.string.theme_unlocked
        DeckAccess.Pickable -> Res.string.theme_pickable
        DeckAccess.Locked -> Res.string.theme_locked
    },
)

/** Text in the phone's language, falling back to English, then to any language. */
@Composable
private fun Map<String, String>.localized(): String = this[Locale.current.language] ?: this["en"] ?: values.firstOrNull().orEmpty()

@Composable
private fun Level.description(): String = stringResource(
    when (this) {
        Level.CASUAL -> Res.string.level_casual_desc
        Level.HARD -> Res.string.level_hard_desc
        Level.SPICY -> Res.string.level_spicy_desc
    },
)
