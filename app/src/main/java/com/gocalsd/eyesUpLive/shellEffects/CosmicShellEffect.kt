package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import com.gocalsd.eyesUpLive.retina.CosmicMote
import com.gocalsd.eyesUpLive.settings.GhostSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders deep-space nebula clouds, luminous filaments, twinkling starfields, trim weathering,
 * and drifting stardust motes across both Classic and Orbital Sphere Ghost shells.
 *
 * ### Internal Mechanics & Communication
 * - Shifts space/nebula palettes slightly toward the user's `primaryColor` via [cosmicSpaceColor]
 *   and clips nebula layers, curved filaments, and 4-point stars into each plate, wing, cap, or
 *   quadrant path.
 * - Driven by `cosmicLevel`, `cosmicFlare`, and `CosmicMote` pools from
 *   [com.gocalsd.eyesUpLive.retina.EyeMotion] through
 *   [com.gocalsd.eyesUpLive.shell.ClassicGhostShell] and
 *   [com.gocalsd.eyesUpLive.shell.SphereGhostShell].
 */
class CosmicShellEffect {
    fun drawAura(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        val cobalt = cosmicSpaceColor(primaryColor, 0xff0b376b.toInt(), 0.22f)
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val pulse = 0.5f + 0.5f * sin(shimmer * 2.0 * PI).toFloat()
        val alpha = ((46f + 16f * pulse + 78f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255)
        val auraRadius = 3.65f + 0.65f * cosmicFlare
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, 0f, auraRadius,
            intArrayOf(
                Color.argb(alpha, Color.red(cerulean), Color.green(cerulean), Color.blue(cerulean)),
                Color.argb((alpha * 0.45f).toInt(), Color.red(cobalt), Color.green(cobalt), Color.blue(cobalt)),
                Color.argb(0, 4, 18, 38),
            ),
            floatArrayOf(0.28f, 0.68f, 1f),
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
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val pulse = 0.5f + 0.5f * sin(shimmer * 2.0 * PI).toFloat()
        val coronaAlpha = ((135f + 24f * pulse + 85f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255)
        val outerGlow = coreRadius * (1.18f + 0.14f * cosmicFlare)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, 0f, outerGlow,
            intArrayOf(
                Color.argb((coronaAlpha * 0.9f).toInt().coerceIn(0, 255), 0xd8, 0xf6, 0xff),
                Color.argb((coronaAlpha * 0.55f).toInt().coerceIn(0, 255), Color.red(cerulean), Color.green(cerulean), Color.blue(cerulean)),
                Color.argb(0, 4, 18, 38),
            ),
            floatArrayOf(0.58f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, outerGlow, paint)
        paint.shader = null
    }

    fun drawPlate(
        canvas: Canvas,
        paint: Paint,
        plate: Path,
        isTop: Boolean,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        val dir = if (isTop) -1f else 1f
        val deepNavy = cosmicSpaceColor(primaryColor, 0xff041226.toInt(), 0.12f)
        val cobalt = cosmicSpaceColor(primaryColor, 0xff0b376b.toInt(), 0.22f)
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val phaseAngle = shimmer * 2.0 * PI
        val driftX = sin(phaseAngle).toFloat() * 0.08f
        val driftY = cos(phaseAngle).toFloat() * 0.06f

        canvas.withClip(plate) {
            // 1. Deep cosmos window gradient radiating from inner bezel outward
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                0f, dir * 1.15f, 2.75f,
                intArrayOf(
                    applyCosmicAlpha(ShellEffectUtils.blendColor(cerulean, 0xff70d4ff.toInt(), 0.25f + 0.35f * cosmicFlare), cosmicLevel),
                    applyCosmicAlpha(cobalt, cosmicLevel),
                    applyCosmicAlpha(deepNavy, cosmicLevel),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawPath(plate, paint)
            paint.shader = null

            // 2. Milky Way galactic nebula plume sweeping from the eye socket into the plate
            drawNebulaCloud(
                this, paint,
                cx = driftX,
                cy = dir * 1.72f + driftY,
                rx = 1.15f + 0.22f * cosmicFlare,
                ry = 1.05f,
                coreColor = 0xffeefaff.toInt(),
                midColor = ShellEffectUtils.blendColor(cerulean, 0xff5fd0ff.toInt(), 0.42f),
                strength = cosmicLevel * (0.68f + 0.32f * cosmicFlare),
            )
            drawNebulaCloud(
                this, paint,
                cx = (if (isTop) 0.42f else -0.45f) + driftX * 0.6f,
                cy = dir * 2.38f,
                rx = 0.92f,
                ry = 0.68f,
                coreColor = 0xffbdeeff.toInt(),
                midColor = cerulean,
                strength = cosmicLevel * (0.42f + 0.25f * cosmicFlare),
            )

            // 3. Delicate galactic dust filaments
            drawCosmicFilaments(
                this, paint,
                seedBase = if (isTop) 101 else 211,
                xMin = -1.65f, xMax = 1.65f,
                yMin = if (isTop) -3.2f else 1.25f,
                yMax = if (isTop) -1.25f else 3.2f,
                count = 7,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )

            // 4. Crisp deterministic starfield + 4-point twinkling star glints
            drawCosmicStarfield(
                this, paint,
                seedBase = if (isTop) 313 else 419,
                xMin = -1.78f, xMax = 1.78f,
                yMin = if (isTop) -3.45f else 1.12f,
                yMax = if (isTop) -1.12f else 3.45f,
                starCount = 72,
                glintCount = 5,
                shimmer = shimmer,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )

            // 5. Recessed structural grooves & luminous celestial corona along inner eye cutout
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.032f
            paint.color = Color.argb((140f * cosmicLevel).toInt().coerceIn(0, 255), 0x80, 0xd4, 0xff)
            drawLine(-0.55f, dir * 1.45f, -1.22f, dir * 2.28f, paint)
            drawLine(0.55f, dir * 1.45f, 1.22f, dir * 2.28f, paint)

            val coronaPath = Path().apply {
                moveTo(-1.02f, dir * 1.04f)
                lineTo(0f, dir * 1.35f)
                lineTo(1.02f, dir * 1.04f)
            }
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.12f + 0.05f * cosmicFlare
            paint.color = Color.argb(((120f + 95f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0x73, 0xd7, 0xff)
            drawPath(coronaPath, paint)
            paint.strokeWidth = 0.038f + 0.02f * cosmicFlare
            paint.color = Color.argb(((195f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0xec, 0xfb, 0xff)
            drawPath(coronaPath, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }

        // Crisp cosmic outer border stroke
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = Color.argb((190f * cosmicLevel).toInt().coerceIn(0, 255), 0x7d, 0xcf, 0xf6)
        canvas.drawPath(plate, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawWing(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        upperWing: Path,
        lowerWing: Path,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        val deepNavy = cosmicSpaceColor(primaryColor, 0xff041226.toInt(), 0.12f)
        val cobalt = cosmicSpaceColor(primaryColor, 0xff0b376b.toInt(), 0.22f)
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val phaseAngle = shimmer * 2.0 * PI
        val driftX = sin(phaseAngle + side).toFloat() * 0.08f
        val driftY = cos(phaseAngle).toFloat() * 0.05f
        val wingSeed = if (side > 0f) 503 else 607

        val combinedWings = Path().apply {
            addPath(upperWing)
            addPath(lowerWing)
        }
        canvas.withClip(combinedWings) {
            // 1. Deep cosmos gradient sweeping from eye core to wing tip
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                1.28f, 0f, 2.85f,
                intArrayOf(
                    applyCosmicAlpha(ShellEffectUtils.blendColor(cerulean, 0xff70d4ff.toInt(), 0.28f + 0.35f * cosmicFlare), cosmicLevel),
                    applyCosmicAlpha(cobalt, cosmicLevel),
                    applyCosmicAlpha(deepNavy, cosmicLevel),
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawPath(upperWing, paint)
            drawPath(lowerWing, paint)
            paint.shader = null

            // 2. Signature bright horizontal Milky Way galactic band radiating from eye across wing
            drawNebulaCloud(
                this, paint,
                cx = 1.98f + driftX,
                cy = driftY * 0.5f,
                rx = 1.55f + 0.25f * cosmicFlare,
                ry = 0.72f + 0.14f * cosmicFlare,
                coreColor = 0xfff4fcff.toInt(),
                midColor = ShellEffectUtils.blendColor(cerulean, 0xff6ad5ff.toInt(), 0.48f),
                strength = cosmicLevel * (0.88f + 0.12f * cosmicFlare),
            )
            drawNebulaCloud(
                this, paint,
                cx = 2.88f + driftX * 0.6f,
                cy = -0.18f + driftY,
                rx = 0.95f,
                ry = 0.44f,
                coreColor = 0xffcdefff.toInt(),
                midColor = cerulean,
                strength = cosmicLevel * (0.58f + 0.28f * cosmicFlare),
            )

            // 3. Wispy galactic filaments
            drawCosmicFilaments(
                this, paint,
                seedBase = wingSeed,
                xMin = 1.25f, xMax = 3.55f,
                yMin = -1.65f, yMax = 1.65f,
                count = 8,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )

            // 4. Dense pinpoint starfield + 4-point star glints across upper & lower wings
            drawCosmicStarfield(
                this, paint,
                seedBase = wingSeed + 37,
                xMin = 1.15f, xMax = 3.72f,
                yMin = -1.85f, yMax = 1.85f,
                starCount = 86,
                glintCount = 6,
                shimmer = shimmer,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )

            // 5. Recessed structural cosmic grooves & luminous inner rim along eye opening
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.03f
            paint.color = Color.argb((135f * cosmicLevel).toInt().coerceIn(0, 255), 0x80, 0xd4, 0xff)
            drawLine(1.86f, -0.78f, 2.74f, -0.45f, paint)
            drawLine(1.86f, 0.78f, 2.74f, 0.45f, paint)

            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.11f + 0.045f * cosmicFlare
            paint.color = Color.argb(((115f + 95f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0x73, 0xd7, 0xff)
            drawLine(1.02f, -1.04f, 1.73f, -0.19f, paint)
            drawLine(1.02f, 1.04f, 1.73f, 0.19f, paint)
            paint.strokeWidth = 0.036f + 0.02f * cosmicFlare
            paint.color = Color.argb(((195f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0xec, 0xfb, 0xff)
            drawLine(1.02f, -1.04f, 1.73f, -0.19f, paint)
            drawLine(1.02f, 1.04f, 1.73f, 0.19f, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }

        // Cosmic steel rim outlines
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = Color.argb((190f * cosmicLevel).toInt().coerceIn(0, 255), 0x7d, 0xcf, 0xf6)
        canvas.drawPath(upperWing, paint)
        canvas.drawPath(lowerWing, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawSphereCap(
        canvas: Canvas,
        paint: Paint,
        cap: Path,
        isTop: Boolean,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        val dir = if (isTop) -1f else 1f
        val baseAngle = if (isTop) -90f else 90f
        val deepNavy = cosmicSpaceColor(primaryColor, 0xff041226.toInt(), 0.12f)
        val cobalt = cosmicSpaceColor(primaryColor, 0xff0b376b.toInt(), 0.22f)
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val phaseAngle = shimmer * 2.0 * PI
        val driftX = sin(phaseAngle).toFloat() * 0.06f
        val driftY = cos(phaseAngle).toFloat() * 0.05f

        canvas.withClip(cap) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                0f, dir * 1.24f, 2.25f,
                intArrayOf(
                    applyCosmicAlpha(ShellEffectUtils.blendColor(cerulean, 0xff70d4ff.toInt(), 0.25f + 0.35f * cosmicFlare), cosmicLevel),
                    applyCosmicAlpha(cobalt, cosmicLevel),
                    applyCosmicAlpha(deepNavy, cosmicLevel),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawPath(cap, paint)
            paint.shader = null

            drawNebulaCloud(
                this, paint,
                cx = driftX,
                cy = dir * 2.05f + driftY,
                rx = 0.78f + 0.18f * cosmicFlare,
                ry = 0.92f,
                coreColor = 0xffeefaff.toInt(),
                midColor = ShellEffectUtils.blendColor(cerulean, 0xff5fd0ff.toInt(), 0.45f),
                strength = cosmicLevel * (0.72f + 0.28f * cosmicFlare),
            )
            drawCosmicFilaments(
                this, paint,
                seedBase = if (isTop) 701 else 809,
                xMin = -0.95f, xMax = 0.95f,
                yMin = if (isTop) -3.06f else 1.24f,
                yMax = if (isTop) -1.24f else 3.06f,
                count = 5,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )
            drawCosmicStarfield(
                this, paint,
                seedBase = if (isTop) 733 else 823,
                xMin = -0.95f, xMax = 0.95f,
                yMin = if (isTop) -3.06f else 1.24f,
                yMax = if (isTop) -1.24f else 3.06f,
                starCount = 44,
                glintCount = 3,
                shimmer = shimmer,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )

            // Inner celestial corona arc along cap bezel
            val innerArcRect = RectF(-1.28f, -1.28f, 1.28f, 1.28f)
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.11f + 0.045f * cosmicFlare
            paint.color = Color.argb(((120f + 95f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0x73, 0xd7, 0xff)
            drawArc(innerArcRect, baseAngle - 16f, 32f, false, paint)
            paint.strokeWidth = 0.036f + 0.02f * cosmicFlare
            paint.color = Color.argb(((195f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0xec, 0xfb, 0xff)
            drawArc(innerArcRect, baseAngle - 16f, 32f, false, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = Color.argb((190f * cosmicLevel).toInt().coerceIn(0, 255), 0x7d, 0xcf, 0xf6)
        canvas.drawPath(cap, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawSphereQuadrant(
        canvas: Canvas,
        paint: Paint,
        quadrant: Path,
        midAngleDeg: Float,
        index: Int,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
        sweepAngleDeg: Float = 64f,
    ) {
        val deepNavy = cosmicSpaceColor(primaryColor, 0xff041226.toInt(), 0.12f)
        val cobalt = cosmicSpaceColor(primaryColor, 0xff0b376b.toInt(), 0.22f)
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val midRad = Math.toRadians(midAngleDeg.toDouble())
        val cx = (cos(midRad) * 2.25f).toFloat()
        val cy = (sin(midRad) * 2.25f).toFloat()
        val bounds = RectF()
        quadrant.computeBounds(bounds, true)

        canvas.withClip(quadrant) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                (cos(midRad) * 1.48f).toFloat(),
                (sin(midRad) * 1.48f).toFloat(),
                2.15f,
                intArrayOf(
                    applyCosmicAlpha(ShellEffectUtils.blendColor(cerulean, 0xff70d4ff.toInt(), 0.28f + 0.35f * cosmicFlare), cosmicLevel),
                    applyCosmicAlpha(cobalt, cosmicLevel),
                    applyCosmicAlpha(deepNavy, cosmicLevel),
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawPath(quadrant, paint)
            paint.shader = null

            val drift = sin(shimmer * 2.0 * PI + index * 1.4).toFloat() * 0.06f
            drawNebulaCloud(
                this, paint,
                cx = cx + drift,
                cy = cy - drift * 0.7f,
                rx = 1.05f + 0.18f * cosmicFlare,
                ry = 0.85f + 0.14f * cosmicFlare,
                coreColor = 0xfff4fcff.toInt(),
                midColor = ShellEffectUtils.blendColor(cerulean, 0xff6ad5ff.toInt(), 0.48f),
                strength = cosmicLevel * (0.82f + 0.18f * cosmicFlare),
            )
            drawCosmicFilaments(
                this, paint,
                seedBase = 907 + index * 53,
                xMin = bounds.left, xMax = bounds.right,
                yMin = bounds.top, yMax = bounds.bottom,
                count = 6,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )
            drawCosmicStarfield(
                this, paint,
                seedBase = 953 + index * 61,
                xMin = bounds.left, xMax = bounds.right,
                yMin = bounds.top, yMax = bounds.bottom,
                starCount = 58,
                glintCount = 4,
                shimmer = shimmer,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )

            // Curved structural orbital groove + inner luminous rim
            val grooveSweep = sweepAngleDeg * 0.82f
            val rimSweep = sweepAngleDeg * 0.94f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.028f
            paint.color = Color.argb((135f * cosmicLevel).toInt().coerceIn(0, 255), 0x80, 0xd4, 0xff)
            drawArc(RectF(-2.12f, -2.12f, 2.12f, 2.12f), midAngleDeg - grooveSweep * 0.5f, grooveSweep, false, paint)

            val innerRimRect = RectF(-1.58f, -1.58f, 1.58f, 1.58f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.11f + 0.045f * cosmicFlare
            paint.color = Color.argb(((115f + 95f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0x73, 0xd7, 0xff)
            drawArc(innerRimRect, midAngleDeg - rimSweep * 0.5f, rimSweep, false, paint)
            paint.strokeWidth = 0.036f + 0.02f * cosmicFlare
            paint.color = Color.argb(((195f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0xec, 0xfb, 0xff)
            drawArc(innerRimRect, midAngleDeg - rimSweep * 0.5f, rimSweep, false, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = Color.argb((190f * cosmicLevel).toInt().coerceIn(0, 255), 0x7d, 0xcf, 0xf6)
        canvas.drawPath(quadrant, paint)
        paint.style = Paint.Style.FILL
    }

    /**
     * Generic deep-cosmos segment fill for any shell plate, ring arc, wing, or crystal shard.
     */
    fun drawSegment(
        canvas: Canvas,
        paint: Paint,
        segmentPath: Path,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
        seed: Int,
        focalX: Float? = null,
        focalY: Float? = null,
        innerRimPath: Path? = null,
        starCount: Int = 52,
    ) {
        if (cosmicLevel <= 0.01f) return
        val bounds = RectF()
        segmentPath.computeBounds(bounds, true)
        if (bounds.isEmpty) return

        val deepNavy = cosmicSpaceColor(primaryColor, 0xff041226.toInt(), 0.12f)
        val cobalt = cosmicSpaceColor(primaryColor, 0xff0b376b.toInt(), 0.22f)
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val fx = focalX ?: bounds.centerX()
        val fy = focalY ?: bounds.centerY()
        val span = maxOf(bounds.width(), bounds.height()).coerceAtLeast(0.8f)
        val drift = sin(shimmer * 2.0 * PI + seed * 0.37).toFloat() * 0.06f

        canvas.withClip(segmentPath) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                fx,
                fy,
                span * 1.18f,
                intArrayOf(
                    applyCosmicAlpha(ShellEffectUtils.blendColor(cerulean, 0xff70d4ff.toInt(), 0.26f + 0.35f * cosmicFlare), cosmicLevel),
                    applyCosmicAlpha(cobalt, cosmicLevel),
                    applyCosmicAlpha(deepNavy, cosmicLevel),
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawPath(segmentPath, paint)
            paint.shader = null

            drawNebulaCloud(
                this,
                paint,
                cx = bounds.centerX() + drift,
                cy = bounds.centerY() - drift * 0.7f,
                rx = bounds.width() * 0.48f + 0.16f * cosmicFlare,
                ry = bounds.height() * 0.42f + 0.12f * cosmicFlare,
                coreColor = 0xfff0fbff.toInt(),
                midColor = ShellEffectUtils.blendColor(cerulean, 0xff62d2ff.toInt(), 0.45f),
                strength = cosmicLevel * (0.76f + 0.24f * cosmicFlare),
            )
            drawCosmicFilaments(
                this,
                paint,
                seedBase = seed,
                xMin = bounds.left,
                xMax = bounds.right,
                yMin = bounds.top,
                yMax = bounds.bottom,
                count = 5,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )
            drawCosmicStarfield(
                this,
                paint,
                seedBase = seed + 47,
                xMin = bounds.left,
                xMax = bounds.right,
                yMin = bounds.top,
                yMax = bounds.bottom,
                starCount = starCount,
                glintCount = 3,
                shimmer = shimmer,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
            )

            if (innerRimPath != null) {
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 0.11f + 0.045f * cosmicFlare
                paint.color = Color.argb(((115f + 95f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0x73, 0xd7, 0xff)
                drawPath(innerRimPath, paint)
                paint.strokeWidth = 0.036f + 0.02f * cosmicFlare
                paint.color = Color.argb(((195f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0xec, 0xfb, 0xff)
                drawPath(innerRimPath, paint)
                paint.strokeCap = Paint.Cap.BUTT
                paint.style = Paint.Style.FILL
            }
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = Color.argb((190f * cosmicLevel).toInt().coerceIn(0, 255), 0x7d, 0xcf, 0xf6)
        canvas.drawPath(segmentPath, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawTrimWeather(
        canvas: Canvas,
        paint: Paint,
        clipPath: Path,
        cosmicLevel: Float,
        seedOffset: Int,
    ) {
        val bounds = RectF()
        clipPath.computeBounds(bounds, true)
        if (bounds.isEmpty) return
        canvas.withClip(clipPath) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            for (i in 0 until 24) {
                val px = bounds.left + bounds.width() * ShellEffectUtils.surgeHash(seedOffset, i, 5)
                val py = bounds.top + bounds.height() * ShellEffectUtils.surgeHash(seedOffset, i, 13)
                val r = 0.012f + 0.020f * ShellEffectUtils.surgeHash(seedOffset, i, 21)
                val bright = ShellEffectUtils.surgeHash(seedOffset, i, 37) > 0.52f
                val alpha = ((if (bright) 88f else 75f) * cosmicLevel).toInt().coerceIn(0, 255)
                paint.color = if (bright) {
                    Color.argb(alpha, 0xb8, 0xeb, 0xff)
                } else {
                    Color.argb(alpha, 0x0b, 0x26, 0x42)
                }
                drawCircle(px, py, r, paint)
            }
        }
    }

    fun drawMotes(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        motes: List<CosmicMote>,
        cosmicFlare: Float,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        val phaseBase = shimmer * 2.0 * PI
        for (mote in motes) {
            val twinkle = 0.55f + 0.45f * sin(phaseBase + mote.twinkleOffset).toFloat()
            val alpha = (mote.alpha * twinkle * 255f).toInt().coerceIn(0, 255)
            if (alpha <= 2) continue
            if (mote.isFourPoint) {
                drawFourPointStar(canvas, paint, mote.x, mote.y, mote.size * (2.6f + 0.8f * cosmicFlare), alpha)
            } else {
                paint.color = Color.argb((alpha * 0.38f).toInt(), 0x5c, 0xc8, 0xff)
                canvas.drawCircle(mote.x, mote.y, mote.size * 2.1f, paint)
                paint.color = Color.argb(alpha, 0xe8, 0xf9, 0xff)
                canvas.drawCircle(mote.x, mote.y, mote.size, paint)
            }
        }
    }

    private fun cosmicSpaceColor(primaryColor: Int, baseColor: Int, blendRatio: Float): Int {
        return if (primaryColor == GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR) {
            baseColor
        } else {
            ShellEffectUtils.blendColor(baseColor, primaryColor, blendRatio)
        }
    }

    private fun drawNebulaCloud(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        coreColor: Int,
        midColor: Int,
        strength: Float,
    ) {
        if (strength <= 0.01f) return
        val coreAlpha = (195f * strength).toInt().coerceIn(0, 255)
        val midAlpha = (115f * strength).toInt().coerceIn(0, 255)
        canvas.withSave {
            translate(cx, cy)
            scale(rx, ry)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    Color.argb(coreAlpha, Color.red(coreColor), Color.green(coreColor), Color.blue(coreColor)),
                    Color.argb(midAlpha, Color.red(midColor), Color.green(midColor), Color.blue(midColor)),
                    Color.argb(0, Color.red(midColor), Color.green(midColor), Color.blue(midColor)),
                ),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawCircle(0f, 0f, 1f, paint)
            paint.shader = null
        }
    }

    private fun drawCosmicFilaments(
        canvas: Canvas,
        paint: Paint,
        seedBase: Int,
        xMin: Float,
        xMax: Float,
        yMin: Float,
        yMax: Float,
        count: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until count) {
            val sx = xMin + (xMax - xMin) * ShellEffectUtils.surgeHash(seedBase, i, 3)
            val sy = yMin + (yMax - yMin) * ShellEffectUtils.surgeHash(seedBase, i, 7)
            val angle = ShellEffectUtils.surgeHash(seedBase, i, 13) * PI.toFloat() * 2f
            val len = 0.28f + 0.48f * ShellEffectUtils.surgeHash(seedBase, i, 19)
            val ex = sx + cos(angle) * len
            val ey = sy + sin(angle) * len
            val path = Path()
            ShellEffectUtils.appendJaggedBolt(path, sx, sy, ex, ey, segments = 4, jitter = 0.08f, seed = seedBase + i * 17)
            val alpha = ((52f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255)
            paint.strokeWidth = 0.012f
            paint.color = Color.argb(alpha, 0xb8, 0xea, 0xff)
            canvas.drawPath(path, paint)
        }
        paint.strokeCap = Paint.Cap.BUTT
        paint.style = Paint.Style.FILL
    }

    private fun drawCosmicStarfield(
        canvas: Canvas,
        paint: Paint,
        seedBase: Int,
        xMin: Float,
        xMax: Float,
        yMin: Float,
        yMax: Float,
        starCount: Int,
        glintCount: Int,
        shimmer: Float,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        val phaseBase = shimmer * 2.0 * PI
        for (i in 0 until starCount) {
            val sx = xMin + (xMax - xMin) * ShellEffectUtils.surgeHash(seedBase, i, 11)
            val sy = yMin + (yMax - yMin) * ShellEffectUtils.surgeHash(seedBase, i, 23)
            val twinklePhase = ShellEffectUtils.surgeHash(seedBase, i, 31) * 2.0 * PI
            val twinkle = 0.55f + 0.45f * sin(phaseBase + twinklePhase).toFloat()
            val radius = (0.008f + 0.022f * ShellEffectUtils.surgeHash(seedBase, i, 41)) * (1f + 0.25f * cosmicFlare)
            val alpha = ((125f + 125f * twinkle) * cosmicLevel).toInt().coerceIn(0, 255)
            val tint = ShellEffectUtils.surgeHash(seedBase, i, 53)
            paint.color = when {
                tint > 0.72f -> Color.argb(alpha, 0xff, 0xff, 0xff)
                tint > 0.35f -> Color.argb(alpha, 0xc4, 0xee, 0xff)
                else -> Color.argb(alpha, 0x73, 0xcc, 0xff)
            }
            canvas.drawCircle(sx, sy, radius, paint)
        }

        for (i in 0 until glintCount) {
            val gx = xMin + (xMax - xMin) * (0.15f + 0.70f * ShellEffectUtils.surgeHash(seedBase + 900, i, 17))
            val gy = yMin + (yMax - yMin) * (0.15f + 0.70f * ShellEffectUtils.surgeHash(seedBase + 900, i, 29))
            val twinklePhase = ShellEffectUtils.surgeHash(seedBase + 900, i, 47) * 2.0 * PI
            val twinkle = 0.5f + 0.5f * sin(phaseBase + twinklePhase).toFloat()
            val size = (0.055f + 0.045f * twinkle) * (1f + 0.55f * cosmicFlare)
            val alpha = ((150f + 105f * twinkle) * cosmicLevel).toInt().coerceIn(0, 255)
            drawFourPointStar(canvas, paint, gx, gy, size, alpha)
        }
    }

    private fun drawFourPointStar(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        size: Float,
        alpha: Int,
    ) {
        paint.color = Color.argb((alpha * 0.38f).toInt(), 0x62, 0xcc, 0xff)
        canvas.drawCircle(cx, cy, size * 0.55f, paint)
        val inner = size * 0.16f
        val star = ShellEffectUtils.polygon(
            cx, cy - size,
            cx + inner, cy - inner,
            cx + size, cy,
            cx + inner, cy + inner,
            cx, cy + size,
            cx - inner, cy + inner,
            cx - size, cy,
            cx - inner, cy - inner,
        )
        paint.color = Color.argb(alpha, 0xf2, 0xfb, 0xff)
        canvas.drawPath(star, paint)
    }

    private fun applyCosmicAlpha(color: Int, cosmicLevel: Float): Int {
        val alpha = (242f * cosmicLevel).toInt().coerceIn(0, 255)
        return Color.argb(
            alpha,
            Color.red(color),
            Color.green(color),
            Color.blue(color),
        )
    }
}
