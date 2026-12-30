package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import com.gocalsd.eyesUpLive.retina.FrostParticle
import com.gocalsd.eyesUpLive.retina.FrostParticleKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Renders frost buildup, hoarfrost crystalline edges, eye-cavity icicle overhangs, cold vapor
 * auras, and shattered ice/mist particles across classic and sphere Ghost shells.
 *
 * ### Internal Mechanics & Communication
 * - Growth speed, maximum coat density, and self-melting are governed upstream in
 *   [com.gocalsd.eyesUpLive.retina.EyeMotion] using
 *   [com.gocalsd.eyesUpLive.listeners.DeviceThermalState].
 * - [com.gocalsd.eyesUpLive.shell.ClassicGhostShell] and
 *   [com.gocalsd.eyesUpLive.shell.SphereGhostShell] call [drawAura], [drawCore],
 *   [drawPlate]/[drawWing] or [drawSphereCap]/[drawSphereQuadrant] during shell drawing, and
 *   [drawEyeOverhang] + [drawParticles] during the foreground pass.
 */
class FrostShellEffect {
    fun drawAura(canvas: Canvas, paint: Paint, shimmer: Float, frostLevel: Float) {
        val baseAngle = shimmer * 2.0 * PI
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0.35f, 0.1f, 3.1f,
            intArrayOf(
                Color.argb((82f * frostLevel).toInt().coerceIn(0, 255), 0x8a, 0xe8, 0xff),
                Color.argb((38f * frostLevel).toInt().coerceIn(0, 255), 0x3b, 0xaf, 0xe0),
                Color.argb(0, 0x3b, 0xaf, 0xe0),
            ),
            floatArrayOf(0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0.35f, 0.1f, 3.1f, paint)

        // Wispy cold vapor drifting upward/leftward off the chilled shell
        for (i in 0 until 5) {
            val angle = baseAngle * (if (i % 2 == 0) 0.45 else -0.45) + i * (2.0 * PI / 5.0) - 0.65
            val r = 1.75f + 0.38f * sin(baseAngle + i * 1.3).toFloat()
            val cx = (r * cos(angle)).toFloat() - 0.25f * frostLevel
            val cy = (r * sin(angle)).toFloat() - 0.18f * frostLevel
            val puffR = 0.95f + 0.35f * frostLevel
            val puffAlpha = (56f * frostLevel * (0.72f + 0.28f * cos(baseAngle * 2.0 + i).toFloat())).toInt().coerceIn(0, 255)
            paint.shader = RadialGradient(
                cx, cy, puffR,
                intArrayOf(
                    Color.argb(puffAlpha, 0xdc, 0xf6, 0xff),
                    Color.argb((puffAlpha * 0.35f).toInt(), 0x70, 0xd6, 0xff),
                    Color.argb(0, 0x70, 0xd6, 0xff),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, puffR, paint)
        }
        paint.shader = null
    }

    fun drawCore(canvas: Canvas, paint: Paint, coreRadius: Float, frostLevel: Float) {
        val growth = ((frostLevel - 0.08f) / 0.92f).coerceIn(0f, 1f)
        if (growth <= 0.01f) return
        paint.shader = null
        // Subtle cyan ice sheen & bristling rime crystals creeping up the right/bottom core housing
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.042f + 0.04f * growth
        paint.color = Color.argb((175f * growth).toInt().coerceIn(0, 255), 0xc8, 0xf5, 0xff)
        canvas.drawArc(-coreRadius * 0.85f, -coreRadius * 0.85f, coreRadius * 0.85f, coreRadius * 0.85f, -35f, 125f * growth, false, paint)
        paint.color = Color.argb((115f * growth).toInt().coerceIn(0, 255), 0x6c, 0xdc, 0xff)
        canvas.drawArc(-coreRadius * 0.85f, -coreRadius * 0.85f, coreRadius * 0.85f, coreRadius * 0.85f, 185f, 75f * growth, false, paint)

        // Small frost needles encroaching onto the right/bottom rim of the eye recess
        drawCoreRimFrostNeedles(canvas, paint, coreRadius * 0.72f, growth)
        paint.style = Paint.Style.FILL
    }

    fun drawPlate(canvas: Canvas, paint: Paint, plate: Path, isTop: Boolean, frostLevel: Float) {
        canvas.withClip(plate) {
            paint.shader = null
            if (isTop) {
                // Left/upper translucent Stasis-cyan ice glaze letting bevels show beneath
                drawIceGlazePatch(this, paint, -1.15f, -2.05f, 1.35f, frostLevel, threshold = 0.0f)
                drawIceGlazePatch(this, paint, -0.35f, -2.65f, 1.10f, frostLevel, threshold = 0.08f)
                // Right-side encroaching white/icy frost blanket
                drawFrostRimePatch(this, paint, 1.05f, -2.35f, 1.05f, frostLevel, threshold = 0.04f)
                drawFrostRimePatch(this, paint, 0.45f, -3.15f, 0.92f, frostLevel, threshold = 0.12f)
                drawFrostRimePatch(this, paint, 0.88f, -1.55f, 0.75f, frostLevel, threshold = 0.24f)
            } else {
                // Bottom shell heavily glazed & frosted across the lower right and tip
                drawIceGlazePatch(this, paint, -0.85f, 1.85f, 1.15f, frostLevel, threshold = 0.04f)
                drawIceGlazePatch(this, paint, 0.65f, 1.95f, 1.25f, frostLevel, threshold = 0.02f)
                drawFrostRimePatch(this, paint, 0.85f, 2.25f, 1.08f, frostLevel, threshold = 0.06f)
                drawFrostRimePatch(this, paint, 0.05f, 3.05f, 1.12f, frostLevel, threshold = 0.10f)
                drawFrostRimePatch(this, paint, -0.58f, 2.92f, 0.88f, frostLevel, threshold = 0.18f)
                drawFrostRimePatch(this, paint, 0.45f, 1.48f, 0.68f, frostLevel, threshold = 0.28f)
            }
        }

        if (isTop) {
            // Hoarfrost needles along top-right slope, crown, and a light edge tuft on top-left
            drawHoarfrostEdge(canvas, paint, 0.40f, -3.60f, 1.80f, -2.02f, 0.26f, 18, frostLevel, threshold = 0.08f)
            drawHoarfrostEdge(canvas, paint, -0.40f, -3.62f, 0.42f, -3.62f, 0.22f, 9, frostLevel, threshold = 0.16f)
            drawHoarfrostEdge(canvas, paint, -1.80f, -2.02f, -1.05f, -2.85f, 0.16f, 8, frostLevel, threshold = 0.26f)
            // Eye recess top-right and brow rim frost hanging over the eye
            drawHoarfrostEdge(canvas, paint, 1.02f, -1.06f, 0.05f, -1.36f, 0.22f, 10, frostLevel, threshold = 0.22f)
            drawHoarfrostEdge(canvas, paint, 0.05f, -1.36f, -0.82f, -1.12f, 0.17f, 8, frostLevel, threshold = 0.30f)

            // Asymmetric layered crystal clusters (heaviest on upper-right)
            drawIceCluster(canvas, paint, 1.28f, -2.55f, 0.48f, 38f, frostLevel, threshold = 0.16f)
            drawIceCluster(canvas, paint, 1.65f, -2.05f, 0.40f, 52f, frostLevel, threshold = 0.26f)
            drawIceCluster(canvas, paint, 0.48f, -3.48f, 0.34f, 16f, frostLevel, threshold = 0.34f)
            drawIceCluster(canvas, paint, -1.55f, -2.18f, 0.28f, -45f, frostLevel, threshold = 0.42f)
            // Brow icicles hanging down from the top plate lip over the eye
            drawIceCrystalSpike(canvas, paint, 0.42f, -1.24f, 0.56f, 0.11f, 188f, frostLevel, threshold = 0.20f)
            drawIceCrystalSpike(canvas, paint, -0.18f, -1.28f, 0.48f, 0.095f, 174f, frostLevel, threshold = 0.28f)
            drawIceCrystalSpike(canvas, paint, 0.84f, -1.08f, 0.46f, 0.095f, 206f, frostLevel, threshold = 0.24f)
            // Sharp jutting icicle needles
            drawIceCrystalSpike(canvas, paint, 1.56f, -2.25f, 0.42f, 0.09f, 44f, frostLevel, threshold = 0.28f)
            drawIceCrystalSpike(canvas, paint, 0.85f, -3.12f, 0.34f, 0.08f, 22f, frostLevel, threshold = 0.38f)
        } else {
            // Heavy hoarfrost fringe encrusting the bottom plate, tip, and right-lower rim
            drawHoarfrostEdge(canvas, paint, 1.80f, 2.02f, 0.42f, 3.60f, 0.32f, 18, frostLevel, threshold = 0.08f)
            drawHoarfrostEdge(canvas, paint, 0.42f, 3.64f, -0.42f, 3.64f, 0.30f, 10, frostLevel, threshold = 0.12f)
            drawHoarfrostEdge(canvas, paint, -0.42f, 3.60f, -1.35f, 2.52f, 0.24f, 12, frostLevel, threshold = 0.20f)
            // Eye recess bottom-right rim frost creeping upward over the eye
            drawHoarfrostEdge(canvas, paint, 0.02f, 1.36f, 1.02f, 1.06f, 0.24f, 11, frostLevel, threshold = 0.20f)
            drawHoarfrostEdge(canvas, paint, -0.78f, 1.14f, 0.02f, 1.36f, 0.18f, 8, frostLevel, threshold = 0.32f)

            // Prominent bottom-tip and lower-right crystalline ice clusters
            drawIceCluster(canvas, paint, 0.12f, 3.55f, 0.50f, 174f, frostLevel, threshold = 0.14f)
            drawIceCluster(canvas, paint, 1.12f, 2.75f, 0.46f, 140f, frostLevel, threshold = 0.22f)
            drawIceCluster(canvas, paint, -0.78f, 3.05f, 0.38f, -148f, frostLevel, threshold = 0.30f)
            drawIceCluster(canvas, paint, 0.52f, 1.34f, 0.36f, -18f, frostLevel, threshold = 0.24f)
            // Signature sharp icicle needles protruding downward & left/right
            drawIceCrystalSpike(canvas, paint, 0.08f, 3.62f, 0.52f, 0.10f, 175f, frostLevel, threshold = 0.24f)
            drawIceCrystalSpike(canvas, paint, -0.52f, 3.48f, 0.44f, 0.085f, -162f, frostLevel, threshold = 0.34f)
            drawIceCrystalSpike(canvas, paint, -1.28f, 2.48f, 0.42f, 0.08f, -135f, frostLevel, threshold = 0.42f)
            drawIceCrystalSpike(canvas, paint, 1.35f, 2.45f, 0.45f, 0.09f, 132f, frostLevel, threshold = 0.32f)
        }
    }

    fun drawWing(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        upperWing: Path,
        lowerWing: Path,
        frostLevel: Float,
    ) {
        val isRightWing = side > 0f
        if (isRightWing) {
            // Right wing: heavy crystalline ice crust + cyan subsurface refraction + spiky fringe
            canvas.withClip(upperWing) {
                paint.shader = null
                drawIceGlazePatch(this, paint, 2.25f, -0.75f, 1.55f, frostLevel, threshold = 0.0f)
                drawFrostRimePatch(this, paint, 2.05f, -1.15f, 1.05f, frostLevel, threshold = 0.04f)
                drawFrostRimePatch(this, paint, 3.05f, -0.55f, 0.98f, frostLevel, threshold = 0.10f)
                drawFrostRimePatch(this, paint, 2.40f, -0.32f, 0.85f, frostLevel, threshold = 0.18f)
            }
            canvas.withClip(lowerWing) {
                paint.shader = null
                drawIceGlazePatch(this, paint, 2.25f, 0.72f, 1.55f, frostLevel, threshold = 0.02f)
                drawFrostRimePatch(this, paint, 2.15f, 1.08f, 1.08f, frostLevel, threshold = 0.06f)
                drawFrostRimePatch(this, paint, 3.12f, 0.48f, 0.96f, frostLevel, threshold = 0.12f)
                drawFrostRimePatch(this, paint, 1.55f, 0.68f, 0.80f, frostLevel, threshold = 0.22f)
            }
            // Dense bristling hoarfrost needles along outer right silhouette & inner eye seam
            drawHoarfrostEdge(canvas, paint, 1.84f, -1.96f, 3.78f, -0.39f, 0.30f, 18, frostLevel, threshold = 0.08f)
            drawHoarfrostEdge(canvas, paint, 3.80f, -0.36f, 3.80f, 0.36f, 0.28f, 7, frostLevel, threshold = 0.12f)
            drawHoarfrostEdge(canvas, paint, 3.78f, 0.39f, 1.84f, 1.96f, 0.30f, 18, frostLevel, threshold = 0.10f)
            drawHoarfrostEdge(canvas, paint, 1.65f, -0.19f, 1.05f, -1.00f, 0.16f, 7, frostLevel, threshold = 0.28f)
            drawHoarfrostEdge(canvas, paint, 1.05f, 1.00f, 1.65f, 0.19f, 0.16f, 7, frostLevel, threshold = 0.28f)

            // Layered crystalline ice chunks on right wing
            drawIceCluster(canvas, paint, 3.52f, -0.18f, 0.48f, 84f, frostLevel, threshold = 0.16f)
            drawIceCluster(canvas, paint, 2.75f, -1.18f, 0.46f, 46f, frostLevel, threshold = 0.22f)
            drawIceCluster(canvas, paint, 2.82f, 1.12f, 0.50f, 134f, frostLevel, threshold = 0.18f)
            drawIceCluster(canvas, paint, 2.15f, 0.25f, 0.40f, 98f, frostLevel, threshold = 0.32f)
            drawIceCluster(canvas, paint, 2.10f, -0.78f, 0.38f, 62f, frostLevel, threshold = 0.36f)
            // Sharp jutting Stasis-style needles
            drawIceCrystalSpike(canvas, paint, 3.68f, -0.05f, 0.54f, 0.10f, 88f, frostLevel, threshold = 0.26f)
            drawIceCrystalSpike(canvas, paint, 3.12f, 0.72f, 0.52f, 0.095f, 126f, frostLevel, threshold = 0.30f)
            drawIceCrystalSpike(canvas, paint, 2.95f, -0.95f, 0.45f, 0.09f, 48f, frostLevel, threshold = 0.34f)
            drawIceCrystalSpike(canvas, paint, 2.28f, 1.48f, 0.48f, 0.09f, 142f, frostLevel, threshold = 0.42f)
        } else {
            // Left wing: translucent glowing cyan ice glaze with frosted outer tip & a few crisp spikes
            canvas.withClip(upperWing) {
                paint.shader = null
                drawIceGlazePatch(this, paint, 2.35f, -0.58f, 1.50f, frostLevel, threshold = 0.0f)
                drawFrostRimePatch(this, paint, 3.35f, -0.34f, 0.72f, frostLevel, threshold = 0.14f)
                drawFrostRimePatch(this, paint, 1.95f, -1.35f, 0.65f, frostLevel, threshold = 0.26f)
            }
            canvas.withClip(lowerWing) {
                paint.shader = null
                drawIceGlazePatch(this, paint, 2.30f, 0.55f, 1.45f, frostLevel, threshold = 0.04f)
                drawFrostRimePatch(this, paint, 3.35f, 0.34f, 0.72f, frostLevel, threshold = 0.18f)
                drawFrostRimePatch(this, paint, 1.68f, 1.25f, 0.66f, frostLevel, threshold = 0.28f)
            }
            // Delicate edge hoarfrost near outer tip & bottom-left shoulder
            drawHoarfrostEdge(canvas, paint, 3.05f, -0.98f, 3.78f, -0.38f, 0.18f, 8, frostLevel, threshold = 0.18f)
            drawHoarfrostEdge(canvas, paint, 3.78f, 0.38f, 2.45f, 1.48f, 0.20f, 10, frostLevel, threshold = 0.20f)
            drawIceCluster(canvas, paint, 3.62f, 0.04f, 0.34f, 92f, frostLevel, threshold = 0.26f)
            drawIceCluster(canvas, paint, 2.35f, 1.46f, 0.32f, 138f, frostLevel, threshold = 0.36f)
            drawIceCrystalSpike(canvas, paint, 2.42f, 1.38f, 0.44f, 0.085f, 132f, frostLevel, threshold = 0.38f)
            drawIceCrystalSpike(canvas, paint, 3.66f, -0.18f, 0.36f, 0.075f, 78f, frostLevel, threshold = 0.46f)
        }
    }

    fun drawSphereCap(canvas: Canvas, paint: Paint, cap: Path, isTop: Boolean, frostLevel: Float) {
        val dir = if (isTop) -1f else 1f
        val baseAngle = if (isTop) -90f else 90f
        canvas.withClip(cap) {
            paint.shader = null
            drawIceGlazePatch(this, paint, -0.35f, dir * 1.95f, 1.05f, frostLevel, threshold = 0.0f)
            drawIceGlazePatch(this, paint, 0.40f, dir * 2.40f, 0.95f, frostLevel, threshold = 0.06f)
            drawFrostRimePatch(this, paint, 0.32f, dir * 2.75f, 0.85f, frostLevel, threshold = 0.08f)
            drawFrostRimePatch(this, paint, -0.22f, dir * 2.45f, 0.72f, frostLevel, threshold = 0.16f)
        }
        drawHoarfrostArc(canvas, paint, 3.04f, baseAngle - 16f, 32f, 0.28f, 12, frostLevel, threshold = 0.08f, outward = true)
        drawHoarfrostArc(canvas, paint, 1.26f, baseAngle - 15f, 30f, 0.18f, 7, frostLevel, threshold = 0.22f, outward = false)
        drawIceCluster(canvas, paint, 0.36f, dir * 2.86f, 0.40f, if (isTop) 12f else 166f, frostLevel, threshold = 0.16f)
        drawIceCluster(canvas, paint, -0.45f, dir * 2.52f, 0.32f, if (isTop) -22f else -152f, frostLevel, threshold = 0.28f)
        drawIceCrystalSpike(canvas, paint, 0.10f, dir * 3.02f, 0.46f, 0.09f, if (isTop) 6f else 174f, frostLevel, threshold = 0.24f)
        drawIceCrystalSpike(canvas, paint, 0.26f, dir * 1.28f, 0.40f, 0.08f, if (isTop) 192f else -14f, frostLevel, threshold = 0.26f)
    }

    fun drawSphereQuadrant(
        canvas: Canvas,
        paint: Paint,
        quadrant: Path,
        midAngleDeg: Float,
        index: Int,
        frostLevel: Float,
        sweepAngleDeg: Float = 64f,
    ) {
        val isRight = cos(Math.toRadians(midAngleDeg.toDouble())) > 0.0
        fun polar(angleOffset: Float, radius: Float): Pair<Float, Float> {
            val rad = Math.toRadians((midAngleDeg + angleOffset).toDouble())
            return (cos(rad) * radius).toFloat() to (sin(rad) * radius).toFloat()
        }
        canvas.withClip(quadrant) {
            paint.shader = null
            val (gx, gy) = polar(-6f, 2.20f)
            drawIceGlazePatch(this, paint, gx, gy, 1.25f, frostLevel, threshold = 0.0f)
            val (rx1, ry1) = polar(12f, 2.52f)
            drawFrostRimePatch(this, paint, rx1, ry1, 0.92f, frostLevel, threshold = if (isRight) 0.05f else 0.14f)
            val (rx2, ry2) = polar(-18f, 2.15f)
            drawFrostRimePatch(this, paint, rx2, ry2, 0.78f, frostLevel, threshold = if (isRight) 0.14f else 0.24f)
        }
        val outerSweep = sweepAngleDeg * 0.94f
        val innerSweep = sweepAngleDeg * 0.86f
        drawHoarfrostArc(
            canvas, paint, 2.96f, midAngleDeg - outerSweep * 0.5f, outerSweep,
            maxSpikeLen = if (isRight) 0.28f else 0.20f,
            count = if (isRight) 16 else 11,
            frostLevel = frostLevel,
            threshold = if (isRight) 0.08f else 0.16f,
            outward = true,
        )
        drawHoarfrostArc(
            canvas, paint, 1.56f, midAngleDeg - innerSweep * 0.5f, innerSweep,
            maxSpikeLen = 0.16f,
            count = 8,
            frostLevel = frostLevel,
            threshold = 0.24f,
            outward = false,
        )
        val (cx1, cy1) = polar(if (isRight) 10f else -14f, 2.84f)
        drawIceCluster(canvas, paint, cx1, cy1, if (isRight) 0.44f else 0.34f, midAngleDeg + 95f, frostLevel, threshold = if (isRight) 0.16f else 0.26f)
        if (isRight || index == 2) {
            val (sx, sy) = polar(-8f, 2.95f)
            drawIceCrystalSpike(canvas, paint, sx, sy, if (isRight) 0.48f else 0.38f, 0.088f, midAngleDeg + 84f, frostLevel, threshold = 0.28f)
        }
    }

    /**
     * Generic frost & ice encrustation for any shell segment [segmentPath] and optional outer
     * [edges] for hoarfrost needles and protruding ice spikes.
     */
    fun drawSegment(
        canvas: Canvas,
        paint: Paint,
        segmentPath: Path,
        frostLevel: Float,
        seed: Int,
        edges: List<ShellEdgeSegment> = emptyList(),
        heavyCrust: Boolean = false,
    ) {
        if (frostLevel <= 0.01f) return
        val bounds = RectF()
        segmentPath.computeBounds(bounds, true)
        if (bounds.isEmpty) return
        val span = maxOf(bounds.width(), bounds.height()).coerceAtLeast(0.5f)
        canvas.withClip(segmentPath) {
            paint.shader = null
            drawIceGlazePatch(
                this,
                paint,
                cx = bounds.centerX() + (ShellEffectUtils.surgeHash(seed, 1, 3) - 0.5f) * bounds.width() * 0.25f,
                cy = bounds.centerY() + (ShellEffectUtils.surgeHash(seed, 2, 5) - 0.5f) * bounds.height() * 0.25f,
                maxRadius = span * 0.78f,
                frostLevel = frostLevel,
                threshold = 0f,
            )
            val rimeCount = if (heavyCrust) 3 else 2
            for (i in 0 until rimeCount) {
                val rx = bounds.left + bounds.width() * (0.2f + 0.6f * ShellEffectUtils.surgeHash(seed, i, 17))
                val ry = bounds.top + bounds.height() * (0.2f + 0.6f * ShellEffectUtils.surgeHash(seed, i, 29))
                drawFrostRimePatch(
                    this,
                    paint,
                    cx = rx,
                    cy = ry,
                    maxRadius = span * (0.38f + 0.14f * ShellEffectUtils.surgeHash(seed, i, 41)),
                    frostLevel = frostLevel,
                    threshold = (0.05f + i * 0.08f).coerceAtMost(0.30f),
                )
            }
        }
        for ((idx, edge) in edges.withIndex()) {
            drawHoarfrostEdge(
                canvas,
                paint,
                edge.x1,
                edge.y1,
                edge.x2,
                edge.y2,
                edge.spikeLength * (if (heavyCrust) 1.12f else 0.85f),
                edge.needleCount,
                frostLevel,
                edge.threshold,
            )
            if (idx == 0 || (heavyCrust && idx == 1)) {
                val mx = (edge.x1 + edge.x2) * 0.5f
                val my = (edge.y1 + edge.y2) * 0.5f
                val dx = edge.x2 - edge.x1
                val dy = edge.y2 - edge.y1
                val normalAngleDeg = (kotlin.math.atan2(-dx.toDouble(), dy.toDouble()) * 180.0 / PI).toFloat()
                drawIceCluster(canvas, paint, mx, my, if (heavyCrust) 0.40f else 0.30f, normalAngleDeg, frostLevel, threshold = 0.20f)
                drawIceCrystalSpike(canvas, paint, mx, my, if (heavyCrust) 0.46f else 0.34f, 0.085f, normalAngleDeg, frostLevel, threshold = 0.28f)
            }
        }
    }

    fun drawEyeOverhang(canvas: Canvas, paint: Paint, frostLevel: Float) {
        val eyeClip = Path().apply { addCircle(0f, 0f, 1.06f, Path.Direction.CW) }

        // Translucent frosted glaze creeping inward across the outer edge of the eye glass
        canvas.withClip(eyeClip) {
            paint.shader = null
            drawIceGlazePatch(this, paint, 0.92f, -0.25f, 0.82f, frostLevel, threshold = 0.06f)
            drawIceGlazePatch(this, paint, 0.65f, 0.78f, 0.80f, frostLevel, threshold = 0.10f)
            drawIceGlazePatch(this, paint, -0.20f, -0.96f, 0.70f, frostLevel, threshold = 0.16f)
            drawFrostRimePatch(this, paint, 0.96f, 0.18f, 0.60f, frostLevel, threshold = 0.18f)
            drawFrostRimePatch(this, paint, 0.54f, -0.84f, 0.58f, frostLevel, threshold = 0.22f)
            drawFrostRimePatch(this, paint, -0.58f, 0.86f, 0.52f, frostLevel, threshold = 0.30f)

            // Delicate hairline frost fractures creeping over the outer glass rim
            val crackGrowth = ((frostLevel - 0.24f) / 0.76f).coerceIn(0f, 1f)
            if (crackGrowth > 0.02f) {
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.016f
                paint.color = Color.argb((185f * crackGrowth).toInt().coerceIn(0, 255), 0xe6, 0xfb, 0xff)
                val cracks = Path().apply {
                    moveTo(1.02f, -0.18f)
                    lineTo(1.02f - 0.34f * crackGrowth, -0.10f)
                    lineTo(1.02f - 0.50f * crackGrowth, -0.22f)
                    moveTo(0.84f, 0.56f)
                    lineTo(0.84f - 0.26f * crackGrowth, 0.56f - 0.18f * crackGrowth)
                    lineTo(0.84f - 0.42f * crackGrowth, 0.56f - 0.12f * crackGrowth)
                    moveTo(-0.34f, -0.98f)
                    lineTo(-0.24f, -0.98f + 0.30f * crackGrowth)
                    lineTo(-0.32f, -0.98f + 0.44f * crackGrowth)
                }
                drawPath(cracks, paint)
                paint.style = Paint.Style.FILL
            }
        }

        // Dense bristling hoarfrost needles encroaching inward over the eye lens rim
        val primaryRimGrowth = ((frostLevel - 0.08f) / 0.92f).coerceIn(0f, 1f)
        if (primaryRimGrowth > 0.02f) {
            drawInwardRimNeedles(
                canvas, paint, radius = 1.08f,
                startDeg = -62f, sweepDeg = 175f,
                maxSpikeLen = 0.34f, count = 24, growth = primaryRimGrowth,
            )
        }
        val secondaryRimGrowth = ((frostLevel - 0.22f) / 0.78f).coerceIn(0f, 1f)
        if (secondaryRimGrowth > 0.02f) {
            drawInwardRimNeedles(
                canvas, paint, radius = 1.07f,
                startDeg = 185f, sweepDeg = 115f,
                maxSpikeLen = 0.25f, count = 16, growth = secondaryRimGrowth,
            )
        }

        // Faceted ice shelves & crystal clusters overhanging the eye bezel (keeping center retina clear)
        drawIceCluster(canvas, paint, 0.98f, -0.38f, 0.38f, -112f, frostLevel, threshold = 0.14f)
        drawIceCluster(canvas, paint, 1.02f, 0.26f, 0.42f, -80f, frostLevel, threshold = 0.16f)
        drawIceCluster(canvas, paint, 0.66f, 0.88f, 0.38f, -38f, frostLevel, threshold = 0.20f)
        drawIceCluster(canvas, paint, 0.34f, -1.04f, 0.36f, -158f, frostLevel, threshold = 0.22f)
        drawIceCluster(canvas, paint, -0.44f, -1.00f, 0.32f, 156f, frostLevel, threshold = 0.30f)
        drawIceCluster(canvas, paint, -0.78f, 0.76f, 0.30f, 44f, frostLevel, threshold = 0.34f)

        // Hanging icicles & sharp needles reaching over the eye glass
        drawIceCrystalSpike(canvas, paint, 0.06f, -1.08f, 0.56f, 0.105f, 182f, frostLevel, threshold = 0.18f)
        drawIceCrystalSpike(canvas, paint, -0.46f, -0.96f, 0.46f, 0.09f, 158f, frostLevel, threshold = 0.28f)
        drawIceCrystalSpike(canvas, paint, 0.96f, -0.52f, 0.48f, 0.095f, -116f, frostLevel, threshold = 0.22f)
        drawIceCrystalSpike(canvas, paint, 1.04f, 0.14f, 0.52f, 0.10f, -84f, frostLevel, threshold = 0.24f)
        drawIceCrystalSpike(canvas, paint, 0.74f, 0.78f, 0.44f, 0.085f, -44f, frostLevel, threshold = 0.32f)
        drawIceCrystalSpike(canvas, paint, -0.84f, 0.64f, 0.38f, 0.08f, 52f, frostLevel, threshold = 0.40f)
    }

    fun drawParticles(canvas: Canvas, paint: Paint, particles: List<FrostParticle>) {
        paint.shader = null
        for (particle in particles) {
            val alpha = (particle.alpha * 255f).toInt().coerceIn(0, 255)
            if (particle.kind == FrostParticleKind.MIST) {
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    particle.x, particle.y, particle.size,
                    intArrayOf(
                        Color.argb(alpha, 0xd8, 0xf7, 0xff),
                        Color.argb(0, 0xd8, 0xf7, 0xff),
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(particle.x, particle.y, particle.size, paint)
                paint.shader = null
            } else {
                val baseColor = when (particle.variant) {
                    0 -> 0xffeefcff.toInt()
                    1 -> 0xff94e2ff.toInt()
                    else -> 0xff4ec0f0.toInt()
                }
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(
                    alpha,
                    Color.red(baseColor),
                    Color.green(baseColor),
                    Color.blue(baseColor)
                )
                canvas.withSave {
                    translate(particle.x, particle.y)
                    rotate(particle.rotation)
                    val s = particle.size
                    val shard = ShellEffectUtils.polygon(
                        0f, -s * 1.1f,
                        s * 0.55f, -s * 0.15f,
                        s * 0.25f, s * 0.9f,
                        -s * 0.5f, s * 0.3f,
                    )
                    drawPath(shard, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 0.012f
                    paint.color = Color.argb(alpha, 0xff, 0xff, 0xff)
                    drawPath(shard, paint)
                }
            }
        }
        paint.shader = null
    }

    private fun drawIceGlazePatch(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        maxRadius: Float,
        frostLevel: Float,
        threshold: Float,
    ) {
        val growth = ((frostLevel - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        if (growth <= 0.01f) return
        val r = maxRadius * (0.35f + 0.65f * growth)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(
                Color.argb((175f * growth).toInt().coerceIn(0, 255), 0x86, 0xee, 0xff),
                Color.argb((125f * growth).toInt().coerceIn(0, 255), 0x3b, 0xb8, 0xe8),
                Color.argb(0, 0x3b, 0xb8, 0xe8),
            ),
            floatArrayOf(0.10f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
    }

    private fun drawFrostRimePatch(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        maxRadius: Float,
        frostLevel: Float,
        threshold: Float,
    ) {
        val growth = ((frostLevel - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        if (growth <= 0.01f) return
        val r = maxRadius * (0.3f + 0.7f * growth)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(
                Color.argb((215f * growth).toInt().coerceIn(0, 255), 0xf2, 0xfc, 0xff),
                Color.argb((140f * growth).toInt().coerceIn(0, 255), 0x99, 0xe5, 0xff),
                Color.argb(0, 0x99, 0xe5, 0xff),
            ),
            floatArrayOf(0.15f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
    }

    private fun drawHoarfrostEdge(
        canvas: Canvas,
        paint: Paint,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        maxSpikeLen: Float,
        count: Int,
        frostLevel: Float,
        threshold: Float,
    ) {
        val growth = ((frostLevel - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        if (growth <= 0.02f || count <= 0) return

        val dx = x2 - x1
        val dy = y2 - y1
        val len = hypot(dx, dy)
        if (len <= 0.001f) return
        // Outward normal assuming clockwise edge traversal
        val nx = dy / len
        val ny = -dx / len

        val rimePath = Path()
        val highlightPath = Path()
        for (i in 0 until count) {
            val t = (i + 0.5f) / count
            val bx = x1 + dx * t
            val by = y1 + dy * t
            // Deterministic varied spike height & slight fan tilt
            val hash = sin((i * 19.73 + x1 * 7.1 + y1 * 11.3)).toFloat()
            val spike = maxSpikeLen * growth * (0.45f + 0.55f * abs(hash))
            val halfBase = (len / count) * (0.58f + 0.25f * growth)
            val tx = (dx / len) * halfBase
            val ty = (dy / len) * halfBase
            val tilt = hash * 0.35f * spike
            val tipX = bx + nx * spike + (dx / len) * tilt
            val tipY = by + ny * spike + (dy / len) * tilt

            rimePath.moveTo(bx - tx - nx * 0.03f, by - ty - ny * 0.03f)
            rimePath.lineTo(tipX, tipY)
            rimePath.lineTo(bx + tx - nx * 0.03f, by + ty - ny * 0.03f)
            rimePath.close()

            if (i % 2 == 0) {
                highlightPath.moveTo(bx - tx * 0.45f, by - ty * 0.45f)
                highlightPath.lineTo(bx + nx * spike * 1.15f + (dx / len) * tilt, by + ny * spike * 1.15f + (dy / len) * tilt)
                highlightPath.lineTo(bx + tx * 0.35f, by + ty * 0.35f)
                highlightPath.close()
            }
        }
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.argb((195f * growth).toInt().coerceIn(0, 255), 0xb4, 0xec, 0xff)
        canvas.drawPath(rimePath, paint)
        paint.color = Color.argb((220f * growth).toInt().coerceIn(0, 255), 0xf4, 0xfc, 0xff)
        canvas.drawPath(highlightPath, paint)
    }

    private fun drawHoarfrostArc(
        canvas: Canvas,
        paint: Paint,
        radius: Float,
        startDeg: Float,
        sweepDeg: Float,
        maxSpikeLen: Float,
        count: Int,
        frostLevel: Float,
        threshold: Float,
        outward: Boolean,
    ) {
        val growth = ((frostLevel - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        if (growth <= 0.02f || count <= 0) return

        val dirSign = if (outward) 1f else -1f
        val rimePath = Path()
        val highlightPath = Path()
        val arcLen = radius * Math.toRadians(sweepDeg.toDouble()).toFloat()
        for (i in 0 until count) {
            val t = (i + 0.5f) / count
            val deg = startDeg + sweepDeg * t
            val rad = Math.toRadians(deg.toDouble())
            val nx = cos(rad).toFloat() * dirSign
            val ny = sin(rad).toFloat() * dirSign
            val txDir = -sin(rad).toFloat()
            val tyDir = cos(rad).toFloat()
            val bx = cos(rad).toFloat() * radius
            val by = sin(rad).toFloat() * radius

            val hash = sin((i * 17.31 + startDeg * 0.41)).toFloat()
            val spike = maxSpikeLen * growth * (0.45f + 0.55f * abs(hash))
            val halfBase = (arcLen / count) * (0.58f + 0.25f * growth)
            val tx = txDir * halfBase
            val ty = tyDir * halfBase
            val tilt = hash * 0.32f * spike
            val tipX = bx + nx * spike + txDir * tilt
            val tipY = by + ny * spike + tyDir * tilt

            rimePath.moveTo(bx - tx - nx * 0.025f, by - ty - ny * 0.025f)
            rimePath.lineTo(tipX, tipY)
            rimePath.lineTo(bx + tx - nx * 0.025f, by + ty - ny * 0.025f)
            rimePath.close()

            if (i % 2 == 0) {
                highlightPath.moveTo(bx - tx * 0.45f, by - ty * 0.45f)
                highlightPath.lineTo(bx + nx * spike * 1.15f + txDir * tilt, by + ny * spike * 1.15f + tyDir * tilt)
                highlightPath.lineTo(bx + tx * 0.35f, by + ty * 0.35f)
                highlightPath.close()
            }
        }
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.argb((195f * growth).toInt().coerceIn(0, 255), 0xb4, 0xec, 0xff)
        canvas.drawPath(rimePath, paint)
        paint.color = Color.argb((220f * growth).toInt().coerceIn(0, 255), 0xf4, 0xfc, 0xff)
        canvas.drawPath(highlightPath, paint)
    }

    private fun drawInwardRimNeedles(
        canvas: Canvas,
        paint: Paint,
        radius: Float,
        startDeg: Float,
        sweepDeg: Float,
        maxSpikeLen: Float,
        count: Int,
        growth: Float,
    ) {
        val basePath = Path()
        val tipPath = Path()
        val effectiveCount = (count * (0.25f + 0.75f * growth)).toInt().coerceAtLeast(3)
        for (i in 0 until effectiveCount) {
            val angleDeg = startDeg + sweepDeg * (i + 0.5f) / count
            val rad = Math.toRadians(angleDeg.toDouble())
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            val hash = sin(i * 17.3 + startDeg * 0.3).toFloat()
            val spike = maxSpikeLen * growth * (0.42f + 0.58f * abs(hash))
            val bx = radius * c
            val by = radius * s
            val halfW = 0.055f + 0.025f * growth
            val tx = -s * halfW
            val ty = c * halfW
            val tipX = bx - c * spike + (-s) * hash * 0.06f
            val tipY = by - s * spike + c * hash * 0.06f

            basePath.moveTo(bx - tx + c * 0.04f, by - ty + s * 0.04f)
            basePath.lineTo(tipX, tipY)
            basePath.lineTo(bx + tx + c * 0.04f, by + ty + s * 0.04f)
            basePath.close()

            if (i % 2 == 0) {
                tipPath.moveTo(bx - tx * 0.45f, by - ty * 0.45f)
                tipPath.lineTo(bx - c * spike * 1.15f + (-s) * hash * 0.06f, by - s * spike * 1.15f + c * hash * 0.06f)
                tipPath.lineTo(bx + tx * 0.4f, by + ty * 0.4f)
                tipPath.close()
            }
        }
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.argb((195f * growth).toInt().coerceIn(0, 255), 0x9c, 0xe5, 0xff)
        canvas.drawPath(basePath, paint)
        paint.color = Color.argb((225f * growth).toInt().coerceIn(0, 255), 0xf4, 0xfd, 0xff)
        canvas.drawPath(tipPath, paint)
    }

    private fun drawCoreRimFrostNeedles(
        canvas: Canvas,
        paint: Paint,
        radius: Float,
        growth: Float,
    ) {
        if (growth <= 0.02f) return
        drawInwardRimNeedles(
            canvas, paint, radius = radius,
            startDeg = -38f, sweepDeg = 108f,
            maxSpikeLen = 0.14f, count = 14, growth = growth,
        )
    }

    private fun drawIceCluster(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        maxSize: Float,
        angleDeg: Float,
        frostLevel: Float,
        threshold: Float,
    ) {
        val growth = ((frostLevel - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        if (growth <= 0.02f) return
        val s = maxSize * (0.28f + 0.72f * growth)
        val alpha = (232f * growth).toInt().coerceIn(0, 255)
        canvas.withSave {
            translate(cx, cy)
            rotate(angleDeg)
            // Secondary flanking prism on the left
            drawFacetedIcePrism(this, paint, -s * 0.34f, s * 0.14f, s * 0.62f, -24f, alpha, growth)
            // Secondary flanking prism on the right
            drawFacetedIcePrism(this, paint, s * 0.32f, s * 0.18f, s * 0.56f, 28f, alpha, growth)
            // Primary central crystal spire
            drawFacetedIcePrism(this, paint, 0f, -s * 0.06f, s, 0f, alpha, growth)
        }
    }

    private fun drawFacetedIcePrism(
        canvas: Canvas,
        paint: Paint,
        ox: Float,
        oy: Float,
        s: Float,
        rotDeg: Float,
        alpha: Int,
        growth: Float,
    ) {
        canvas.withSave {
            translate(ox, oy)
            rotate(rotDeg)
            val crystal = ShellEffectUtils.polygon(
                0f, -s * 1.22f,
                s * 0.48f, -s * 0.30f,
                s * 0.34f, s * 0.62f,
                -s * 0.36f, s * 0.58f,
                -s * 0.52f, -s * 0.24f,
            )
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = LinearGradient(
                -s * 0.45f, -s, s * 0.45f, s * 0.65f,
                Color.argb(alpha, 0xf2, 0xfd, 0xff),
                Color.argb((alpha * 0.92f).toInt(), 0x4b, 0xbc, 0xeb),
                Shader.TileMode.CLAMP
            )
            drawPath(crystal, paint)
            paint.shader = null

            // Shadowed right bevel
            paint.color = Color.argb((135f * growth).toInt().coerceIn(0, 255), 0x2d, 0x89, 0xbd)
            drawPath(ShellEffectUtils.polygon(0f, -s * 1.22f, s * 0.48f, -s * 0.30f, s * 0.34f, s * 0.62f, 0f, s * 0.22f), paint)

            // Crisp bright specular left/top facet
            paint.color = Color.argb((175f * growth).toInt().coerceIn(0, 255), 0xff, 0xff, 0xff)
            drawPath(ShellEffectUtils.polygon(0f, -s * 1.18f, -s * 0.48f, -s * 0.24f, -s * 0.04f, s * 0.14f), paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.013f
            paint.color = Color.argb((225f * growth).toInt().coerceIn(0, 255), 0xe8, 0xfc, 0xff)
            drawPath(crystal, paint)
        }
    }

    private fun drawIceCrystalSpike(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        maxLength: Float,
        maxHalfWidth: Float,
        angleDeg: Float,
        frostLevel: Float,
        threshold: Float,
    ) {
        val growth = ((frostLevel - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        if (growth <= 0.02f) return
        val l = maxLength * (0.3f + 0.7f * growth)
        val w = maxHalfWidth * (0.4f + 0.6f * growth)
        val alpha = (230f * growth).toInt().coerceIn(0, 255)
        canvas.withSave {
            translate(cx, cy)
            rotate(angleDeg)
            val spike = ShellEffectUtils.polygon(
                0f, -l,
                w, 0f,
                0f, l * 0.25f,
                -w, 0f,
            )
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = LinearGradient(
                -w, -l, w, 0f,
                Color.argb(alpha, 0xff, 0xff, 0xff),
                Color.argb(alpha, 0x6c, 0xd8, 0xfc),
                Shader.TileMode.CLAMP
            )
            drawPath(spike, paint)
            paint.shader = null
            paint.color = Color.argb((170f * growth).toInt().coerceIn(0, 255), 0xff, 0xff, 0xff)
            drawPath(ShellEffectUtils.polygon(0f, -l, 0f, l * 0.22f, -w * 0.9f, 0f), paint)
        }
    }
}
