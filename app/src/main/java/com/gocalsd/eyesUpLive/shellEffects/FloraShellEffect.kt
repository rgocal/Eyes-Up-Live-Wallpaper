package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import com.gocalsd.eyesUpLive.retina.FloraParticle
import com.gocalsd.eyesUpLive.retina.FloraParticleKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders organic moss patches, animated growing vines, swaying leaves, blossoms, and floating
 * petals/pollen across Classic and Orbital Sphere Ghost shells.
 *
 * ### Internal Mechanics & Communication
 * - Uses `PathMeasure` inside [drawGrowingVine] to progressively unfurl clipped vine tendrils with
 *   buds and leaves along each panel/cap/quadrant as `floraLevel` matures, swaying with `shimmer`
 *   and `floraFlare`.
 * - Triggered by [com.gocalsd.eyesUpLive.shell.ClassicGhostShell] and
 *   [com.gocalsd.eyesUpLive.shell.SphereGhostShell] using `floraLevel`, `floraFlare`, and
 *   `FloraParticle` pools from [com.gocalsd.eyesUpLive.retina.EyeMotion].
 */
class FloraShellEffect {
    fun drawAura(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val pulse = 0.5f + 0.5f * sin(shimmer * 2.0 * PI).toFloat()
        val alpha = ((32f + 12f * pulse + 46f * floraFlare) * floraLevel).toInt().coerceIn(0, 255)
        val auraRadius = 3.45f + 0.55f * floraFlare
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, 0f, auraRadius,
            intArrayOf(
                Color.argb(alpha, 0x62, 0xc8, 0x5c),
                Color.argb((alpha * 0.45f).toInt(), 0x26, 0x6b, 0x2c),
                Color.argb(0, 0x16, 0x3a, 0x1a),
            ),
            floatArrayOf(0.25f, 0.65f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, auraRadius, paint)
        paint.shader = null
    }

    fun drawCore(
        canvas: Canvas,
        paint: Paint,
        coreRadius: Float,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val sway = sin(shimmer * 2.0 * PI).toFloat() * (0.02f + 0.055f * floraFlare)
        val coreClip = Path().apply { addCircle(0f, 0f, coreRadius * 0.99f, Path.Direction.CW) }
        canvas.withClip(coreClip) {
            drawMossPatch(this, paint, -0.95f, 0.78f, 0.68f, floraLevel, seed = 13)
            drawMossPatch(this, paint, 0.88f, -0.82f, 0.56f, floraLevel, seed = 29)
            drawMossPatch(this, paint, -0.35f, -1.22f, 0.48f, floraLevel, seed = 41)

            val coreVine = Path().apply {
                moveTo(-1.38f, 0.42f)
                cubicTo(-1.26f, 0.95f, -0.78f, 1.32f, -0.15f + sway * 0.4f, 1.34f)
            }
            val vineGrowth = ((floraLevel - 0.14f) / 0.55f).coerceIn(0f, 1f)
            if (vineGrowth > 0.02f) {
                drawGrowingVine(this, paint, coreVine, vineGrowth, strokeWidth = 0.045f)
            }
        }
        drawFloraLeaf(canvas, paint, -1.16f, 0.88f, angleDeg = 212f + sway * 35f, size = 0.22f, growth = (floraLevel - 0.26f) / 0.35f)
        drawFloraLeaf(canvas, paint, -0.74f, 1.24f, angleDeg = 138f - sway * 30f, size = 0.19f, growth = (floraLevel - 0.34f) / 0.35f)
        drawFloraBlossom(canvas, paint, -1.04f, 1.04f, scale = 0.18f, rotationDeg = 18f + sway * 25f, growth = (floraLevel - 0.54f) / 0.35f, flare = floraFlare, variant = 0)
    }

    fun drawPlate(
        canvas: Canvas,
        paint: Paint,
        plate: Path,
        isTop: Boolean,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val dir = if (isTop) -1f else 1f
        val seedBase = if (isTop) 101 else 211
        val sway = sin(shimmer * 2.0 * PI + (if (isTop) 0.4 else 2.1)).toFloat() * (0.025f + 0.075f * floraFlare)

        // 1. Lush mossy creeping patina inside plate bounds
        canvas.withClip(plate) {
            drawMossPatch(this, paint, -0.76f, dir * 1.26f, 0.72f, floraLevel, seed = seedBase + 3)
            drawMossPatch(this, paint, 0.82f, dir * 1.32f, 0.64f, floraLevel, seed = seedBase + 11)
            drawMossPatch(this, paint, if (isTop) 0.25f else -0.30f, dir * 2.28f, 0.68f, (floraLevel - 0.08f) * 1.1f, seed = seedBase + 19)
            drawMossPatch(this, paint, 0f, dir * 3.12f, 0.52f, (floraLevel - 0.18f) * 1.2f, seed = seedBase + 27)
        }

        // 2. Winding organic vines snaking from bezel & edges across the plate
        val leftVine = Path().apply {
            moveTo(-0.92f, dir * 1.08f)
            cubicTo(-1.42f, dir * 1.65f, -1.10f, dir * 2.38f, -0.44f + sway * 0.5f, dir * 3.22f)
            cubicTo(-0.26f + sway * 0.6f, dir * 3.44f, 0.06f + sway * 0.8f, dir * 3.36f, 0.12f + sway, dir * 3.14f)
        }
        val rightVine = Path().apply {
            moveTo(0.84f, dir * 1.14f)
            cubicTo(1.38f, dir * 1.68f, 1.05f, dir * 2.22f, 0.54f - sway * 0.45f, dir * 2.84f)
            cubicTo(0.32f - sway * 0.6f, dir * 3.06f, 0.16f - sway * 0.7f, dir * 2.94f, 0.24f - sway * 0.8f, dir * 2.74f)
        }
        val centerShoot = Path().apply {
            moveTo(0f, dir * 1.32f)
            cubicTo(-0.34f, dir * 1.68f, 0.36f, dir * 2.08f, 0.12f + sway * 0.6f, dir * 2.54f)
        }

        val primaryGrowth = ((floraLevel - 0.10f) / 0.55f).coerceIn(0f, 1f)
        val secondaryGrowth = ((floraLevel - 0.20f) / 0.55f).coerceIn(0f, 1f)
        val shootGrowth = ((floraLevel - 0.28f) / 0.52f).coerceIn(0f, 1f)

        if (primaryGrowth > 0.02f) drawGrowingVine(canvas, paint, leftVine, primaryGrowth, strokeWidth = 0.052f)
        if (secondaryGrowth > 0.02f) drawGrowingVine(canvas, paint, rightVine, secondaryGrowth, strokeWidth = 0.046f)
        if (shootGrowth > 0.02f) drawGrowingVine(canvas, paint, centerShoot, shootGrowth, strokeWidth = 0.036f)

        // 3. Paired botanical leaves along the vines
        val leafSway = sway * 380f
        drawFloraLeaf(canvas, paint, -1.16f, dir * 1.56f, angleDeg = if (isTop) 215f else 145f + leafSway, size = 0.26f, growth = (floraLevel - 0.22f) / 0.32f)
        drawFloraLeaf(canvas, paint, -0.96f, dir * 2.02f, angleDeg = if (isTop) -35f else 35f - leafSway, size = 0.24f, growth = (floraLevel - 0.30f) / 0.32f)
        drawFloraLeaf(canvas, paint, -0.78f, dir * 2.66f, angleDeg = if (isTop) 205f else 155f + leafSway, size = 0.23f, growth = (floraLevel - 0.38f) / 0.32f)
        drawFloraLeaf(canvas, paint, 1.12f, dir * 1.62f, angleDeg = if (isTop) -32f else 32f - leafSway, size = 0.25f, growth = (floraLevel - 0.32f) / 0.32f)
        drawFloraLeaf(canvas, paint, 0.88f, dir * 2.28f, angleDeg = if (isTop) 195f else 165f + leafSway, size = 0.22f, growth = (floraLevel - 0.42f) / 0.32f)
        drawFloraLeaf(canvas, paint, 0.22f, dir * 2.12f, angleDeg = if (isTop) -50f else 50f - leafSway, size = 0.20f, growth = (floraLevel - 0.48f) / 0.32f)
        drawFloraLeaf(canvas, paint, -0.26f, dir * 3.12f, angleDeg = if (isTop) -115f else 115f + leafSway, size = 0.21f, growth = (floraLevel - 0.56f) / 0.32f)

        // 4. Flower buds & multi-petal blossoms blooming at vine nodes
        drawFloraBlossom(canvas, paint, -1.04f, dir * 1.88f, scale = 0.24f, rotationDeg = 14f + leafSway * 0.4f, growth = (floraLevel - 0.44f) / 0.38f, flare = floraFlare, variant = if (isTop) 0 else 1)
        drawFloraBlossom(canvas, paint, 0.92f, dir * 1.98f, scale = 0.21f, rotationDeg = 42f - leafSway * 0.4f, growth = (floraLevel - 0.52f) / 0.38f, flare = floraFlare, variant = if (isTop) 2 else 0)
        drawFloraBlossom(canvas, paint, -0.34f, dir * 3.06f, scale = 0.23f, rotationDeg = -18f + leafSway * 0.5f, growth = (floraLevel - 0.62f) / 0.35f, flare = floraFlare, variant = if (isTop) 1 else 2)
        drawFloraBlossom(canvas, paint, 0.16f, dir * 2.46f, scale = 0.17f, rotationDeg = 28f, growth = (floraLevel - 0.70f) / 0.30f, flare = floraFlare, variant = 0)
    }

    fun drawWing(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        upperWing: Path,
        lowerWing: Path,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val seedBase = if (side > 0f) 401 else 509
        val sway = sin(shimmer * 2.0 * PI + side * 1.3).toFloat() * (0.025f + 0.075f * floraFlare)
        val combinedWings = Path().apply {
            addPath(upperWing)
            addPath(lowerWing)
        }

        // 1. Moss tufts along collar & rib crevices
        canvas.withClip(combinedWings) {
            drawMossPatch(this, paint, 1.24f, -0.68f, 0.62f, floraLevel, seed = seedBase + 5)
            drawMossPatch(this, paint, 1.30f, 0.64f, 0.58f, floraLevel, seed = seedBase + 13)
            drawMossPatch(this, paint, 2.55f, -0.45f, 0.56f, (floraLevel - 0.14f) * 1.15f, seed = seedBase + 23)
            drawMossPatch(this, paint, 2.38f, 0.52f, 0.50f, (floraLevel - 0.22f) * 1.2f, seed = seedBase + 31)
        }

        // 2. Curling vines along upper & lower wings
        val upperVine = Path().apply {
            moveTo(1.10f, -0.92f)
            cubicTo(1.68f, -1.42f, 2.48f, -1.12f, 3.22f, -0.58f + sway * 0.6f)
            cubicTo(3.52f, -0.38f + sway * 0.8f, 3.58f, -0.18f + sway, 3.36f, -0.16f + sway)
        }
        val lowerVine = Path().apply {
            moveTo(1.14f, 0.86f)
            cubicTo(1.75f, 1.36f, 2.36f, 0.96f, 2.98f, 0.48f - sway * 0.5f)
            cubicTo(3.26f, 0.28f - sway * 0.7f, 3.16f, 0.12f - sway * 0.8f, 2.95f, 0.20f - sway * 0.8f)
        }

        val upperGrowth = ((floraLevel - 0.12f) / 0.55f).coerceIn(0f, 1f)
        val lowerGrowth = ((floraLevel - 0.22f) / 0.55f).coerceIn(0f, 1f)
        if (upperGrowth > 0.02f) drawGrowingVine(canvas, paint, upperVine, upperGrowth, strokeWidth = 0.048f)
        if (lowerGrowth > 0.02f) drawGrowingVine(canvas, paint, lowerVine, lowerGrowth, strokeWidth = 0.044f)

        // 3. Leaves along wing stems
        val leafSway = sway * 360f
        drawFloraLeaf(canvas, paint, 1.56f, -1.18f, angleDeg = -62f + leafSway, size = 0.24f, growth = (floraLevel - 0.24f) / 0.32f)
        drawFloraLeaf(canvas, paint, 2.18f, -1.16f, angleDeg = 22f - leafSway, size = 0.25f, growth = (floraLevel - 0.34f) / 0.32f)
        drawFloraLeaf(canvas, paint, 2.86f, -0.78f, angleDeg = -48f + leafSway, size = 0.22f, growth = (floraLevel - 0.44f) / 0.32f)
        drawFloraLeaf(canvas, paint, 1.66f, 1.12f, angleDeg = 58f - leafSway, size = 0.23f, growth = (floraLevel - 0.32f) / 0.32f)
        drawFloraLeaf(canvas, paint, 2.42f, 0.86f, angleDeg = -28f + leafSway, size = 0.21f, growth = (floraLevel - 0.46f) / 0.32f)

        // 4. Wing blossoms
        val variantOffset = if (side > 0f) 0 else 1
        drawFloraBlossom(canvas, paint, 1.88f, -1.24f, scale = 0.22f, rotationDeg = 12f + leafSway * 0.4f, growth = (floraLevel - 0.46f) / 0.38f, flare = floraFlare, variant = (0 + variantOffset) % 3)
        drawFloraBlossom(canvas, paint, 2.98f, -0.62f, scale = 0.19f, rotationDeg = 35f - leafSway * 0.4f, growth = (floraLevel - 0.60f) / 0.35f, flare = floraFlare, variant = (2 + variantOffset) % 3)
        drawFloraBlossom(canvas, paint, 2.14f, 1.04f, scale = 0.20f, rotationDeg = -22f + leafSway * 0.4f, growth = (floraLevel - 0.54f) / 0.38f, flare = floraFlare, variant = (1 + variantOffset) % 3)
    }

    fun drawSphereCap(
        canvas: Canvas,
        paint: Paint,
        cap: Path,
        isTop: Boolean,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val dir = if (isTop) -1f else 1f
        val seedBase = if (isTop) 613 else 719
        val sway = sin(shimmer * 2.0 * PI + (if (isTop) 0.4 else 2.1)).toFloat() * (0.025f + 0.075f * floraFlare)

        canvas.withClip(cap) {
            drawMossPatch(this, paint, -0.30f, dir * 1.65f, 0.56f, floraLevel, seed = seedBase + 3)
            drawMossPatch(this, paint, 0.32f, dir * 2.18f, 0.54f, (floraLevel - 0.08f) * 1.1f, seed = seedBase + 11)
            drawMossPatch(this, paint, -0.08f, dir * 2.75f, 0.48f, (floraLevel - 0.18f) * 1.2f, seed = seedBase + 19)
        }

        val capVine = Path().apply {
            moveTo(-0.34f, dir * 1.32f)
            cubicTo(-0.66f, dir * 1.88f, 0.58f, dir * 2.26f, 0.14f + sway, dir * 2.86f)
        }
        val primaryGrowth = ((floraLevel - 0.10f) / 0.55f).coerceIn(0f, 1f)
        if (primaryGrowth > 0.02f) {
            drawGrowingVine(canvas, paint, capVine, primaryGrowth, strokeWidth = 0.048f)
        }

        val leafSway = sway * 360f
        drawFloraLeaf(canvas, paint, -0.44f, dir * 1.76f, angleDeg = if (isTop) 210f else 150f + leafSway, size = 0.22f, growth = (floraLevel - 0.24f) / 0.32f)
        drawFloraLeaf(canvas, paint, 0.36f, dir * 2.24f, angleDeg = if (isTop) -28f else 28f - leafSway, size = 0.21f, growth = (floraLevel - 0.34f) / 0.32f)
        drawFloraLeaf(canvas, paint, -0.18f, dir * 2.66f, angleDeg = if (isTop) 195f else 165f + leafSway, size = 0.20f, growth = (floraLevel - 0.44f) / 0.32f)

        drawFloraBlossom(canvas, paint, 0.18f, dir * 2.78f, scale = 0.21f, rotationDeg = 16f + leafSway * 0.4f, growth = (floraLevel - 0.50f) / 0.36f, flare = floraFlare, variant = if (isTop) 0 else 2)
        drawFloraBlossom(canvas, paint, -0.32f, dir * 1.98f, scale = 0.18f, rotationDeg = -22f - leafSway * 0.4f, growth = (floraLevel - 0.62f) / 0.34f, flare = floraFlare, variant = if (isTop) 1 else 0)
    }

    fun drawSphereQuadrant(
        canvas: Canvas,
        paint: Paint,
        quadrant: Path,
        midAngleDeg: Float,
        index: Int,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val seedBase = 811 + index * 37
        val sway = sin(shimmer * 2.0 * PI + index * 1.15).toFloat() * (0.025f + 0.075f * floraFlare)
        fun polar(angleOffset: Float, radius: Float): Pair<Float, Float> {
            val rad = Math.toRadians((midAngleDeg + angleOffset).toDouble())
            return (kotlin.math.cos(rad) * radius).toFloat() to (kotlin.math.sin(rad) * radius).toFloat()
        }

        canvas.withClip(quadrant) {
            val (mx1, my1) = polar(-14f, 1.88f)
            val (mx2, my2) = polar(14f, 2.38f)
            val (mx3, my3) = polar(0f, 2.74f)
            drawMossPatch(this, paint, mx1, my1, 0.56f, floraLevel, seed = seedBase + 5)
            drawMossPatch(this, paint, mx2, my2, 0.52f, (floraLevel - 0.12f) * 1.15f, seed = seedBase + 13)
            drawMossPatch(this, paint, mx3, my3, 0.46f, (floraLevel - 0.22f) * 1.2f, seed = seedBase + 23)
        }

        val (sx, sy) = polar(-24f, 1.66f)
        val (c1x, c1y) = polar(-10f, 2.52f)
        val (c2x, c2y) = polar(12f, 2.02f)
        val (ex, ey) = polar(24f, 2.68f)
        val orbitalVine = Path().apply {
            moveTo(sx, sy)
            cubicTo(c1x, c1y, c2x, c2y, ex + sway * 0.5f, ey + sway * 0.5f)
        }
        val growth = ((floraLevel - 0.12f) / 0.55f).coerceIn(0f, 1f)
        if (growth > 0.02f) {
            drawGrowingVine(canvas, paint, orbitalVine, growth, strokeWidth = 0.048f)
        }

        val leafSway = sway * 360f
        val (lx1, ly1) = polar(-14f, 2.12f)
        val (lx2, ly2) = polar(4f, 2.42f)
        val (lx3, ly3) = polar(18f, 2.24f)
        drawFloraLeaf(canvas, paint, lx1, ly1, angleDeg = midAngleDeg - 48f + leafSway, size = 0.23f, growth = (floraLevel - 0.24f) / 0.32f)
        drawFloraLeaf(canvas, paint, lx2, ly2, angleDeg = midAngleDeg + 36f - leafSway, size = 0.22f, growth = (floraLevel - 0.36f) / 0.32f)
        drawFloraLeaf(canvas, paint, lx3, ly3, angleDeg = midAngleDeg - 22f + leafSway, size = 0.20f, growth = (floraLevel - 0.48f) / 0.32f)

        val (bx1, by1) = polar(-4f, 2.28f)
        val (bx2, by2) = polar(20f, 2.62f)
        drawFloraBlossom(canvas, paint, bx1, by1, scale = 0.21f, rotationDeg = midAngleDeg + leafSway * 0.4f, growth = (floraLevel - 0.46f) / 0.38f, flare = floraFlare, variant = index % 3)
        drawFloraBlossom(canvas, paint, bx2, by2, scale = 0.18f, rotationDeg = midAngleDeg + 32f - leafSway * 0.4f, growth = (floraLevel - 0.58f) / 0.35f, flare = floraFlare, variant = (index + 2) % 3)
    }

    /**
     * Generic botanical growth (moss tufts, winding vine, leaves, and blossoms) adapted to any
     * shell segment [segmentPath]. Optionally accepts a custom [vinePath]; otherwise synthesizes a
     * winding S-curve across the segment bounds.
     */
    fun drawSegment(
        canvas: Canvas,
        paint: Paint,
        segmentPath: Path,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
        seed: Int,
        vinePath: Path? = null,
    ) {
        if (floraLevel <= 0.01f) return
        val bounds = android.graphics.RectF()
        segmentPath.computeBounds(bounds, true)
        if (bounds.isEmpty) return

        val sway = sin(shimmer * 2.0 * PI + seed * 0.41).toFloat() * (0.025f + 0.075f * floraFlare)
        val span = maxOf(bounds.width(), bounds.height()).coerceAtLeast(0.5f)
        canvas.withClip(segmentPath) {
            for (i in 0 until 3) {
                val mx = bounds.left + bounds.width() * (0.2f + 0.6f * ShellEffectUtils.surgeHash(seed, i, 7))
                val my = bounds.top + bounds.height() * (0.2f + 0.6f * ShellEffectUtils.surgeHash(seed, i, 19))
                drawMossPatch(
                    this,
                    paint,
                    mx,
                    my,
                    maxRadius = span * 0.34f,
                    level = (floraLevel - i * 0.08f) * 1.1f,
                    seed = seed + i * 13,
                )
            }
        }

        val resolvedVine = vinePath ?: Path().apply {
            val sx = bounds.left + bounds.width() * 0.22f
            val sy = bounds.top + bounds.height() * 0.22f
            val ex = bounds.left + bounds.width() * 0.78f + sway * 0.5f
            val ey = bounds.top + bounds.height() * 0.78f + sway * 0.5f
            moveTo(sx, sy)
            cubicTo(
                bounds.left + bounds.width() * 0.78f,
                bounds.top + bounds.height() * 0.28f,
                bounds.left + bounds.width() * 0.22f,
                bounds.top + bounds.height() * 0.72f,
                ex,
                ey,
            )
        }
        val vineGrowth = ((floraLevel - 0.12f) / 0.55f).coerceIn(0f, 1f)
        if (vineGrowth > 0.02f) {
            drawGrowingVine(canvas, paint, resolvedVine, vineGrowth, strokeWidth = 0.046f)
        }

        val pm = PathMeasure(resolvedVine, false)
        val totalLen = pm.length
        if (totalLen > 0.05f) {
            val pos = FloatArray(2)
            val tan = FloatArray(2)
            val leafSway = sway * 340f
            for ((idx, frac) in floatArrayOf(0.28f, 0.55f, 0.80f).withIndex()) {
                pm.getPosTan(totalLen * frac, pos, tan)
                val baseAngle = (kotlin.math.atan2(tan[1].toDouble(), tan[0].toDouble()) * 180.0 / PI).toFloat()
                val sideAngle = if (idx % 2 == 0) -48f else 48f
                drawFloraLeaf(
                    canvas,
                    paint,
                    pos[0],
                    pos[1],
                    angleDeg = baseAngle + sideAngle + leafSway * (if (idx % 2 == 0) 1f else -1f),
                    size = 0.22f,
                    growth = (floraLevel - (0.24f + idx * 0.12f)) / 0.32f,
                )
            }
            for ((idx, frac) in floatArrayOf(0.42f, 0.86f).withIndex()) {
                pm.getPosTan(totalLen * frac, pos, tan)
                drawFloraBlossom(
                    canvas,
                    paint,
                    pos[0],
                    pos[1],
                    scale = if (idx == 0) 0.21f else 0.18f,
                    rotationDeg = seed * 17f + idx * 31f + leafSway * 0.4f,
                    growth = (floraLevel - (0.48f + idx * 0.12f)) / 0.36f,
                    flare = floraFlare,
                    variant = (seed + idx) % 3,
                )
            }
        }
    }

    fun drawParticles(
        canvas: Canvas,
        paint: Paint,
        particles: List<FloraParticle>,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        for (particle in particles) {
            val alpha = (particle.alpha * 255f).toInt().coerceIn(0, 255)
            if (alpha <= 2) continue
            if (particle.kind == FloraParticleKind.POLLEN) {
                paint.color = Color.argb((alpha * 0.35f).toInt(), 0xb8, 0xf2, 0x68)
                canvas.drawCircle(particle.x, particle.y, particle.size * 2.1f, paint)
                paint.color = Color.argb(alpha, 0xff, 0xe8, 0x7d)
                canvas.drawCircle(particle.x, particle.y, particle.size, paint)
            } else {
                val baseColor = when (particle.variant) {
                    0 -> 0xffffb7c5.toInt()
                    1 -> 0xffff82a0.toInt()
                    else -> 0xfffff0f3.toInt()
                }
                val r = Color.red(baseColor)
                val g = Color.green(baseColor)
                val b = Color.blue(baseColor)
                canvas.withSave {
                    translate(particle.x, particle.y)
                    rotate(particle.rotation)
                    val s = particle.size
                    val petal = Path().apply {
                        moveTo(0f, -s * 0.9f)
                        quadTo(s * 0.85f, -s * 0.25f, 0f, s * 0.95f)
                        quadTo(-s * 0.85f, -s * 0.25f, 0f, -s * 0.9f)
                        close()
                    }
                    paint.color = Color.argb(alpha, r, g, b)
                    drawPath(petal, paint)
                }
            }
        }
    }

    private fun drawMossPatch(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        maxRadius: Float,
        level: Float,
        seed: Int,
    ) {
        val growth = level.coerceIn(0f, 1f)
        if (growth <= 0.02f) return
        val r = maxRadius * (0.35f + 0.65f * growth)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(
                Color.argb((195f * growth).toInt().coerceIn(0, 255), 0x26, 0x62, 0x2c),
                Color.argb((130f * growth).toInt().coerceIn(0, 255), 0x1a, 0x45, 0x1f),
                Color.argb(0, 0x1a, 0x45, 0x1f),
            ),
            floatArrayOf(0.2f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null

        for (i in 0 until 5) {
            val ang = ShellEffectUtils.surgeHash(seed, i, 7) * 6.283f
            val dist = r * (0.22f + 0.45f * ShellEffectUtils.surgeHash(seed, i, 13))
            val tuftR = r * (0.14f + 0.14f * ShellEffectUtils.surgeHash(seed, i, 23))
            val px = cx + cos(ang) * dist
            val py = cy + sin(ang) * dist
            val bright = i % 2 == 0
            paint.color = if (bright) {
                Color.argb((165f * growth).toInt().coerceIn(0, 255), 0x68, 0xaa, 0x44)
            } else {
                Color.argb((180f * growth).toInt().coerceIn(0, 255), 0x23, 0x54, 0x27)
            }
            canvas.drawCircle(px, py, tuftR, paint)
        }
    }

    private fun drawGrowingVine(
        canvas: Canvas,
        paint: Paint,
        fullPath: Path,
        growth: Float,
        strokeWidth: Float,
    ) {
        val pm = PathMeasure(fullPath, false)
        val totalLen = pm.length
        if (totalLen <= 0.001f) return
        val drawn = Path()
        pm.getSegment(0f, totalLen * growth.coerceIn(0f, 1f), drawn, true)

        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        // Dark woody shadow edge
        paint.strokeWidth = strokeWidth * 1.48f
        paint.color = 0xd8133217.toInt()
        canvas.drawPath(drawn, paint)

        // Rich emerald vine stem
        paint.strokeWidth = strokeWidth
        paint.color = 0xff36823f.toInt()
        canvas.drawPath(drawn, paint)

        // Sunlit highlight core
        paint.strokeWidth = strokeWidth * 0.36f
        paint.color = 0xb06fc45d.toInt()
        canvas.drawPath(drawn, paint)

        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeJoin = Paint.Join.MITER
        paint.style = Paint.Style.FILL
    }

    private fun drawFloraLeaf(
        canvas: Canvas,
        paint: Paint,
        x: Float,
        y: Float,
        angleDeg: Float,
        size: Float,
        growth: Float,
    ) {
        val g = growth.coerceIn(0f, 1f)
        if (g <= 0.04f) return
        val s = size * (0.25f + 0.75f * g)
        canvas.withSave {
            translate(x, y)
            rotate(angleDeg)
            val leafPath = Path().apply {
                moveTo(0f, 0f)
                quadTo(s * 0.45f, -s * 0.42f, s, 0f)
                quadTo(s * 0.45f, s * 0.42f, 0f, 0f)
                close()
            }
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = LinearGradient(
                0f, -s * 0.35f, s, s * 0.35f,
                0xff6fc45b.toInt(),
                0xff225928.toInt(),
                Shader.TileMode.CLAMP,
            )
            drawPath(leafPath, paint)
            paint.shader = null

            // Leaf outline & central midrib vein
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.012f
            paint.color = 0xff163b1a.toInt()
            drawPath(leafPath, paint)
            paint.strokeWidth = 0.010f
            paint.color = 0xb5b7ea96.toInt()
            drawLine(s * 0.08f, 0f, s * 0.82f, 0f, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawFloraBlossom(
        canvas: Canvas,
        paint: Paint,
        x: Float,
        y: Float,
        scale: Float,
        rotationDeg: Float,
        growth: Float,
        flare: Float,
        variant: Int,
    ) {
        val g = growth.coerceIn(0f, 1f)
        if (g <= 0.04f) return

        val outerColor: Int
        val innerColor: Int
        when (variant) {
            0 -> {
                outerColor = 0xffffa6bc.toInt()
                innerColor = 0xffffeaf0.toInt()
            }
            1 -> {
                outerColor = 0xffff7092.toInt()
                innerColor = 0xffffceda.toInt()
            }
            else -> {
                outerColor = 0xfff5e3d3.toInt()
                innerColor = 0xffffffff.toInt()
            }
        }

        val pulseScale = scale * (0.35f + 0.65f * g) * (1f + 0.16f * flare)
        canvas.withSave {
            translate(x, y)
            rotate(rotationDeg)

            // Green calyx base behind petals
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = 0xff2b6b32.toInt()
            drawCircle(0f, 0f, pulseScale * 0.44f, paint)

            if (g < 0.35f) {
                // Tight flower bud before petals unfurl
                val budR = pulseScale * 0.56f
                paint.color = outerColor
                drawCircle(0f, -budR * 0.18f, budR, paint)
                paint.color = innerColor
                drawCircle(-budR * 0.15f, -budR * 0.32f, budR * 0.42f, paint)
            } else {
                val open = ((g - 0.35f) / 0.65f).coerceIn(0f, 1f)
                val petalLen = pulseScale * (0.65f + 0.52f * open)
                val petalW = petalLen * 0.48f
                val petalPath = Path().apply {
                    moveTo(0f, 0f)
                    cubicTo(-petalW, -petalLen * 0.36f, -petalW * 0.85f, -petalLen, 0f, -petalLen * 0.92f)
                    cubicTo(petalW * 0.85f, -petalLen, petalW, -petalLen * 0.36f, 0f, 0f)
                    close()
                }
                for (petalIndex in 0 until 5) {
                    withSave {
                        rotate(petalIndex * 72f)
                        paint.style = Paint.Style.FILL
                        paint.color = Color.WHITE
                        paint.shader = LinearGradient(
                            0f, 0f, 0f, -petalLen,
                            innerColor,
                            outerColor,
                            Shader.TileMode.CLAMP,
                        )
                        drawPath(petalPath, paint)
                        paint.shader = null
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = 0.009f
                        paint.color = 0x668a2c48
                        drawPath(petalPath, paint)
                    }
                }
                // Warm golden stamen center
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = 0xffffcf54.toInt()
                drawCircle(0f, 0f, pulseScale * 0.28f, paint)
                paint.color = 0xffd98218.toInt()
                drawCircle(0f, 0f, pulseScale * 0.14f, paint)
            }
        }
    }
}
