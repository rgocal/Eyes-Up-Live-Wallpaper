package com.gocalsd.eyesUpLive

import com.gocalsd.eyesUpLive.listeners.SensorGazeCapabilities
import com.gocalsd.eyesUpLive.listeners.SensorGazeEstimator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SensorGazeEstimatorTest {

    private fun rotationYMatrix(radians: Double): FloatArray {
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        return floatArrayOf(
            c, 0f, s,
            0f, 1f, 0f,
            -s, 0f, c,
        )
    }

    private fun rotationXMatrix(radians: Double): FloatArray {
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        return floatArrayOf(
            1f, 0f, 0f,
            0f, c, -s,
            0f, s, c,
        )
    }

    @Test
    fun rotationMatrixTracksCounterRotationEyeContactAndAutoRecenters() {
        val estimator = SensorGazeEstimator()
        val identity = rotationYMatrix(0.0)

        val initial = estimator.onRotationMatrix(identity, nowMs = 0L)
        assertEquals(0f, initial.x, 0.0001f)
        assertEquals(0f, initial.y, 0.0001f)

        // Turn phone right (screen +Z swings toward +X) -> user's face is now to the LEFT (-X)
        val turnedRight = rotationYMatrix(Math.toRadians(22.0))
        val lookLeft = estimator.onRotationMatrix(turnedRight, nowMs = 50L)
        assertTrue("Expected counter-rotation gaze left (< -0.5), was ${lookLeft.x}", lookLeft.x < -0.5f)
        assertEquals(0f, lookLeft.y, 0.01f)

        // Holding the new posture smoothly adapts the neutral baseline back toward center
        var latest = lookLeft
        var t = 50L
        repeat(160) { // ~16 seconds
            t += 100L
            latest = estimator.onRotationMatrix(turnedRight, nowMs = t)
        }
        assertTrue("Expected neutral recentering over time, was ${latest.x}", kotlin.math.abs(latest.x) < 0.05f)
    }

    @Test
    fun pitchingTopAwayLooksUpAndPitchingTowardUserLooksDown() {
        val estimator = SensorGazeEstimator()
        estimator.onRotationMatrix(rotationXMatrix(0.0), nowMs = 0L)

        // Pitch top of phone away from user (rotate around +X by +22 deg -> screen +Z tilts down,
        // so user's face is now ABOVE screen normal -> Ghost looks UP (negative screen Y))
        val pitchedBack = rotationXMatrix(Math.toRadians(22.0))
        val lookUp = estimator.onRotationMatrix(pitchedBack, nowMs = 40L)
        assertTrue("Expected upward gaze (< -0.5), was ${lookUp.y}", lookUp.y < -0.5f)

        // Reset and pitch top toward user (-22 deg) -> Ghost looks DOWN (positive screen Y)
        estimator.reset()
        estimator.onRotationMatrix(rotationXMatrix(0.0), nowMs = 0L)
        val pitchedForward = rotationXMatrix(Math.toRadians(-22.0))
        val lookDown = estimator.onRotationMatrix(pitchedForward, nowMs = 40L)
        assertTrue("Expected downward gaze (> 0.5), was ${lookDown.y}", lookDown.y > 0.5f)
    }

    @Test
    fun gravityFallbackRespondsToTiltAndRecenters() {
        val estimator = SensorGazeEstimator()
        val upright = estimator.onGravity(0f, 9.81f, 0f, nowMs = 0L)
        assertEquals(0f, upright.x, 0.001f)
        assertEquals(0f, upright.y, 0.001f)

        // Tilt phone right (+gx) -> Ghost looks left (-X)
        val tilted = estimator.onGravity(3.8f, 9.0f, 0f, nowMs = 40L)
        assertTrue("Expected gravity tilt to shift gaze left (< -0.4), was ${tilted.x}", tilted.x < -0.4f)
    }

    @Test
    fun proximityNearTriggersUpwardGlanceBlinkAndRespectsCooldown() {
        val estimator = SensorGazeEstimator()

        val near1 = estimator.onProximity(near = true, nowMs = 1_000L)
        assertTrue("Expected upward glance toward top sensor (${near1.y})", near1.y <= -0.65f)
        assertTrue("Expected positive attention pulse (${near1.attentionPulse})", near1.attentionPulse > 0.5f)
        assertTrue("Expected positive proximity focus boost (${near1.focusBias})", near1.focusBias > 0.05f)
        assertTrue("Expected blink on first near transition", near1.triggerBlink)

        // Release and quickly re-trigger inside cooldown -> glances up, but does not spam blink
        estimator.onProximity(near = false, nowMs = 1_200L)
        val near2 = estimator.onProximity(near = true, nowMs = 1_500L)
        assertFalse("Expected blink cooldown to prevent rapid re-blink", near2.triggerBlink)

        // After cooldown expires -> blink triggers again
        estimator.onProximity(near = false, nowMs = 2_600L)
        val near3 = estimator.onProximity(near = true, nowMs = 3_000L)
        assertTrue("Expected blink after cooldown elapsed", near3.triggerBlink)
    }

    @Test
    fun ambientLightDilatesInDarkConstrictsInSunlightAndDetectsShadowCue() {
        val darkBias = SensorGazeEstimator.computeLightFocusBias(4f)
        val brightBias = SensorGazeEstimator.computeLightFocusBias(8_000f)
        assertTrue("Expected dark room to dilate iris ($darkBias > 0.05)", darkBias > 0.05f)
        assertTrue("Expected bright light to constrict iris ($brightBias < -0.05)", brightBias < -0.05f)

        val estimator = SensorGazeEstimator()
        val lit = estimator.onAmbientLight(lux = 260f, nowMs = 0L)
        assertEquals(0f, lit.attentionPulse, 0.001f)

        // Sudden shadow cast across the phone (260 -> 60 lux) triggers presence attention pulse
        val shadow = estimator.onAmbientLight(lux = 60f, nowMs = 120L)
        assertTrue("Expected shadow drop to emit attention pulse (${shadow.attentionPulse})", shadow.attentionPulse > 0.4f)
    }

    @Test
    fun capabilitiesSummaryReflectsPrivacyFirstAvailableSensors() {
        val full = SensorGazeCapabilities(
            hasRotationVector = true,
            hasGravityFallback = true,
            hasProximity = true,
            hasLight = true,
        )
        assertTrue(full.hasAnySensor)
        assertTrue(full.summaryLabel().contains("no camera", ignoreCase = true))
        assertTrue(full.summaryLabel().contains("motion parallax"))
        assertTrue(full.summaryLabel().contains("proximity"))
        assertTrue(full.summaryLabel().contains("ambient light"))

        val none = SensorGazeCapabilities(
            hasRotationVector = false,
            hasGravityFallback = false,
            hasProximity = false,
            hasLight = false,
        )
        assertFalse(none.hasAnySensor)
    }
}
