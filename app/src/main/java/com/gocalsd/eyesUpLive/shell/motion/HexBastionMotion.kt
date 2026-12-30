package com.gocalsd.eyesUpLive.shell.motion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Kinematic state for the Hex-Bastion tactical hexagonal armor shell.
 *
 * ### Animation Character
 * Hydraulic, heavy-plate lock-and-vent cadence:
 * - Vertical keystone wedges ([keystoneSlide]) and the 4 angled flank plates ([flankExpand])
 *   actuate on alternating cycle windows so the carapace never looks floaty.
 * - `flare` and `chargingSurgeFlare` unlock all 6 plates simultaneously to expose internal energy
 * - **Rear Bastion Indexing**: The rear armored hex chassis smoothly quintic-indexes 180° during
 *   the two flank-vent windows and rests flush in 2-fold hex alignment (`0°` / `180°`) between
 *   events so timing motion and `backgroundSpin` blend and settle with zero snap.
 */
internal data class HexBastionMotion(
    val flankExpand: Float,
    val keystoneSlide: Float,
    val chassisScale: Float,
    val ventGlowBoost: Float,
    val microJitter: Float,
    val rearChassisDeg: Float,
    val rearChassisScale: Float,
) {
    companion object {
        fun at(
            phase: Float,
            flare: Float = 0f,
            shimmer: Float = 0f,
            chargingSurgeFlare: Float = 0f,
            buildup: Float = 0f,
        ): HexBastionMotion {
            val cycle = ((phase % 1f) + 1f) % 1f
            val clampedBuildup = buildup.coerceIn(0f, 1f)
            val stiffness = 1f - clampedBuildup * 0.68f
            val effectiveFlare = flare.coerceIn(0f, 1f) * (1f - clampedBuildup * 0.35f)
            val dynamo = chargingSurgeFlare.coerceIn(0f, 1f)

            val breath = (0.5f - 0.5f * cos(2.0 * PI * cycle * 2.0).toFloat()) * stiffness
            val keystoneVent = (
                pulse(cycle, start = 0.08f, width = 0.20f) +
                    pulse(cycle, start = 0.58f, width = 0.18f) * 0.45f
                ) * stiffness
            val flankVent = (
                pulse(cycle, start = 0.32f, width = 0.22f) +
                    pulse(cycle, start = 0.80f, width = 0.18f)
                ) * stiffness

            val flankExpand = (
                breath * 0.055f +
                    flankVent * 0.24f +
                    effectiveFlare * 0.34f +
                    dynamo * 0.24f
                ).coerceAtLeast(0f)

            val keystoneSlide = (
                breath * 0.045f +
                    keystoneVent * 0.26f +
                    effectiveFlare * 0.38f +
                    dynamo * 0.26f
                ).coerceAtLeast(0f)

            val chassisScale = 0.94f + flankVent * 0.03f + effectiveFlare * 0.07f + dynamo * 0.05f
            val ventGlowBoost = (flankVent * 0.55f + effectiveFlare * 0.85f + dynamo * 0.95f).coerceIn(0f, 1f)
            val microJitter = if (dynamo > 0.01f) {
                sin(shimmer * 48.0 * PI).toFloat() * 0.025f * dynamo
            } else {
                0f
            }

            // Rear hex silhouette has 180° symmetry; smoothly step 0 -> 180 -> 360 across flank vents
            // and rest flush in place between timing windows.
            val rearChassisDeg = (
                quinticStep(cycle, start = 0.24f, end = 0.50f) * 180f +
                    quinticStep(cycle, start = 0.74f, end = 0.95f) * 180f
                ) % 360f
            val rearChassisScale = 0.86f + flankVent * 0.03f + effectiveFlare * 0.05f + dynamo * 0.05f

            return HexBastionMotion(
                flankExpand = flankExpand,
                keystoneSlide = keystoneSlide,
                chassisScale = chassisScale,
                ventGlowBoost = ventGlowBoost,
                microJitter = microJitter,
                rearChassisDeg = rearChassisDeg,
                rearChassisScale = rearChassisScale,
            )
        }

        private fun pulse(cycle: Float, start: Float, width: Float): Float {
            val progress = ((cycle - start + 1f) % 1f) / width
            if (progress !in 0f..1f) return 0f
            val s = sin(progress * PI).toFloat()
            return s * s
        }

        private fun quinticStep(cycle: Float, start: Float, end: Float): Float {
            if (cycle <= start) return 0f
            if (cycle >= end) return 1f
            val t = (cycle - start) / (end - start)
            return t * t * t * (t * (t * 6f - 15f) + 10f)
        }
    }
}
