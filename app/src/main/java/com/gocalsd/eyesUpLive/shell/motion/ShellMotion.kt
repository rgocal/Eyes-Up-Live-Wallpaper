package com.gocalsd.eyesUpLive.shell.motion

import kotlin.math.PI
import kotlin.math.sin

/**
 * Per-plate displacement offsets computed from [com.gocalsd.eyesUpLive.retina.EyeMotion.shellPhase]
 * for [com.gocalsd.eyesUpLive.shell.ClassicGhostShell].
 *
 * [top] and [bottom] fold inward along the vertical diamond axis, while [left] and [right] breathe
 * and periodically flare outward along the horizontal axis.
 */
internal data class ShellMotion(
    val top: Float,
    val right: Float,
    val bottom: Float,
    val left: Float
) {
    companion object {
        fun at(phase: Float): ShellMotion {
            val cycle = ((phase % 1f) + 1f) % 1f
            return ShellMotion(
                top = movement(cycle, 0f, 0.04f, foldInward = true),
                right = movement(cycle, 0.27f, 0.28f),
                bottom = movement(cycle, 0.51f, 0.52f, foldInward = true),
                left = movement(cycle, 0.76f, 0.76f)
            )
        }

        private fun movement(
            cycle: Float, breathOffset: Float, stretchStart: Float, foldInward: Boolean = false
        ): Float {
            val breathing = 0.35 * sin(2.0 * PI * (cycle * 2f + breathOffset))
            val progress = ((cycle - stretchStart + 1f) % 1f) / 0.14f
            val stretch = if (progress in 0f..1f) {
                val ease = sin(progress * PI)
                1.25 * ease * ease
            } else {
                0.0
            }
            return if (foldInward) {
                (-(0.35 + breathing) / 2.0 - stretch).toFloat()
            } else {
                (breathing + stretch).toFloat()
            }
        }
    }
}
