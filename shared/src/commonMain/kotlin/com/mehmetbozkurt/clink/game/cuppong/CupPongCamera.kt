package com.mehmetbozkurt.clink.game.cuppong

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/** A camera behind the thrower looking down the table (spec §5.4): projects world points onto a canvas of this size. */
class CupPongCamera(width: Float, height: Float) {
    private val eye = Vec3(0f, 40f, 85f)
    private val forward = (Vec3(0f, 215f, 0f) - eye).normalized()
    private val right = (forward cross Vec3(0f, 0f, 1f)).normalized()
    private val up = right cross forward
    // 2 × width (the approved framing); a short canvas (16:9 phones) shrinks it so the resting ball stays on screen.
    val focal = minOf(width * 2.0f, height * 1.2f)
    private val centerX = width / 2f
    private val centerY = height * 0.3f

    /** Screen x, screen y and depth; a world length L at depth d is L × [focal] / d pixels long. */
    fun project(p: Vec3): Triple<Float, Float, Float> {
        val d = p - eye
        val depth = d dot forward
        return Triple(centerX + focal * (d dot right) / depth, centerY - focal * (d dot up) / depth, depth)
    }

    /** Where the ray through a screen point meets the level plane at [height] (the table is 0); null at or above the horizon. */
    fun onTable(screenX: Float, screenY: Float, height: Float = 0f): Vec3? {
        val dir = forward + right * ((screenX - centerX) / focal) + up * ((centerY - screenY) / focal)
        if (dir.z >= -0.0001f) return null
        return eye + dir * ((height - eye.z) / dir.z)
    }
}

/**
 * How far an aimed throw may land from the ring's centre, in table units (spec 2026-12-10-cup-pong-aim). A ball whose
 * centre comes down within ~4.9 of a cup's centre drops in, so aiming at a cup's middle goes in about 65% of the time.
 */
const val AIM_SPREAD = 6f

/** A table point is an aim only on the table and past its middle; anything nearer cancels the throw. */
fun isAim(target: Vec3): Boolean =
    abs(target.x) <= CupPongPhysics.TABLE_HALF_WIDTH && target.y in CupPongPhysics.TABLE_LENGTH / 2f..CupPongPhysics.TABLE_LENGTH

/** The throw whose ball comes down through cup-top height right over [target] (free flight, no rims). */
fun throwAt(target: Vec3): ThrowInput = with(CupPongPhysics) {
    val dx = target.x - REST.x
    val dy = target.y - REST.y
    val distance = hypot(dx, dy)
    val pitch = PITCH_DEGREES * PI.toFloat() / 180f
    // z(d) = rest + d·tan(pitch) − g·d² / (2·s²·cos²(pitch)), solved for s at z = cup height.
    val lift = distance * tan(pitch) - (CUP_HEIGHT - REST.z)
    val speed = if (lift > 0f) sqrt(GRAVITY * distance * distance / (2f * cos(pitch) * cos(pitch) * lift)) else MAX_SPEED
    ThrowInput(atan2(dx, dy) * 180f / PI.toFloat(), speed).sanitized() ?: ThrowInput(0f, MIN_SPEED)
}

/** An aimed throw: [target] moved by a random point within [AIM_SPREAD], so a good aim usually, not always, goes in. */
fun aimedThrow(target: Vec3, random: Random = Random.Default): ThrowInput {
    val r = AIM_SPREAD * sqrt(random.nextFloat())
    val angle = random.nextFloat() * 2f * PI.toFloat()
    return throwAt(Vec3(target.x + r * cos(angle), target.y + r * sin(angle), 0f))
}
