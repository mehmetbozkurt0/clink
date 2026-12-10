package com.mehmetbozkurt.clink.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.ui.theme.ClinkColors

/** Where a card of the deck sits: lifted by [y], turned by [rotation] degrees, shrunk to [scale]. */
private data class Slot(val y: Dp, val rotation: Float, val scale: Float)

// The stack under the top card: the same paper, a shade darker, peeking out a little below it like a real deck.
private val Back1 = Slot(7.dp, 1.5f, 0.98f)
private val Back2 = Slot(14.dp, -1.5f, 0.96f)
private val Back1Color = lerp(ClinkColors.Paper, ClinkColors.Ink, 0.16f)
private val Back2Color = lerp(ClinkColors.Paper, ClinkColors.Ink, 0.28f)
private val Lifted = Slot((-120).dp, -8f, 0.97f)

/**
 * A question card on top of a small deck (spec 2026-12-10-ml-deck). When [item] changes, the old card lifts up, turns
 * its back and slides under the deck while the card behind comes forward with [content] for the new item (~0.6 s).
 * The old item is kept, so the leaving card still shows its own text. A newly shown deck brings its first card forward
 * the same way. No animation with the phone's animations off.
 */
@Composable
fun <T> DeckPoster(item: T, modifier: Modifier = Modifier, rotation: Float = -1f, content: @Composable ColumnScope.(T) -> Unit) {
    val reduceMotion = LocalAppContainer.current.reduceMotion
    var shown by remember { mutableStateOf(item) }
    var leaving by remember { mutableStateOf<T?>(null) }
    // A deck that just appeared (game start, back from a penalty) deals its first card forward from the back too.
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(item) {
        if (item == shown) {
            progress.animateTo(1f, tween(durationMillis = 350, easing = FastOutSlowInEasing))
            return@LaunchedEffect
        }
        if (reduceMotion) {
            shown = item
            return@LaunchedEffect
        }
        leaving = shown
        shown = item
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
        leaving = null
    }
    val p = progress.value
    val front = Slot(0.dp, rotation, 1f)
    val gone = leaving
    // Room below for the cards peeking out under the top one. A question and a penalty differ in height, so the deck
    // eases to the new height instead of snapping.
    Box(modifier = modifier.animateContentSize(tween(durationMillis = 300, easing = FastOutSlowInEasing)).padding(bottom = 16.dp)) {
        // Back to front: the leaving card once it is under the deck, the two back cards, the new card, and the
        // leaving card while it is still lifted on top.
        if (gone != null && p >= 0.5f) BackCard(lerp(Lifted, Back2, (p - 0.5f) / 0.5f), Back2Color, Modifier.matchParentSize())
        BackCard(Back2, Back2Color, Modifier.matchParentSize())
        BackCard(Back1, Back1Color, Modifier.matchParentSize())
        Poster(modifier = Modifier.fillMaxWidth().slot(lerp(Back1, front, p))) { content(shown) }
        if (gone != null && p < 0.5f) {
            // Its own height, so the old card is not squeezed to the new card's size while it lifts.
            Poster(modifier = Modifier.fillMaxWidth().slot(lerp(front, Lifted, p / 0.5f))) { content(gone) }
        }
    }
}

@Composable
private fun BackCard(slot: Slot, color: Color, modifier: Modifier) {
    Box(modifier.slot(slot).clip(TornEdgeShape).background(color))
}

private fun Modifier.slot(slot: Slot) = graphicsLayer {
    translationY = slot.y.toPx()
    rotationZ = slot.rotation
    scaleX = slot.scale
    scaleY = slot.scale
}

private fun lerp(a: Slot, b: Slot, t: Float) = Slot(
    y = a.y + (b.y - a.y) * t,
    rotation = a.rotation + (b.rotation - a.rotation) * t,
    scale = a.scale + (b.scale - a.scale) * t,
)
