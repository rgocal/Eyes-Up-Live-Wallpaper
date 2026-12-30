package com.gocalsd.eyesUpLive

import com.gocalsd.eyesUpLive.shell.motion.AstrolabeMotion
import com.gocalsd.eyesUpLive.shell.motion.HexBastionMotion
import com.gocalsd.eyesUpLive.shell.motion.LucentCowlMotion
import com.gocalsd.eyesUpLive.shell.motion.PrismMonolithMotion
import com.gocalsd.eyesUpLive.shell.motion.ShellMotion
import com.gocalsd.eyesUpLive.shell.motion.SphereShellMotion
import com.gocalsd.eyesUpLive.shell.motion.ValkyrieMotion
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

    @Test
    fun hexBastionSeparatesKeystoneAndFlankVentingAndIsContinuous() {
        val keystonePeak = HexBastionMotion.at(phase = 0.18f)
        val flankPeak = HexBastionMotion.at(phase = 0.43f)
        assertTrue(keystonePeak.keystoneSlide > flankPeak.keystoneSlide + 0.15f)
        assertTrue(flankPeak.flankExpand > keystonePeak.flankExpand + 0.15f)

        // Rear chassis rests flush at 0°/180° between flank vents and sweeps smoothly during vents
        assertEquals(0f, HexBastionMotion.at(phase = 0.10f).rearChassisDeg, 0.001f)
        assertTrue(HexBastionMotion.at(phase = 0.37f).rearChassisDeg in 70f..110f)
        assertEquals(180f, HexBastionMotion.at(phase = 0.60f).rearChassisDeg, 0.001f)

        val flared = HexBastionMotion.at(phase = 0.43f, flare = 0.9f, buildup = 0f)
        val rusted = HexBastionMotion.at(phase = 0.43f, flare = 0.9f, buildup = 1f)
        assertTrue(flared.flankExpand > rusted.flankExpand)
        assertTrue(flared.keystoneSlide > rusted.keystoneSlide)

        val before = HexBastionMotion.at(0.99999f)
        val after = HexBastionMotion.at(1.00001f)
        assertEquals(before.flankExpand, after.flankExpand, 0.001f)
        assertEquals(before.keystoneSlide, after.keystoneSlide, 0.001f)
        assertEquals(0f, ((before.rearChassisDeg - after.rearChassisDeg + 540f) % 360f) - 180f, 0.05f)
    }

    @Test
    fun astrolabeCounterRotatesRingsAndAlternatesCardinalAxes() {
        val verticalPeak = AstrolabeMotion.at(phase = 0.23f)
        val lateralPeak = AstrolabeMotion.at(phase = 0.47f)
        assertTrue(verticalPeak.verticalSpireOffset > lateralPeak.verticalSpireOffset + 0.15f)
        assertTrue(lateralPeak.lateralFinOffset > verticalPeak.lateralFinOffset + 0.15f)

        // Telescope rack-focus sweeps one way (CW outer / CCW inner), reverses back the opposite way,
        // and settles cleanly onto 0° target lock
        val forwardSweep = AstrolabeMotion.at(phase = 0.19f)
        val reverseSweep = AstrolabeMotion.at(phase = 0.30f)
        val lockedHold = AstrolabeMotion.at(phase = 0.50f)
        assertTrue(forwardSweep.outerRingDeg > 25f)
        assertTrue(forwardSweep.innerRingDeg < -35f)
        assertTrue(reverseSweep.outerRingDeg < -12f)
        assertTrue(reverseSweep.innerRingDeg > 16f)
        assertEquals(0f, lockedHold.outerRingDeg, 0.01f)
        assertEquals(0f, lockedHold.innerRingDeg, 0.01f)
        assertEquals(0f, lockedHold.rearMeridianDeg, 0.01f)

        // Inner targeting ring zooms inward as focus lock / flare engages while flare blends smoothly without snapping rest angle
        val flaredAtHold = AstrolabeMotion.at(phase = 0.50f, flare = 0.9f)
        assertEquals(0f, flaredAtHold.outerRingDeg, 0.01f)
        assertEquals(0f, flaredAtHold.innerRingDeg, 0.01f)
        assertTrue(flaredAtHold.focusLock > 0.8f)
        assertTrue(flaredAtHold.innerRingScale < 0.96f)
        assertTrue(flaredAtHold.ringScale > lockedHold.ringScale + 0.04f)

        val before = AstrolabeMotion.at(0.99999f)
        val after = AstrolabeMotion.at(1.00001f)
        assertEquals(before.verticalSpireOffset, after.verticalSpireOffset, 0.001f)
        assertEquals(before.lateralFinOffset, after.lateralFinOffset, 0.001f)
        assertEquals(0f, ((before.outerRingDeg - after.outerRingDeg + 540f) % 360f) - 180f, 0.1f)
        assertEquals(0f, ((before.innerRingDeg - after.innerRingDeg + 540f) % 360f) - 180f, 0.1f)
        assertEquals(0f, ((before.rearMeridianDeg - after.rearMeridianDeg + 540f) % 360f) - 180f, 0.1f)

        // Zero wrap snap even under heavy rust/frost buildup and charging shimmer wrap
        val rustedBefore = AstrolabeMotion.at(phase = 0.99999f, buildup = 1f)
        val rustedAfter = AstrolabeMotion.at(phase = 1.00001f, buildup = 1f)
        assertEquals(0f, ((rustedBefore.outerRingDeg - rustedAfter.outerRingDeg + 540f) % 360f) - 180f, 0.1f)
        assertEquals(0f, ((rustedBefore.innerRingDeg - rustedAfter.innerRingDeg + 540f) % 360f) - 180f, 0.1f)

        val shimmerBefore = AstrolabeMotion.at(phase = 0.50f, shimmer = 0.99999f, chargingSurgeFlare = 1f)
        val shimmerAfter = AstrolabeMotion.at(phase = 0.50f, shimmer = 0.00001f, chargingSurgeFlare = 1f)
        assertEquals(0f, ((shimmerBefore.outerRingDeg - shimmerAfter.outerRingDeg + 540f) % 360f) - 180f, 0.1f)
        assertEquals(0f, ((shimmerBefore.innerRingDeg - shimmerAfter.innerRingDeg + 540f) % 360f) - 180f, 0.1f)
    }

    @Test
    fun valkyrieFluttersBackgroundWingsAtVaryingSpeedsAndGetsExcitedOnFlare() {
        // Measure total flutter activity (sum of |Δangle|) in equal 0.08-phase windows across the cycle;
        // variable-speed phase warping should produce clearly faster flurries vs. slower dreamy glides.
        val windowActivities = (0 until 12).map { w ->
            val start = w / 12f
            val samples = (0..40).map { i -> ValkyrieMotion.at(phase = start + i * (0.08f / 40f)) }
            samples.zipWithNext { a, b -> abs(b.midFeatherFlutterDeg - a.midFeatherFlutterDeg) }.sum()
        }
        val slowestWindow = windowActivities.min()
        val fastestWindow = windowActivities.max()
        assertTrue(slowestWindow > 5f)
        assertTrue(fastestWindow > slowestWindow * 1.8f)

        // Front wings & background feathers flutter with 3D foreshortening and phase lag
        val beatSamples = (0..24).map { i -> ValkyrieMotion.at(phase = 0.15f + i * (0.05f / 24f)) }
        val upperSweepRange = beatSamples.maxOf { it.upperWingSweepDeg } - beatSamples.minOf { it.upperWingSweepDeg }
        val midFeatherRange = beatSamples.maxOf { it.midFeatherFlutterDeg } - beatSamples.minOf { it.midFeatherFlutterDeg }
        val midScaleRange = beatSamples.maxOf { it.midFeatherScaleX } - beatSamples.minOf { it.midFeatherScaleX }
        assertTrue(upperSweepRange > 5f)
        assertTrue(midFeatherRange > 6f)
        assertTrue(midScaleRange > 0.04f)
        val upperPeakIdx = beatSamples.indices.maxBy { beatSamples[it].upperWingSweepDeg }
        val lowerPeakIdx = beatSamples.indices.maxBy { beatSamples[it].lowerWingSweepDeg }
        assertTrue(upperPeakIdx != lowerPeakIdx)

        // Flare makes the wings get excited: rapid high-frequency flutter across shimmer + wider spread & fan
        // Sample 32 points over 0.125 shimmer (2 full excited wingbeats at 16 cycles/shimmer)
        val calmShimmerSamples = (0..32).map { i -> ValkyrieMotion.at(phase = 0.04f, flare = 0f, shimmer = i * (0.125f / 32f)) }
        val excitedShimmerSamples = (0..32).map { i -> ValkyrieMotion.at(phase = 0.04f, flare = 1f, shimmer = i * (0.125f / 32f)) }
        val calmShimmerDelta = calmShimmerSamples.maxOf { it.midFeatherFlutterDeg } - calmShimmerSamples.minOf { it.midFeatherFlutterDeg }
        val excitedShimmerDelta = excitedShimmerSamples.maxOf { it.midFeatherFlutterDeg } - excitedShimmerSamples.minOf { it.midFeatherFlutterDeg }
        val excitedFrontDelta = excitedShimmerSamples.maxOf { it.upperWingSweepDeg } - excitedShimmerSamples.minOf { it.upperWingSweepDeg }
        assertEquals(0f, calmShimmerDelta, 0.001f)
        assertTrue(excitedShimmerDelta > 10f)
        assertTrue(excitedFrontDelta > 8f)

        val rest = ValkyrieMotion.at(phase = 0.04f, flare = 0f)
        val flared = ValkyrieMotion.at(phase = 0.04f, flare = 1f)
        assertTrue(flared.excitement > 0.9f)
        assertTrue(flared.browSplitX > rest.browSplitX + 0.15f)
        assertTrue(flared.featherFan > rest.featherFan + 0.55f)
        assertTrue(flared.wingSpread > rest.wingSpread + 0.25f)

        // Heavy rust/frost buildup stiffens flutter cleanly
        val normal = ValkyrieMotion.at(phase = 0.22f, flare = 0.6f, buildup = 0f)
        val rusted = ValkyrieMotion.at(phase = 0.22f, flare = 0.6f, buildup = 1f)
        assertTrue(normal.featherFan > rusted.featherFan + 0.25f)

        // Seamless continuity at both phase 0/1 and shimmer 0/1 boundaries (idle & excited)
        val before = ValkyrieMotion.at(phase = 0.99999f, flare = 0.5f, shimmer = 0.35f)
        val after = ValkyrieMotion.at(phase = 1.00001f, flare = 0.5f, shimmer = 0.35f)
        assertEquals(before.upperWingSweepDeg, after.upperWingSweepDeg, 0.12f)
        assertEquals(before.lowerWingSweepDeg, after.lowerWingSweepDeg, 0.12f)
        assertEquals(before.upperWingScaleX, after.upperWingScaleX, 0.005f)
        assertEquals(before.midFeatherFlutterDeg, after.midFeatherFlutterDeg, 0.15f)
        assertEquals(before.upperFeatherSweepDeg, after.upperFeatherSweepDeg, 0.15f)
        assertEquals(before.lowerFeatherSweepDeg, after.lowerFeatherSweepDeg, 0.15f)
        assertEquals(before.browSplitX, after.browSplitX, 0.001f)

        val shimmerBefore = ValkyrieMotion.at(phase = 0.22f, flare = 1f, shimmer = 0.99999f, chargingSurgeFlare = 1f)
        val shimmerAfter = ValkyrieMotion.at(phase = 0.22f, flare = 1f, shimmer = 0.00001f, chargingSurgeFlare = 1f)
        assertEquals(shimmerBefore.upperWingSweepDeg, shimmerAfter.upperWingSweepDeg, 0.15f)
        assertEquals(shimmerBefore.midFeatherFlutterDeg, shimmerAfter.midFeatherFlutterDeg, 0.18f)
        assertEquals(shimmerBefore.thrusterPulse, shimmerAfter.thrusterPulse, 0.02f)
    }

    @Test
    fun prismMonolithExpandsOnFlareCompressesOnChargingAndFluttersDarkBackgroundWings() {
        val rest = PrismMonolithMotion.at(phase = 0.0f)
        val flared = PrismMonolithMotion.at(phase = 0.0f, flare = 1f)
        val charging = PrismMonolithMotion.at(phase = 0.0f, chargingSurgeFlare = 1f)

        assertTrue(flared.radialExpansion > rest.radialExpansion + 0.30f)
        assertTrue(charging.radialExpansion < rest.radialExpansion)
        assertTrue(charging.filamentPulse > rest.filamentPulse + 0.40f)
        assertTrue(flared.darkWingSpread > rest.darkWingSpread + 0.25f)
        assertTrue(charging.darkWingSpread < rest.darkWingSpread)

        // Darker background wings flutter at organically varying speeds across the cycle
        val windowActivities = (0 until 12).map { w ->
            val start = w / 12f
            val samples = (0..40).map { i -> PrismMonolithMotion.at(phase = start + i * (0.08f / 40f)) }
            samples.zipWithNext { a, b -> abs(b.midDarkWingFlutterDeg - a.midDarkWingFlutterDeg) }.sum()
        }
        val slowestWindow = windowActivities.min()
        val fastestWindow = windowActivities.max()
        assertTrue(slowestWindow > 5f)
        assertTrue(fastestWindow > slowestWindow * 1.7f)

        // Flare excites only the darker background wings into rapid shimmer flutter; light foreground shards stay poised
        val calmShimmerSamples = (0..32).map { i -> PrismMonolithMotion.at(phase = 0.10f, flare = 0f, shimmer = i * (0.125f / 32f)) }
        val excitedShimmerSamples = (0..32).map { i -> PrismMonolithMotion.at(phase = 0.10f, flare = 1f, shimmer = i * (0.125f / 32f)) }
        val calmDarkDelta = calmShimmerSamples.maxOf { it.midDarkWingFlutterDeg } - calmShimmerSamples.minOf { it.midDarkWingFlutterDeg }
        val excitedDarkDelta = excitedShimmerSamples.maxOf { it.midDarkWingFlutterDeg } - excitedShimmerSamples.minOf { it.midDarkWingFlutterDeg }
        val excitedDarkScaleDelta = excitedShimmerSamples.maxOf { it.midDarkWingScale } - excitedShimmerSamples.minOf { it.midDarkWingScale }
        val excitedLightBobDelta = excitedShimmerSamples.maxOf { it.upperShardBobY } - excitedShimmerSamples.minOf { it.upperShardBobY }
        val excitedLightTiltDelta = excitedShimmerSamples.maxOf { it.shardTiltDeg } - excitedShimmerSamples.minOf { it.shardTiltDeg }

        assertEquals(0f, calmDarkDelta, 0.001f)
        assertTrue(excitedDarkDelta > 10f)
        assertTrue(excitedDarkScaleDelta > 0.08f)
        assertEquals(0f, excitedLightBobDelta, 0.0001f)
        assertEquals(0f, excitedLightTiltDelta, 0.0001f)

        // Seamless continuity at both phase 0/1 and shimmer 0/1 boundaries
        val before = PrismMonolithMotion.at(phase = 0.99999f, flare = 0.5f, shimmer = 0.35f)
        val after = PrismMonolithMotion.at(phase = 1.00001f, flare = 0.5f, shimmer = 0.35f)
        assertEquals(before.topBobY, after.topBobY, 0.001f)
        assertEquals(before.radialExpansion, after.radialExpansion, 0.001f)
        assertEquals(before.shardTiltDeg, after.shardTiltDeg, 0.01f)
        assertEquals(before.upperDarkWingFlutterDeg, after.upperDarkWingFlutterDeg, 0.15f)
        assertEquals(before.midDarkWingFlutterDeg, after.midDarkWingFlutterDeg, 0.15f)
        assertEquals(before.lowerDarkWingFlutterDeg, after.lowerDarkWingFlutterDeg, 0.15f)
        assertEquals(before.midDarkWingScale, after.midDarkWingScale, 0.005f)

        val shimmerBefore = PrismMonolithMotion.at(phase = 0.22f, flare = 1f, shimmer = 0.99999f, chargingSurgeFlare = 1f)
        val shimmerAfter = PrismMonolithMotion.at(phase = 0.22f, flare = 1f, shimmer = 0.00001f, chargingSurgeFlare = 1f)
        assertEquals(shimmerBefore.midDarkWingFlutterDeg, shimmerAfter.midDarkWingFlutterDeg, 0.18f)
        assertEquals(shimmerBefore.upperDarkWingFlutterDeg, shimmerAfter.upperDarkWingFlutterDeg, 0.18f)
        assertEquals(shimmerBefore.filamentPulse, shimmerAfter.filamentPulse, 0.02f)
    }

    @Test
    fun lucentCowlBreathesWithLagExpandsOnFlareAndWrapsSeamlessly() {
        val rest = LucentCowlMotion.at(phase = 0.0f, flare = 0f, shimmer = 0.10f)
        val flared = LucentCowlMotion.at(phase = 0.0f, flare = 1f, shimmer = 0.10f)
        val charging = LucentCowlMotion.at(phase = 0.0f, chargingSurgeFlare = 1f, shimmer = 0.10f)

        assertTrue(flared.cowlPartX > rest.cowlPartX + 0.25f)
        assertTrue(flared.shoulderSpreadX > rest.shoulderSpreadX + 0.35f)
        assertTrue(flared.gorgetDropY > rest.gorgetDropY + 0.22f)
        assertTrue(flared.filigreePulse > rest.filigreePulse + 0.45f)
        assertTrue(charging.filigreePulse > rest.filigreePulse + 0.50f)
        assertTrue(flared.domeCageScale > rest.domeCageScale + 0.06f)

        // Heavy rust/frost buildup dampens breathing and flare opening
        val clean = LucentCowlMotion.at(phase = 0.34f, flare = 0.6f, buildup = 0f)
        val rusted = LucentCowlMotion.at(phase = 0.34f, flare = 0.6f, buildup = 1f)
        assertTrue(clean.cowlPartX > rusted.cowlPartX + 0.12f)
        assertTrue(clean.shoulderSpreadX > rusted.shoulderSpreadX + 0.15f)

        // Rear shoulder fins trail behind the main cowl breath (phase lag)
        val breathSamples = (0 until 40).map { i -> LucentCowlMotion.at(phase = i / 40f, flare = 0f) }
        val cowlPeakIdx = breathSamples.indices.maxBy { breathSamples[it].cowlPartX }
        val shoulderPeakIdx = breathSamples.indices.maxBy { breathSamples[it].shoulderSpreadX }
        assertTrue("Expected phase-lagged rear shoulder peak vs cowl peak", cowlPeakIdx != shoulderPeakIdx)

        // Strict continuity across both phase 0/1 and shimmer 0/1 boundaries
        val phaseBefore = LucentCowlMotion.at(phase = 0.99999f, flare = 0.55f, shimmer = 0.35f)
        val phaseAfter = LucentCowlMotion.at(phase = 1.00001f, flare = 0.55f, shimmer = 0.35f)
        assertEquals(phaseBefore.cowlPartX, phaseAfter.cowlPartX, 0.001f)
        assertEquals(phaseBefore.cowlLiftY, phaseAfter.cowlLiftY, 0.001f)
        assertEquals(phaseBefore.cowlTiltDeg, phaseAfter.cowlTiltDeg, 0.01f)
        assertEquals(phaseBefore.shoulderSpreadX, phaseAfter.shoulderSpreadX, 0.001f)
        assertEquals(phaseBefore.shoulderTiltDeg, phaseAfter.shoulderTiltDeg, 0.02f)
        assertEquals(phaseBefore.gorgetDropY, phaseAfter.gorgetDropY, 0.001f)
        assertEquals(phaseBefore.filigreePulse, phaseAfter.filigreePulse, 0.001f)

        val shimmerBefore = LucentCowlMotion.at(phase = 0.25f, flare = 0.7f, shimmer = 0.99999f, chargingSurgeFlare = 0.8f)
        val shimmerAfter = LucentCowlMotion.at(phase = 0.25f, flare = 0.7f, shimmer = 0.00001f, chargingSurgeFlare = 0.8f)
        assertEquals(shimmerBefore.filigreePulse, shimmerAfter.filigreePulse, 0.005f)
        assertEquals(shimmerBefore.microJitter, shimmerAfter.microJitter, 0.005f)
    }
}
