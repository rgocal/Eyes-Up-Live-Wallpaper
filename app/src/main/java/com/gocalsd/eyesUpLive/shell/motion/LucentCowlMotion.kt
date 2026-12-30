package com.gocalsd.eyesUpLive.shell.motion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kinematic state for the Lucent Cowl Hive-inspired Ghost shell.
 *
 * ### Animation Character
 * Regal, breathing carapace cadence with harmonic phase lag:
 * - The twin sculpted V-cowl bone cheeks ([cowlPartX], [cowlLiftY], [cowlTiltDeg]) gently breathe
 *   apart and settle inward along `phase`, then glide wide open with an outward arch during `flare`
 *   and `chargingSurgeFlare`.
 * - Layered rear stepped shoulder fins ([shoulderSpreadX], [shoulderTiltDeg]) trail slightly behind
 *   the main cowl's breath to create organic overlapping armor articulation, fanning open on flare
 *   to reveal glowing internal fissures.
 * - The synced glowing filigree gorget ([gorgetDropY]) dips gracefully as the cowl opens, while
 *   [filigreePulse] drives continuous eye-synced Light energy across the baroque collar trim and
 *   inner cowl veins.
 * - All curves are strictly periodic over both `phase` and `shimmer` `[0, 1)` boundaries so loop
 *   wraps never jump or reset.
 */
internal data class LucentCowlMotion(
    val cowlPartX: Float,
    val cowlLiftY: Float,
    val cowlTiltDeg: Float,
    val shoulderSpreadX: Float,
    val shoulderTiltDeg: Float,
    val gorgetDropY: Float,
    val domeCageScale: Float,
    val filigreePulse: Float,
    val microJitter: Float,
) {
    companion object {
        fun at(
            phase: Float,
            flare: Float = 0f,
            shimmer: Float = 0f,
            chargingSurgeFlare: Float = 0f,
            buildup: Float = 0f,
        ): LucentCowlMotion {
            val cycle = ((phase % 1f) + 1f) % 1f
            val shimmerCycle = ((shimmer % 1f) + 1f) % 1f
            val clampedBuildup = buildup.coerceIn(0f, 1f)
            val stiffness = 1f - (clampedBuildup * 0.65f)
            val effectiveFlare = flare.coerceIn(0f, 1f) * (1f - clampedBuildup * 0.32f)
            val dynamo = chargingSurgeFlare.coerceIn(0f, 1f)

            // Smooth organic carapace breathing (2 full gentle breaths per shell cycle)
            val primaryBreath = (0.5f - 0.5f * cos(2.0 * PI * cycle * 2.0).toFloat()) * stiffness
            // Slightly phase-lagged secondary breath for rear stepped shoulder fins
            val laggedAngle = 2.0 * PI * cycle * 2.0 - 0.68
            val trailingBreath = (0.5f - 0.5f * cos(laggedAngle).toFloat()) * stiffness
            // Periodic regal swell windows across the cycle, with rear fins trailing organically
            val bloomWindow = (
                pulse(cycle, start = 0.22f, width = 0.28f) +
                    pulse(cycle, start = 0.72f, width = 0.22f) * 0.55f
                ) * stiffness
            val shoulderBloomWindow = (
                pulse(cycle, start = 0.28f, width = 0.28f) +
                    pulse(cycle, start = 0.78f, width = 0.22f) * 0.55f
                ) * stiffness

            val cowlPartX = (
                primaryBreath * 0.065f +
                    bloomWindow * 0.11f +
                    effectiveFlare * 0.30f +
                    dynamo * 0.18f
                ).coerceAtLeast(0f)

            val cowlLiftY = (
                primaryBreath * 0.028f +
                    bloomWindow * 0.045f +
                    effectiveFlare * 0.11f +
                    dynamo * 0.07f
                ).coerceAtLeast(0f)

            val cowlTiltDeg = (
                primaryBreath * 1.4f +
                    bloomWindow * 2.4f +
                    effectiveFlare * 5.2f +
                    dynamo * 3.4f
                ).coerceAtLeast(0f)

            val shoulderSpreadX = (
                trailingBreath * 0.085f +
                    shoulderBloomWindow * 0.16f +
                    effectiveFlare * 0.42f +
                    dynamo * 0.26f
                ).coerceAtLeast(0f)

            val shoulderTiltDeg = (
                trailingBreath * 2.2f +
                    shoulderBloomWindow * 4.0f +
                    effectiveFlare * 9.5f +
                    dynamo * 5.5f
                ).coerceAtLeast(0f)

            val gorgetDropY = (
                primaryBreath * 0.045f +
                    bloomWindow * 0.09f +
                    effectiveFlare * 0.28f +
                    dynamo * 0.16f
                ).coerceAtLeast(0f)

            val domeCageScale = 1f + primaryBreath * 0.025f + bloomWindow * 0.035f + effectiveFlare * 0.095f + dynamo * 0.06f

            // Continuous shimmer-locked pulse (integer harmonic ensures seamless shimmer 0/1 wrap)
            val shimmerWave = 0.5f + 0.5f * sin(2.0 * PI * shimmerCycle * 2.0).toFloat()
            val filigreePulse = (
                0.34f +
                    shimmerWave * 0.18f +
                    bloomWindow * 0.16f +
                    effectiveFlare * 0.56f +
                    dynamo * 0.62f
                ).coerceIn(0.25f, 1.25f)

            val microJitter = if (dynamo > 0.01f) {
                sin(2.0 * PI * shimmerCycle * 24.0).toFloat() * 0.022f * dynamo
            } else {
                0f
            }

            return LucentCowlMotion(
                cowlPartX = cowlPartX,
                cowlLiftY = cowlLiftY,
                cowlTiltDeg = cowlTiltDeg,
                shoulderSpreadX = shoulderSpreadX,
                shoulderTiltDeg = shoulderTiltDeg,
                gorgetDropY = gorgetDropY,
                domeCageScale = domeCageScale,
                filigreePulse = filigreePulse,
                microJitter = microJitter,
            )
        }

        private fun pulse(cycle: Float, start: Float, width: Float): Float {
            val progress = ((cycle - start + 1f) % 1f) / width
            if (progress !in 0f..1f) return 0f
            val s = sin(progress * PI).toFloat()
            return s * s
        }
    }
}
