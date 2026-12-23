package com.mehmetbozkurt.clink.ui.night

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.night.NightStat
import com.mehmetbozkurt.clink.night.NightTitle
import com.mehmetbozkurt.clink.purchase.canSeeNight
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.night_dares
import com.mehmetbozkurt.clink.resources.night_locked
import com.mehmetbozkurt.clink.resources.night_passes
import com.mehmetbozkurt.clink.resources.night_picks
import com.mehmetbozkurt.clink.resources.night_share
import com.mehmetbozkurt.clink.resources.night_summary
import com.mehmetbozkurt.clink.resources.night_title_dare
import com.mehmetbozkurt.clink.resources.night_title_pass
import com.mehmetbozkurt.clink.resources.night_title_picked
import com.mehmetbozkurt.clink.resources.night_title_pong
import com.mehmetbozkurt.clink.resources.night_title_truth
import com.mehmetbozkurt.clink.resources.night_tonight
import com.mehmetbozkurt.clink.resources.night_truths
import com.mehmetbozkurt.clink.resources.night_wins
import com.mehmetbozkurt.clink.resources.teaser_end_see
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.TapeLabel
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import com.mehmetbozkurt.clink.ui.theme.ClinkFonts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The night's titles on one card, shared as a picture (spec 2026-12-23-night-summary). Without Clink+ only the first
 * title names anyone, and the button leads to the store.
 */
@Composable
fun NightSummaryScreen(onSeePlus: () -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val prefs by container.prefs.prefs.collectAsState()
    val entitlements by container.entitlements.collectAsState()
    val scope = rememberCoroutineScope()
    val picture = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack, title = stringResource(Res.string.night_summary))
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            NightCard(
                titles = container.night.titles(prefs.night),
                unlocked = entitlements.canSeeNight,
                // Drawn through a layer, so what is on screen can be saved as the shared picture.
                modifier = Modifier.drawWithContent {
                    picture.record { this@drawWithContent.drawContent() }
                    drawLayer(picture)
                },
            )
        }
        if (entitlements.canSeeNight) {
            PrimaryButton(
                text = stringResource(Res.string.night_share),
                enabled = !sharing,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    sharing = true
                    scope.launch {
                        try {
                            container.shareImage(picture.toImageBitmap())
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // No room to save the picture, or nothing to share it with: the button stays for another try.
                        }
                        sharing = false
                    }
                },
            )
        } else {
            Text(stringResource(Res.string.night_locked), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
            PrimaryButton(text = stringResource(Res.string.teaser_end_see), modifier = Modifier.fillMaxWidth(), onClick = onSeePlus)
        }
    }
}

@Composable
private fun NightCard(titles: List<NightTitle>, unlocked: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ClinkColors.Wall)
            .border(3.dp, ClinkColors.Pink)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "clink.", color = ClinkColors.Acid, style = TextStyle(fontFamily = ClinkFonts.spray, fontSize = 40.sp))
            TapeLabel(stringResource(Res.string.night_tonight))
        }
        titles.forEachIndexed { index, title -> TitleRow(title, open = unlocked || index == 0) }
        Text(text = "clink-game.com", color = ClinkColors.Muted, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TitleRow(title: NightTitle, open: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = if (open) title.stat.emoji() else "🔒", fontSize = 34.sp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(title.stat.label()).toUpperCase(Locale.current),
                color = ClinkColors.Acid,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = if (open) title.names.joinToString(" · ") else "???",
                color = ClinkColors.Paper,
                style = MaterialTheme.typography.headlineSmall,
            )
            if (open) {
                Text(
                    text = pluralStringResource(title.stat.amount(), title.count, title.count),
                    color = ClinkColors.Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private fun NightStat.emoji(): String = when (this) {
    NightStat.DARE -> "😈"
    NightStat.PASS -> "🙈"
    NightStat.TRUTH -> "😇"
    NightStat.PICKED -> "👉"
    NightStat.PONG_WIN -> "🏓"
}

private fun NightStat.label(): StringResource = when (this) {
    NightStat.DARE -> Res.string.night_title_dare
    NightStat.PASS -> Res.string.night_title_pass
    NightStat.TRUTH -> Res.string.night_title_truth
    NightStat.PICKED -> Res.string.night_title_picked
    NightStat.PONG_WIN -> Res.string.night_title_pong
}

private fun NightStat.amount(): PluralStringResource = when (this) {
    NightStat.DARE -> Res.plurals.night_dares
    NightStat.PASS -> Res.plurals.night_passes
    NightStat.TRUTH -> Res.plurals.night_truths
    NightStat.PICKED -> Res.plurals.night_picks
    NightStat.PONG_WIN -> Res.plurals.night_wins
}
