package com.gocalsd.eyesUpLive.shell.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kinematic state for the Astrolabe Halo orbital-ring shell.
 *
 * ### Animation Character
 * Optical telescope rack-focus & targeting motion:
 * - [outerRingDeg] and [innerRingDeg] counter-oscillate smoothly in one direction, reverse past
 *   center to dial in focus, fine-tune back to `0°`, and hold steady on target between acquisition
 *   windows. Flare and charging surge amplify the ongoing focus sweep and zoom lock instead of
 *   injecting conflicting step offsets, so flare impulses blend seamlessly into the cycle timer.
 * - [innerRingScale] subtly contracts (zooms inward toward the retina) as [focusLock] peaks while
 *   [ringScale] breathes outward, evoking a telephoto lens barrel locking onto a target.
 * - Vertical spires ([verticalSpireOffset]) and horizontal fins ([lateralFinOffset]) telescope
 *   outward on alternating cross-axis windows while crescent brackets ([bracketRadiusOffset])
 *   breathe around the ocular bezel.
 */
internal data class AstrolabeMotion(
    val outerRingDeg: Float,
    val innerRingDeg: Float,
    val rearMeridianDeg: Float,
    val verticalSpireOffset: Float,
    val lateralFinOffset: Float,
    val bracketRadiusOffset: Float,
    val ringScale: Float,
    val innerRingScale: Float,
    val focusLock: Float,
) {
    companion object {
        fun at(
            phase: Float,
            flare: Float = 0f,
            shimmer: Float = 0f,
            chargingSurgeFlare: Float = 0f,
            buildup: Float = 0f,
        ): AstrolabeMotion {
            val cycle = ((phase % 1f) + 1f) % 1f
            val clampedBuildup = buildup.coerceIn(0f, 1f)
            val stiffness = 1f - clampedBuildup * 0.70f
            val effectiveFlare = flare.coerceIn(0f, 1f) * (1f - clampedBuildup * 0.35f)
            val dynamo = chargingSurgeFlare.coerceIn(0f, 1f)

            val verticalPulse = (
                pulse(cycle, start = 0.12f, width = 0.22f) +
                    pulse(cycle, start = 0.62f, width = 0.20f)
                ) * stiffness
            val lateralPulse = (
                pulse(cycle, start = 0.36f, width = 0.22f) +
                    pulse(cycle, start = 0.84f, width = 0.15f)
                ) * stiffness

            // Bidirectional rack-focus sweeps: wind CW -> reverse CCW -> fine-tune -> hold on target,
            // then mirror CCW -> CW -> fine-tune -> hold on the second half of the cycle.
            val passA = rackFocusSweep(cycle, start = 0.06f, end = 0.44f)
            val passB = -rackFocusSweep(cycle, start = 0.56f, end = 0.94f)
            val rackSweep = (passA + passB) * stiffness

            // Target-lock envelope peaks as each rack-focus pass dials into sharp focus & holds
            val lockA = pulse(cycle, start = 0.32f, width = 0.18f)
            val lockB = pulse(cycle, start = 0.82f, width = 0.16f)
            val timerFocusLock = (lockA + lockB).coerceIn(0f, 1f) * stiffness
            val focusLock = maxOf(
                timerFocusLock,
                effectiveFlare * 0.92f,
                dynamo * 0.95f,
            ).coerceIn(0f, 1f)

            // Flare and charging smoothly amplify the ongoing timer sweep (never fighting or resetting it)
            val sweepGain = 1f + effectiveFlare * 0.38f + dynamo * 0.32f
            val dynamoTremor = sin(2.0 * PI * shimmer).toFloat()

            val outerRingDeg = (
                rackSweep * 48f * sweepGain +
                    dynamoTremor * 4.5f * dynamo
                ) % 360f

            // Inner optical ring counter-rotates with sharper rack-focus travel for clear vernier parallax
            val innerRingDeg = (
                -rackSweep * 66f * sweepGain -
                    dynamoTremor * 6.5f * dynamo
                ) % 360f

            // Rear meridian skeleton counter-tracks softly behind the outer ring and settles flush at 0°
            val rearMeridianDeg = (
                -rackSweep * 24f * sweepGain +
                    dynamoTremor * 3.0f * dynamo
                ) % 360f

            val breath = (0.5f - 0.5f * cos(2.0 * PI * cycle * 2.0).toFloat()) * stiffness
            val verticalSpireOffset = (
                breath * 0.05f +
                    verticalPulse * 0.28f +
                    effectiveFlare * 0.44f +
                    dynamo * 0.28f
                ).coerceAtLeast(0f)

            val lateralFinOffset = (
                breath * 0.045f +
                    lateralPulse * 0.26f +
                    effectiveFlare * 0.40f +
                    dynamo * 0.24f
                ).coerceAtLeast(0f)

            val bracketRadiusOffset = (
                breath * 0.035f +
                    (verticalPulse + lateralPulse) * 0.05f +
                    effectiveFlare * 0.16f +
                    dynamo * 0.12f
                ).coerceAtLeast(0f)

            // Outer ring subtly expands during search/flare; inner ring zooms INWARD on target lock
            val searchExpand = (abs(rackSweep) * 0.045f).coerceIn(0f, 0.06f)
            val ringScale = 1f + searchExpand + (verticalPulse + lateralPulse) * 0.020f +
                effectiveFlare * 0.065f + dynamo * 0.05f
            val innerRingScale = (
                1f + searchExpand * 0.65f -
                    focusLock * 0.065f +
                    breath * 0.012f
                ).coerceIn(0.92f, 1.06f)

            return AstrolabeMotion(
                outerRingDeg = outerRingDeg,
                innerRingDeg = innerRingDeg,
                rearMeridianDeg = rearMeridianDeg,
                verticalSpireOffset = verticalSpireOffset,
                lateralFinOffset = lateralFinOffset,
                bracketRadiusOffset = bracketRadiusOffset,
                ringScale = ringScale,
                innerRingScale = innerRingScale,
                focusLock = focusLock,
            )
        }

        private fun pulse(cycle: Float, start: Float, width: Float): Float {
            val progress = ((cycle - start + 1f) % 1f) / width
            if (progress !in 0f..1f) return 0f
            val s = sin(progress * PI).toFloat()
            return s * s
        }

        /**
         * Smooth C2 rack-focus waveform over `start..end`:
         * sweeps `0 -> +1.0` (scan), reverses `+1.0 -> -0.52` (dial past focal plane),
         * micro-corrects `-0.52 -> +0.18`, and settles cleanly back to `0` (target lock).
         */
        private fun rackFocusSweep(cycle: Float, start: Float, end: Float): Float {
            if (cycle <= start || cycle >= end) return 0f
            val u = (cycle - start) / (end - start)
            return when {
                u < 0.34f -> lerp(0f, 1f, quintic(u / 0.34f))
                u < 0.64f -> lerp(1f, -0.52f, quintic((u - 0.34f) / 0.30f))
                u < 0.84f -> lerp(-0.52f, 0.18f, quintic((u - 0.64f) / 0.20f))
                else -> lerp(0.18f, 0f, quintic((u - 0.84f) / 0.16f))
            }
        }

        private fun quintic(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return c * c * c * (c * (c * 6f - 15f) + 10f)
        }

        private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    }
}
