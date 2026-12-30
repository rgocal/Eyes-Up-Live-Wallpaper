package com.gocalsd.eyesUpLive.shell.motion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kinematic state for the Prism Monolith floating crystalline shard shell.
 *
 * ### Animation Character
 * Telekinetic harmonic suspension for the light foreground monolith shards paired with
 * variable-speed fairy-wing flutter exclusively for the darker background crystal wings:
 * - Light foreground shards bob on staggered harmonic sine waves ([topBobY], [bottomBobY],
 *   [upperShardBobY], [lowerShardBobY]) with subtle angular precession ([shardTiltDeg]).
 * - Unlock/gyro `flare` widens the suspension gap ([radialExpansion]), whereas `chargingSurgeFlare`
 *   magnetically pulls the shards tighter toward the core ([radialExpansion] compresses) while
 *   amplifying [filamentPulse] to convey energy containment.
 * - Darker background crystal wings ([upperDarkWingFlutterDeg], [midDarkWingFlutterDeg],
 *   [lowerDarkWingFlutterDeg] and their hinged 3D foreshortening scales) flutter at organically
 *   varying speeds (~0.45 Hz meditative hums to ~3.15 Hz brisk flurries) using seamless
 *   multi-harmonic phase warping, and get excited with rapid high-frequency wingbeats (~4.6 Hz)
 *   during flares without affecting the poised float of the light foreground shards.
 */
internal data class PrismMonolithMotion(
    val topBobY: Float,
    val bottomBobY: Float,
    val upperShardBobY: Float,
    val lowerShardBobY: Float,
    val radialExpansion: Float,
    val shardTiltDeg: Float,
    val filamentPulse: Float,
    val upperDarkWingFlutterDeg: Float,
    val upperDarkWingScale: Float,
    val midDarkWingFlutterDeg: Float,
    val midDarkWingScale: Float,
    val lowerDarkWingFlutterDeg: Float,
    val lowerDarkWingScale: Float,
    val darkWingSpread: Float,
    val darkWingExcitement: Float,
) {
    companion object {
        // Exact integer cycle counts per 20s shell loop & 4s shimmer loop -> 100% wrap-continuous.
        private const val DARK_WING_AVG_BEATS_PER_CYCLE = 34.0
        private const val TWO_PI = 2.0 * PI

        fun at(
            phase: Float,
            flare: Float = 0f,
            shimmer: Float = 0f,
            chargingSurgeFlare: Float = 0f,
            buildup: Float = 0f,
        ): PrismMonolithMotion {
            val cycle = ((phase % 1f) + 1f) % 1f
            val clampedBuildup = buildup.coerceIn(0f, 1f)
            val mobility = 1f - clampedBuildup * 0.62f
            val effectiveFlare = flare.coerceIn(0f, 1f) * (1f - clampedBuildup * 0.35f)
            val dynamo = chargingSurgeFlare.coerceIn(0f, 1f)

            val bobAmp = 0.085f * mobility * (1f - dynamo * 0.55f)
            val topBobY = sin(TWO_PI * (cycle * 2.0 + 0.00)).toFloat() * bobAmp
            val upperShardBobY = sin(TWO_PI * (cycle * 2.0 + 0.25)).toFloat() * bobAmp
            val lowerShardBobY = sin(TWO_PI * (cycle * 2.0 + 0.50)).toFloat() * bobAmp
            val bottomBobY = sin(TWO_PI * (cycle * 2.0 + 0.75)).toFloat() * bobAmp

            val harmonicPulse = (
                pulse(cycle, start = 0.14f, width = 0.24f) +
                    pulse(cycle, start = 0.64f, width = 0.22f)
                ) * mobility

            // Unlock/gyro flare expands shards; charging surge pulls them inward into tight containment
            val radialExpansion = (
                harmonicPulse * 0.20f +
                    effectiveFlare * 0.38f -
                    dynamo * 0.22f
                ).coerceIn(-0.24f, 0.58f)

            val shardTiltDeg = (
                sin(TWO_PI * (cycle + 0.15)).toFloat() * 3.5f * mobility +
                    effectiveFlare * 4.5f -
                    dynamo * 3.0f
                )

            // Variable-speed organic wing flutter exclusively for the darker background crystal wings
            val darkWingExcitement = (effectiveFlare + dynamo * 0.75f).coerceIn(0f, 1.25f)

            val upperRad = darkWingFlutterRad(cycle, seedShift = 0.90)
            val midRad = darkWingFlutterRad(cycle, seedShift = 0.0)
            val lowerRad = darkWingFlutterRad(cycle, seedShift = 1.75)

            val upperSpeedNorm = darkWingSpeedNorm(cycle, seedShift = 0.90)
            val midSpeedNorm = darkWingSpeedNorm(cycle, seedShift = 0.0)
            val lowerSpeedNorm = darkWingSpeedNorm(cycle, seedShift = 1.75)

            val upperIdleBeat = wingStroke(upperRad - 0.42)
            val midIdleBeat = wingStroke(midRad)
            val lowerIdleBeat = wingStroke(lowerRad - 0.88)

            // High-frequency excited wingbeat gated smoothly by flare / charging surge amplitude
            // (exact integer harmonics in shimmer & cycle -> zero snap on wrap or flare decay)
            val excitedRad = TWO_PI * (shimmer * 16.0 + cycle * 14.0) // ~4.7 Hz
            val upperExcitedBeat = wingStroke(excitedRad - 0.50)
            val midExcitedBeat = wingStroke(excitedRad)
            val lowerExcitedBeat = wingStroke(excitedRad - 1.05)

            val upperIdleAmp = (0.44f + upperSpeedNorm * 0.58f) * mobility
            val midIdleAmp = (0.48f + midSpeedNorm * 0.62f) * mobility
            val lowerIdleAmp = (0.44f + lowerSpeedNorm * 0.58f) * mobility

            val upperTotalIntensity = (upperIdleAmp + darkWingExcitement * 0.92f).coerceIn(0f, 1.60f)
            val midTotalIntensity = (midIdleAmp + darkWingExcitement * 1.00f).coerceIn(0f, 1.68f)
            val lowerTotalIntensity = (lowerIdleAmp + darkWingExcitement * 0.92f).coerceIn(0f, 1.60f)

            val upperCombinedBeat = (
                upperIdleBeat * upperIdleAmp +
                    upperExcitedBeat * (darkWingExcitement * 0.96f)
                ).coerceIn(-1.50f, 1.50f)
            val midCombinedBeat = (
                midIdleBeat * midIdleAmp +
                    midExcitedBeat * (darkWingExcitement * 1.05f)
                ).coerceIn(-1.55f, 1.55f)
            val lowerCombinedBeat = (
                lowerIdleBeat * lowerIdleAmp +
                    lowerExcitedBeat * (darkWingExcitement * 0.96f)
                ).coerceIn(-1.50f, 1.50f)

            // Hinged 3D perspective wingbeat foreshortening along each dark shard's radial span
            val upperBackstroke = (0.5f - 0.5f * (upperCombinedBeat / 1.50f)).coerceIn(0f, 1f)
            val midBackstroke = (0.5f - 0.5f * (midCombinedBeat / 1.55f)).coerceIn(0f, 1f)
            val lowerBackstroke = (0.5f - 0.5f * (lowerCombinedBeat / 1.50f)).coerceIn(0f, 1f)

            val upperDarkWingScale = (1.02f - (0.115f * upperTotalIntensity) * upperBackstroke)
                .coerceIn(0.78f, 1.05f)
            val midDarkWingScale = (1.025f - (0.130f * midTotalIntensity) * midBackstroke)
                .coerceIn(0.75f, 1.05f)
            val lowerDarkWingScale = (1.02f - (0.115f * lowerTotalIntensity) * lowerBackstroke)
                .coerceIn(0.78f, 1.05f)

            val upperDarkWingFlutterDeg = (
                effectiveFlare * 5.2f -
                    dynamo * 2.5f +
                    upperCombinedBeat * 7.6f
                ).coerceIn(-13f, 16f)
            val midDarkWingFlutterDeg = (midCombinedBeat * 8.4f).coerceIn(-14f, 14f)
            val lowerDarkWingFlutterDeg = (
                -effectiveFlare * 5.2f +
                    dynamo * 2.5f +
                    lowerCombinedBeat * 7.6f
                ).coerceIn(-16f, 13f)

            val darkWingSpread = (
                midSpeedNorm * 0.14f * mobility +
                    harmonicPulse * 0.12f +
                    effectiveFlare * 0.34f -
                    dynamo * 0.14f
                ).coerceIn(-0.18f, 0.55f)

            val filamentFlutter = if (dynamo > 0.01f) {
                (0.5f + 0.5f * sin(shimmer * 26.0 * PI).toFloat()) * 0.32f * dynamo
            } else {
                0f
            }
            val wingBeatGlow = (0.5f + 0.5f * (midCombinedBeat / 1.55f)).coerceIn(0f, 1f) *
                (0.14f * midIdleAmp + 0.22f * darkWingExcitement)
            val filamentPulse = (
                0.28f +
                    harmonicPulse * 0.26f +
                    wingBeatGlow +
                    effectiveFlare * 0.42f +
                    dynamo * 0.52f +
                    filamentFlutter
                ).coerceIn(0f, 1f)

            return PrismMonolithMotion(
                topBobY = topBobY,
                bottomBobY = bottomBobY,
                upperShardBobY = upperShardBobY,
                lowerShardBobY = lowerShardBobY,
                radialExpansion = radialExpansion,
                shardTiltDeg = shardTiltDeg,
                filamentPulse = filamentPulse,
                upperDarkWingFlutterDeg = upperDarkWingFlutterDeg,
                upperDarkWingScale = upperDarkWingScale,
                midDarkWingFlutterDeg = midDarkWingFlutterDeg,
                midDarkWingScale = midDarkWingScale,
                lowerDarkWingFlutterDeg = lowerDarkWingFlutterDeg,
                lowerDarkWingScale = lowerDarkWingScale,
                darkWingSpread = darkWingSpread,
                darkWingExcitement = darkWingExcitement,
            )
        }

        /**
         * Phase-warped oscillator for the darker background crystal wings.
         * Exact integral of `DARK_WING_AVG_BEATS_PER_CYCLE + sum(c_k * cos(2π*k*cycle + φ_k))`
         * where `sum(|c_k|) = 25 < 34`, so instantaneous speed varies organically between
         * ~0.45 Hz and ~2.95 Hz while staying strictly forward and 100% continuous across 0..1.
         */
        private fun darkWingFlutterRad(cycle: Float, seedShift: Double): Double {
            val tau = TWO_PI * cycle
            val warpedCycles =
                DARK_WING_AVG_BEATS_PER_CYCLE * cycle +
                    (5.5 / (TWO_PI * 1.0)) * sin(tau * 1.0 + 0.70 + seedShift) +
                    (6.5 / (TWO_PI * 2.0)) * sin(tau * 2.0 + 2.35 + seedShift * 0.70) +
                    (6.0 / (TWO_PI * 3.0)) * sin(tau * 3.0 + 4.10 - seedShift * 0.60) +
                    (4.5 / (TWO_PI * 5.0)) * sin(tau * 5.0 + 1.25 + seedShift * 1.15) +
                    (2.5 / (TWO_PI * 7.0)) * sin(tau * 7.0 + 3.55 - seedShift * 0.85)
            return TWO_PI * warpedCycles
        }

        private fun darkWingSpeedNorm(cycle: Float, seedShift: Double): Float {
            val tau = TWO_PI * cycle
            val beatsPerCycle =
                DARK_WING_AVG_BEATS_PER_CYCLE +
                    5.5 * cos(tau * 1.0 + 0.70 + seedShift) +
                    6.5 * cos(tau * 2.0 + 2.35 + seedShift * 0.70) +
                    6.0 * cos(tau * 3.0 + 4.10 - seedShift * 0.60) +
                    4.5 * cos(tau * 5.0 + 1.25 + seedShift * 1.15) +
                    2.5 * cos(tau * 7.0 + 3.55 - seedShift * 0.85)
            return ((beatsPerCycle - 9.0) / 50.0).toFloat().coerceIn(0f, 1f)
        }

        /**
         * Asymmetric fairy-wing beat waveform in [-1, 1]: crisp downstroke followed by a buoyant upstroke.
         */
        private fun wingStroke(radians: Double): Float {
            return ((sin(radians) + 0.22 * sin(2.0 * radians)) / 1.15).toFloat().coerceIn(-1f, 1f)
        }

        private fun pulse(cycle: Float, start: Float, width: Float): Float {
            val progress = ((cycle - start + 1f) % 1f) / width
            if (progress !in 0f..1f) return 0f
            val s = sin(progress * PI).toFloat()
            return s * s
        }
    }
}
