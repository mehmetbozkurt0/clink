package com.mehmetbozkurt.clink.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.art_pong
import com.mehmetbozkurt.clink.resources.art_spin
import com.mehmetbozkurt.clink.resources.art_tod
import com.mehmetbozkurt.clink.resources.game_cuppong
import com.mehmetbozkurt.clink.resources.game_ml_accent
import com.mehmetbozkurt.clink.resources.art_never
import com.mehmetbozkurt.clink.resources.ic_game_never
import com.mehmetbozkurt.clink.resources.game_never
import com.mehmetbozkurt.clink.resources.game_never_meta
import com.mehmetbozkurt.clink.resources.game_never_players
import com.mehmetbozkurt.clink.resources.game_never_accent
import com.mehmetbozkurt.clink.resources.game_ml_meta
import com.mehmetbozkurt.clink.resources.game_ml_players
import com.mehmetbozkurt.clink.resources.game_mostlikely
import com.mehmetbozkurt.clink.resources.game_pong_accent
import com.mehmetbozkurt.clink.resources.game_pong_meta
import com.mehmetbozkurt.clink.resources.game_pong_players
import com.mehmetbozkurt.clink.resources.game_spin
import com.mehmetbozkurt.clink.resources.game_spin_accent
import com.mehmetbozkurt.clink.resources.game_spin_meta
import com.mehmetbozkurt.clink.resources.game_spin_players
import com.mehmetbozkurt.clink.resources.game_tod
import com.mehmetbozkurt.clink.resources.game_tod_accent
import com.mehmetbozkurt.clink.resources.game_tod_meta
import com.mehmetbozkurt.clink.resources.game_tod_players
import com.mehmetbozkurt.clink.resources.ic_game_pong
import com.mehmetbozkurt.clink.resources.ic_game_spin
import com.mehmetbozkurt.clink.resources.art_mostlikely
import com.mehmetbozkurt.clink.resources.ic_game_mostlikely
import com.mehmetbozkurt.clink.resources.ic_game_tod
import com.mehmetbozkurt.clink.resources.poster_mostlikely
import com.mehmetbozkurt.clink.resources.poster_pong
import com.mehmetbozkurt.clink.resources.poster_spin
import com.mehmetbozkurt.clink.resources.poster_tod
import org.jetbrains.compose.resources.DrawableResource
import com.mehmetbozkurt.clink.ui.components.Poster
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import org.jetbrains.compose.resources.stringResource

/** Shared layout pieces of the flow screens. */
@Composable
internal fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/**
 * A poster-style screen title (design §4): Anton, upper case for the current language, last word in acid
 * ("NE OYNUYORUZ?"). [overline] is an optional small acid line above it.
 */
@Composable
internal fun ScreenTitle(text: String, overline: String? = null) {
    val upper = text.toUpperCase(Locale.current)
    val split = upper.lastIndexOf(' ')
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)) {
        if (overline != null) {
            Text(text = overline.toUpperCase(Locale.current), color = ClinkColors.Acid, style = MaterialTheme.typography.labelLarge)
        }
        Text(
            text = buildAnnotatedString {
                append(if (split > 0) upper.substring(0, split + 1) else "")
                withStyle(SpanStyle(color = ClinkColors.Acid)) { append(if (split > 0) upper.substring(split + 1) else upper) }
            },
            color = ClinkColors.Paper,
            style = MaterialTheme.typography.headlineLarge.copy(lineHeight = 38.sp),
        )
    }
}

@Composable
internal fun GameId.icon(): DrawableResource = when (this) {
    GameId.TRUTH_OR_DARE -> Res.drawable.ic_game_tod
    GameId.SPIN_THE_BOTTLE -> Res.drawable.ic_game_spin
    GameId.CUP_PONG -> Res.drawable.ic_game_pong
    GameId.MOST_LIKELY_TO -> Res.drawable.ic_game_mostlikely
    GameId.NEVER_HAVE_I_EVER -> Res.drawable.ic_game_never
}

/** The game's illustration on its poster (design §7; placeholders until the commissioned art arrives). */
internal fun GameId.art(): DrawableResource = when (this) {
    GameId.TRUTH_OR_DARE -> Res.drawable.art_tod
    GameId.SPIN_THE_BOTTLE -> Res.drawable.art_spin
    GameId.CUP_PONG -> Res.drawable.art_pong
    GameId.MOST_LIKELY_TO -> Res.drawable.art_mostlikely
    GameId.NEVER_HAVE_I_EVER -> Res.drawable.art_never
}

/** The game's ink line drawing on its home poster (spec 2026-11-24-home-poster-text §Design 2). */
internal fun GameId.posterArt(): DrawableResource = when (this) {
    GameId.TRUTH_OR_DARE -> Res.drawable.poster_tod
    GameId.SPIN_THE_BOTTLE -> Res.drawable.poster_spin
    GameId.CUP_PONG -> Res.drawable.poster_pong
    GameId.MOST_LIKELY_TO -> Res.drawable.poster_mostlikely
    // Not on the home wall (spec 2026-12-01-never-have-i-ever), so no poster drawing of its own.
    GameId.NEVER_HAVE_I_EVER -> Res.drawable.art_never
}

/** Players and a one-line rule, e.g. "2–12 kişi · Kart çek, yap ya da ceza". */
@Composable
internal fun GameId.meta(): String = stringResource(
    when (this) {
        GameId.TRUTH_OR_DARE -> Res.string.game_tod_meta
        GameId.SPIN_THE_BOTTLE -> Res.string.game_spin_meta
        GameId.CUP_PONG -> Res.string.game_pong_meta
        GameId.MOST_LIKELY_TO -> Res.string.game_ml_meta
        GameId.NEVER_HAVE_I_EVER -> Res.string.game_never_meta
    },
)

/** Just the players, for the home screen's posters, e.g. "2–12 kişi". */
@Composable
internal fun GameId.players(): String = stringResource(
    when (this) {
        GameId.TRUTH_OR_DARE -> Res.string.game_tod_players
        GameId.SPIN_THE_BOTTLE -> Res.string.game_spin_players
        GameId.CUP_PONG -> Res.string.game_pong_players
        GameId.MOST_LIKELY_TO -> Res.string.game_ml_players
        GameId.NEVER_HAVE_I_EVER -> Res.string.game_never_players
    },
)

/** The title word highlighted on the home poster, e.g. "Cesaret". */
@Composable
internal fun GameId.accent(): String = stringResource(
    when (this) {
        GameId.TRUTH_OR_DARE -> Res.string.game_tod_accent
        GameId.SPIN_THE_BOTTLE -> Res.string.game_spin_accent
        GameId.CUP_PONG -> Res.string.game_pong_accent
        GameId.MOST_LIKELY_TO -> Res.string.game_ml_accent
        GameId.NEVER_HAVE_I_EVER -> Res.string.game_never_accent
    },
)

/** A tappable poster; disabled ones are dimmed and ignore taps. Text inside defaults to ink. */
@Composable
internal fun ChoiceCard(
    onClick: () -> Unit,
    enabled: Boolean = true,
    rotation: Float = 0f,
    content: @Composable ColumnScope.() -> Unit,
) {
    Poster(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick),
        rotation = rotation,
        content = content,
    )
}

@Composable
internal fun GameId.title(): String = stringResource(
    when (this) {
        GameId.TRUTH_OR_DARE -> Res.string.game_tod
        GameId.SPIN_THE_BOTTLE -> Res.string.game_spin
        GameId.CUP_PONG -> Res.string.game_cuppong
        GameId.MOST_LIKELY_TO -> Res.string.game_mostlikely
        GameId.NEVER_HAVE_I_EVER -> Res.string.game_never
    },
)
