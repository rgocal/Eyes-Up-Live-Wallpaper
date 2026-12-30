package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import com.gocalsd.eyesUpLive.retina.RustFlake

/**
 * Renders oxidation corrosion across both Ghost shell geometries and shedding rust flakes during
 * foreground passes.
 *
 * ### Internal Mechanics & Communication
 * - Draws clipped oxide radial clusters on classic plates/wings ([drawPlate], [drawWing]), sphere
 *   caps/quadrants ([drawSphereCap], [drawSphereQuadrant]), and core rim arcs ([drawCore]),
 *   progressively unlocking more clusters as `rustLevel` rises.
 * - Renders tumbling rust flake debris ([drawFlakes]) spawned by
 *   [com.gocalsd.eyesUpLive.retina.EyeMotion] when the user shakes the device.
 */
class RustShellEffect {
    fun drawPlate(canvas: Canvas, paint: Paint, plate: Path, isTop: Boolean, rustLevel: Float) {
        val sign = if (isTop) -1f else 1f
        canvas.withClip(plate) {
            paint.shader = null
            drawRustCluster(this, paint, -1.18f, sign * 1.92f, 0.62f, rustLevel, threshold = 0.0f)
            drawRustCluster(this, paint, 1.05f, sign * 2.25f, 0.56f, rustLevel, threshold = 0.08f)
            drawRustCluster(this, paint, -0.35f, sign * 2.88f, 0.52f, rustLevel, threshold = 0.16f)
            drawRustCluster(this, paint, 0.48f, sign * 1.48f, 0.50f, rustLevel, threshold = 0.24f)
            drawRustCluster(this, paint, -0.62f, sign * 1.32f, 0.45f, rustLevel, threshold = 0.34f)
            drawRustCluster(this, paint, 0.15f, sign * 3.32f, 0.42f, rustLevel, threshold = 0.42f)
        }
    }

    fun drawWing(
        canvas: Canvas,
        paint: Paint,
        upperWing: Path,
        lowerWing: Path,
        rustLevel: Float,
    ) {
        canvas.withClip(upperWing) {
            paint.shader = null
            drawRustCluster(this, paint, 1.65f, -1.25f, 0.55f, rustLevel, threshold = 0.02f)
            drawRustCluster(this, paint, 2.95f, -0.58f, 0.52f, rustLevel, threshold = 0.14f)
            drawRustCluster(this, paint, 2.15f, -0.38f, 0.46f, rustLevel, threshold = 0.28f)
        }
        canvas.withClip(lowerWing) {
            paint.shader = null
            drawRustCluster(this, paint, 1.85f, 1.18f, 0.58f, rustLevel, threshold = 0.05f)
            drawRustCluster(this, paint, 3.05f, 0.52f, 0.48f, rustLevel, threshold = 0.18f)
            drawRustCluster(this, paint, 1.35f, 0.68f, 0.44f, rustLevel, threshold = 0.32f)
        }
    }

    fun drawSphereCap(canvas: Canvas, paint: Paint, cap: Path, isTop: Boolean, rustLevel: Float) {
        val sign = if (isTop) -1f else 1f
        canvas.withClip(cap) {
            paint.shader = null
            drawRustCluster(this, paint, -0.48f, sign * 2.15f, 0.56f, rustLevel, threshold = 0.02f)
            drawRustCluster(this, paint, 0.46f, sign * 2.55f, 0.52f, rustLevel, threshold = 0.12f)
            drawRustCluster(this, paint, 0.0f, sign * 1.48f, 0.46f, rustLevel, threshold = 0.24f)
            drawRustCluster(this, paint, -0.20f, sign * 2.92f, 0.44f, rustLevel, threshold = 0.34f)
        }
    }

    fun drawSphereQuadrant(
        canvas: Canvas,
        paint: Paint,
        quadrant: Path,
        midAngleDeg: Float,
        index: Int,
        rustLevel: Float,
    ) {
        fun polar(angleOffset: Float, radius: Float): Pair<Float, Float> {
            val rad = Math.toRadians((midAngleDeg + angleOffset).toDouble())
            return (kotlin.math.cos(rad) * radius).toFloat() to (kotlin.math.sin(rad) * radius).toFloat()
        }
        val (x1, y1) = polar(-18f, 2.02f)
        val (x2, y2) = polar(16f, 2.62f)
        val (x3, y3) = polar(-4f, 2.86f)
        val (x4, y4) = polar(22f, 1.78f)
        canvas.withClip(quadrant) {
            paint.shader = null
            drawRustCluster(this, paint, x1, y1, 0.58f, rustLevel, threshold = 0.02f + (index % 2) * 0.04f)
            drawRustCluster(this, paint, x2, y2, 0.54f, rustLevel, threshold = 0.12f)
            drawRustCluster(this, paint, x3, y3, 0.48f, rustLevel, threshold = 0.24f)
            drawRustCluster(this, paint, x4, y4, 0.44f, rustLevel, threshold = 0.34f)
        }
    }

    /**
     * Generic oxidation pass for any shell plate, ring segment, wing, or shard [segmentPath].
     * Places deterministic rust clusters clipped cleanly inside the path bounds.
     */
    fun drawSegment(
        canvas: Canvas,
        paint: Paint,
        segmentPath: Path,
        rustLevel: Float,
        seed: Int,
        clusterCount: Int = 4,
    ) {
        if (rustLevel <= 0.01f) return
        val bounds = android.graphics.RectF()
        segmentPath.computeBounds(bounds, true)
        if (bounds.isEmpty) return
        val span = maxOf(bounds.width(), bounds.height()).coerceAtLeast(0.4f)
        canvas.withClip(segmentPath) {
            paint.shader = null
            for (i in 0 until clusterCount) {
                val u = 0.18f + 0.64f * ShellEffectUtils.surgeHash(seed, i, 11)
                val v = 0.18f + 0.64f * ShellEffectUtils.surgeHash(seed, i, 23)
                val cx = bounds.left + bounds.width() * u
                val cy = bounds.top + bounds.height() * v
                val maxR = (0.34f + 0.22f * ShellEffectUtils.surgeHash(seed, i, 37)) * (span / 1.8f).coerceIn(0.65f, 1.25f)
                val threshold = (i * 0.09f).coerceAtMost(0.42f)
                drawRustCluster(this, paint, cx, cy, maxR, rustLevel, threshold)
            }
        }
    }

    fun drawCore(canvas: Canvas, paint: Paint, coreRadius: Float, rustLevel: Float) {
        val growth = ((rustLevel - 0.15f) / 0.85f).coerceIn(0f, 1f)
        if (growth <= 0.01f) return
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.055f + 0.045f * growth
        paint.color = Color.argb((170f * growth).toInt().coerceIn(0, 255), 0x8a, 0x38, 0x14)
        canvas.drawArc(-coreRadius * 0.86f, -coreRadius * 0.86f, coreRadius * 0.86f, coreRadius * 0.86f, 20f, 85f * growth, false, paint)
        canvas.drawArc(-coreRadius * 0.86f, -coreRadius * 0.86f, coreRadius * 0.86f, coreRadius * 0.86f, 195f, 95f * growth, false, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawFlakes(canvas: Canvas, paint: Paint, flakes: List<RustFlake>) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        for (flake in flakes) {
            val baseColor = when (flake.variant) {
                0 -> 0xffb8551f.toInt()
                1 -> 0xff7d3011.toInt()
                else -> 0xff4f1d0a.toInt()
            }
            val alpha = (flake.alpha * 255f).toInt().coerceIn(0, 255)
            paint.color = Color.argb(
                alpha,
                Color.red(baseColor),
                Color.green(baseColor),
                Color.blue(baseColor)
            )
            canvas.withSave {
                translate(flake.x, flake.y)
                rotate(flake.rotation)
                val s = flake.size
                drawPath(
                    ShellEffectUtils.polygon(-s, -s * 0.35f, s * 0.4f, -s * 0.85f, s, s * 0.3f, -s * 0.3f, s * 0.75f),
                    paint
                )
            }
        }
    }

    private fun drawRustCluster(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        maxRadius: Float,
        rustLevel: Float,
        threshold: Float,
    ) {
        val growth = ((rustLevel - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        if (growth <= 0.01f) return
        val r = maxRadius * (0.28f + 0.72f * growth)

        // Outer powdery ochre-orange oxide halo
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            cx, cy, r * 1.15f,
            intArrayOf(
                Color.argb((195f * growth).toInt().coerceIn(0, 255), 0xb8, 0x57, 0x1e),
                Color.argb((110f * growth).toInt().coerceIn(0, 255), 0x8c, 0x39, 0x14),
                Color.argb(0, 0x8c, 0x39, 0x14),
            ),
            floatArrayOf(0.15f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 1.15f, paint)
        paint.shader = null

        // Irregular inner burnt sienna & dark crust blobs
        paint.color = Color.argb((210f * growth).toInt().coerceIn(0, 255), 0x7a, 0x2e, 0x10)
        canvas.drawCircle(cx - r * 0.16f, cy + r * 0.10f, r * 0.44f, paint)
        canvas.drawCircle(cx + r * 0.24f, cy - r * 0.14f, r * 0.36f, paint)
        paint.color = Color.argb((220f * growth).toInt().coerceIn(0, 255), 0x45, 0x1a, 0x09)
        canvas.drawCircle(cx + r * 0.05f, cy + r * 0.04f, r * 0.24f, paint)
        canvas.drawCircle(cx - r * 0.34f, cy - r * 0.18f, r * 0.12f, paint)
        canvas.drawCircle(cx + r * 0.38f, cy + r * 0.22f, r * 0.10f, paint)
    }
}
