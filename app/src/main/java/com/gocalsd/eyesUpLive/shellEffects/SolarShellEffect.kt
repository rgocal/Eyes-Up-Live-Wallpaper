package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders billowing hearthfire plumes, side-seam exhaust jets, ember/smoke particles, and glowing
 * surface scorch marks across Classic and Orbital Sphere Ghost shells.
 *
 * ### Internal Mechanics & Communication
 * - Draws back-layer smoke and flames behind the shell (`drawBackFlames` for Classic crowns/tails,
 *   `drawSphereSideBackFlames` for Orbital Sphere equatorial seams scaled by side opening angle).
 * - Renders `ScorchMark` pools per zone (`TOP_PLATE`, `BOTTOM_PLATE`, `LEFT_WING`, `RIGHT_WING`,
 *   `CORE`) inside clipped panel/quadrant paths and foreground flame/ember/smoke `SolarParticle`
 *   streams emitted by [com.gocalsd.eyesUpLive.retina.EyeMotion].
 */
class SolarShellEffect {
    fun drawAura(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        solarLevel: Float,
        solarFlare: Float,
    ) {
        val pulse = 0.5f + 0.5f * sin(shimmer * 4.0 * PI).toFloat()
        val auraAlpha = ((54f + 16f * pulse + 85f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
        val auraRadius = 4.1f + 0.95f * solarFlare
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, -0.25f, auraRadius,
            intArrayOf(
                Color.argb(auraAlpha, 0x8f, 0x24, 0x07),
                Color.argb((auraAlpha * 0.60f).toInt(), 0x45, 0x0d, 0x03),
                Color.argb(0, 0x16, 0x03, 0x01),
            ),
            floatArrayOf(0.22f, 0.64f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, -0.25f, auraRadius, paint)
        paint.shader = null
    }

    fun drawBackFlames(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        solarLevel: Float,
        solarFlare: Float,
        solarParticles: List<SolarParticle>,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        val phaseBase = shimmer * 2.0 * PI

        // 1. Billowing dark burnt-crimson smoke haze behind the top crown & lower tail (Hearthfire vibe)
        for (cloudIdx in 0 until 5) {
            val driftX = sin(phaseBase * 1.4 + cloudIdx * 1.9).toFloat() * 0.34f + (cloudIdx - 2) * 0.32f
            val riseY = -3.35f - cloudIdx * 0.38f + cos(phaseBase * 1.8 + cloudIdx * 1.3).toFloat() * 0.22f
            val r = (1.35f + 0.38f * ShellEffectUtils.surgeHash(709, cloudIdx, 5)) * (1f + 0.28f * solarFlare)
            val smokeA = ((68f + 44f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
            paint.shader = RadialGradient(
                driftX, riseY, r,
                intArrayOf(
                    Color.argb(smokeA, 0x4a, 0x11, 0x05),
                    Color.argb((smokeA * 0.65f).toInt(), 0x26, 0x06, 0x02),
                    Color.argb(0, 0x10, 0x02, 0x01),
                ),
                floatArrayOf(0.15f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(driftX, riseY, r, paint)
        }
        // Subtle trailing smoke & warm ember glow under the bottom plate
        for (bIdx in 0 until 2) {
            val bx = sin(phaseBase * 1.6 + bIdx * 2.4).toFloat() * 0.28f + (bIdx - 0.5f) * 0.35f
            val by = 3.55f + bIdx * 0.48f
            val br = (1.25f + 0.25f * bIdx) * (1f + 0.24f * solarFlare)
            val ba = ((52f + 40f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
            paint.shader = RadialGradient(
                bx, by, br,
                intArrayOf(
                    Color.argb(ba, 0x85, 0x22, 0x07),
                    Color.argb((ba * 0.55f).toInt(), 0x38, 0x0a, 0x02),
                    Color.argb(0, 0x12, 0x02, 0x01),
                ),
                floatArrayOf(0.15f, 0.56f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(bx, by, br, paint)
        }
        paint.shader = null

        // 2. Dynamic rising billowing smoke clouds behind the fire & shell
        for (particle in solarParticles) {
            if (particle.kind != SolarParticleKind.SMOKE || (particle.seed and 3) == 0) continue
            drawSmokePuff(canvas, paint, particle, alphaScale = solarLevel * 0.92f)
        }

        // 3. Soft radiant hearth glow tucked behind the top apex seam
        val pulse = 0.5f + 0.5f * sin(phaseBase * 4.5).toFloat()
        val apexGlowR = 1.45f + 0.35f * solarFlare
        val apexGlowA = ((110f + 35f * pulse + 85f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
        paint.shader = RadialGradient(
            0f, -3.1f, apexGlowR,
            intArrayOf(
                Color.argb(apexGlowA, 0xff, 0x9e, 0x38),
                Color.argb((apexGlowA * 0.55f).toInt(), 0xc4, 0x2c, 0x06),
                Color.argb(0, 0x3a, 0x08, 0x01),
            ),
            floatArrayOf(0.08f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, -3.1f, apexGlowR, paint)
        paint.shader = null

        // 4. Sparse, organic, fibrous fire plumes flickering randomly upward from the top
        for (particle in solarParticles) {
            if (particle.kind != SolarParticleKind.TOP_PLUME) continue
            val alpha = (particle.alpha * solarLevel).coerceIn(0f, 1f)
            if (alpha <= 0.02f) continue
            val p = (particle.age / particle.duration).coerceIn(0f, 1f)
            val windDrift = (0.35f + 0.45f * p) * (0.6f + 0.6f * ShellEffectUtils.surgeHash(particle.seed, 1, 3))
            val flutterFreq = 16f + 12f * solarFlare
            val flutter = sin(particle.age * flutterFreq + particle.seed) * particle.size * (0.32f + 0.14f * solarFlare)
            val h = particle.size * (2.55f + 0.85f * p) * (1f + 0.48f * solarFlare)
            val w = particle.size * (0.95f - 0.25f * p) * (1f + 0.16f * solarFlare)
            canvas.withSave {
                translate(particle.x, particle.y)
                rotate(particle.angleDeg)
                drawRealisticFirePlume(
                    this, paint,
                    width = w,
                    height = h,
                    windBend = windDrift + flutter,
                    alphaScale = alpha,
                    hotCoreFactor = (1f - p * 0.55f + 0.22f * solarFlare).coerceIn(0f, 1f),
                    seed = particle.seed,
                    age = particle.age,
                )
            }
        }
        paint.shader = null
    }

    /**
     * Renders solar hearth glow, billowing smoke haze, and outward-jetting fire plumes
     * erupting from the open left and right equatorial sides of [com.gocalsd.eyesUpLive.shell.SphereGhostShell].
     */
    fun drawSphereSideBackFlames(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        solarLevel: Float,
        solarFlare: Float,
        sideHalfGapDeg: Float,
        quadrantExpand: Float,
        solarParticles: List<SolarParticle>,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        val phaseBase = shimmer * 2.0 * PI
        val openFactor = ((sideHalfGapDeg - 1.4f) / 9.5f).coerceIn(0.18f, 1.35f)
        val ventScale = (0.42f + 0.68f * openFactor) * (1f + 0.34f * solarFlare)

        // 1. Dynamic rising smoke clouds behind the shell
        for (particle in solarParticles) {
            if (particle.kind != SolarParticleKind.SMOKE || (particle.seed and 3) == 0) continue
            drawSmokePuff(canvas, paint, particle, alphaScale = solarLevel * 0.92f)
        }

        // 2. Side-venting smoke haze, hearth furnace glow, and outward fire tongues on both open sides
        for (side in floatArrayOf(-1f, 1f)) {
            val baseX = side * (2.15f + quadrantExpand * 0.72f)
            // Soft dark crimson smoke haze drifting outward and upward from the side opening
            for (cloudIdx in 0 until 3) {
                val driftX = baseX + side * (0.95f + cloudIdx * 0.42f) +
                    cos(phaseBase * 1.4 + cloudIdx * 1.7 + side).toFloat() * 0.16f
                val riseY = -0.22f - cloudIdx * 0.34f +
                    sin(phaseBase * 1.8 + cloudIdx * 1.3).toFloat() * 0.16f
                val r = (1.10f + 0.28f * cloudIdx) * (0.72f + 0.42f * openFactor) * (1f + 0.24f * solarFlare)
                val smokeA = ((62f + 42f * solarFlare) * solarLevel * (0.65f + 0.35f * openFactor)).toInt().coerceIn(0, 255)
                paint.shader = RadialGradient(
                    driftX, riseY, r,
                    intArrayOf(
                        Color.argb(smokeA, 0x4a, 0x11, 0x05),
                        Color.argb((smokeA * 0.62f).toInt(), 0x26, 0x06, 0x02),
                        Color.argb(0, 0x10, 0x02, 0x01),
                    ),
                    floatArrayOf(0.15f, 0.58f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(driftX, riseY, r, paint)
            }

            // Radiant furnace core sitting inside the side opening
            val pulse = 0.5f + 0.5f * sin(phaseBase * 4.5 + if (side > 0f) 0.0 else 1.7).toFloat()
            val ventGlowR = (1.15f + 0.45f * openFactor + 0.30f * solarFlare)
            val ventGlowA = ((105f + 45f * pulse + 90f * solarFlare) * solarLevel * (0.55f + 0.45f * openFactor))
                .toInt().coerceIn(0, 255)
            paint.shader = RadialGradient(
                side * (2.45f + quadrantExpand * 0.75f), 0f, ventGlowR,
                intArrayOf(
                    Color.argb(ventGlowA, 0xff, 0xa8, 0x42),
                    Color.argb((ventGlowA * 0.55f).toInt(), 0xc4, 0x2c, 0x06),
                    Color.argb(0, 0x3a, 0x08, 0x01),
                ),
                floatArrayOf(0.08f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(side * (2.45f + quadrantExpand * 0.75f), 0f, ventGlowR, paint)
            paint.shader = null

            // Staggered organic fire plumes blasting straight out of the open sides & curling upward
            val plumeOffsets = floatArrayOf(-0.18f, 0.02f, 0.20f)
            for ((pIdx, yFrac) in plumeOffsets.withIndex()) {
                val flutter = sin(phaseBase * 5.2 + pIdx * 2.1 + side * 1.3).toFloat()
                val yAnchor = yFrac * (0.55f + 0.65f * openFactor) + flutter * 0.045f
                val plumeLen = (1.28f + (if (pIdx == 1) 0.48f else 0.14f) + flutter * 0.12f) * ventScale
                val plumeWidth = (0.42f + (if (pIdx == 1) 0.14f else 0.04f)) * (0.72f + 0.40f * openFactor)
                val outTiltDeg = side * (86f - pIdx * 5f + flutter * 5f)
                val curlUp = -side * (0.28f + 0.20f * openFactor) * (0.85f + 0.15f * flutter)
                canvas.withSave {
                    translate(baseX, yAnchor)
                    rotate(outTiltDeg)
                    drawRealisticFirePlume(
                        this, paint,
                        width = plumeWidth,
                        height = plumeLen,
                        windBend = curlUp,
                        alphaScale = (solarLevel * (0.62f + 0.38f * openFactor)).coerceIn(0f, 1f),
                        hotCoreFactor = (0.72f + 0.28f * solarFlare).coerceIn(0f, 1f),
                        seed = 401 + pIdx * 73 + if (side > 0f) 19 else 0,
                        age = shimmer * 4f + pIdx * 0.35f,
                    )
                }
            }
        }

        // 3. Dynamic side/crown flame plume particles
        for (particle in solarParticles) {
            if (particle.kind != SolarParticleKind.TOP_PLUME) continue
            val alpha = (particle.alpha * solarLevel).coerceIn(0f, 1f)
            if (alpha <= 0.02f) continue
            val p = (particle.age / particle.duration).coerceIn(0f, 1f)
            val sideSign = if (particle.x >= 0f) 1f else -1f
            val windDrift = -sideSign * (0.24f + 0.36f * p) * (0.6f + 0.5f * ShellEffectUtils.surgeHash(particle.seed, 1, 3))
            val flutterFreq = 16f + 12f * solarFlare
            val flutter = sin(particle.age * flutterFreq + particle.seed) * particle.size * (0.28f + 0.14f * solarFlare)
            val h = particle.size * (2.20f + 0.75f * p) * (0.75f + 0.35f * openFactor) * (1f + 0.48f * solarFlare)
            val w = particle.size * (0.82f - 0.22f * p) * (1f + 0.16f * solarFlare)
            canvas.withSave {
                translate(particle.x, particle.y)
                rotate(particle.angleDeg)
                drawRealisticFirePlume(
                    this, paint,
                    width = w,
                    height = h,
                    windBend = windDrift + flutter,
                    alphaScale = alpha,
                    hotCoreFactor = (1f - p * 0.55f + 0.22f * solarFlare).coerceIn(0f, 1f),
                    seed = particle.seed,
                    age = particle.age,
                )
            }
        }
        paint.shader = null
    }

    fun drawCore(
        canvas: Canvas,
        paint: Paint,
        coreRadius: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        val coreClip = Path().apply { addCircle(0f, 0f, coreRadius * 0.99f, Path.Direction.CW) }
        canvas.withClip(coreClip) {
            for (mark in scorchMarks) {
                drawScorchMark(this, paint, mark, solarLevel, solarFlare)
            }
        }
        // Subtle molten rim glow around the eye bezel
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.06f + 0.04f * solarFlare
        paint.color = Color.argb(((85f + 115f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x7b, 0x1a)
        canvas.drawCircle(0f, 0f, 1.21f, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawPlate(
        canvas: Canvas,
        paint: Paint,
        plate: Path,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        canvas.withClip(plate) {
            // Subtle warm heat wash across the metal
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(((24f + 42f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x5c, 0x12)
            drawPath(plate, paint)

            for (mark in scorchMarks) {
                drawScorchMark(this, paint, mark, solarLevel, solarFlare)
            }
        }

        // Heated ember edge glow around the plate perimeter
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.036f + 0.030f * solarFlare
        paint.color = Color.argb(((95f + 125f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x6c, 0x14)
        canvas.drawPath(plate, paint)
        paint.strokeWidth = 0.012f + 0.012f * solarFlare
        paint.color = Color.argb(((120f + 120f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0xe0, 0x82)
        canvas.drawPath(plate, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawWing(
        canvas: Canvas,
        paint: Paint,
        upperWing: Path,
        lowerWing: Path,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        val combinedWings = Path().apply {
            addPath(upperWing)
            addPath(lowerWing)
        }
        canvas.withClip(combinedWings) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(((24f + 42f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x5c, 0x12)
            drawPath(upperWing, paint)
            drawPath(lowerWing, paint)

            for (mark in scorchMarks) {
                drawScorchMark(this, paint, mark, solarLevel, solarFlare)
            }
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.034f + 0.028f * solarFlare
        paint.color = Color.argb(((95f + 125f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x6c, 0x14)
        canvas.drawPath(upperWing, paint)
        canvas.drawPath(lowerWing, paint)
        paint.strokeWidth = 0.012f + 0.010f * solarFlare
        paint.color = Color.argb(((115f + 120f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0xe0, 0x82)
        canvas.drawPath(upperWing, paint)
        canvas.drawPath(lowerWing, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawSphereQuadrant(
        canvas: Canvas,
        paint: Paint,
        quadrant: Path,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        drawPlate(canvas, paint, quadrant, solarLevel, solarFlare, scorchMarks)
    }

    /**
     * Generic heated-metal wash, scorch marks, and ember edge glow for any shell segment [segmentPath].
     */
    fun drawSegment(
        canvas: Canvas,
        paint: Paint,
        segmentPath: Path,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        drawPlate(canvas, paint, segmentPath, solarLevel, solarFlare, scorchMarks)
    }

    /**
     * Renders hearth furnace glow, billowing crimson smoke haze, and directional fire plumes from an
     * arbitrary list of [SolarVentSpec] apertures on any shell model.
     */
    fun drawSeamPlumes(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        solarLevel: Float,
        solarFlare: Float,
        vents: List<SolarVentSpec>,
        solarParticles: List<SolarParticle>,
    ) {
        if (solarLevel <= 0.01f) return
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        val phaseBase = shimmer * 2.0 * PI

        for (particle in solarParticles) {
            if (particle.kind != SolarParticleKind.SMOKE || (particle.seed and 3) == 0) continue
            drawSmokePuff(canvas, paint, particle, alphaScale = solarLevel * 0.92f)
        }

        for ((vIdx, vent) in vents.withIndex()) {
            val openFactor = vent.openFactor.coerceIn(0.18f, 1.4f)
            val ventScale = (0.45f + 0.65f * openFactor) * (1f + 0.34f * solarFlare)
            val rad = Math.toRadians(vent.outAngleDeg.toDouble())
            val dirX = cos(rad).toFloat()
            val dirY = sin(rad).toFloat()
            val pulse = 0.5f + 0.5f * sin(phaseBase * 4.5 + vIdx * 1.4).toFloat()

            val ventGlowR = 1.05f + 0.40f * openFactor + 0.28f * solarFlare
            val ventGlowA = ((98f + 42f * pulse + 85f * solarFlare) * solarLevel * (0.55f + 0.45f * openFactor))
                .toInt().coerceIn(0, 255)
            paint.shader = RadialGradient(
                vent.x + dirX * 0.25f,
                vent.y + dirY * 0.25f,
                ventGlowR,
                intArrayOf(
                    Color.argb(ventGlowA, 0xff, 0xa8, 0x42),
                    Color.argb((ventGlowA * 0.55f).toInt(), 0xc4, 0x2c, 0x06),
                    Color.argb(0, 0x3a, 0x08, 0x01),
                ),
                floatArrayOf(0.08f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(vent.x + dirX * 0.25f, vent.y + dirY * 0.25f, ventGlowR, paint)
            paint.shader = null

            val flutter = sin(phaseBase * 5.2 + vIdx * 2.1).toFloat()
            val plumeLen = (1.24f + flutter * 0.14f) * ventScale
            val plumeWidth = 0.42f * (0.72f + 0.38f * openFactor)
            canvas.withSave {
                translate(vent.x, vent.y)
                rotate(vent.outAngleDeg + 90f + flutter * 5f)
                drawRealisticFirePlume(
                    this,
                    paint,
                    width = plumeWidth,
                    height = plumeLen,
                    windBend = vent.curlSign * (0.24f + 0.16f * openFactor),
                    alphaScale = (solarLevel * (0.62f + 0.38f * openFactor)).coerceIn(0f, 1f),
                    hotCoreFactor = (0.72f + 0.28f * solarFlare).coerceIn(0f, 1f),
                    seed = 503 + vent.seedOffset + vIdx * 79,
                    age = shimmer * 4f + vIdx * 0.35f,
                )
            }
        }

        for (particle in solarParticles) {
            if (particle.kind != SolarParticleKind.TOP_PLUME) continue
            val alpha = (particle.alpha * solarLevel).coerceIn(0f, 1f)
            if (alpha <= 0.02f) continue
            val p = (particle.age / particle.duration).coerceIn(0f, 1f)
            val flutterFreq = 16f + 12f * solarFlare
            val flutter = sin(particle.age * flutterFreq + particle.seed) * particle.size * (0.28f + 0.14f * solarFlare)
            val h = particle.size * (2.25f + 0.75f * p) * (1f + 0.48f * solarFlare)
            val w = particle.size * (0.85f - 0.22f * p) * (1f + 0.16f * solarFlare)
            canvas.withSave {
                translate(particle.x, particle.y)
                rotate(particle.angleDeg)
                drawRealisticFirePlume(
                    this,
                    paint,
                    width = w,
                    height = h,
                    windBend = flutter,
                    alphaScale = alpha,
                    hotCoreFactor = (1f - p * 0.55f + 0.22f * solarFlare).coerceIn(0f, 1f),
                    seed = particle.seed,
                    age = particle.age,
                )
            }
        }
        paint.shader = null
    }

    fun drawParticles(
        canvas: Canvas,
        paint: Paint,
        particles: List<SolarParticle>,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        for (particle in particles) {
            val alpha = particle.alpha.coerceIn(0f, 1f)
            if (alpha <= 0.02f) continue
            when (particle.kind) {
                SolarParticleKind.TOP_PLUME -> Unit
                SolarParticleKind.SMOKE -> {
                    if ((particle.seed and 3) == 0) {
                        drawSmokePuff(canvas, paint, particle, alphaScale = 0.45f)
                    }
                }
                SolarParticleKind.EMBER -> {
                    val a = (alpha * 255f).toInt().coerceIn(0, 255)
                    paint.color = Color.argb((a * 0.45f).toInt(), 0xff, 0x6a, 0x12)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 2.1f, paint)
                    paint.color = Color.argb(a, 0xff, 0xf0, 0xb8)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 0.72f, paint)
                }
                SolarParticleKind.FLAME -> {
                    val p = (particle.age / particle.duration).coerceIn(0f, 1f)
                    val bend = sin(particle.age * 16f + particle.seed) * particle.size * 0.38f
                    canvas.withSave {
                        translate(particle.x, particle.y)
                        rotate(particle.angleDeg)
                        drawRealisticFirePlume(
                            this, paint,
                            width = particle.size * (0.85f - 0.30f * p),
                            height = particle.size * (2.15f + 0.75f * p),
                            windBend = bend,
                            alphaScale = alpha * 0.65f,
                            hotCoreFactor = (1f - p).coerceIn(0f, 1f),
                            seed = particle.seed,
                            age = particle.age,
                        )
                    }
                }
            }
        }
        paint.shader = null
    }

    private fun drawSmokePuff(
        canvas: Canvas,
        paint: Paint,
        particle: SolarParticle,
        alphaScale: Float,
    ) {
        val alpha = (particle.alpha * alphaScale).coerceIn(0f, 1f)
        if (alpha <= 0.02f) return
        val p = (particle.age / particle.duration).coerceIn(0f, 1f)
        val expand = 0.72f + 1.35f * p
        val baseR = particle.size * expand
        val warmth = (1f - p * 0.72f).coerceIn(0f, 1f)

        canvas.withSave {
            translate(particle.x, particle.y)
            rotate(particle.angleDeg)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            // 3 overlapping soft billowing smoke lobes with warm firelit ash tones
            for (lobe in 0 until 3) {
                val ang = ShellEffectUtils.surgeHash(particle.seed, lobe, 7) * 6.283f
                val dist = baseR * (0.18f + 0.26f * ShellEffectUtils.surgeHash(particle.seed, lobe, 13))
                val lx = cos(ang) * dist
                val ly = sin(ang) * dist
                val lr = baseR * (0.76f + 0.34f * ShellEffectUtils.surgeHash(particle.seed, lobe, 19))

                val smokeA = ((92f + 30f * warmth) * alpha * (1f - lobe * 0.14f)).toInt().coerceIn(0, 255)
                val innerR = (0x44 + (0x4c * warmth).toInt()).coerceIn(0, 255)
                val innerG = (0x2a + (0x16 * warmth).toInt()).coerceIn(0, 255)
                val innerB = (0x28 - (0x12 * warmth).toInt()).coerceIn(0, 255)
                val midR = (0x2c + (0x22 * warmth).toInt()).coerceIn(0, 255)
                val midG = (0x20 + (0x08 * warmth).toInt()).coerceIn(0, 255)
                val midB = 0x20

                paint.shader = RadialGradient(
                    lx, ly, lr,
                    intArrayOf(
                        Color.argb(smokeA, innerR, innerG, innerB),
                        Color.argb((smokeA * 0.62f).toInt(), midR, midG, midB),
                        Color.argb(0, 0x16, 0x10, 0x10),
                    ),
                    floatArrayOf(0.10f, 0.56f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(lx, ly, lr, paint)
            }
            paint.shader = null
        }
    }

    private fun drawRealisticFirePlume(
        canvas: Canvas,
        paint: Paint,
        width: Float,
        height: Float,
        windBend: Float,
        alphaScale: Float,
        hotCoreFactor: Float,
        seed: Int,
        age: Float,
    ) {
        // A. Smoky dark-crimson backdrop plume (pure radial gradients, zero hard border)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        val smokeR = maxOf(width * 1.45f, height * 0.72f)
        val smokeA = (84f * alphaScale).toInt().coerceIn(0, 255)
        paint.shader = RadialGradient(
            windBend * 0.45f, -height * 0.48f, smokeR,
            intArrayOf(
                Color.argb(smokeA, 0x5c, 0x15, 0x05),
                Color.argb((smokeA * 0.55f).toInt(), 0x26, 0x07, 0x02),
                Color.argb(0, 0x10, 0x02, 0x01),
            ),
            floatArrayOf(0.10f, 0.56f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(windBend * 0.45f, -height * 0.48f, smokeR, paint)

        // B. Soft stepped heat bloom along the rising spine so filaments sit inside luminous fire haze
        for (step in 0 until 4) {
            val t = step / 3.5f
            val bx = windBend * t * t * 0.72f
            val by = -height * (0.14f + t * 0.56f)
            val br = width * (0.85f - 0.32f * t)
            val ba = ((76f * (1f - t * 0.65f)) * alphaScale).toInt().coerceIn(0, 255)
            paint.shader = RadialGradient(
                bx, by, br,
                intArrayOf(
                    Color.argb(ba, 0xff, 0x7b, 0x20),
                    Color.argb((ba * 0.45f).toInt(), 0xb8, 0x28, 0x06),
                    Color.argb(0, 0x42, 0x08, 0x01),
                ),
                floatArrayOf(0.05f, 0.50f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(bx, by, br, paint)
        }
        paint.shader = null

        // C. Multiple staggered, asymmetric, dual-pass translucent plasma filaments (Hearthfire windswept streaks)
        val strandCount = 5
        for (s in 0 until strandCount) {
            val latOffset = (ShellEffectUtils.surgeHash(seed, s, 11) - 0.5f) * width * 0.64f
            val sHeight = height * (0.58f + 0.44f * ShellEffectUtils.surgeHash(seed, s, 17))
            val sWidth = width * (0.14f + 0.12f * ShellEffectUtils.surgeHash(seed, s, 23))
            val curl = windBend * (0.75f + 0.55f * ShellEffectUtils.surgeHash(seed, s, 29)) +
                sin(age * 19f + s * 2.1f + seed) * width * 0.24f
            val midWave = (ShellEffectUtils.surgeHash(seed, s, 37) - 0.5f) * width * 0.36f

            // Outer soft halo pass + inner luminous filament pass (replaces hard edge with layered falloff)
            for (pass in 0 until 2) {
                val passWidth = if (pass == 0) sWidth * 1.9f else sWidth * 0.78f
                val passAlphaMul = if (pass == 0) 0.34f else 0.68f
                val strandPath = Path().apply {
                    moveTo(latOffset - passWidth * 0.5f, 0.08f)
                    cubicTo(
                        latOffset - passWidth * 0.42f + midWave, -sHeight * 0.30f,
                        latOffset + curl * 0.35f - passWidth * 0.16f, -sHeight * 0.68f,
                        latOffset + curl, -sHeight,
                    )
                    cubicTo(
                        latOffset + curl * 0.42f + passWidth * 0.18f, -sHeight * 0.64f,
                        latOffset + passWidth * 0.44f + midWave * 0.6f, -sHeight * 0.28f,
                        latOffset + passWidth * 0.5f, 0.08f,
                    )
                    close()
                }
                val baseA = ((125f + 60f * (1f - s / strandCount.toFloat())) * alphaScale * passAlphaMul).toInt().coerceIn(0, 255)
                paint.shader = LinearGradient(
                    latOffset, 0.05f, latOffset + curl, -sHeight,
                    if (pass == 0) {
                        intArrayOf(
                            Color.argb(baseA, 0xff, 0x7a, 0x1c),
                            Color.argb((baseA * 0.72f).toInt(), 0xc4, 0x2b, 0x06),
                            Color.argb(0, 0x3d, 0x08, 0x02),
                        )
                    } else {
                        intArrayOf(
                            Color.argb(baseA, 0xff, 0xed, 0xc2),
                            Color.argb((baseA * 0.80f).toInt(), 0xff, 0x92, 0x2d),
                            Color.argb(0, 0x8f, 0x1c, 0x04),
                        )
                    },
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawPath(strandPath, paint)
            }
        }
        paint.shader = null

        // D. Soft radial hot peach-white hearth core anchored at the base seam
        val coreW = width * 0.75f
        val coreH = height * 0.52f
        val coreA = ((170f + 75f * hotCoreFactor) * alphaScale).toInt().coerceIn(0, 255)
        paint.shader = RadialGradient(
            0f, -0.22f, 0.62f,
            intArrayOf(
                Color.argb(coreA, 0xff, 0xf8, 0xe2),
                Color.argb((coreA * 0.72f).toInt(), 0xff, 0xb4, 0x52),
                Color.argb(0, 0xff, 0x5e, 0x12),
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.withSave {
            scale(coreW, coreH)
            drawCircle(0f, -0.22f, 0.62f, paint)
        }
        paint.shader = null
    }

    private fun drawScorchMark(
        canvas: Canvas,
        paint: Paint,
        mark: ScorchMark,
        solarLevel: Float,
        solarFlare: Float,
    ) {
        val charStrength = (mark.charAlpha * solarLevel).coerceIn(0f, 1f)
        val emberStrength = (mark.emberAlpha * solarLevel * (1f + 0.45f * solarFlare)).coerceIn(0f, 1f)
        if (charStrength <= 0.01f && emberStrength <= 0.01f) return

        canvas.withSave {
            translate(mark.x, mark.y)
            rotate(mark.rotation)
            val r = mark.radius

            // 1. Irregular dark charred soot cloud
            if (charStrength > 0.01f) {
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    0f, 0f, r * 1.25f,
                    intArrayOf(
                        Color.argb((220f * charStrength).toInt().coerceIn(0, 255), 0x0b, 0x06, 0x05),
                        Color.argb((155f * charStrength).toInt().coerceIn(0, 255), 0x2a, 0x12, 0x07),
                        Color.argb(0, 0x2a, 0x12, 0x07),
                    ),
                    floatArrayOf(0.18f, 0.58f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(0f, 0f, r * 1.25f, paint)
                paint.shader = null

                for (lobe in 0 until 3) {
                    val ang = ShellEffectUtils.surgeHash(mark.seed, lobe, 5) * 6.283f
                    val dist = r * (0.25f + 0.35f * ShellEffectUtils.surgeHash(mark.seed, lobe, 11))
                    val lr = r * (0.35f + 0.25f * ShellEffectUtils.surgeHash(mark.seed, lobe, 17))
                    paint.color = Color.argb((140f * charStrength).toInt().coerceIn(0, 255), 0x12, 0x08, 0x05)
                    drawCircle(cos(ang) * dist, sin(ang) * dist, lr, paint)
                }
            }

            // 2. Active burning ember core & glowing heat fissures inside the scorch
            if (emberStrength > 0.01f) {
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    0f, 0f, r * 0.72f,
                    intArrayOf(
                        Color.argb((240f * emberStrength).toInt().coerceIn(0, 255), 0xff, 0xec, 0x9e),
                        Color.argb((210f * emberStrength).toInt().coerceIn(0, 255), 0xff, 0x6b, 0x14),
                        Color.argb(0, 0xb8, 0x22, 0x06),
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(0f, 0f, r * 0.72f, paint)
                paint.shader = null

                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 0.018f
                paint.color = Color.argb((220f * emberStrength).toInt().coerceIn(0, 255), 0xff, 0x9c, 0x2b)
                for (crack in 0 until 3) {
                    val ang = ShellEffectUtils.surgeHash(mark.seed, crack, 23) * 6.283f
                    val len = r * (0.45f + 0.40f * ShellEffectUtils.surgeHash(mark.seed, crack, 29))
                    drawLine(0f, 0f, cos(ang) * len, sin(ang) * len, paint)
                }
                paint.strokeCap = Paint.Cap.BUTT
                paint.style = Paint.Style.FILL
            }
        }
    }
}
