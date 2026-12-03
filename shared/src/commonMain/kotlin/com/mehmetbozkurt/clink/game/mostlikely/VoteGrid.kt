package com.mehmetbozkurt.clink.game.mostlikely

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.mehmetbozkurt.clink.ui.theme.ClinkColors

private val TileShape = RoundedCornerShape(14.dp)
private val ShadowOffset = 4.dp
private val TileColors = listOf(ClinkColors.Acid, ClinkColors.Pink, ClinkColors.Amber, ClinkColors.Tape, ClinkColors.Paper)

/**
 * The players as big stickers to point at, each in its own color with an ink outline and a hard shadow like the
 * neon buttons: two columns, or three once [compactChips] says the list is long, so twelve still fit above the
 * buttons. [counts] puts a round badge in a tile's corner. With [vote] (online) a tile is a vote that stays picked:
 * [selected] keeps it sunk while the rest dim. Without it (one phone) a tile is a one-shot tap. A null [onPick] makes
 * the tiles read-only (an online spectator).
 */
@Composable
internal fun VoteGrid(
    players: List<String>,
    counts: List<Int> = emptyList(),
    vote: Boolean = false,
    selected: Int? = null,
    onPick: ((Int) -> Unit)?,
) {
    val compact = compactChips(players.size)
    val columns = if (compact) 3 else 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        players.indices.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { index ->
                    VoteTile(
                        name = players[index],
                        count = counts.getOrElse(index) { 0 },
                        color = TileColors[index % TileColors.size],
                        // Stuck on the wall by hand: neighbours, across and down, lean opposite ways.
                        tilt = if ((index / columns + index % columns) % 2 == 0) -1.2f else 1.2f,
                        selected = selected == index,
                        // Once you voted online, the others step back so your pick stands out.
                        dimmed = vote && selected != null && selected != index,
                        vote = vote,
                        compact = compact,
                        onClick = onPick?.let { { it(index) } },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Keep the last row's tiles the same width as the rows above.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun VoteTile(
    name: String,
    count: Int,
    color: Color,
    tilt: Float,
    selected: Boolean,
    dimmed: Boolean,
    vote: Boolean,
    compact: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Like the neon buttons it sinks onto its shadow while pressed; an online vote stays sunk.
    val sink by animateDpAsState(if (pressed || selected) ShadowOffset else 0.dp, tween(durationMillis = 90))
    Box(
        modifier = modifier
            .height(if (compact) 56.dp else 70.dp)
            .graphicsLayer { rotationZ = tilt }
            .alpha(if (dimmed) 0.5f else 1f),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(start = ShadowOffset, top = ShadowOffset)
                .background(ClinkColors.Ink, TileShape),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(sink, sink)
                .padding(end = ShadowOffset, bottom = ShadowOffset)
                .clip(TileShape)
                .background(color)
                .border(2.dp, ClinkColors.Ink, TileShape)
                .let {
                    when {
                        onClick == null -> it
                        vote -> it.selectable(selected, interaction, null, role = Role.RadioButton, onClick = onClick)
                        else -> it.clickable(interaction, null, role = Role.Button, onClick = onClick)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                // Locale-aware: a Turkish "i" becomes "İ".
                text = name.toUpperCase(Locale.current),
                modifier = Modifier.fillMaxWidth().padding(horizontal = if (count > 0) 32.dp else 10.dp),
                color = ClinkColors.Ink,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = if (compact) 17.sp else 21.sp, letterSpacing = 0.04.em),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .sizeIn(minWidth = 24.dp, minHeight = 24.dp)
                        .clip(CircleShape)
                        .background(ClinkColors.Ink),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = count.toString(),
                        modifier = Modifier.padding(horizontal = 6.dp),
                        color = ClinkColors.Acid,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
