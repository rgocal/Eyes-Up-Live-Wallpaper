package com.gocalsd.eyesUpLive

import com.gocalsd.eyesUpLive.shell.ShellMotion
import com.gocalsd.eyesUpLive.shell.SphereShellMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ShellMotionTest {
    @Test
    fun allSectionsKeepBreathingBetweenStretches() {
        val first = ShellMotion.at(0.22f)
        val next = ShellMotion.at(0.23f)
        val differences = listOf(
            abs(first.top - next.top), abs(first.right - next.right),
            abs(first.bottom - next.bottom), abs(first.left - next.left)
        )
        differences.forEach { assertTrue(it > 0.001f) }
        listOf(first.top, first.right, first.bottom, first.left).forEach {
            assertTrue(abs(it) <= 0.35f)
        }
    }

    @Test
    fun verticalSectionsFoldInwardWhileWingsStretchOutwardIndependently() {
        val peaks = listOf(
            ShellMotion.at(0.11f), ShellMotion.at(0.35f),
            ShellMotion.at(0.59f), ShellMotion.at(0.83f)
        )
        peaks.forEachIndexed { index, motion ->
            val values = listOf(motion.top, motion.right, motion.bottom, motion.left)
            values.forEachIndexed { section, value ->
                if (section == index) {
                    if (section == 0 || section == 2) assertTrue(value < -1.24f)
                    else assertTrue(value > 0.89f)
                } else {
                    assertTrue(abs(value) <= 0.351f)
                }
            }
        }
    }

    @Test
    fun verticalSectionsNeverMoveOutward() {
        for (step in 0 until 1000) {
            val motion = ShellMotion.at(step / 1000f)
            assertTrue(motion.top <= 0f)
            assertTrue(motion.bottom <= 0f)
        }
    }

    @Test
    fun motionIsContinuousAtCycleBoundary() {
        val before = ShellMotion.at(0.99999f)
        val after = ShellMotion.at(1.00001f)
        assertEquals(before.top, after.top, 0.001f)
        assertEquals(before.right, after.right, 0.001f)
        assertEquals(before.bottom, after.bottom, 0.001f)
        assertEquals(before.left, after.left, 0.001f)
    }

    @Test
    fun sphereMotionSeparatesCapLiftFromSideEnclosingQuadrantBloom() {
        val rest = SphereShellMotion.at(phase = 0.0f)
        val quadrantBloom = SphereShellMotion.at(phase = 0.19f)
        val capLift = SphereShellMotion.at(phase = 0.43f)
        val quadrantBloomB = SphereShellMotion.at(phase = 0.68f)

        assertTrue(rest.sideHalfGapDeg <= 2.2f)
        assertTrue(quadrantBloom.quadrantExpand > rest.quadrantExpand + 0.10f)
        assertTrue(quadrantBloom.sideHalfGapDeg > rest.sideHalfGapDeg + 7f)
        assertTrue(quadrantBloomB.sideHalfGapDeg > rest.sideHalfGapDeg + 7f)

        // Caps lift independently during their own cycle window while quadrants stay enclosed
        assertTrue(capLift.capExpand > quadrantBloom.capExpand + 0.15f)
        assertTrue(capLift.sideHalfGapDeg < quadrantBloom.sideHalfGapDeg - 5f)
        assertTrue(rest.capExpand >= 0f)
        assertTrue(capLift.capExpand >= 0f)
    }

    @Test
    fun sphereMotionFlareExpandsAndBuildupStiffensMovement() {
        val normalFlare = SphereShellMotion.at(phase = 0.19f, flare = 0.8f, buildup = 0f)
        val rustedFlare = SphereShellMotion.at(phase = 0.19f, flare = 0.8f, buildup = 1f)

        assertTrue(normalFlare.quadrantExpand > rustedFlare.quadrantExpand)
        assertTrue(normalFlare.capExpand > rustedFlare.capExpand)
        assertTrue(normalFlare.sideHalfGapDeg > rustedFlare.sideHalfGapDeg)
        assertTrue(normalFlare.gimbalScale > 1.05f)
    }

    @Test
    fun sphereMotionIsContinuousAtCycleBoundary() {
        val before = SphereShellMotion.at(0.99999f)
        val after = SphereShellMotion.at(1.00001f)
        assertEquals(before.quadrantExpand, after.quadrantExpand, 0.001f)
        assertEquals(before.capExpand, after.capExpand, 0.001f)
        assertEquals(before.sideHalfGapDeg, after.sideHalfGapDeg, 0.05f)
    }
}
