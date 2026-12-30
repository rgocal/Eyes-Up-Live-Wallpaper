package com.gocalsd.eyesUpLive.shell.motion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Separated kinematic state for [com.gocalsd.eyesUpLive.shell.SphereGhostShell], driving outer orbital quadrants, inner gimbal
 * rotation, rear silhouette counter-orbit, and top/bottom polar caps independently.
 */
internal data class SphereShellMotion(
    val quadrantExpand: Float,
    val sideHalfGapDeg: Float,
    val capExpand: Float,
    val gimbalAngleDeg: Float,
    val gimbalScale: Float,
    val rearOrbitDeg: Float,
) {
    companion object {
        /**
         * Spherical orbital animation cycle with separated layer timing:
         * - The 4 outer quadrants breathe, expand radially, and open/close their equatorial sides
         *   during the first/third quarters of the cycle (~0.10..0.28 and ~0.58..0.78)
         * - The top and bottom middle caps sit as an upper layer and shift strictly outward/inward
         *   along Y on alternating windows (~0.34..0.52 and ~0.82..0.98), separated from the
         *   outer quadrants beneath them
         */
        fun at(
            phase: Float,
            flare: Float = 0f,
            shimmer: Float = 0f,
            chargingSurgeFlare: Float = 0f,
            buildup: Float = 0f,
        ): SphereShellMotion {
            val cycle = ((phase % 1f) + 1f) % 1f
            val stiffness = 1f - buildup.coerceIn(0f, 1f) * 0.65f
            val effectiveFlare = flare.coerceIn(0f, 1f) * (1f - buildup.coerceIn(0f, 1f) * 0.35f)
            val dynamo = chargingSurgeFlare.coerceIn(0f, 1f)

            val quadrantBreath = (0.5f - 0.5f * cos(2.0 * PI * cycle * 2.0).toFloat()) * 0.032f * stiffness
            val capBreath = (0.5f - 0.5f * cos(2.0 * PI * (cycle * 2.0 + 0.5)).toFloat()) * 0.038f * stiffness

            val quadrantBloomA = bloomPulse(cycle, start = 0.10f, width = 0.18f) * stiffness
            val quadrantBloomB = bloomPulse(cycle, start = 0.58f, width = 0.20f) * stiffness
            val quadrantBloom = quadrantBloomA + quadrantBloomB

            val capLiftA = bloomPulse(cycle, start = 0.34f, width = 0.18f) * stiffness
            val capLiftB = bloomPulse(cycle, start = 0.82f, width = 0.16f) * stiffness
            val capLift = capLiftA + capLiftB

            val quadrantExpand = (
                quadrantBreath +
                    quadrantBloom * 0.16f +
                    effectiveFlare * 0.30f +
                    dynamo * 0.22f
                ).coerceAtLeast(0f)

            val capExpand = (
                capBreath +
                    capLift * 0.25f +
                    effectiveFlare * 0.40f +
                    dynamo * 0.28f
                ).coerceAtLeast(0f)

            val dynamoPulse = if (dynamo > 0.01f) {
                (0.5f + 0.5f * sin(shimmer * 28.0 * PI).toFloat()) * 2.4f * dynamo
            } else {
                0f
            }
            val sideHalfGapDeg = (
                1.8f +
                    (quadrantBreath / 0.032f.coerceAtLeast(0.001f)) * 2.4f +
                    quadrantBloom * 9.5f +
                    effectiveFlare * 10.5f +
                    dynamo * 5.2f +
                    dynamoPulse
                ).coerceIn(1.6f, 18f)

            val gimbalAngleDeg = (
                cycle * 360f * 0.5f * stiffness +
                    (quadrantBloomA - quadrantBloomB) * 24f +
                    effectiveFlare * 22f -
                    shimmer * 180f * dynamo
                ) % 360f
            val gimbalScale = 1f + quadrantBloom * 0.045f + effectiveFlare * 0.085f + dynamo * 0.07f
            val rearOrbitDeg = (
                -cycle * 360f * 0.25f * stiffness +
                    (quadrantBloomB - quadrantBloomA) * 16f -
                    shimmer * 240f * dynamo
                ) % 360f

            return SphereShellMotion(
                quadrantExpand = quadrantExpand,
                sideHalfGapDeg = sideHalfGapDeg,
                capExpand = capExpand,
                gimbalAngleDeg = gimbalAngleDeg,
                gimbalScale = gimbalScale,
                rearOrbitDeg = rearOrbitDeg,
            )
        }

        private fun bloomPulse(cycle: Float, start: Float, width: Float): Float {
            val progress = ((cycle - start + 1f) % 1f) / width
            if (progress !in 0f..1f) return 0f
            val s = sin(progress * PI).toFloat()
            return s * s
        }
    }
}
