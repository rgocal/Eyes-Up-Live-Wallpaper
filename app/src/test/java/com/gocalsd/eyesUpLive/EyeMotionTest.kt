package com.gocalsd.eyesUpLive

import android.os.BatteryManager
import com.gocalsd.eyesUpLive.listeners.BatteryState
import com.gocalsd.eyesUpLive.listeners.DeviceThermalState
import com.gocalsd.eyesUpLive.listeners.FlashlightState
import com.gocalsd.eyesUpLive.listeners.SensorGazeSample
import com.gocalsd.eyesUpLive.retina.EyeMotion
import com.gocalsd.eyesUpLive.retina.FloraParticleKind
import com.gocalsd.eyesUpLive.retina.FrostParticleKind
import com.gocalsd.eyesUpLive.retina.GhostEye
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.settings.GhostGender
import com.gocalsd.eyesUpLive.settings.GhostShellStyle
import com.gocalsd.eyesUpLive.settings.ShellEffect
import com.gocalsd.eyesUpLive.shell.AstrolabeGhostShell
import com.gocalsd.eyesUpLive.shell.ClassicGhostShell
import com.gocalsd.eyesUpLive.shell.HexBastionGhostShell
import com.gocalsd.eyesUpLive.shell.LucentCowlGhostShell
import com.gocalsd.eyesUpLive.shell.PrismMonolithGhostShell
import com.gocalsd.eyesUpLive.shell.SphereGhostShell
import com.gocalsd.eyesUpLive.shell.ValkyrieGhostShell
import com.gocalsd.eyesUpLive.shell.createGhostShell
import com.gocalsd.eyesUpLive.shell.profile.emitterProfileFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

class EyeMotionTest {
    @Test
    fun gazeTracksTouchAndStaysInsideLens() {
        val motion = EyeMotion()
        motion.advance(0)
        motion.lookAt(100f, 0f, 100f, 100f, 0, true)
        for (time in 1..60) motion.advance(time * 16L)
        assertTrue(motion.gazeX > 0.15f)
        assertTrue(motion.gazeY < -0.15f)
        assertTrue(hypot(motion.gazeX, motion.gazeY) <= 0.24f)
    }

    @Test
    fun heldTouchDoesNotRecenterUntilFourSecondsAfterRelease() {
        val motion = EyeMotion()
        motion.lookAt(100f, 50f, 100f, 100f, 0, true)
        for (time in 0..500) motion.advance(time * 16L)
        assertTrue(motion.gazeX > 0.23f)
        motion.release(8_000)
        for (time in 501..740) motion.advance(time * 16L)
        assertTrue(motion.gazeX > 0.23f)
        for (time in 741..900) motion.advance(time * 16L)
        assertTrue(motion.gazeX < 0.01f)
    }

    @Test
    fun randomlyTimedBlinksCloseAndReopenWithoutInterruptingGaze() {
        val motion = EyeMotion(Random(7))
        motion.lookAt(100f, 50f, 100f, 100f, 0, true)
        var blinkCount = 0
        var fullyClosed = false
        var reopened = false
        var wasBlinking = false
        for (frame in 0..1600) {
            motion.advance(frame * 25L)
            val blinking = motion.blink > 0f
            if (blinking && !wasBlinking) blinkCount++
            if (motion.blink == 1f) fullyClosed = true
            if (wasBlinking && !blinking) reopened = true
            assertTrue(motion.blink in 0f..1f)
            wasBlinking = blinking
        }
        assertTrue(blinkCount >= 2)
        assertTrue(fullyClosed)
        assertTrue(reopened)
        assertTrue(motion.gazeX > 0.23f)
    }

    @Test
    fun motionUsesElapsedTimeAndPausesWithoutJumping() {
        val fast = EyeMotion()
        val slow = EyeMotion()
        fast.lookAt(100f, 50f, 100f, 100f, 0, false)
        slow.lookAt(100f, 50f, 100f, 100f, 0, false)
        for (time in 0..100) fast.advance(time * 5L)
        for (time in 0..10) slow.advance(time * 50L)
        assertEquals(fast.gazeX, slow.gazeX, 0.0001f)
        assertEquals(fast.phase, slow.phase, 0.0001f)
        val gazeBeforePause = fast.gazeX
        fast.pause(500)
        fast.advance(20_000)
        assertEquals(gazeBeforePause, fast.gazeX, 0.0001f)
    }

    @Test
    fun gyroDeadzoneIgnoresStationarySensorNoise() {
        val motion = EyeMotion()
        motion.advance(0)
        for (frame in 1..60) {
            val time = frame * 16L
            motion.onGyroscope(0.05f, time)
            motion.advance(time)
        }
        assertEquals(0f, motion.flare, 0.0001f)
        assertEquals(0f, motion.backgroundSpin, 0.0001f)
    }

    @Test
    fun gentleMovementFlaresSlightlyWithoutSpinningBackgroundShell() {
        val motion = EyeMotion()
        motion.advance(0)
        for (frame in 1..30) {
            val time = frame * 16L
            motion.onGyroscope(0.45f, time)
            motion.advance(time)
        }
        assertTrue(motion.flare > 0.02f)
        assertEquals(0f, motion.backgroundSpin, 0.0001f)
    }

    @Test
    fun gyroMovementFlaresShellAndAcceleratesBackgroundSpin() {
        val motion = EyeMotion()
        motion.advance(0)
        var maxFlare = 0f
        var sawSpinProgress = false
        var previousSpin = 0f
        var initialDelta = 0f
        var laterDelta = 0f

        for (frame in 1..30) {
            val time = frame * 16L
            motion.onGyroscope(2.5f, time)
            motion.advance(time)
            maxFlare = maxOf(maxFlare, motion.flare)
            val delta = (motion.backgroundSpin - previousSpin + 360f) % 360f
            if (frame == 2) initialDelta = delta
            if (frame == 20) laterDelta = delta
            if (delta > 0f) sawSpinProgress = true
            previousSpin = motion.backgroundSpin
        }

        assertTrue("Expected flare > 0.5, was $maxFlare", maxFlare > 0.5f)
        assertTrue("Expected background spin to advance", sawSpinProgress)
        assertTrue("Expected spin to accelerate ($initialDelta -> $laterDelta)", laterDelta > initialDelta)
    }

    @Test
    fun gyroFlareAndSpinSettleBackToRestWhenMovementStops() {
        val motion = EyeMotion()
        motion.advance(0)
        for (frame in 1..20) {
            val time = frame * 16L
            motion.onGyroscope(3.0f, time)
            motion.advance(time)
        }
        assertTrue(motion.flare > 0.5f)

        // Advance 5 seconds with no gyro movement
        for (frame in 21..350) {
            motion.advance(frame * 16L)
        }
        assertEquals(0f, motion.flare, 0.001f)
        assertEquals(0f, motion.backgroundSpin, 0.001f)
    }

    @Test
    fun retinaFocusDoesNothingWhenDisabled() {
        val motion = EyeMotion(Random(7))
        for (frame in 0..400) {
            motion.advance(frame * 25L, eyeFocusEnabled = false)
            assertEquals(1f, motion.eyeFocusScale, 0.0001f)
            assertEquals(0f, motion.eyeFlare, 0.0001f)
        }
    }

    @Test
    fun retinaFocusRandomlyAdjustsScaleAndFlaresWhenEnabled() {
        val motion = EyeMotion(Random(7))
        var minScale = 1f
        var maxScale = 1f
        var maxFlare = 0f
        var settledAfterFlare = false
        var sawFlare = false

        for (frame in 0..600) {
            motion.advance(frame * 25L, eyeFocusEnabled = true)
            minScale = minOf(minScale, motion.eyeFocusScale)
            maxScale = maxOf(maxScale, motion.eyeFocusScale)
            maxFlare = maxOf(maxFlare, motion.eyeFlare)
            if (motion.eyeFlare > 0.5f) sawFlare = true
            if (sawFlare && motion.eyeFlare == 0f && motion.eyeFocusScale == 1f) {
                settledAfterFlare = true
            }
            assertTrue(motion.eyeFlare in 0f..1f)
        }

        assertTrue("Expected retina constriction, minScale=$minScale", minScale < 0.85f)
        assertTrue("Expected retina dilation, maxScale=$maxScale", maxScale > 1.10f)
        assertTrue("Expected retina flare peak, maxFlare=$maxFlare", maxFlare > 0.9f)
        assertTrue("Expected focus to settle back to rest after flaring", settledAfterFlare)
    }

    @Test
    fun retinaStretchDoesNothingWhenDisabled() {
        val motion = EyeMotion(Random(7))
        for (frame in 0..400) {
            motion.advance(frame * 25L, eyeStretchEnabled = false)
            assertEquals(0f, motion.retinaStretch, 0.0001f)
        }
    }

    @Test
    fun retinaStretchSeparatesAndRetractsWhenEnabled() {
        val motion = EyeMotion(Random(7))
        var maxStretch = 0f
        var sawStretch = false
        var settledAfterStretch = false

        for (frame in 0..600) {
            motion.advance(frame * 25L, eyeStretchEnabled = true)
            maxStretch = maxOf(maxStretch, motion.retinaStretch)
            if (motion.retinaStretch > 0.8f) sawStretch = true
            if (sawStretch && motion.retinaStretch == 0f) {
                settledAfterStretch = true
            }
            assertTrue(motion.retinaStretch in 0f..1f)
        }

        assertTrue("Expected retina stretch peak > 0.9, was $maxStretch", maxStretch > 0.9f)
        assertTrue("Expected stretch to retract back to 0", settledAfterStretch)
    }

    @Test
    fun rustBuildsUpOverTimeAndClearsWhenDisabled() {
        val motion = EyeMotion(Random(7))
        for (frame in 0..600) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.RUST)
        }
        assertTrue("Expected heavy rust buildup, was ${motion.rustLevel}", motion.rustLevel > 0.9f)
        motion.advance(30_100L, shellEffect = ShellEffect.NONE)
        assertEquals(0f, motion.rustLevel, 0.0001f)
    }

    @Test
    fun rustMakesGazeAndShellAnimationSluggish() {
        val clean = EyeMotion(Random(7))
        val rusted = EyeMotion(Random(7))

        for (frame in 0..600) {
            val time = frame * 50L
            clean.advance(time, shellEffect = ShellEffect.NONE)
            rusted.advance(time, shellEffect = ShellEffect.RUST)
        }
        assertTrue(rusted.rustLevel > 0.95f)

        val phaseCleanStart = clean.phase
        val phaseRustedStart = rusted.phase
        clean.lookAt(100f, 50f, 100f, 100f, 30_000L, true)
        rusted.lookAt(100f, 50f, 100f, 100f, 30_000L, true)
        for (step in 1..10) {
            val time = 30_000L + step * 25L
            clean.advance(time, shellEffect = ShellEffect.NONE)
            rusted.advance(time, shellEffect = ShellEffect.RUST)
        }

        val cleanPhaseDelta = (clean.phase - phaseCleanStart + 1f) % 1f
        val rustedPhaseDelta = (rusted.phase - phaseRustedStart + 1f) % 1f
        assertTrue("Expected sluggish gaze under rust (${rusted.gazeX} vs ${clean.gazeX})", rusted.gazeX < clean.gazeX * 0.45f)
        assertTrue("Expected slower animation phase under rust ($rustedPhaseDelta vs $cleanPhaseDelta)", rustedPhaseDelta < cleanPhaseDelta * 0.4f)
    }

    @Test
    fun shakingShedsRustEmitsFallingFlakesAndRevivesGhost() {
        val motion = EyeMotion(Random(7))
        for (frame in 0..600) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.RUST)
        }
        assertTrue(motion.rustLevel > 0.95f)

        var sawFallingFlakes = false
        var peakReviveGlow = 0f
        for (step in 1..40) {
            val time = 30_000L + step * 50L
            motion.onShake(0.95f, time)
            motion.advance(time, shellEffect = ShellEffect.RUST)
            if (motion.rustParticles.isNotEmpty()) sawFallingFlakes = true
            peakReviveGlow = maxOf(peakReviveGlow, motion.reviveGlow)
        }

        assertEquals(0f, motion.rustLevel, 0.0001f)
        assertTrue("Expected rust flakes to fall off during shake", sawFallingFlakes)
        assertTrue("Expected revival glow surge when rust cleared, was $peakReviveGlow", peakReviveGlow > 0.75f)
    }

    @Test
    fun frostBuildsUpEmitsMistAndClearsWhenDisabled() {
        val motion = EyeMotion(Random(7))
        var sawFrostMist = false
        for (frame in 0..600) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.FROST)
            if (motion.frostParticles.any { it.kind == FrostParticleKind.MIST }) {
                sawFrostMist = true
            }
        }
        assertTrue("Expected heavy frost buildup, was ${motion.frostLevel}", motion.frostLevel > 0.9f)
        assertTrue("Expected ambient frost mist particles to be emitted", sawFrostMist)
        motion.advance(30_100L, shellEffect = ShellEffect.NONE)
        assertEquals(0f, motion.frostLevel, 0.0001f)
    }

    @Test
    fun frostSlowsGazeAndShellAnimation() {
        val clean = EyeMotion(Random(7))
        val frosted = EyeMotion(Random(7))

        for (frame in 0..600) {
            val time = frame * 50L
            clean.advance(time, shellEffect = ShellEffect.NONE)
            frosted.advance(time, shellEffect = ShellEffect.FROST)
        }
        assertTrue(frosted.frostLevel > 0.95f)

        val phaseCleanStart = clean.phase
        val phaseFrostedStart = frosted.phase
        clean.lookAt(100f, 50f, 100f, 100f, 30_000L, true)
        frosted.lookAt(100f, 50f, 100f, 100f, 30_000L, true)
        for (step in 1..10) {
            val time = 30_000L + step * 25L
            clean.advance(time, shellEffect = ShellEffect.NONE)
            frosted.advance(time, shellEffect = ShellEffect.FROST)
        }

        val cleanPhaseDelta = (clean.phase - phaseCleanStart + 1f) % 1f
        val frostedPhaseDelta = (frosted.phase - phaseFrostedStart + 1f) % 1f
        assertTrue("Expected sluggish gaze under frost (${frosted.gazeX} vs ${clean.gazeX})", frosted.gazeX < clean.gazeX * 0.45f)
        assertTrue("Expected slower animation phase under frost ($frostedPhaseDelta vs $cleanPhaseDelta)", frostedPhaseDelta < cleanPhaseDelta * 0.4f)
    }

    @Test
    fun shakingShattersIceEmitsShardsAndFreesGhost() {
        val motion = EyeMotion(Random(7))
        for (frame in 0..600) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.FROST)
        }
        assertTrue(motion.frostLevel > 0.95f)

        var sawIceShards = false
        var peakReviveGlow = 0f
        for (step in 1..40) {
            val time = 30_000L + step * 50L
            motion.onShake(0.95f, time)
            motion.advance(time, shellEffect = ShellEffect.FROST)
            if (motion.frostParticles.any { it.kind == FrostParticleKind.ICE_SHARD }) {
                sawIceShards = true
            }
            peakReviveGlow = maxOf(peakReviveGlow, motion.reviveGlow)
        }

        assertEquals(0f, motion.frostLevel, 0.0001f)
        assertTrue("Expected ice shards to shatter off during shake", sawIceShards)
        assertTrue("Expected revival glow surge when ice shattered, was $peakReviveGlow", peakReviveGlow > 0.75f)
    }

    @Test
    fun electricalSurgeActivatesAndFlaresSpikesOnShake() {
        val motion = EyeMotion(Random(7))
        var sawAmbientSparks = false
        var sawAmbientArcs = false
        var maxIdleArcs = 0
        for (frame in 0..40) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.ELECTRICAL_SURGE)
            if (motion.surgeSparks.isNotEmpty()) sawAmbientSparks = true
            if (motion.surgeArcs.isNotEmpty()) sawAmbientArcs = true
            maxIdleArcs = maxOf(maxIdleArcs, motion.surgeArcs.size)
        }
        assertTrue("Expected surge level near 1, was ${motion.surgeLevel}", motion.surgeLevel > 0.95f)
        assertTrue("Expected ambient surge sparks", sawAmbientSparks)
        assertTrue("Expected intermittent random static arcs at idle", sawAmbientArcs)
        assertTrue("Expected sparse intermittent arcs at idle (<= 8), was $maxIdleArcs", maxIdleArcs <= 8)
        assertEquals(0f, motion.surgeFlare, 0.0001f)

        var maxShakeArcs = 0
        for (step in 0..14) {
            val time = 2_050L + step * 33L
            motion.onShake(0.92f, time)
            motion.advance(time, shellEffect = ShellEffect.ELECTRICAL_SURGE)
            maxShakeArcs = maxOf(maxShakeArcs, motion.surgeArcs.size)
        }
        assertTrue("Expected shake to spike surgeFlare, was ${motion.surgeFlare}", motion.surgeFlare > 0.85f)
        assertTrue("Expected shake to spawn more static arcs ($maxShakeArcs > $maxIdleArcs)", maxShakeArcs > maxIdleArcs)

        // Advance without shaking; surgeFlare should decay back toward 0 while surgeLevel remains active
        for (step in 1..80) {
            motion.advance(2_550L + step * 50L, shellEffect = ShellEffect.ELECTRICAL_SURGE)
        }
        assertTrue("Expected surgeFlare to decay after shake, was ${motion.surgeFlare}", motion.surgeFlare < 0.05f)
        assertTrue("Expected surgeLevel to remain active, was ${motion.surgeLevel}", motion.surgeLevel > 0.95f)

        motion.advance(6_600L, shellEffect = ShellEffect.NONE)
        assertEquals(0f, motion.surgeLevel, 0.0001f)
        assertEquals(0f, motion.surgeFlare, 0.0001f)
    }

    @Test
    fun cosmicActivatesAndFlaresStardustOnShake() {
        val motion = EyeMotion(Random(7))
        var sawAmbientMotes = false
        var maxIdleMotes = 0
        for (frame in 0..40) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.COSMIC)
            if (motion.cosmicMotes.isNotEmpty()) sawAmbientMotes = true
            maxIdleMotes = maxOf(maxIdleMotes, motion.cosmicMotes.size)
        }
        assertTrue("Expected cosmic level near 1, was ${motion.cosmicLevel}", motion.cosmicLevel > 0.95f)
        assertTrue("Expected ambient stardust motes", sawAmbientMotes)
        assertEquals(0f, motion.cosmicFlare, 0.0001f)

        var maxMotesOnShake = 0
        for (step in 0..8) {
            val time = 2_050L + step * 33L
            motion.onShake(0.92f, time)
            motion.advance(time, shellEffect = ShellEffect.COSMIC)
            maxMotesOnShake = maxOf(maxMotesOnShake, motion.cosmicMotes.size)
        }
        assertTrue("Expected shake to spike cosmicFlare, was ${motion.cosmicFlare}", motion.cosmicFlare > 0.85f)
        assertTrue("Expected shake to burst stardust motes ($maxMotesOnShake > $maxIdleMotes)", maxMotesOnShake > maxIdleMotes)

        for (step in 1..80) {
            motion.advance(2_350L + step * 50L, shellEffect = ShellEffect.COSMIC)
        }
        assertTrue("Expected cosmicFlare to decay after shake, was ${motion.cosmicFlare}", motion.cosmicFlare < 0.05f)
        assertTrue("Expected cosmicLevel to remain active, was ${motion.cosmicLevel}", motion.cosmicLevel > 0.95f)

        motion.advance(6_400L, shellEffect = ShellEffect.NONE)
        assertEquals(0f, motion.cosmicLevel, 0.0001f)
        assertEquals(0f, motion.cosmicFlare, 0.0001f)
        for (step in 1..40) {
            motion.advance(6_400L + step * 50L, shellEffect = ShellEffect.NONE)
        }
        assertTrue("Expected cosmic motes to fade out when disabled", motion.cosmicMotes.isEmpty())
    }

    @Test
    fun floraGrowsProgressivelyAndScattersPetalsOnShake() {
        val motion = EyeMotion(Random(7))
        for (frame in 0..8) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.FLORA)
        }
        val earlyFlora = motion.floraLevel
        assertTrue("Expected initial moss/sprouts to appear quickly, was $earlyFlora", earlyFlora > 0.1f)

        var sawAmbientParticles = false
        var maxIdleParticles = 0
        for (frame in 9..360) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.FLORA)
            if (motion.floraParticles.isNotEmpty()) sawAmbientParticles = true
            maxIdleParticles = maxOf(maxIdleParticles, motion.floraParticles.size)
        }
        assertTrue("Expected full floral overgrowth after ~18s, was ${motion.floraLevel}", motion.floraLevel > 0.95f)
        assertTrue("Expected ambient pollen/petals during growth", sawAmbientParticles)
        assertEquals(0f, motion.floraFlare, 0.0001f)

        var maxShakeParticles = 0
        var sawPetalsOnShake = false
        for (step in 0..8) {
            val time = 18_050L + step * 33L
            motion.onShake(0.92f, time)
            motion.advance(time, shellEffect = ShellEffect.FLORA)
            maxShakeParticles = maxOf(maxShakeParticles, motion.floraParticles.size)
            if (motion.floraParticles.any { it.kind == FloraParticleKind.PETAL }) {
                sawPetalsOnShake = true
            }
        }
        assertTrue("Expected shake to spike floraFlare, was ${motion.floraFlare}", motion.floraFlare > 0.85f)
        assertTrue("Expected shake to scatter petals", sawPetalsOnShake)
        assertTrue("Expected shake to burst more flora particles ($maxShakeParticles > $maxIdleParticles)", maxShakeParticles > maxIdleParticles)

        for (step in 1..80) {
            motion.advance(18_350L + step * 50L, shellEffect = ShellEffect.FLORA)
        }
        assertTrue("Expected floraFlare to decay after shake, was ${motion.floraFlare}", motion.floraFlare < 0.05f)
        assertTrue("Expected floraLevel to remain grown, was ${motion.floraLevel}", motion.floraLevel > 0.95f)

        motion.advance(22_400L, shellEffect = ShellEffect.NONE)
        assertEquals(0f, motion.floraLevel, 0.0001f)
        assertEquals(0f, motion.floraFlare, 0.0001f)
        for (step in 1..50) {
            motion.advance(22_400L + step * 50L, shellEffect = ShellEffect.NONE)
        }
        assertTrue("Expected flora particles to fade out when disabled", motion.floraParticles.isEmpty())
    }

    @Test
    fun solarRadiatesFlamesAndRandomScorchMarks() {
        val motion = EyeMotion(Random(7))
        var sawTopPlumes = false
        var sawFlames = false
        var sawEmbers = false
        var sawSmoke = false
        var sawScorches = false
        var maxIdleScorches = 0
        for (frame in 0..50) {
            motion.advance(frame * 50L, shellEffect = ShellEffect.SOLAR)
            if (motion.solarParticles.any { it.kind == SolarParticleKind.TOP_PLUME && it.y < -1.3f }) sawTopPlumes = true
            if (motion.solarParticles.any { it.kind == SolarParticleKind.FLAME }) sawFlames = true
            if (motion.solarParticles.any { it.kind == SolarParticleKind.EMBER }) sawEmbers = true
            if (motion.solarParticles.any { it.kind == SolarParticleKind.SMOKE }) sawSmoke = true
            if (motion.scorchMarks.isNotEmpty()) sawScorches = true
            maxIdleScorches = maxOf(maxIdleScorches, motion.scorchMarks.size)
        }
        assertTrue("Expected solar level near 1, was ${motion.solarLevel}", motion.solarLevel > 0.95f)
        assertTrue("Expected large top flame plumes", sawTopPlumes)
        assertTrue("Expected radiating flames", sawFlames)
        assertTrue("Expected rising embers", sawEmbers)
        assertTrue("Expected rising smoke puffs", sawSmoke)
        assertTrue("Expected random scorch marks", sawScorches)
        assertEquals(0f, motion.solarFlare, 0.0001f)

        var maxShakeScorches = 0
        var maxShakeParticles = 0
        for (step in 0..10) {
            val time = 2_550L + step * 40L
            motion.onShake(0.92f, time)
            motion.advance(time, shellEffect = ShellEffect.SOLAR)
            maxShakeScorches = maxOf(maxShakeScorches, motion.scorchMarks.size)
            maxShakeParticles = maxOf(maxShakeParticles, motion.solarParticles.size)
        }
        assertTrue("Expected shake to spike solarFlare, was ${motion.solarFlare}", motion.solarFlare > 0.85f)
        assertTrue("Expected shake to ignite more scorches ($maxShakeScorches > $maxIdleScorches)", maxShakeScorches > maxIdleScorches)
        assertTrue("Expected shake to erupt flames & embers", maxShakeParticles >= 14)

        for (step in 1..80) {
            motion.advance(2_980L + step * 50L, shellEffect = ShellEffect.SOLAR)
        }
        assertTrue("Expected solarFlare to decay after shake, was ${motion.solarFlare}", motion.solarFlare < 0.05f)
        assertTrue("Expected solarLevel to remain active, was ${motion.solarLevel}", motion.solarLevel > 0.95f)

        motion.advance(7_050L, shellEffect = ShellEffect.NONE)
        assertEquals(0f, motion.solarLevel, 0.0001f)
        assertEquals(0f, motion.solarFlare, 0.0001f)
        assertTrue("Expected scorch marks to clear when disabled", motion.scorchMarks.isEmpty())
        for (step in 1..40) {
            motion.advance(7_050L + step * 50L, shellEffect = ShellEffect.NONE)
        }
        assertTrue("Expected solar particles to fade out when disabled", motion.solarParticles.isEmpty())
    }

    @Test
    fun batteryStateParsesChargingAndLowBatterySeverity() {
        val healthy = BatteryState.fromExtras(
            level = 80,
            scale = 100,
            status = BatteryManager.BATTERY_STATUS_DISCHARGING,
            plugged = 0,
        )
        assertEquals(0.80f, healthy.level, 0.0001f)
        assertFalse(healthy.isCharging)
        assertEquals(0f, healthy.lowBatterySeverity, 0.0001f)

        val chargingLow = BatteryState.fromExtras(
            level = 10,
            scale = 100,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            plugged = BatteryManager.BATTERY_PLUGGED_USB,
        )
        assertTrue(chargingLow.isCharging)
        assertEquals(0.10f, chargingLow.level, 0.0001f)
        assertEquals(0f, chargingLow.lowBatterySeverity, 0.0001f)

        val midLow = BatteryState(level = 0.125f, isCharging = false)
        assertEquals(0.50f, midLow.lowBatterySeverity, 0.001f)

        val critical = BatteryState(level = 0.04f, isCharging = false)
        assertEquals(1f, critical.lowBatterySeverity, 0.0001f)

        val full = BatteryState.fromExtras(
            level = 100,
            scale = 100,
            status = BatteryManager.BATTERY_STATUS_FULL,
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
        )
        assertTrue(full.isCharging)
        assertTrue(full.isFull)
        assertEquals(1f, full.level, 0.0001f)
    }

    @Test
    fun batteryChargingTracksProgressAndClearsGlitch() {
        val motion = EyeMotion(Random(7))
        motion.onBatteryChanged(BatteryState(level = 0.06f, isCharging = false))
        for (frame in 0..80) {
            motion.advance(frame * 33L)
        }
        assertTrue("Expected lowBatterySeverity > 0.85, was ${motion.lowBatterySeverity}", motion.lowBatterySeverity > 0.85f)

        // Plugging in switches to charging, pulses reviveGlow, and clears flicker/glitch
        motion.onBatteryChanged(BatteryState(level = 0.42f, isCharging = true))
        assertTrue("Expected batteryCharging to be true", motion.batteryCharging)
        assertTrue("Expected reviveGlow pulse on plug-in, was ${motion.reviveGlow}", motion.reviveGlow > 0.5f)
        for (frame in 81..160) {
            motion.advance(frame * 33L)
        }
        assertEquals(0.42f, motion.batteryLevel, 0.01f)
        assertEquals(0f, motion.lowBatterySeverity, 0.01f)
        assertEquals(1f, motion.eyeFlicker, 0.01f)
        assertEquals(0f, motion.glitchIntensity, 0.01f)
    }

    @Test
    fun lowBatteryFlickersEyeAndWorsensGlitchAsLevelDrops() {
        val mildMotion = EyeMotion(Random(11))
        mildMotion.onBatteryChanged(BatteryState(level = 0.16f, isCharging = false))
        var mildMinFlicker = 1f
        var mildMaxGlitch = 0f
        var mildGlitchFrames = 0
        for (frame in 0..240) {
            mildMotion.advance(frame * 33L)
            mildMinFlicker = minOf(mildMinFlicker, mildMotion.eyeFlicker)
            mildMaxGlitch = maxOf(mildMaxGlitch, mildMotion.glitchIntensity)
            if (mildMotion.glitchIntensity > 0.15f) mildGlitchFrames++
        }

        val criticalMotion = EyeMotion(Random(11))
        criticalMotion.onBatteryChanged(BatteryState(level = 0.04f, isCharging = false))
        var criticalMinFlicker = 1f
        var criticalMaxGlitch = 0f
        var criticalGlitchFrames = 0
        var sawGlitchOffset = false
        for (frame in 0..240) {
            criticalMotion.advance(frame * 33L)
            criticalMinFlicker = minOf(criticalMinFlicker, criticalMotion.eyeFlicker)
            criticalMaxGlitch = maxOf(criticalMaxGlitch, criticalMotion.glitchIntensity)
            if (criticalMotion.glitchIntensity > 0.15f) criticalGlitchFrames++
            if (abs(criticalMotion.glitchOffsetX) > 0.02f) sawGlitchOffset = true
        }

        assertTrue("Expected mild low battery to begin flickering ($mildMinFlicker < 0.85)", mildMinFlicker < 0.85f)
        assertTrue("Expected critical battery to flicker deeper ($criticalMinFlicker < $mildMinFlicker)", criticalMinFlicker < mildMinFlicker)
        assertTrue("Expected critical battery to drop near blackout ($criticalMinFlicker < 0.25)", criticalMinFlicker < 0.25f)
        assertTrue("Expected critical battery to glitch stronger ($criticalMaxGlitch > $mildMaxGlitch)", criticalMaxGlitch > mildMaxGlitch)
        assertTrue("Expected critical battery to glitch more frequently ($criticalGlitchFrames > $mildGlitchFrames)", criticalGlitchFrames > mildGlitchFrames)
        assertTrue("Expected glitch offset displacement at critical battery", sawGlitchOffset)
    }

    @Test
    fun unlockTriggersShellFlareSpinAndDecaysToRest() {
        val motion = EyeMotion(Random(7))
        motion.advance(0L)
        motion.onUnlock(16L)

        var peakFlare = 0f
        var peakSpin = 0f
        var peakReviveGlow = 0f
        for (i in 1..25) {
            motion.advance(i * 16L)
            peakFlare = maxOf(peakFlare, motion.flare)
            peakSpin = maxOf(peakSpin, motion.backgroundSpin)
            peakReviveGlow = maxOf(peakReviveGlow, motion.reviveGlow)
        }

        assertTrue("Expected unlock to flare shell strongly ($peakFlare > 0.7)", peakFlare > 0.7f)
        assertTrue("Expected unlock to trigger wake glow ($peakReviveGlow > 0.5)", peakReviveGlow > 0.5f)
        assertTrue("Expected unlock to spin background shell ($peakSpin > 10)", peakSpin > 10f)

        // Advance ~4 seconds without further input and confirm it settles back to rest
        var now = 25 * 16L
        repeat(120) {
            now += 33L
            motion.advance(now)
        }
        assertTrue("Expected unlock flare to decay back near zero (${motion.flare})", motion.flare < 0.02f)
    }

    @Test
    fun unlockRightBeforeVisibilityResumeStillFlares() {
        val motion = EyeMotion(Random(9))
        motion.advance(1_000L)
        motion.pause(1_050L)

        // ACTION_USER_PRESENT arrives 80ms before wallpaper becomes visible again
        motion.onUnlock(5_000L)
        motion.advance(5_080L, shellEffect = ShellEffect.COSMIC) // First frame after pause (establishes lastFrame)
        var peakFlare = 0f
        var peakCosmicFlare = 0f
        for (i in 1..20) {
            motion.advance(5_080L + i * 16L, shellEffect = ShellEffect.COSMIC)
            peakFlare = maxOf(peakFlare, motion.flare)
            peakCosmicFlare = maxOf(peakCosmicFlare, motion.cosmicFlare)
        }

        assertTrue("Expected unlock flare after pause ($peakFlare > 0.65)", peakFlare > 0.65f)
        assertTrue("Expected cosmic shell effect wake pulse ($peakCosmicFlare > 0.35)", peakCosmicFlare > 0.35f)
    }

    @Test
    fun staleUnlockExpiresWithoutFlaring() {
        val motion = EyeMotion(Random(13))
        motion.advance(1_000L)
        motion.pause(1_050L)

        // User unlocks into another app and only returns to home screen 10 seconds later
        motion.onUnlock(2_000L)
        motion.advance(12_000L)
        var peakFlare = 0f
        for (i in 1..20) {
            motion.advance(12_000L + i * 16L)
            peakFlare = maxOf(peakFlare, motion.flare)
        }

        assertEquals(0f, peakFlare, 0.001f)
    }

    @Test
    fun deviceThermalStateMapsCoolAverageWarmAndHotThresholds() {
        val cool = DeviceThermalState.fromRaw(batteryTempTenthsC = 210)
        assertEquals(21.0f, cool.temperatureC, 0.01f)
        assertEquals(0f, cool.heatStress, 0.001f)
        assertTrue("Expected faster buildup when cool (${cool.frostBuildMultiplier})", cool.frostBuildMultiplier > 1.4f)
        assertEquals(1f, cool.frostMaxLevel, 0.001f)
        assertEquals(0f, cool.frostSelfBreakRate, 0.001f)

        val normal = DeviceThermalState.fromRaw(batteryTempTenthsC = 310)
        assertEquals(0f, normal.heatStress, 0.001f)
        assertEquals(1f, normal.frostBuildMultiplier, 0.01f)
        assertEquals(0f, normal.frostSelfBreakRate, 0.001f)

        val aboveAverage = DeviceThermalState.fromRaw(batteryTempTenthsC = 370)
        assertTrue("Expected positive heat stress above average (${aboveAverage.heatStress})", aboveAverage.heatStress > 0.1f)
        assertTrue("Expected self-break rate above average (${aboveAverage.frostSelfBreakRate})", aboveAverage.frostSelfBreakRate > 0f)
        assertTrue("Expected reduced frost ceiling (${aboveAverage.frostMaxLevel})", aboveAverage.frostMaxLevel < 1f)

        val hot = DeviceThermalState.fromRaw(batteryTempTenthsC = 420)
        assertTrue("Expected elevated heat stress when hot (${hot.heatStress})", hot.heatStress > 0.65f)
        assertEquals(0f, hot.frostBuildMultiplier, 0.001f)
        assertEquals(0f, hot.frostMaxLevel, 0.001f)
        assertTrue("Expected fast self-break when hot (${hot.frostSelfBreakRate})", hot.frostSelfBreakRate > aboveAverage.frostSelfBreakRate)

        val throttled = DeviceThermalState.fromRaw(
            batteryTempTenthsC = 330,
            thermalStatus = DeviceThermalState.THERMAL_STATUS_MODERATE,
        )
        assertEquals(0f, throttled.frostBuildMultiplier, 0.001f)
        assertEquals(0f, throttled.frostMaxLevel, 0.001f)
        assertTrue("Expected OS thermal throttling to raise heatStress (${throttled.heatStress})", throttled.heatStress >= 0.5f)
    }

    @Test
    fun frostBuildsFasterWhenCoolAndNeverBuildsWhenInternalTempTooHigh() {
        val coolMotion = EyeMotion(Random(21))
        coolMotion.onThermalChanged(DeviceThermalState(temperatureC = 20.0f))

        val warmEdgeMotion = EyeMotion(Random(21))
        warmEdgeMotion.onThermalChanged(DeviceThermalState(temperatureC = 34.5f))

        val hotMotion = EyeMotion(Random(21))
        hotMotion.onThermalChanged(DeviceThermalState(temperatureC = 41.5f))

        var now = 0L
        repeat(150) { // ~5 seconds
            now += 33L
            coolMotion.advance(now, shellEffect = ShellEffect.FROST)
            warmEdgeMotion.advance(now, shellEffect = ShellEffect.FROST)
            hotMotion.advance(now, shellEffect = ShellEffect.FROST)
        }

        assertTrue(
            "Expected cool device (${coolMotion.frostLevel}) to build frost faster than warm-normal (${warmEdgeMotion.frostLevel})",
            coolMotion.frostLevel > warmEdgeMotion.frostLevel * 1.6f,
        )
        assertEquals(
            "Expected hot device to never build up frost",
            0f,
            hotMotion.frostLevel,
            0.0001f,
        )
    }

    @Test
    fun aboveAverageTemperatureBreaksOffExistingFrostAndStressesRetina() {
        val motion = EyeMotion(Random(33))
        motion.onThermalChanged(DeviceThermalState(temperatureC = 24.0f))

        var now = 0L
        // Build substantial frost while cool
        repeat(350) {
            now += 33L
            motion.advance(now, shellEffect = ShellEffect.FROST)
        }
        val builtFrost = motion.frostLevel
        assertTrue("Expected frost coat to build while cool ($builtFrost > 0.5)", builtFrost > 0.5f)
        assertEquals(0f, motion.thermalStress, 0.01f)

        // Device heats up above average internal temperature (no shake!)
        motion.onThermalChanged(DeviceThermalState(temperatureC = 41.0f))
        var sawThermalIceShard = false
        var sawRetinaTremor = false
        repeat(240) { // ~8 seconds
            now += 33L
            motion.advance(now, shellEffect = ShellEffect.FROST)
            if (motion.frostParticles.any { it.kind == FrostParticleKind.ICE_SHARD }) {
                sawThermalIceShard = true
            }
            if (kotlin.math.abs(motion.thermalJitterX) > 0.002f || kotlin.math.abs(motion.thermalJitterY) > 0.002f) {
                sawRetinaTremor = true
            }
        }

        assertTrue("Expected frost to fracture and shed ice shards on its own", sawThermalIceShard)
        assertEquals("Expected existing frost to break off completely when hot", 0f, motion.frostLevel, 0.01f)
        assertTrue("Expected retina thermal stress to rise (${motion.thermalStress})", motion.thermalStress > 0.55f)
        assertTrue("Expected strained retina micro-tremor under heat", sawRetinaTremor)

        // Cooling back down clears thermal stress cleanly
        motion.onThermalChanged(DeviceThermalState(temperatureC = 30.0f))
        repeat(150) {
            now += 33L
            motion.advance(now, shellEffect = ShellEffect.FROST)
        }
        assertTrue("Expected thermal stress to ease back down (${motion.thermalStress})", motion.thermalStress < 0.05f)
    }

    @Test
    fun electricalSurgeChargingActivatesDistinctOverchargedFlare() {
        val motion = EyeMotion(Random(42))
        motion.onBatteryChanged(BatteryState(level = 0.65f, isCharging = false))
        motion.advance(0L, shellEffect = ShellEffect.ELECTRICAL_SURGE)

        // While NOT charging, gyro movement flares normally but chargingSurgeFlare stays 0
        var now = 0L
        repeat(15) {
            now += 33L
            motion.onGyroscope(4.5f, now)
            motion.advance(now, shellEffect = ShellEffect.ELECTRICAL_SURGE)
        }
        assertTrue("Expected normal flare while unplugged (${motion.flare})", motion.flare > 0.5f)
        assertEquals(0f, motion.chargingSurgeFlare, 0.001f)

        // Plugging in while Electrical Surge is active triggers an immediate overcharged dynamo flare
        motion.onBatteryChanged(BatteryState(level = 0.66f, isCharging = true))
        now += 33L
        motion.advance(now, shellEffect = ShellEffect.ELECTRICAL_SURGE)
        assertTrue(
            "Expected immediate chargingSurgeFlare kick on plug-in (${motion.chargingSurgeFlare})",
            motion.chargingSurgeFlare > 0.7f,
        )

        // Let it settle, then verify gyro movement while charging re-triggers chargingSurgeFlare
        repeat(140) {
            now += 33L
            motion.advance(now, shellEffect = ShellEffect.ELECTRICAL_SURGE)
        }
        assertTrue("Expected chargingSurgeFlare to decay when idle (${motion.chargingSurgeFlare})", motion.chargingSurgeFlare < 0.05f)

        repeat(12) {
            now += 33L
            motion.onGyroscope(4.5f, now)
            motion.advance(now, shellEffect = ShellEffect.ELECTRICAL_SURGE)
        }
        assertTrue(
            "Expected gyro flare while charging to energize chargingSurgeFlare (${motion.chargingSurgeFlare})",
            motion.chargingSurgeFlare > 0.7f,
        )
        assertTrue("Expected orbital sparks during charging surge flare", motion.surgeSparks.isNotEmpty())

        // Unplugging clears chargingSurgeFlare cleanly
        motion.onBatteryChanged(BatteryState(level = 0.68f, isCharging = false))
        repeat(45) {
            now += 33L
            motion.advance(now, shellEffect = ShellEffect.ELECTRICAL_SURGE)
        }
        assertTrue("Expected chargingSurgeFlare to clear after unplugging (${motion.chargingSurgeFlare})", motion.chargingSurgeFlare < 0.02f)
    }

    @Test
    fun chargingSurgeFlareStaysZeroForOtherShellEffects() {
        val motion = EyeMotion(Random(44))
        motion.onBatteryChanged(BatteryState(level = 0.80f, isCharging = true))
        motion.advance(0L, shellEffect = ShellEffect.COSMIC)

        var now = 0L
        repeat(20) {
            now += 33L
            motion.onGyroscope(4.5f, now)
            motion.onShake(0.9f, now)
            motion.advance(now, shellEffect = ShellEffect.COSMIC)
        }

        assertEquals(0f, motion.chargingSurgeFlare, 0.0001f)
    }

    @Test
    fun sphereShellStyleSpawnsScorchesInsideCircularBoundsAndClearsOnSwap() {
        val motion = EyeMotion(Random(77))
        motion.advance(0L, shellEffect = ShellEffect.SOLAR, shellStyle = GhostShellStyle.SPHERE)

        var now = 0L
        var sawSphereScorches = false
        repeat(60) {
            now += 50L
            motion.advance(now, shellEffect = ShellEffect.SOLAR, shellStyle = GhostShellStyle.SPHERE)
            if (motion.scorchMarks.isNotEmpty()) {
                sawSphereScorches = true
                for (mark in motion.scorchMarks) {
                    val dist = hypot(mark.x, mark.y)
                    assertTrue("Scorch mark outside sphere radius ($dist)", dist <= 3.05f)
                }
            }
        }
        assertTrue("Expected sphere scorch marks to spawn", sawSphereScorches)

        // Swapping shell style clears previous shell's scorch coordinates cleanly
        motion.advance(now + 50L, shellEffect = ShellEffect.SOLAR, shellStyle = GhostShellStyle.CLASSIC)
        assertTrue("Expected scorch marks to reset when swapping shell style", motion.scorchMarks.isEmpty())
    }

    @Test
    fun sphereSolarEmitsFlamesFromOpenSides() {
        val motion = EyeMotion(Random(91))
        var sawRightSidePlume = false
        var sawLeftSidePlume = false
        var now = 0L
        repeat(80) {
            now += 50L
            motion.advance(now, shellEffect = ShellEffect.SOLAR, shellStyle = GhostShellStyle.SPHERE)
            for (particle in motion.solarParticles) {
                if (particle.kind == SolarParticleKind.TOP_PLUME || particle.kind == SolarParticleKind.FLAME) {
                    if (particle.x > 1.9f && particle.vx > 0.5f && kotlin.math.abs(particle.y) < 1.2f) {
                        sawRightSidePlume = true
                    }
                    if (particle.x < -1.9f && particle.vx < -0.5f && kotlin.math.abs(particle.y) < 1.2f) {
                        sawLeftSidePlume = true
                    }
                }
            }
        }
        assertTrue("Expected solar flame plumes emerging from open right side", sawRightSidePlume)
        assertTrue("Expected solar flame plumes emerging from open left side", sawLeftSidePlume)
    }

    @Test
    fun flashlightStateAggregatesMultipleCamerasAndStrengthLevels() {
        val offState = FlashlightState.fromActiveTorches(mapOf("0" to false, "1" to false))
        assertFalse(offState.isOn)
        assertEquals(0f, offState.effectiveLevel, 0.0001f)

        val dimState = FlashlightState.fromActiveTorches(
            torchStates = mapOf("0" to true, "1" to false),
            torchStrengths = mapOf("0" to 0.25f, "1" to 1f),
        )
        assertTrue(dimState.isOn)
        assertEquals(0.25f, dimState.strengthFraction, 0.0001f)
        assertEquals(0.685f, dimState.effectiveLevel, 0.001f)

        val multiActive = FlashlightState.fromActiveTorches(
            torchStates = mapOf("0" to true, "1" to true),
            torchStrengths = mapOf("0" to 0.30f, "1" to 0.90f),
        )
        assertTrue(multiActive.isOn)
        assertEquals(0.90f, multiActive.strengthFraction, 0.0001f)
        assertTrue(multiActive.effectiveLevel > dimState.effectiveLevel)
    }

    @Test
    fun flashlightFlaresShellHoldsSteadyEyeAndDecaysWhenOff() {
        val motion = EyeMotion(Random(7))
        motion.advance(0L)
        assertEquals(0f, motion.flashlightLevel, 0.0001f)

        motion.onFlashlightChanged(FlashlightState(isOn = true, strengthFraction = 1f))
        var now = 0L
        repeat(150) {
            now += 33L
            motion.advance(now)
            assertEquals("Expected blink to stay open while flashlight is active", 0f, motion.blink, 0.0001f)
        }
        assertTrue("Expected flashlightLevel near 1.0, was ${motion.flashlightLevel}", motion.flashlightLevel > 0.95f)
        assertTrue("Expected shell flare near 0.92, was ${motion.flare}", motion.flare > 0.85f)
        assertEquals("Expected rear shell spin to stay steady when flashlight is on without gyro motion", 0f, motion.backgroundSpin, 0.0001f)

        // Dimmer torch strength scales flashlightLevel smoothly
        motion.onFlashlightChanged(FlashlightState(isOn = true, strengthFraction = 0.20f))
        repeat(60) {
            now += 33L
            motion.advance(now)
        }
        assertTrue("Expected dimmer torch strength to lower flashlightLevel (${motion.flashlightLevel})", motion.flashlightLevel in 0.60f..0.75f)

        // Turning off settles both flashlightLevel and flare cleanly
        motion.onFlashlightChanged(FlashlightState(isOn = false))
        repeat(90) {
            now += 33L
            motion.advance(now)
        }
        assertTrue("Expected flashlightLevel to decay to rest (${motion.flashlightLevel})", motion.flashlightLevel < 0.01f)
        assertTrue("Expected shell flare to decay to rest (${motion.flare})", motion.flare < 0.01f)
    }

    @Test
    fun allShellStyles_createDistinctImplementationsAndEmitterProfiles() {
        val expectedClasses = mapOf(
            GhostShellStyle.CLASSIC to ClassicGhostShell::class.java,
            GhostShellStyle.SPHERE to SphereGhostShell::class.java,
            GhostShellStyle.HEX_BASTION to HexBastionGhostShell::class.java,
            GhostShellStyle.ASTROLABE to AstrolabeGhostShell::class.java,
            GhostShellStyle.VALKYRIE to ValkyrieGhostShell::class.java,
            GhostShellStyle.PRISM_MONOLITH to PrismMonolithGhostShell::class.java,
            GhostShellStyle.LUCENT_COWL to LucentCowlGhostShell::class.java,
        )
        assertEquals(GhostShellStyle.entries.size, expectedClasses.size)
        for (style in GhostShellStyle.entries) {
            val shell = createGhostShell(style)
            assertEquals(expectedClasses[style], shell.javaClass)

            val profile = emitterProfileFor(style)
            val nodes = profile.chargingCageNodes(shimmer = 0.4f, flare = 0.5f, chargingSurgeFlare = 0.8f)
            assertTrue("Expected >= 4 charging cage nodes for $style", nodes.size >= 4)

            val rng = Random(42)
            val arc = profile.createShellEdgeArc(1f, -1f, burst = 0.7f, random = rng)
            assertTrue("Expected finite shell edge arc for $style", arc.x1.isFinite() && arc.y2.isFinite())
            val spike = profile.createOutwardSpikeArc(-1f, 1f, burst = 0.8f, random = rng)
            assertTrue("Expected finite outward spike arc for $style", spike.x2.isFinite() && spike.y2.isFinite())
        }
    }

    @Test
    fun allShellStyles_emitFiniteSolarAndSurgeParticlesAndClearScorchesOnSwap() {
        val motion = EyeMotion(Random(123))
        var now = 0L
        for (style in GhostShellStyle.entries) {
            now += 50L
            motion.advance(now, shellEffect = ShellEffect.SOLAR, shellStyle = style)
            assertTrue("Expected scorch marks to clear on transition to $style", motion.scorchMarks.isEmpty())

            repeat(50) {
                now += 50L
                motion.onShake(0.65f, now)
                motion.advance(now, shellEffect = ShellEffect.SOLAR, shellStyle = style)
            }
            assertTrue("Expected solar particles for $style", motion.solarParticles.isNotEmpty())
            assertTrue(
                "Expected finite scorch coordinates for $style",
                motion.scorchMarks.all { it.x.isFinite() && it.y.isFinite() && hypot(it.x, it.y) <= 4.5f },
            )

            repeat(25) {
                now += 33L
                motion.onGyroscope(3.2f, now)
                motion.onBatteryChanged(BatteryState(level = 0.75f, isCharging = true))
                motion.advance(now, shellEffect = ShellEffect.ELECTRICAL_SURGE, shellStyle = style)
            }
            assertTrue("Expected surge arcs for $style", motion.surgeArcs.isNotEmpty())
            assertTrue(
                "Expected finite surge arc coordinates for $style",
                motion.surgeArcs.all { it.x1.isFinite() && it.y1.isFinite() && it.x2.isFinite() && it.y2.isFinite() },
            )
        }
    }

    @Test
    fun eyeTrackingMovesGazeInsideLensAndRelaxesAfterHoldWindow() {
        val motion = EyeMotion(Random(31))
        motion.advance(1_000L)
        for (step in 1..40) {
            val now = 1_000L + step * 16L
            motion.onEyeTracking(normX = 1f, normY = -1f, now = now)
            motion.advance(now)
        }
        assertTrue("Expected +gazeX when eyes look right (${motion.gazeX})", motion.gazeX > 0.14f)
        assertTrue("Expected -gazeY when eyes look up (${motion.gazeY})", motion.gazeY < -0.14f)
        assertTrue(
            "Expected eye-tracked gaze to stay inside MAX_GAZE radius",
            hypot(motion.gazeX, motion.gazeY) <= 0.2401f,
        )

        // Advance past EYE_TRACK_HOLD_MILLIS (750ms) + relaxation time with no new eye samples.
        var now = 1_000L + 40 * 16L
        repeat(80) {
            now += 33L
            motion.advance(now)
        }
        assertTrue("Expected gazeX to relax back toward center (${motion.gazeX})", motion.gazeX < 0.01f)
        assertTrue("Expected gazeY to relax back toward center (${motion.gazeY})", motion.gazeY > -0.01f)
    }

    @Test
    fun touchOverridesEyeTrackingAndHandsBackCleanlyAfterTouchHold() {
        val motion = EyeMotion(Random(37))
        motion.advance(0L)
        // Start looking left via eye tracking.
        for (i in 1..30) {
            val t = i * 16L
            motion.onEyeTracking(normX = -1f, normY = 0f, now = t)
            motion.advance(t)
        }
        assertTrue("Expected eye tracking left (${motion.gazeX})", motion.gazeX < -0.18f)

        // User touches right side of screen -> touch must win even while eye samples continue.
        var t = 30 * 16L
        motion.lookAt(100f, 50f, 100f, 100f, t, isTouching = true)
        repeat(40) {
            t += 16L
            motion.onEyeTracking(normX = -1f, normY = 0f, now = t)
            motion.advance(t)
        }
        assertTrue("Expected active touch to override eye tracking (${motion.gazeX})", motion.gazeX > 0.18f)

        // Release touch and advance past 4s touch hold while feeding eye samples -> resumes eye tracking.
        motion.release(t)
        repeat(160) {
            t += 33L
            motion.onEyeTracking(normX = -1f, normY = 0f, now = t)
            motion.advance(t)
        }
        assertTrue("Expected eye tracking to resume after touch hold (${motion.gazeX})", motion.gazeX < -0.18f)
    }

    @Test
    fun eyeTrackingStrongBlinkMirrorsBlinkAndClearStopsTracking() {
        val motion = EyeMotion(Random(41))
        motion.advance(1_000L)
        motion.onEyeTracking(normX = 0.8f, normY = 0.2f, now = 1_016L, blinkStrength = 0.85f)
        motion.advance(1_016L)
        motion.advance(1_116L)
        assertTrue("Expected strong user blink to trigger Ghost blink (${motion.blink})", motion.blink >= 0.9f)

        motion.clearEyeTracking()
        var now = 1_116L
        repeat(60) {
            now += 33L
            motion.advance(now)
        }
        assertTrue("Expected clearEyeTracking to return gaze to center (${motion.gazeX})", motion.gazeX < 0.01f)
    }

    @Test
    fun notificationArrivalGlancesUpwardFlaresAndEmitsPingWave() {
        val motion = EyeMotion(Random(53))
        motion.advance(1_000L)
        motion.onNotificationState(unreadCount = 2)
        motion.onNotificationArrived(now = 1_016L)

        var minGazeY = 0f
        var peakAlertFlare = 0f
        var peakShellFlare = 0f
        var maxPingProgress = 0f
        var now = 1_016L

        repeat(45) {
            motion.advance(now)
            minGazeY = minOf(minGazeY, motion.gazeY)
            peakAlertFlare = maxOf(peakAlertFlare, motion.notificationAlertFlare)
            peakShellFlare = maxOf(peakShellFlare, motion.flare)
            maxPingProgress = maxOf(maxPingProgress, motion.notificationPingProgress)
            now += 33L
        }

        assertTrue("Expected upward status-bar glance (minGazeY=$minGazeY)", minGazeY < -0.15f)
        assertTrue("Expected notification alert flare > 0.6 ($peakAlertFlare)", peakAlertFlare > 0.6f)
        assertTrue("Expected shell flare reaction > 0.4 ($peakShellFlare)", peakShellFlare > 0.4f)
        assertTrue("Expected ping wave to travel outward ($maxPingProgress)", maxPingProgress > 0.75f)
        assertTrue("Expected unread beacon to stay illuminated (${motion.notificationBeaconLevel})", motion.notificationBeaconLevel > 0.9f)

        // Advance well past glance window + ping duration + flare decay; gaze relaxes while unread beacon stays lit
        repeat(100) {
            motion.advance(now)
            now += 33L
        }
        assertEquals("Expected ping wave to reset after completion", 0f, motion.notificationPingProgress, 0.0001f)
        assertTrue("Expected alert flare to settle (${motion.notificationAlertFlare})", motion.notificationAlertFlare < 0.02f)
        assertTrue("Expected upward glance to relax back to center (${motion.gazeY})", motion.gazeY > -0.02f)
        assertEquals("Expected unread beacon to remain active", 1f, motion.notificationBeaconLevel, 0.01f)
    }

    @Test
    fun touchAndEyeTrackingOverrideNotificationGlanceAndBeaconClearsWhenRead() {
        val motion = EyeMotion(Random(59))
        motion.advance(0L)
        motion.onNotificationState(unreadCount = 1)
        motion.onNotificationArrived(now = 16L)

        // Active touch looking right/down must override the upward notification glance
        var now = 16L
        motion.lookAt(100f, 100f, 100f, 100f, now, isTouching = true)
        repeat(35) {
            motion.advance(now)
            now += 16L
        }
        assertTrue("Expected touch to override upward glance (gazeY=${motion.gazeY})", motion.gazeY > 0.10f)
        motion.release(now)

        // Fresh motion: active eye tracking looking downward overrides notification glance too
        val tracked = EyeMotion(Random(61))
        tracked.advance(0L)
        tracked.onNotificationArrived(now = 16L)
        var t = 16L
        repeat(35) {
            tracked.onEyeTracking(normX = 0f, normY = 1f, now = t)
            tracked.advance(t)
            t += 16L
        }
        assertTrue("Expected eye tracking to override notification glance (gazeY=${tracked.gazeY})", tracked.gazeY > 0.12f)

        // Clearing notifications fades the unread beacon back to 0 cleanly
        motion.onNotificationState(unreadCount = 0)
        repeat(50) {
            motion.advance(now)
            now += 33L
        }
        assertEquals("Expected unread beacon to extinguish when read", 0f, motion.notificationBeaconLevel, 0.005f)
    }

    @Test
    fun deviceThermalStateRampsSolarOverdriveAboveAverageTemperature() {
        val normal = DeviceThermalState.fromRaw(batteryTempTenthsC = 310)
        assertEquals(1f, normal.solarSpawnMultiplier, 0.001f)
        assertEquals(0f, normal.solarThermalFlareFloor, 0.001f)

        val warm = DeviceThermalState.fromRaw(batteryTempTenthsC = 385)
        assertTrue("Expected warm device to increase solar spawn multiplier (${warm.solarSpawnMultiplier})", warm.solarSpawnMultiplier > 1.3f)
        assertTrue("Expected warm device to raise solar flare floor (${warm.solarThermalFlareFloor})", warm.solarThermalFlareFloor > 0.15f)

        val hot = DeviceThermalState.fromRaw(batteryTempTenthsC = 430)
        assertTrue("Expected hot device to push solar spawn multiplier > 2.0 (${hot.solarSpawnMultiplier})", hot.solarSpawnMultiplier > 2.0f)
        assertTrue("Expected hot device to push solar flare floor > 0.55 (${hot.solarThermalFlareFloor})", hot.solarThermalFlareFloor > 0.55f)

        val throttled = DeviceThermalState.fromRaw(
            batteryTempTenthsC = 320,
            thermalStatus = DeviceThermalState.THERMAL_STATUS_SEVERE,
        )
        assertTrue("Expected OS thermal throttling to trigger aggressive solar flare (${throttled.solarThermalFlareFloor})", throttled.solarThermalFlareFloor > 0.60f)
    }

    @Test
    fun solarFlamesGrowMoreAggressiveWhenDeviceIsHotAndCalmDownWhenCooled() {
        val normalMotion = EyeMotion(Random(71))
        normalMotion.onThermalChanged(DeviceThermalState(temperatureC = 31.0f))

        val hotMotion = EyeMotion(Random(71))
        hotMotion.onThermalChanged(DeviceThermalState(temperatureC = 42.5f))

        var now = 0L
        var normalPeakParticles = 0
        var hotPeakParticles = 0
        var normalPeakScorches = 0
        var hotPeakScorches = 0
        repeat(90) {
            now += 33L
            normalMotion.advance(now, shellEffect = ShellEffect.SOLAR)
            hotMotion.advance(now, shellEffect = ShellEffect.SOLAR)
            normalPeakParticles = maxOf(normalPeakParticles, normalMotion.solarParticles.size)
            hotPeakParticles = maxOf(hotPeakParticles, hotMotion.solarParticles.size)
            normalPeakScorches = maxOf(normalPeakScorches, normalMotion.scorchMarks.size)
            hotPeakScorches = maxOf(hotPeakScorches, hotMotion.scorchMarks.size)
        }

        assertEquals("Expected calm solarFlare at normal temp", 0f, normalMotion.solarFlare, 0.001f)
        assertTrue("Expected sustained elevated solarFlare when hot (${hotMotion.solarFlare})", hotMotion.solarFlare > 0.50f)
        assertTrue("Expected hotter device to flare shell open (${hotMotion.flare} > ${normalMotion.flare})", hotMotion.flare > normalMotion.flare + 0.25f)
        assertTrue(
            "Expected hotter device to emit significantly more solar particles ($hotPeakParticles vs $normalPeakParticles)",
            hotPeakParticles > normalPeakParticles * 1.6f,
        )
        assertTrue(
            "Expected hotter device to ignite more scorch marks ($hotPeakScorches >= $normalPeakScorches)",
            hotPeakScorches >= normalPeakScorches,
        )

        // Shaking while hot spikes even higher, then settles back to the hot thermal floor (not 0)
        repeat(8) {
            now += 33L
            hotMotion.onShake(0.95f, now)
            hotMotion.advance(now, shellEffect = ShellEffect.SOLAR)
        }
        assertTrue("Expected shake while hot to spike solarFlare (${hotMotion.solarFlare})", hotMotion.solarFlare > 0.85f)

        repeat(100) {
            now += 33L
            hotMotion.advance(now, shellEffect = ShellEffect.SOLAR)
        }
        assertTrue("Expected solarFlare to settle at elevated thermal floor (${hotMotion.solarFlare})", hotMotion.solarFlare > 0.50f)

        // Cooling back down relaxes solarFlare smoothly back to 0
        hotMotion.onThermalChanged(DeviceThermalState(temperatureC = 30.0f))
        repeat(160) {
            now += 33L
            hotMotion.advance(now, shellEffect = ShellEffect.SOLAR)
        }
        assertTrue("Expected solarFlare to calm down after device cools (${hotMotion.solarFlare})", hotMotion.solarFlare < 0.02f)
    }

    @Test
    fun genderPersonalityDifferentiatesGazeSpeedTiltAndDoubleBlinks() {
        val neutralMotion = EyeMotion(Random(17))
        val maleMotion = EyeMotion(Random(17))
        val femaleMotion = EyeMotion(Random(17))

        var now = 0L
        neutralMotion.advance(now, ghostGender = GhostGender.NEUTRAL)
        maleMotion.advance(now, ghostGender = GhostGender.MALE)
        femaleMotion.advance(now, ghostGender = GhostGender.FEMALE)

        // Tap right edge: Male should lock on snappier than Neutral, and Neutral snappier than Female
        neutralMotion.lookAt(100f, 50f, 100f, 100f, now, isTouching = true)
        maleMotion.lookAt(100f, 50f, 100f, 100f, now, isTouching = true)
        femaleMotion.lookAt(100f, 50f, 100f, 100f, now, isTouching = true)

        repeat(4) { // ~132ms
            now += 33L
            neutralMotion.advance(now, ghostGender = GhostGender.NEUTRAL)
            maleMotion.advance(now, ghostGender = GhostGender.MALE)
            femaleMotion.advance(now, ghostGender = GhostGender.FEMALE)
        }

        assertTrue(
            "Expected Male gaze (${maleMotion.gazeX}) to snap faster than Neutral (${neutralMotion.gazeX})",
            maleMotion.gazeX > neutralMotion.gazeX,
        )
        assertTrue(
            "Expected Neutral gaze (${neutralMotion.gazeX}) to move faster than smoother Female (${femaleMotion.gazeX})",
            neutralMotion.gazeX > femaleMotion.gazeX,
        )

        // Sustained sideways gaze produces curious head-tilt on Female, but level 0° on Neutral & Male
        repeat(24) {
            now += 33L
            neutralMotion.advance(now, ghostGender = GhostGender.NEUTRAL)
            maleMotion.advance(now, ghostGender = GhostGender.MALE)
            femaleMotion.advance(now, ghostGender = GhostGender.FEMALE)
        }
        assertEquals(0f, neutralMotion.expressionTiltDeg, 0.001f)
        assertEquals(0f, maleMotion.expressionTiltDeg, 0.001f)
        assertTrue(
            "Expected Female curious head-tilt when looking sideways (${femaleMotion.expressionTiltDeg})",
            femaleMotion.expressionTiltDeg > 2.5f,
        )

        // Switching Female back to Neutral relaxes tilt smoothly back to 0°
        repeat(40) {
            now += 33L
            femaleMotion.advance(now, ghostGender = GhostGender.NEUTRAL)
        }
        assertEquals(0f, femaleMotion.expressionTiltDeg, 0.05f)

        // Verify Female exhibits double-blinks over an extended idle window
        val blinkMotion = EyeMotion(Random(42))
        var t = 0L
        blinkMotion.advance(t, ghostGender = GhostGender.FEMALE)
        var inBlink = false
        var lastBlinkEndMs = Long.MIN_VALUE
        var sawDoubleBlink = false
        repeat(1800) { // ~45 seconds at 25ms steps
            t += 25L
            blinkMotion.advance(t, ghostGender = GhostGender.FEMALE)
            val blinkingNow = blinkMotion.blink > 0.05f
            if (blinkingNow && !inBlink) {
                if (lastBlinkEndMs != Long.MIN_VALUE && (t - lastBlinkEndMs) <= 450L) {
                    sawDoubleBlink = true
                }
            } else if (!blinkingNow && inBlink) {
                lastBlinkEndMs = t
            }
            inBlink = blinkingNow
        }
        assertTrue("Expected Female motion personality to perform occasional double-blinks", sawDoubleBlink)
    }

    @Test
    fun sensorGazeDrivesParallaxPupilDilationAttentionFlareAndBlink() {
        val motion = EyeMotion(Random(11))
        var now = 0L
        motion.advance(now)

        // Feed a tilted + dim-room + proximity-peek sample
        motion.onSensorGaze(
            SensorGazeSample(
                x = -0.8f,
                y = -0.6f,
                focusBias = 0.11f,
                attentionPulse = 0.85f,
                triggerBlink = true,
                timestampMs = now,
            ),
        )

        var sawBlink = false
        var peakFocus = 1f
        var peakFlare = 0f
        repeat(18) { // ~594ms
            now += 33L
            motion.advance(now)
            if (motion.blink > 0.3f) sawBlink = true
            peakFocus = maxOf(peakFocus, motion.eyeFocusScale)
            peakFlare = maxOf(peakFlare, motion.eyeFlare)
        }

        assertTrue("Expected sensor gaze X to track left (< -0.10), was ${motion.gazeX}", motion.gazeX < -0.10f)
        assertTrue("Expected sensor gaze Y to track up (< -0.08), was ${motion.gazeY}", motion.gazeY < -0.08f)
        assertTrue("Expected pupil focus scale to dilate (> 1.05), was $peakFocus", peakFocus > 1.05f)
        assertTrue("Expected attention pulse to flare eye (> 0.20), was $peakFlare", peakFlare > 0.20f)
        assertTrue("Expected proximity triggerBlink to initiate a blink", sawBlink)

        // Clearing sensor gaze relaxes focus & gaze cleanly back to neutral
        motion.clearEyeTracking()
        repeat(45) {
            now += 33L
            motion.advance(now)
        }
        assertEquals(0f, motion.gazeX, 0.02f)
        assertEquals(0f, motion.gazeY, 0.02f)
        assertEquals(1f, motion.eyeFocusScale, 0.02f)
    }

    @Test
    fun femaleIrisFiligreeAndThermalAnimationsWrapSeamlessly() {
        val twoPi = 2.0 * PI
        fun normalizedTickAngles(phase: Float, parity: Int): List<Double> {
            val rot = GhostEye.femaleIrisFiligreeRotationRad(phase)
            return (0 until 12)
                .filter { it % 2 == parity }
                .map { i -> (((rot + i * (PI / 6.0)) % twoPi) + twoPi) % twoPi }
                .sorted()
        }

        // At phase -> 1.0, both long ticks (parity 0) and short ticks (parity 1) must align
        // seamlessly with phase = 0.0 on the unit circle so the rotating filigree never snaps back.
        for (parity in 0..1) {
            val startAngles = normalizedTickAngles(0f, parity)
            val endAngles = normalizedTickAngles(0.99999f, parity)
            assertEquals(startAngles.size, endAngles.size)
            for (startAngle in startAngles) {
                val nearestDiff = endAngles.minOf { endAngle ->
                    val rawDiff = abs(startAngle - endAngle)
                    minOf(rawDiff, twoPi - rawDiff)
                }
                assertTrue(
                    "Expected seamless filigree wrap for parity=$parity angle=$startAngle, diff=$nearestDiff rad",
                    nearestDiff < 0.001,
                )
            }
        }

        // 6-segment thermal collar repeats every 60° so phase 0 -> 1 wraps cleanly
        val startCollar = (0 until 6).map { (GhostEye.thermalCollarRotationDeg(0f) + it * 60f) % 360f }
        val endCollar = (0 until 6).map { (GhostEye.thermalCollarRotationDeg(0.99999f) + it * 60f) % 360f }
        for (startDeg in startCollar) {
            val nearestDiff = endCollar.minOf { endDeg ->
                val rawDiff = abs(startDeg - endDeg)
                minOf(rawDiff, 360f - rawDiff)
            }
            assertTrue("Expected seamless thermal collar wrap, diff=$nearestDiff deg", nearestDiff < 0.05f)
        }

        // Blended harmonic pulses remain continuous at phase wrap for all blend ratios
        for (blend in floatArrayOf(0f, 0.35f, 0.73f, 1f)) {
            val p0 = GhostEye.harmonicPulse(0f, slowCycles = 3, fastCycles = 8, blend = blend, offsetRad = 1.3)
            val p1 = GhostEye.harmonicPulse(0.99999f, slowCycles = 3, fastCycles = 8, blend = blend, offsetRad = 1.3)
            assertEquals("Expected seamless harmonicPulse wrap at blend=$blend", p0, p1, 0.005f)
        }
    }

    @Test
    fun femaleEyeAnimationsRemainContinuousAcrossShellFlaresAndPhaseWraps() {
        val motion = EyeMotion(Random(23))
        var now = 0L
        motion.advance(
            now,
            eyeFocusEnabled = true,
            eyeStretchEnabled = true,
            ghostGender = GhostGender.FEMALE,
        )

        var prevPhase = motion.phase
        var prevFocus = motion.eyeFocusScale
        var prevEyeFlare = motion.eyeFlare
        var prevActiveEyeFlare = motion.activeEyeFlare
        var prevIrisRot = motion.irisFiligreeRotationDeg
        var prevStretch = motion.retinaStretch
        var prevTilt = motion.expressionTiltDeg
        var prevFlare = motion.flare
        var phaseWraps = 0
        var sawShellFlare = false
        var peakIrisStep = 0f
        var settledIrisStep = 0f

        // Run ~12 seconds at 60 FPS (720 frames) across multiple phase wraps and shell flares
        for (frame in 1..720) {
            now += 16L
            if (frame in 60..75 || frame in 240..255 || frame in 460..480) {
                motion.onGyroscope(3.8f, now)
            }
            if (frame == 180) {
                motion.onUnlock(now)
            }
            if (frame == 320 || frame == 520) {
                motion.onSensorGaze(
                    SensorGazeSample(
                        x = if (frame == 320) 0.7f else -0.6f,
                        y = -0.3f,
                        focusBias = 0.08f,
                        attentionPulse = 0.85f,
                        triggerBlink = false,
                        timestampMs = now,
                    ),
                )
            }

            motion.advance(
                now,
                eyeFocusEnabled = true,
                eyeStretchEnabled = true,
                ghostGender = GhostGender.FEMALE,
            )

            // Phase should advance smoothly forward (wrapping 1 -> 0 cleanly) and never reset backward
            val phaseStep = ((motion.phase - prevPhase) + 1f) % 1f
            assertTrue(
                "Expected monotonic phase advance at frame=$frame, step=$phaseStep",
                phaseStep in 0.0005f..0.02f,
            )
            if (motion.phase < prevPhase) phaseWraps++
            if (motion.flare > 0.6f) sawShellFlare = true

            // Female iris rotation must strictly advance forward with zero reversals or jumps
            val irisStep = ((motion.irisFiligreeRotationDeg - prevIrisRot) + 360f) % 360f
            assertTrue(
                "Expected monotonic forward iris rotation at frame=$frame, step=$irisStep deg",
                irisStep in 0.15f..1.2f,
            )
            peakIrisStep = maxOf(peakIrisStep, irisStep)
            if (frame == 720) settledIrisStep = irisStep

            // No abrupt single-frame snaps on focus, eye flare, stretch, tilt, or shell flare
            assertTrue(
                "Unexpected focus jump at frame=$frame: $prevFocus -> ${motion.eyeFocusScale}",
                abs(motion.eyeFocusScale - prevFocus) < 0.05f,
            )
            assertTrue(
                "Unexpected eyeFlare jump at frame=$frame: $prevEyeFlare -> ${motion.eyeFlare}",
                abs(motion.eyeFlare - prevEyeFlare) < 0.14f,
            )
            assertTrue(
                "Unexpected activeEyeFlare jump at frame=$frame: $prevActiveEyeFlare -> ${motion.activeEyeFlare}",
                abs(motion.activeEyeFlare - prevActiveEyeFlare) < 0.22f,
            )
            assertTrue(
                "Unexpected stretch jump at frame=$frame: $prevStretch -> ${motion.retinaStretch}",
                abs(motion.retinaStretch - prevStretch) < 0.08f,
            )
            assertTrue(
                "Unexpected tilt jump at frame=$frame: $prevTilt -> ${motion.expressionTiltDeg}",
                abs(motion.expressionTiltDeg - prevTilt) < 0.35f,
            )
            assertTrue(
                "Unexpected shell flare jump at frame=$frame: $prevFlare -> ${motion.flare}",
                abs(motion.flare - prevFlare) < 0.18f,
            )

            prevPhase = motion.phase
            prevFocus = motion.eyeFocusScale
            prevEyeFlare = motion.eyeFlare
            prevActiveEyeFlare = motion.activeEyeFlare
            prevIrisRot = motion.irisFiligreeRotationDeg
            prevStretch = motion.retinaStretch
            prevTilt = motion.expressionTiltDeg
            prevFlare = motion.flare
        }

        assertTrue("Expected multiple phase wraps during test ($phaseWraps)", phaseWraps >= 2)
        assertTrue("Expected shell flare to activate during test", sawShellFlare)
        assertTrue(
            "Expected iris rotation to accelerate smoothly during flare ($peakIrisStep > $settledIrisStep)",
            peakIrisStep > settledIrisStep * 1.4f,
        )
    }

    @Test
    fun sensorFocusBiasDoesNotCompoundWhenEyeFocusDisabled() {
        val motion = EyeMotion(Random(31))
        var now = 0L
        motion.advance(now, eyeFocusEnabled = false, ghostGender = GhostGender.FEMALE)

        // Feed steady +0.08 focus bias for 2 seconds with eyeFocusEnabled = false
        repeat(120) {
            now += 16L
            motion.onSensorGaze(
                SensorGazeSample(
                    x = 0.2f,
                    y = 0f,
                    focusBias = 0.08f,
                    attentionPulse = 0f,
                    triggerBlink = false,
                    timestampMs = now,
                ),
            )
            motion.advance(now, eyeFocusEnabled = false, ghostGender = GhostGender.FEMALE)
        }

        // Must settle near 1.08 instead of compounding toward the 1.24 clamp
        assertEquals(
            "Expected sensor focus bias to compose without compounding",
            1.08f,
            motion.eyeFocusScale,
            0.015f,
        )
    }
}
