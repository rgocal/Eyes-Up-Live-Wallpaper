package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Color
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import com.gocalsd.eyesUpLive.settings.GhostSettings
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Shared geometry, color-blending, weathering, and procedural arc utilities used across
 * [com.gocalsd.eyesUpLive.shell.ClassicGhostShell],
 * [com.gocalsd.eyesUpLive.shell.SphereGhostShell], and all `*ShellEffect` renderers.
 */
internal object ShellEffectUtils {
    fun polygon(vararg points: Float): Path = Path().apply {
        moveTo(points[0], points[1])
        for (index in 2 until points.size step 2) lineTo(points[index], points[index + 1])
        close()
    }

    fun buildArcSegmentPath(
        innerR: Float,
        outerR: Float,
        startDeg: Float,
        sweepDeg: Float,
    ): Path = Path().apply {
        val outerRect = RectF(-outerR, -outerR, outerR, outerR)
        val innerRect = RectF(-innerR, -innerR, innerR, innerR)
        arcTo(outerRect, startDeg, sweepDeg, true)
        arcTo(innerRect, startDeg + sweepDeg, -sweepDeg, false)
        close()
    }

    fun blendColor(from: Int, to: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt()
        val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt()
        val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt()
        return Color.rgb(r, g, b)
    }

    fun luminance(color: Int): Float {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    fun tintPrimary(baseColor: Int, primaryColor: Int): Int {
        if (primaryColor == GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR) return baseColor
        val br = Color.red(baseColor) / 255f
        val bg = Color.green(baseColor) / 255f
        val bb = Color.blue(baseColor) / 255f

        val pr = Color.red(primaryColor) / 255f
        val pg = Color.green(primaryColor) / 255f
        val pb = Color.blue(primaryColor) / 255f

        val baseLum = 0.299f * br + 0.587f * bg + 0.114f * bb
        val tintLum = 0.299f * pr + 0.587f * pg + 0.114f * pb
        val sheen = (baseLum - 0.35f).coerceAtLeast(0f) * 0.18f * (1f - tintLum)

        val r = ((br * pr + sheen) * 255f).toInt().coerceIn(0, 255)
        val g = ((bg * pg + sheen) * 255f).toInt().coerceIn(0, 255)
        val b = ((bb * pb + sheen) * 255f).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    fun oxidizeColor(color: Int, rustLevel: Float): Int {
        if (rustLevel <= 0.001f) return color
        return blendColor(color, 0xff6b3316.toInt(), (rustLevel * 0.28f).coerceIn(0f, 0.45f))
    }

    fun chillColor(color: Int, frostLevel: Float): Int {
        if (frostLevel <= 0.001f) return color
        return blendColor(color, 0xffccefff.toInt(), (frostLevel * 0.28f).coerceIn(0f, 0.42f))
    }

    fun panelStrokeFor(shadedDark: Int): Int {
        return if (luminance(shadedDark) < 0.08f) {
            0xff36404a.toInt()
        } else {
            blendColor(shadedDark, 0xff090e14.toInt(), 0.38f)
        }
    }

    fun surgeHash(a: Int, b: Int, c: Int): Float {
        val raw = sin(a * 12.9898 + b * 78.233 + c * 37.719) * 43758.5453
        return (raw - floor(raw)).toFloat()
    }

    fun appendJaggedBolt(
        path: Path,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        segments: Int,
        jitter: Float,
        seed: Int,
    ): PointF {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len
        var midX = (x1 + x2) * 0.5f
        var midY = (y1 + y2) * 0.5f
        val midStep = segments / 2

        path.moveTo(x1, y1)
        for (step in 1 until segments) {
            val t = step.toFloat() / segments
            val envelope = sin(t * PI).toFloat()
            val offset = (surgeHash(step, seed, 43) - 0.5f) * 2f * jitter * envelope
            val px = x1 + dx * t + nx * offset
            val py = y1 + dy * t + ny * offset
            path.lineTo(px, py)
            if (step == midStep) {
                midX = px
                midY = py
            }
        }
        path.lineTo(x2, y2)
        return PointF(midX, midY)
    }
}
