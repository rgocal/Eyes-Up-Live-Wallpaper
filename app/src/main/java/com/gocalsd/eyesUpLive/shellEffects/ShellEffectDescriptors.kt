package com.gocalsd.eyesUpLive.shellEffects

/**
 * Directed edge segment in normalized shell coordinates (`x1, y1 -> x2, y2`).
 *
 * Used by [FrostShellEffect.drawSegment] to orient outward hoarfrost needles along clockwise
 * shell edges without hard-coding per-model geometry inside the effect renderer.
 */
data class ShellEdgeSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val spikeLength: Float = 0.24f,
    val needleCount: Int = 10,
    val threshold: Float = 0.12f,
)

/**
 * Describes a single venting aperture or thruster seam for [SolarShellEffect.drawSeamPlumes].
 */
data class SolarVentSpec(
    val x: Float,
    val y: Float,
    val outAngleDeg: Float,
    val curlSign: Float = 1f,
    val openFactor: Float = 1f,
    val seedOffset: Int = 0,
)
