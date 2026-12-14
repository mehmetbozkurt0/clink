package com.mehmetbozkurt.clink.game.cuppong

import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CupPongCameraTest {
    private val camera = CupPongCamera(1000f, 1600f)

    @Test
    fun projectionRoundTrips() {
        val cup = CupPongPhysics.cups[2]
        val screen = camera.project(cup)
        val back = assertNotNull(camera.onTable(screen.first, screen.second))
        assertTrue(hypot(back.x - cup.x, back.y - cup.y) < 0.1f)
    }
    // A 16:9 phone (short canvas): the resting ball must still be on screen.
    @Test
    fun restingBallIsOnAShortScreen() {
        val short = CupPongCamera(320f, 400f)
        val (_, y, depth) = short.project(CupPongPhysics.REST)
        val r = CupPongPhysics.BALL_RADIUS * short.focal / depth
        assertTrue(y + r <= 400f, "ball bottom at ${y + r}")
    }

    @Test
    fun tallScreenKeepsTheApprovedFraming() = assertEquals(2000f, CupPongCamera(1000f, 1700f).focal, 0.01f)

    @Test
    fun onlyTheFarHalfOfTheTableIsAnAim() {
        assertTrue(isAim(Vec3(0f, 220f, 0f)))
        assertFalse(isAim(Vec3(0f, 120f, 0f)))
        assertFalse(isAim(Vec3(40f, 220f, 0f)))
    }

    @Test
    fun aThrowAtACupGoesIn() {
        CupPongPhysics.cups.forEachIndexed { id, cup ->
            assertEquals(id, simulateThrow(throwAt(cup), CupPongPhysics.ALL_CUPS).cupHit, "cup $id")
        }
    }

    @Test
    fun theThrowTurnsTowardTheTarget() {
        assertTrue(throwAt(Vec3(10f, 225f, 0f)).yawDegrees > 0f)
        assertTrue(throwAt(Vec3(-10f, 225f, 0f)).yawDegrees < 0f)
    }

    @Test
    fun everyAimStaysInTheSpeedBand() {
        for (y in 140..262 step 2) for (x in -30..30 step 5) {
            val speed = throwAt(Vec3(x.toFloat(), y.toFloat(), 0f)).speed
            assertTrue(speed in CupPongPhysics.MIN_SPEED..CupPongPhysics.MAX_SPEED, "($x, $y) is thrown at $speed")
        }
    }
}
