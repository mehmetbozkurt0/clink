package com.mehmetbozkurt.clink.game.spinthebottle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.bottle
import com.mehmetbozkurt.clink.ui.components.WallChip
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import kotlin.random.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

const val MIN_FLICK_DP_PER_SECOND = 300f
const val MAX_FLICK_DP_PER_SECOND = 3000f

/** Where player [index] sits on the circle: 0° points right, clockwise, player 0 at the top. */
fun playerAngleDegrees(index: Int, count: Int): Float = -90f + index * 360f / count

/**
 * The player whose sector [angleDegrees] (in [playerAngleDegrees] terms) falls into. Each sector is centred on its
 * player and spans ±180°/[count]; an angle exactly on a border belongs to the next sector clockwise.
 */
fun sectorAt(angleDegrees: Float, count: Int): Int {
    val sector = 360f / count
    // Shift so sector 0 starts at 0°, then count whole sectors.
    return (normalized(angleDegrees + 90f + sector / 2f) / sector).toInt() % count
}

/**
 * The seats the circle is drawn from, in seat order: everyone who is not in [absentSeats]. With fewer than two left it
 * falls back to every seat — a circle of one would make every spin land on the spinner and the room would be stuck.
 * The reducer picks its target through this same list, so the angle it stores and the angle drawn here agree.
 */
fun presentSeats(playerCount: Int, absentSeats: Set<Int>): List<Int> {
    val present = (0 until playerCount).filter { it !in absentSeats }
    return if (present.size < 2) (0 until playerCount).toList() else present
}

data class SpinMotion(val turns: Int, val durationMillis: Int)

/** A tap spins too: a strength drawn anywhere in the accepted range, so no two taps spin for the same length. */
fun tapSpeed(random: Random): Float =
    MIN_FLICK_DP_PER_SECOND + random.nextFloat() * (MAX_FLICK_DP_PER_SECOND - MIN_FLICK_DP_PER_SECOND)

/** A flick below [MIN_FLICK_DP_PER_SECOND] does nothing; faster flicks spin longer, linearly up to 8 turns and 3.2 s. */
fun flickToSpin(speedDpPerSecond: Float): SpinMotion? {
    if (speedDpPerSecond < MIN_FLICK_DP_PER_SECOND) return null
    val t = ((speedDpPerSecond - MIN_FLICK_DP_PER_SECOND) / (MAX_FLICK_DP_PER_SECOND - MIN_FLICK_DP_PER_SECOND)).coerceIn(0f, 1f)
    return SpinMotion(turns = 3 + (t * 5).roundToInt(), durationMillis = 1800 + (t * 1400).roundToInt())
}

/** The bottle's neck points up at rotation 0. Returns where it points, in [playerAngleDegrees] terms, within [0, 360). */
fun bottleAngleDegrees(rotation: Float): Float = normalized(rotation - 90f)

/** The rotation to animate to: forward from [current], [extraTurns] full turns, ending on [targetAngle]. */
fun spinEndRotation(current: Float, targetAngle: Float, extraTurns: Int): Float =
    current + normalized(targetAngle + 90f - current) + extraTurns * 360f

private fun normalized(degrees: Float) = ((degrees % 360f) + 360f) % 360f

/** Whether the gesture in progress has become a drag, so the flick that ends it is not also taken for a tap. */
private class SpinGesture {
    var dragged = false
}

/** A name that has left fades over this long before the others close the gap; coming back, it fades in after the move. */
private const val SEAT_FADE_MILLIS = 180

/** How long the remaining names take to close the gap, or to open one for someone who came back. */
private const val SEAT_MOVE_MILLIS = 380

/**
 * Players' names on a circle with the bottle in the middle. The spinner is acid, the answerer pink.
 * Only the players who are there are drawn ([absentSeats], [presentSeats]); a name that leaves fades out and the rest
 * close the gap. Flicking the bottle calls [onFlick] with the release speed in dp/s, and tapping it calls [onTap].
 */
@Composable
fun BottleCircle(
    players: List<String>,
    spinner: Int,
    answerer: Int?,
    rotation: Float,
    flickEnabled: Boolean,
    onFlick: (Float) -> Unit,
    onTap: () -> Unit,
    absentSeats: Set<Int> = emptySet(),
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.aspectRatio(1f)) {
        val radiusPx = constraints.maxWidth / 2f * 0.8f
        val gesture = remember { SpinGesture() }
        val seats = presentSeats(players.size, absentSeats)
        // The geometry trails the presence set when someone leaves: the name fades out first, and only then does the
        // gap close. Growing needs no delay — the gap opens, and the name that arrives fades in once it has.
        var geometry by remember { mutableStateOf(seats) }
        LaunchedEffect(seats) {
            if (seats.size < geometry.size) delay(SEAT_FADE_MILLIS.toLong())
            geometry = seats
        }
        val sweep by animateFloatAsState(
            targetValue = 360f / geometry.size,
            animationSpec = tween(SEAT_MOVE_MILLIS, easing = LinearOutSlowInEasing),
        )
        // True from the second composition on, so the names already on the circle are simply there, while one that
        // arrives later fades in.
        var drawnOnce by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { drawnOnce = true }
        val angles = geometry.mapIndexed { index, seat ->
            // Keyed by seat, not by position: without this a name that leaves hands its half-finished animation to
            // whoever takes its place in the list, and that neighbour disappears while it plays out.
            key(seat) {
                val present = seat in seats
                val alpha = remember { Animatable(if (present && drawnOnce) 0f else 1f) }
                LaunchedEffect(present) {
                    alpha.animateTo(
                        targetValue = if (present) 1f else 0f,
                        // Arriving waits for the gap; leaving goes first, and the geometry above waits for it.
                        animationSpec = tween(SEAT_FADE_MILLIS, delayMillis = if (present) SEAT_MOVE_MILLIS else 0),
                    )
                }
                animateFloatAsState(
                    targetValue = playerAngleDegrees(index, geometry.size),
                    animationSpec = tween(SEAT_MOVE_MILLIS, easing = LinearOutSlowInEasing),
                    label = "seat-angle",
                ).value to alpha.value
            }
        }
        Sectors(
            angles = angles.map { it.first },
            sweep = sweep,
            spinner = geometry.indexOf(spinner),
            answerer = answerer?.let { geometry.indexOf(it) }?.takeIf { it >= 0 },
            modifier = Modifier.matchParentSize(),
        )
        geometry.forEachIndexed { index, seat ->
            val (degrees, alpha) = angles[index]
            if (alpha <= 0f) return@forEachIndexed
            val angle = degrees * PI / 180.0
            // Keyed for the same reason as the animations above: the skip on the line before shifts every later chip.
            key(seat) {
            WallChip(
                text = players[seat],
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset((cos(angle) * radiusPx).roundToInt(), (sin(angle) * radiusPx).roundToInt()) }
                    // A name on its way out shrinks a little as it goes, so the fade reads as leaving, not dimming.
                    .graphicsLayer { this.alpha = alpha; scaleX = 0.86f + 0.14f * alpha; scaleY = 0.86f + 0.14f * alpha }
                    .widthIn(max = 104.dp),
                selected = seat == spinner || seat == answerer,
                color = if (seat == spinner) ClinkColors.Acid else ClinkColors.Pink,
                // Smaller chips from 9 names on, so neighbors at the top and bottom of the circle don't touch.
                compact = geometry.size > 8,
            )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize(0.55f)
                .pointerInput(flickEnabled) {
                    if (!flickEnabled) return@pointerInput
                    val tracker = VelocityTracker()
                    detectDragGestures(
                        onDragStart = { gesture.dragged = true; tracker.resetTracking() },
                        onDrag = { change, _ -> tracker.addPosition(change.uptimeMillis, change.position) },
                        onDragEnd = {
                            val velocity = tracker.calculateVelocity()
                            onFlick(hypot(velocity.x, velocity.y) / density)
                        },
                    )
                }
                // Its own detector, so the drag keeps tracking velocity exactly as it did before the tap existed.
                // A flick also reaches this one, so it is only a tap when no drag started: [onPress] runs at the
                // finger's touch, before a drag can begin, and the drag raises the flag before the finger leaves.
                .pointerInput(flickEnabled) {
                    if (!flickEnabled) return@pointerInput
                    detectTapGestures(
                        onPress = { gesture.dragged = false },
                        onTap = { if (!gesture.dragged) onTap() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(Res.drawable.bottle),
                contentDescription = null,
                modifier = Modifier.fillMaxHeight(0.9f).aspectRatio(1f / 3f).graphicsLayer { rotationZ = rotation },
            )
        }
    }
}

/**
 * One wedge per drawn name, centred on it at [angles] and [sweep] wide: two alternating light tones (a third for the
 * last wedge when the count is odd, so no neighbours match), thin dividers and an outer ring. The spinner's wedge is
 * tinted acid, the answerer's pink. The angles are the names' own animated ones, so wedges and names move together.
 */
@Composable
private fun Sectors(angles: List<Float>, sweep: Float, spinner: Int, answerer: Int?, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f * 0.92f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        val count = angles.size
        val line = ClinkColors.Paper.copy(alpha = 0.22f)
        for (i in 0 until count) {
            val start = angles[i] - sweep / 2f
            val base = when {
                count % 2 == 1 && i == count - 1 -> ClinkColors.Paper.copy(alpha = 0.07f)
                i % 2 == 0 -> ClinkColors.Paper.copy(alpha = 0.10f)
                // Paper over the wall, not wall tones: the screen behind is ClinkColors.Wall, so wall-coloured wedges would vanish.
                else -> ClinkColors.Paper.copy(alpha = 0.04f)
            }
            drawArc(base, start, sweep, useCenter = true, topLeft = topLeft, size = arcSize)
            val tint = when (i) {
                spinner -> ClinkColors.Acid.copy(alpha = 0.22f)
                answerer -> ClinkColors.Pink.copy(alpha = 0.28f)
                else -> null
            }
            if (tint != null) drawArc(tint, start, sweep, useCenter = true, topLeft = topLeft, size = arcSize)
        }
        if (count > 1) {
            for (i in 0 until count) {
                val border = (angles[i] - sweep / 2f) * PI.toFloat() / 180f
                drawLine(line, center, center + Offset(cos(border) * radius, sin(border) * radius), strokeWidth = 1.5.dp.toPx())
            }
        }
        drawCircle(line, radius, center, style = Stroke(width = 1.5.dp.toPx()))
    }
}
