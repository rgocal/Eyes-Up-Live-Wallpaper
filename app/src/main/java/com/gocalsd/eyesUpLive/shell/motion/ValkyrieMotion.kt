package com.gocalsd.eyesUpLive.shell.motion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kinematic state for the Valkyrie Chevron swept-wing interceptor shell.
 *
 * ### Animation Character
 * Organic fairy-wing flutter with variable-speed background wings and excited flare bursts:
 * - No spinning rear hardware: the rear assembly is a three-tier feathered wing fan whose
 *   instantaneous flutter speed organically varies between slow dreamy glides (~0.45 Hz) and
 *   brisk playful flurries (~3.1 Hz) using seamless multi-harmonic phase warping.
 * - Front upper delta wings ([upperWingSweepDeg], [upperWingScaleX], [upperWingLiftY]) and
 *   phase-lagged lower stabilizer blades ([lowerWingSweepDeg], [lowerWingScaleX],
 *   [lowerWingLiftY]) beat with hinged 3D perspective foreshortening around each wing root.
 * - When a flare or charging surge hits, an amplitude-gated high-frequency excited flutter
 *   (~4.1–4.8 Hz) blends smoothly onto both front and background wings so they visibly perk up
 *   and beat eagerly without any timer snap or phase reversal as the flare decays.
 * - Split brow horns part horizontally ([browSplitX]) and rise ([browLiftY]) when alerted/flaring.
 */
internal data class ValkyrieMotion(
    val upperWingSweepDeg: Float,
    val upperWingScaleX: Float,
    val upperWingLiftY: Float,
    val lowerWingSweepDeg: Float,
    val lowerWingScaleX: Float,
    val lowerWingLiftY: Float,
    val wingSpread: Float,
    val featherFan: Float,
    val upperFeatherSweepDeg: Float,
    val midFeatherFlutterDeg: Float,
    val midFeatherScaleX: Float,
    val lowerFeatherSweepDeg: Float,
    val pinionScaleX: Float,
    val browSplitX: Float,
    val browLiftY: Float,
    val keelDropY: Float,
    val thrusterPulse: Float,
    val excitement: Float,
) {
    companion object {
        // Exact integer cycle counts per 20s shell loop & 4s shimmer loop -> 100% wrap-continuous.
        private const val FRONT_AVG_BEATS_PER_CYCLE = 28.0
        private const val REAR_AVG_BEATS_PER_CYCLE = 36.0
        private const val TWO_PI = 2.0 * PI

        fun at(
            phase: Float,
            flare: Float = 0f,
            shimmer: Float = 0f,
            chargingSurgeFlare: Float = 0f,
            buildup: Float = 0f,
        ): ValkyrieMotion {
            val cycle = ((phase % 1f) + 1f) % 1f
            val clampedBuildup = buildup.coerceIn(0f, 1f)
            val stiffness = 1f - clampedBuildup * 0.65f
            val effectiveFlare = flare.coerceIn(0f, 1f) * (1f - clampedBuildup * 0.35f)
            val dynamo = chargingSurgeFlare.coerceIn(0f, 1f)

            val excitement = (effectiveFlare + dynamo * 0.72f).coerceIn(0f, 1.25f)
            val wingBreath = (0.5f - 0.5f * cos(TWO_PI * cycle * 2.0).toFloat()) * stiffness
            val hoverSwell = 0.42f + 0.22f * (0.5f - 0.5f * cos(TWO_PI * cycle * 3.0 + 0.7).toFloat())

            // Organic variable-speed phase warps: instantaneous speed varies continuously without
            // ever reversing or snapping at the 0..1 cycle boundary.
            val frontRad = frontFlutterRad(cycle)
            val frontSpeedNorm = frontFlutterSpeedNorm(cycle)
            val rearMidRad = rearFlutterRad(cycle, seedShift = 0.0)
            val rearMidSpeedNorm = rearFlutterSpeedNorm(cycle, seedShift = 0.0)
            val rearDorsalRad = rearFlutterRad(cycle, seedShift = 0.85)
            val rearVentralRad = rearFlutterRad(cycle, seedShift = 1.65)
            val rearPinionSpeedNorm = rearFlutterSpeedNorm(cycle, seedShift = 0.85)

            // Idle organic wingbeat waveforms
            val upperIdleBeat = wingStroke(frontRad)
            val lowerIdleBeat = wingStroke(frontRad - 0.92)
            val midIdleBeat = wingStroke(rearMidRad)
            val dorsalIdleBeat = wingStroke(rearDorsalRad - 0.45)
            val ventralIdleBeat = wingStroke(rearVentralRad - 0.95)

            // High-speed excited flutter oscillators gated smoothly by flare/dynamo amplitude
            // (exact integer harmonics in both shimmer & cycle -> zero snap on wrap or flare decay)
            val frontExcitedRad = TWO_PI * (shimmer * 14.0 + cycle * 12.0) // ~4.1 Hz
            val rearExcitedRad = TWO_PI * (shimmer * 16.0 + cycle * 16.0) // ~4.8 Hz
            val upperExcitedBeat = wingStroke(frontExcitedRad)
            val lowerExcitedBeat = wingStroke(frontExcitedRad - 0.85)
            val midExcitedBeat = wingStroke(rearExcitedRad)
            val dorsalExcitedBeat = wingStroke(rearExcitedRad - 0.55)
            val ventralExcitedBeat = wingStroke(rearExcitedRad - 1.10)

            val frontIdleAmp = (hoverSwell + frontSpeedNorm * 0.42f) * stiffness
            val rearMidIdleAmp = (0.48f + rearMidSpeedNorm * 0.62f) * stiffness
            val rearPinionIdleAmp = (0.46f + rearPinionSpeedNorm * 0.58f) * stiffness

            val frontTotalIntensity = (frontIdleAmp + excitement * 0.82f).coerceIn(0f, 1.55f)
            val rearMidTotalIntensity = (rearMidIdleAmp + excitement * 0.95f).coerceIn(0f, 1.65f)
            val rearPinionTotalIntensity = (rearPinionIdleAmp + excitement * 0.88f).coerceIn(0f, 1.60f)

            // Combined organic + excited wingbeats
            val upperCombinedBeat = (
                upperIdleBeat * frontIdleAmp +
                    upperExcitedBeat * (excitement * 0.95f)
                ).coerceIn(-1.45f, 1.45f)
            val lowerCombinedBeat = (
                lowerIdleBeat * frontIdleAmp +
                    lowerExcitedBeat * (excitement * 0.88f)
                ).coerceIn(-1.45f, 1.45f)
            val midCombinedBeat = (
                midIdleBeat * rearMidIdleAmp +
                    midExcitedBeat * (excitement * 1.05f)
                ).coerceIn(-1.55f, 1.55f)
            val dorsalCombinedBeat = (
                dorsalIdleBeat * rearPinionIdleAmp +
                    dorsalExcitedBeat * (excitement * 0.96f)
                ).coerceIn(-1.50f, 1.50f)
            val ventralCombinedBeat = (
                ventralIdleBeat * rearPinionIdleAmp +
                    ventralExcitedBeat * (excitement * 0.92f)
                ).coerceIn(-1.50f, 1.50f)

            // 3D perspective wingbeat foreshortening anchored at each wing root hinge
            val upperBackstroke = (0.5f - 0.5f * (upperCombinedBeat / 1.45f)).coerceIn(0f, 1f)
            val lowerBackstroke = (0.5f - 0.5f * (lowerCombinedBeat / 1.45f)).coerceIn(0f, 1f)
            val midBackstroke = (0.5f - 0.5f * (midCombinedBeat / 1.55f)).coerceIn(0f, 1f)
            val pinionBackstroke = (0.5f - 0.5f * (dorsalCombinedBeat / 1.50f)).coerceIn(0f, 1f)

            val upperWingScaleX = (1.02f - (0.105f * frontTotalIntensity) * upperBackstroke)
                .coerceIn(0.82f, 1.04f)
            val lowerWingScaleX = (1.015f - (0.095f * frontTotalIntensity) * lowerBackstroke)
                .coerceIn(0.83f, 1.04f)
            val midFeatherScaleX = (1.025f - (0.130f * rearMidTotalIntensity) * midBackstroke)
                .coerceIn(0.76f, 1.05f)
            val pinionScaleX = (1.02f - (0.110f * rearPinionTotalIntensity) * pinionBackstroke)
                .coerceIn(0.80f, 1.04f)

            val upperWingSweepDeg = (
                wingBreath * 1.8f +
                    frontSpeedNorm * 4.5f * stiffness +
                    effectiveFlare * 11.8f +
                    dynamo * 6.0f +
                    upperCombinedBeat * 6.8f
                ).coerceIn(-6f, 25f)

            val lowerWingSweepDeg = (
                wingBreath * 1.4f +
                    frontSpeedNorm * 3.8f * stiffness +
                    effectiveFlare * 9.4f +
                    dynamo * 5.0f +
                    lowerCombinedBeat * 5.8f
                ).coerceIn(-5f, 21f)

            val upperWingLiftY = -upperCombinedBeat * 0.085f
            val lowerWingLiftY = lowerCombinedBeat * 0.075f

            val wingSpread = (
                wingBreath * 0.035f +
                    frontSpeedNorm * 0.09f * stiffness +
                    effectiveFlare * 0.34f +
                    dynamo * 0.22f +
                    (0.5f + 0.5f * (upperCombinedBeat / 1.45f)) * (0.045f + 0.055f * excitement)
                ).coerceAtLeast(0f)

            // Three-tier rear feathered wings fan open organically with speed bursts & excitement
            val featherFan = (
                0.18f * stiffness +
                    rearMidSpeedNorm * 0.38f * stiffness +
                    effectiveFlare * 0.72f +
                    dynamo * 0.45f
                ).coerceIn(0f, 1.30f)

            val upperFeatherSweepDeg = (
                2.5f +
                    featherFan * 9.0f +
                    dorsalCombinedBeat * 7.2f
                ).coerceIn(-7f, 24f)

            val midFeatherFlutterDeg = (midCombinedBeat * 8.2f).coerceIn(-14f, 14f)

            val lowerFeatherSweepDeg = (
                2.5f +
                    featherFan * 8.2f +
                    ventralCombinedBeat * 6.5f
                ).coerceIn(-7f, 22f)

            val browPulse = browAlertPulse(cycle) * stiffness
            val browSplitX = (
                wingBreath * 0.03f +
                    browPulse * 0.12f +
                    effectiveFlare * 0.20f +
                    dynamo * 0.14f
                ).coerceAtLeast(0f)

            val browLiftY = (
                wingBreath * 0.04f +
                    browPulse * 0.18f +
                    effectiveFlare * 0.30f +
                    dynamo * 0.22f
                ).coerceAtLeast(0f)

            val keelDropY = (
                wingBreath * 0.04f +
                    frontSpeedNorm * 0.10f * stiffness +
                    effectiveFlare * 0.32f +
                    dynamo * 0.24f
                ).coerceAtLeast(0f)

            // Exact integer harmonic in shimmer -> zero wrap snap
            val dynamoRipple = if (dynamo > 0.01f) {
                (0.5f + 0.5f * sin(shimmer * 24.0 * PI).toFloat()) * 0.28f * dynamo
            } else {
                0f
            }
            val beatGlow = (0.5f + 0.5f * (midCombinedBeat / 1.55f)).coerceIn(0f, 1f) *
                (0.22f * rearMidIdleAmp + 0.28f * excitement)
            val thrusterPulse = (
                rearMidSpeedNorm * 0.32f * stiffness +
                    beatGlow +
                    effectiveFlare * 0.80f +
                    dynamo * 0.62f +
                    dynamoRipple
                ).coerceIn(0f, 1f)

            return ValkyrieMotion(
                upperWingSweepDeg = upperWingSweepDeg,
                upperWingScaleX = upperWingScaleX,
                upperWingLiftY = upperWingLiftY,
                lowerWingSweepDeg = lowerWingSweepDeg,
                lowerWingScaleX = lowerWingScaleX,
                lowerWingLiftY = lowerWingLiftY,
                wingSpread = wingSpread,
                featherFan = featherFan,
                upperFeatherSweepDeg = upperFeatherSweepDeg,
                midFeatherFlutterDeg = midFeatherFlutterDeg,
                midFeatherScaleX = midFeatherScaleX,
                lowerFeatherSweepDeg = lowerFeatherSweepDeg,
                pinionScaleX = pinionScaleX,
                browSplitX = browSplitX,
                browLiftY = browLiftY,
                keelDropY = keelDropY,
                thrusterPulse = thrusterPulse,
                excitement = excitement,
            )
        }

        /**
         * Phase-warped oscillator for the background feathered wings.
         * Exact integral of `REAR_AVG_BEATS_PER_CYCLE + sum(c_k * cos(2π*k*cycle + φ_k))`
         * where `sum(|c_k|) = 28 < 36`, so instantaneous speed varies organically between
         * ~0.40 Hz (slow dreamy glide) and ~3.20 Hz (brisk flutter flurry) and stays strictly
         * forward with exact continuity at cycle 0 and 1.
         */
        private fun rearFlutterRad(cycle: Float, seedShift: Double): Double {
            val tau = TWO_PI * cycle
            val warpedCycles =
                REAR_AVG_BEATS_PER_CYCLE * cycle +
                    (6.0 / (TWO_PI * 1.0)) * sin(tau * 1.0 + 0.40 + seedShift) +
                    (7.5 / (TWO_PI * 2.0)) * sin(tau * 2.0 + 1.90 + seedShift * 0.75) +
                    (6.5 / (TWO_PI * 3.0)) * sin(tau * 3.0 + 3.70 - seedShift * 0.55) +
                    (5.0 / (TWO_PI * 5.0)) * sin(tau * 5.0 + 5.10 + seedShift * 1.10) +
                    (3.0 / (TWO_PI * 7.0)) * sin(tau * 7.0 + 2.30 - seedShift * 0.80)
            return TWO_PI * warpedCycles
        }

        private fun rearFlutterSpeedNorm(cycle: Float, seedShift: Double): Float {
            val tau = TWO_PI * cycle
            val beatsPerCycle =
                REAR_AVG_BEATS_PER_CYCLE +
                    6.0 * cos(tau * 1.0 + 0.40 + seedShift) +
                    7.5 * cos(tau * 2.0 + 1.90 + seedShift * 0.75) +
                    6.5 * cos(tau * 3.0 + 3.70 - seedShift * 0.55) +
                    5.0 * cos(tau * 5.0 + 5.10 + seedShift * 1.10) +
                    3.0 * cos(tau * 7.0 + 2.30 - seedShift * 0.80)
            return ((beatsPerCycle - 8.0) / 56.0).toFloat().coerceIn(0f, 1f)
        }

        /**
         * Slightly steadier organic phase warp for the front delta wings (~0.60 Hz .. ~2.20 Hz).
         */
        private fun frontFlutterRad(cycle: Float): Double {
            val tau = TWO_PI * cycle
            val warpedCycles =
                FRONT_AVG_BEATS_PER_CYCLE * cycle +
                    (4.5 / (TWO_PI * 1.0)) * sin(tau * 1.0 + 1.10) +
                    (5.0 / (TWO_PI * 2.0)) * sin(tau * 2.0 + 2.80) +
                    (4.0 / (TWO_PI * 3.0)) * sin(tau * 3.0 + 0.55) +
                    (2.5 / (TWO_PI * 5.0)) * sin(tau * 5.0 + 4.20)
            return TWO_PI * warpedCycles
        }

        private fun frontFlutterSpeedNorm(cycle: Float): Float {
            val tau = TWO_PI * cycle
            val beatsPerCycle =
                FRONT_AVG_BEATS_PER_CYCLE +
                    4.5 * cos(tau * 1.0 + 1.10) +
                    5.0 * cos(tau * 2.0 + 2.80) +
                    4.0 * cos(tau * 3.0 + 0.55) +
                    2.5 * cos(tau * 5.0 + 4.20)
            return ((beatsPerCycle - 12.0) / 32.0).toFloat().coerceIn(0f, 1f)
        }

        /**
         * Asymmetric fairy-wing beat waveform in [-1, 1]: snappier power downstroke
         * followed by a buoyant, floaty upstroke.
         */
        private fun wingStroke(radians: Double): Float {
            return ((sin(radians) + 0.22 * sin(2.0 * radians)) / 1.15).toFloat().coerceIn(-1f, 1f)
        }

        private fun browAlertPulse(cycle: Float): Float {
            val progress = ((cycle - 0.36f + 1f) % 1f) / 0.20f
            if (progress !in 0f..1f) return 0f
            val s = sin(progress * PI).toFloat()
            return s * s
        }
    }
}
