package com.gocalsd.eyesUpLive

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import androidx.core.graphics.withScale
import androidx.core.graphics.withClip
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

interface GhostShell {
    fun draw(
        canvas: Canvas, center: PointF, radius: Float, paint: Paint,
        shimmer: Float, motionPhase: Float = 0f,
        flare: Float = 0f, backgroundSpin: Float = 0f,
        flareColor: Int = GhostSettings.DEFAULT_EYE_COLOR,
        primaryColor: Int = GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR,
        secondaryColor: Int = GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR,
        rustLevel: Float = 0f,
        frostLevel: Float = 0f,
        surgeLevel: Float = 0f,
        surgeFlare: Float = 0f,
        chargingSurgeFlare: Float = 0f,
        surgeArcs: List<SurgeArc> = emptyList(),
        cosmicLevel: Float = 0f,
        cosmicFlare: Float = 0f,
        floraLevel: Float = 0f,
        floraFlare: Float = 0f,
        solarLevel: Float = 0f,
        solarFlare: Float = 0f,
        scorchMarks: List<ScorchMark> = emptyList(),
        solarParticles: List<SolarParticle> = emptyList(),
    )

    fun drawForeground(
        canvas: Canvas, center: PointF, radius: Float, paint: Paint,
        shimmer: Float, motionPhase: Float = 0f,
        flare: Float = 0f,
        flareColor: Int = GhostSettings.DEFAULT_EYE_COLOR,
        primaryColor: Int = GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR,
        secondaryColor: Int = GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR,
        rustLevel: Float = 0f,
        rustFlakes: List<RustFlake> = emptyList(),
        frostLevel: Float = 0f,
        frostParticles: List<FrostParticle> = emptyList(),
        surgeLevel: Float = 0f,
        surgeFlare: Float = 0f,
        chargingSurgeFlare: Float = 0f,
        surgeSparks: List<SurgeSpark> = emptyList(),
        surgeArcs: List<SurgeArc> = emptyList(),
        cosmicLevel: Float = 0f,
        cosmicFlare: Float = 0f,
        cosmicMotes: List<CosmicMote> = emptyList(),
        floraLevel: Float = 0f,
        floraFlare: Float = 0f,
        floraParticles: List<FloraParticle> = emptyList(),
        solarLevel: Float = 0f,
        solarFlare: Float = 0f,
        scorchMarks: List<ScorchMark> = emptyList(),
        solarParticles: List<SolarParticle> = emptyList(),
    ) = Unit
}

class ClassicGhostShell : GhostShell {
    override fun draw(
        canvas: Canvas, center: PointF, radius: Float, paint: Paint,
        shimmer: Float, motionPhase: Float,
        flare: Float, backgroundSpin: Float,
        flareColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeLevel: Float,
        surgeFlare: Float,
        chargingSurgeFlare: Float,
        surgeArcs: List<SurgeArc>,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
        solarParticles: List<SolarParticle>,
    ) {
        if (radius <= 0f) return
        val clampedFlare = flare.coerceIn(0f, 1f)
        val clampedRust = rustLevel.coerceIn(0f, 1f)
        val clampedFrost = frostLevel.coerceIn(0f, 1f)
        val clampedSurge = surgeLevel.coerceIn(0f, 1f)
        val clampedSurgeFlare = surgeFlare.coerceIn(0f, 1f)
        val clampedChargingSurge = (chargingSurgeFlare * clampedSurge).coerceIn(0f, 1f)
        val effectiveSurgeFlare = maxOf(clampedSurgeFlare, clampedChargingSurge)
        val clampedCosmic = cosmicLevel.coerceIn(0f, 1f)
        val clampedCosmicFlare = cosmicFlare.coerceIn(0f, 1f)
        val clampedFlora = floraLevel.coerceIn(0f, 1f)
        val clampedFloraFlare = floraFlare.coerceIn(0f, 1f)
        val clampedSolar = solarLevel.coerceIn(0f, 1f)
        val clampedSolarFlare = solarFlare.coerceIn(0f, 1f)

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = ShellMotion.at(motionPhase)

                if (clampedFrost > 0.02f) {
                    drawFrostAura(this, paint, shimmer, clampedFrost)
                }
                if (clampedCosmic > 0.01f) {
                    drawCosmicAura(this, paint, shimmer, primaryColor, clampedCosmic, clampedCosmicFlare)
                }
                if (clampedFlora > 0.02f) {
                    drawFloraAura(this, paint, shimmer, clampedFlora, clampedFloraFlare)
                }
                if (clampedSolar > 0.01f) {
                    drawSolarAura(this, paint, shimmer, clampedSolar, clampedSolarFlare)
                    drawSolarBackFlames(this, paint, shimmer, clampedSolar, clampedSolarFlare, solarParticles)
                }
                if (clampedSurge > 0.01f) {
                    drawSurgeBackStatic(
                        this, paint, shimmer, flareColor, clampedSurge, effectiveSurgeFlare,
                        surgeArcs.filter { !it.foreground },
                    )
                    if (clampedChargingSurge > 0.02f) {
                        drawChargingSurgeBackField(this, paint, shimmer, flareColor, clampedChargingSurge, clampedFlare)
                    }
                }

                // Draw exact copies of the front segments for the rear, mirrored
                withSave {
                    // "Spinning top" effect: stop at rightful spots (multiples of 360), fire in opposite directions at extreme speed.
                    val rotations = 12f
                    val totalDegrees = rotations * 360f

                    val pPhase = motionPhase
                    val topRotation = when {
                        pPhase < 0.15f -> 0f
                        pPhase < 0.3f -> {
                            val t = (pPhase - 0.15f) / 0.15f
                            val t2 = t * 2f
                            val ease = if (t2 < 1f) 0.5f * t2 * t2 * t2 * t2 * t2 else {
                                val t2m2 = t2 - 2f
                                0.5f * (t2m2 * t2m2 * t2m2 * t2m2 * t2m2 + 2f)
                            }
                            ease * totalDegrees
                        }

                        pPhase < 0.65f -> totalDegrees
                        pPhase < 0.8f -> {
                            val t = (pPhase - 0.65f) / 0.15f
                            val t2 = t * 2f
                            val ease = if (t2 < 1f) 0.5f * t2 * t2 * t2 * t2 * t2 else {
                                val t2m2 = t2 - 2f
                                0.5f * (t2m2 * t2m2 * t2m2 * t2m2 * t2m2 + 2f)
                            }
                            totalDegrees - (ease * totalDegrees)
                        }

                        else -> 0f
                    }
                    val dynamoOffset = if (clampedChargingSurge > 0.01f) {
                        val pulseAngle = sin(shimmer * 18.0 * PI).toFloat() * 7f * clampedChargingSurge
                        -backgroundSpin * 1.45f * clampedChargingSurge + 45f * clampedChargingSurge + pulseAngle
                    } else {
                        0f
                    }
                    val rearScale = 0.85f + 0.11f * clampedChargingSurge
                    rotate(topRotation + backgroundSpin + dynamoOffset)
                    // Mirror left/right to face "away" (reverses lighting) and scale down slightly for depth
                    scale(-rearScale, rearScale)
                    drawWing(this, paint, 1f, motion.right, shimmer, clampedFlare, primaryColor, clampedRust, clampedFrost, flareColor, clampedSurge * 0.55f, effectiveSurgeFlare, clampedCosmic * 0.65f, clampedCosmicFlare, clampedFlora * 0.72f, clampedFloraFlare, clampedSolar * 0.65f, clampedSolarFlare, chargingSurgeFlare = clampedChargingSurge * 0.6f)
                    drawWing(this, paint, -1f, motion.left, shimmer, clampedFlare, primaryColor, clampedRust, clampedFrost, flareColor, clampedSurge * 0.55f, effectiveSurgeFlare, clampedCosmic * 0.65f, clampedCosmicFlare, clampedFlora * 0.72f, clampedFloraFlare, clampedSolar * 0.65f, clampedSolarFlare, chargingSurgeFlare = clampedChargingSurge * 0.6f)
                    drawVerticalPlate(this, paint, isTop = true, motion.top, shimmer, clampedFlare, primaryColor, secondaryColor, clampedRust, clampedFrost, flareColor, clampedSurge * 0.55f, effectiveSurgeFlare, clampedCosmic * 0.65f, clampedCosmicFlare, clampedFlora * 0.72f, clampedFloraFlare, clampedSolar * 0.65f, clampedSolarFlare, chargingSurgeFlare = clampedChargingSurge * 0.6f)
                    drawVerticalPlate(this, paint, isTop = false, motion.bottom, shimmer, clampedFlare, primaryColor, secondaryColor, clampedRust, clampedFrost, flareColor, clampedSurge * 0.55f, effectiveSurgeFlare, clampedCosmic * 0.65f, clampedCosmicFlare, clampedFlora * 0.72f, clampedFloraFlare, clampedSolar * 0.65f, clampedSolarFlare, chargingSurgeFlare = clampedChargingSurge * 0.6f)
                }

                // Energy flare radiating from behind the core when gyro movement excites the shell
                if (clampedFlare > 0.01f) {
                    val glowAlpha = (clampedFlare * (135f + 55f * clampedChargingSurge)).toInt().coerceIn(0, 255)
                    val red = android.graphics.Color.red(flareColor)
                    val green = android.graphics.Color.green(flareColor)
                    val blue = android.graphics.Color.blue(flareColor)
                    val glowRadius = 2.35f + 0.85f * clampedChargingSurge
                    paint.style = Paint.Style.FILL
                    paint.color = android.graphics.Color.WHITE
                    paint.shader = android.graphics.RadialGradient(
                        0f, 0f, glowRadius,
                        intArrayOf(
                            android.graphics.Color.argb(glowAlpha, red, green, blue),
                            android.graphics.Color.argb((glowAlpha * 0.45f).toInt(), red, green, blue),
                            android.graphics.Color.argb(0, red, green, blue)
                        ),
                        floatArrayOf(0.45f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    drawCircle(0f, 0f, glowRadius, paint)
                    paint.shader = null
                }

                // Draw Front Wings
                drawWing(this, paint, 1f, motion.right, shimmer, clampedFlare, primaryColor, clampedRust, clampedFrost, flareColor, clampedSurge, effectiveSurgeFlare, clampedCosmic, clampedCosmicFlare, clampedFlora, clampedFloraFlare, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.RIGHT_WING }, clampedChargingSurge)
                drawWing(this, paint, -1f, motion.left, shimmer, clampedFlare, primaryColor, clampedRust, clampedFrost, flareColor, clampedSurge, effectiveSurgeFlare, clampedCosmic, clampedCosmicFlare, clampedFlora, clampedFloraFlare, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.LEFT_WING }, clampedChargingSurge)

                // The core sphere representing the inner housing
                val coreRadius = 1.6f
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.WHITE
                paint.shader = android.graphics.RadialGradient(
                    -coreRadius * 0.3f, -coreRadius * 0.3f, coreRadius * 1.3f,
                    intArrayOf(0xff788b99.toInt(), 0xff25323a.toInt(), 0xff04070a.toInt()),
                    floatArrayOf(0f, 0.4f, 1f),
                    Shader.TileMode.CLAMP
                )
                drawCircle(0f, 0f, coreRadius, paint)

                // Add subtle panel lines/details to the sphere to make it look mechanical
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.color = 0x8004070a.toInt()
                paint.strokeWidth = 0.02f
                drawCircle(0f, 0f, coreRadius * 0.85f, paint)
                drawLine(-coreRadius, 0f, coreRadius, 0f, paint)
                drawLine(0f, -coreRadius, 0f, coreRadius, paint)
                if (clampedRust > 0.01f) {
                    drawCoreRust(this, paint, coreRadius, clampedRust)
                }
                if (clampedFrost > 0.01f) {
                    drawCoreFrost(this, paint, coreRadius, clampedFrost)
                }
                if (clampedSurge > 0.01f) {
                    drawCoreSurge(this, paint, coreRadius, flareColor, clampedSurge, effectiveSurgeFlare, surgeArcs)
                }
                if (clampedCosmic > 0.01f) {
                    drawCoreCosmic(this, paint, coreRadius, shimmer, primaryColor, clampedCosmic, clampedCosmicFlare)
                }
                if (clampedFlora > 0.01f) {
                    drawCoreFlora(this, paint, coreRadius, shimmer, clampedFlora, clampedFloraFlare)
                }
                if (clampedSolar > 0.01f) {
                    drawCoreSolar(this, paint, coreRadius, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.CORE })
                }
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = 0xff1a222a.toInt()
                drawCircle(0f, 0f, 1.14f, paint)
                paint.style = Paint.Style.STROKE
                paint.color = when {
                    clampedCosmic > 0.01f -> blendColor(0xff5b6872.toInt(), 0xffa6e4ff.toInt(), clampedCosmic * (0.55f + 0.3f * clampedCosmicFlare))
                    clampedFlora > 0.01f -> blendColor(0xff5b6872.toInt(), 0xff4b8744.toInt(), clampedFlora * 0.42f)
                    clampedSolar > 0.01f -> blendColor(0xff5b6872.toInt(), 0xffff922b.toInt(), clampedSolar * (0.35f + 0.45f * clampedSolarFlare))
                    else -> 0xff5b6872.toInt()
                }
                paint.strokeWidth = 0.09f
                drawCircle(0f, 0f, 1.13f, paint)
                paint.color = if (clampedCosmic > 0.01f) {
                    blendColor(0xff303e48.toInt(), 0xff62b6ea.toInt(), clampedCosmic * 0.45f)
                } else {
                    0xff303e48.toInt()
                }
                paint.strokeWidth = 0.04f
                drawCircle(0f, 0f, 1.02f, paint)
            } finally {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.WHITE
                paint.strokeCap = Paint.Cap.BUTT
                paint.strokeJoin = Paint.Join.MITER
            }
        }
    }

    override fun drawForeground(
        canvas: Canvas, center: PointF, radius: Float, paint: Paint,
        shimmer: Float, motionPhase: Float, flare: Float,
        flareColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        rustFlakes: List<RustFlake>,
        frostLevel: Float,
        frostParticles: List<FrostParticle>,
        surgeLevel: Float,
        surgeFlare: Float,
        chargingSurgeFlare: Float,
        surgeSparks: List<SurgeSpark>,
        surgeArcs: List<SurgeArc>,
        cosmicLevel: Float,
        cosmicFlare: Float,
        cosmicMotes: List<CosmicMote>,
        floraLevel: Float,
        floraFlare: Float,
        floraParticles: List<FloraParticle>,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
        solarParticles: List<SolarParticle>,
    ) {
        if (radius <= 0f) return
        val clampedFlare = flare.coerceIn(0f, 1f)
        val clampedRust = rustLevel.coerceIn(0f, 1f)
        val clampedFrost = frostLevel.coerceIn(0f, 1f)
        val clampedSurge = surgeLevel.coerceIn(0f, 1f)
        val clampedSurgeFlare = surgeFlare.coerceIn(0f, 1f)
        val clampedChargingSurge = (chargingSurgeFlare * clampedSurge).coerceIn(0f, 1f)
        val effectiveSurgeFlare = maxOf(clampedSurgeFlare, clampedChargingSurge)
        val clampedCosmic = cosmicLevel.coerceIn(0f, 1f)
        val clampedCosmicFlare = cosmicFlare.coerceIn(0f, 1f)
        val clampedFlora = floraLevel.coerceIn(0f, 1f)
        val clampedFloraFlare = floraFlare.coerceIn(0f, 1f)
        val clampedSolar = solarLevel.coerceIn(0f, 1f)
        val clampedSolarFlare = solarFlare.coerceIn(0f, 1f)

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = ShellMotion.at(motionPhase)
                drawVerticalPlate(this, paint, isTop = true, motion.top, shimmer, clampedFlare, primaryColor, secondaryColor, clampedRust, clampedFrost, flareColor, clampedSurge, effectiveSurgeFlare, clampedCosmic, clampedCosmicFlare, clampedFlora, clampedFloraFlare, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.TOP_PLATE }, clampedChargingSurge)
                drawVerticalPlate(this, paint, isTop = false, motion.bottom, shimmer, clampedFlare, primaryColor, secondaryColor, clampedRust, clampedFrost, flareColor, clampedSurge, effectiveSurgeFlare, clampedCosmic, clampedCosmicFlare, clampedFlora, clampedFloraFlare, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.BOTTOM_PLATE }, clampedChargingSurge)
                if (clampedFrost > 0.04f) {
                    drawEyeOverhangFrost(this, paint, clampedFrost)
                }
                if (clampedSurge > 0.01f) {
                    if (clampedChargingSurge > 0.02f) {
                        drawChargingSurgeForegroundCage(this, paint, shimmer, flareColor, clampedChargingSurge, clampedFlare)
                    }
                    drawStaticArcs(
                        this, paint, flareColor, clampedSurge, effectiveSurgeFlare,
                        surgeArcs.filter { it.foreground },
                    )
                }
                if (rustFlakes.isNotEmpty()) {
                    drawRustFlakes(this, paint, rustFlakes)
                }
                if (frostParticles.isNotEmpty()) {
                    drawFrostParticles(this, paint, frostParticles)
                }
                if (surgeSparks.isNotEmpty()) {
                    drawSurgeSparks(this, paint, flareColor, surgeSparks)
                }
                if (cosmicMotes.isNotEmpty()) {
                    drawCosmicMotes(this, paint, shimmer, cosmicMotes, clampedCosmicFlare)
                }
                if (floraParticles.isNotEmpty()) {
                    drawFloraParticles(this, paint, floraParticles)
                }
                if (solarParticles.isNotEmpty()) {
                    drawSolarParticles(this, paint, solarParticles)
                }
            } finally {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.WHITE
                paint.strokeCap = Paint.Cap.BUTT
                paint.strokeJoin = Paint.Join.MITER
            }
        }
    }

    private fun drawVerticalPlate(
        canvas: Canvas,
        paint: Paint,
        isTop: Boolean,
        depth: Float,
        shimmer: Float = 0f,
        flare: Float = 0f,
        primaryColor: Int = GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR,
        secondaryColor: Int = GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR,
        rustLevel: Float = 0f,
        frostLevel: Float = 0f,
        surgeColor: Int = GhostSettings.DEFAULT_EYE_COLOR,
        surgeLevel: Float = 0f,
        surgeFlare: Float = 0f,
        cosmicLevel: Float = 0f,
        cosmicFlare: Float = 0f,
        floraLevel: Float = 0f,
        floraFlare: Float = 0f,
        solarLevel: Float = 0f,
        solarFlare: Float = 0f,
        scorchMarks: List<ScorchMark> = emptyList(),
        chargingSurgeFlare: Float = 0f,
    ) {
        canvas.save()
        try {
            val direction = if (isTop) -1f else 1f
            val buildup = maxOf(rustLevel, frostLevel)
            val stiffness = 1f - buildup * 0.62f
            val effectiveDepth = depth * stiffness
            val effectiveFlare = flare * (1f - buildup * 0.35f)
            val nod = effectiveDepth * if (isTop) 0.25f else 0.5f
            val dynamoBuzz = if (chargingSurgeFlare > 0.01f) {
                sin(shimmer * 44.0 * PI + direction).toFloat() * 0.032f * chargingSurgeFlare
            } else {
                0f
            }
            val dynamoLift = chargingSurgeFlare * 0.28f
            // REDUCED PROTRUSION
            // We want the plates to hug the sphere tighter when they fold down, and flare outward on movement
            canvas.translate(
                dynamoBuzz,
                direction * (nod * 0.15f + effectiveFlare * 0.48f + dynamoLift),
            )
            if (chargingSurgeFlare > 0.01f) {
                // Counter-torqued pinwheel cant during overcharged electrical surge flare
                val cantDeg = direction * (11.5f + sin(shimmer * 22.0 * PI).toFloat() * 2.5f) * chargingSurgeFlare
                canvas.rotate(cantDeg, 0f, direction * 1.25f)
            }
            canvas.scale(
                1f - nod * 0.05f + effectiveFlare * 0.08f + chargingSurgeFlare * 0.05f,
                1f + nod * 0.25f + effectiveFlare * 0.12f + chargingSurgeFlare * 0.06f,
                0f,
                direction * 1.1f
            )

            // DRAW INNER THICKNESS (VISIBLE WHEN EXTENDED)
            // Make them match the mechanical core
            if (isTop) {
                // Inner walls for Top Plate connecting to the sphere
                // The front inner edge is: (-1.02, -1.04) -> (0, -1.83) -> (1.02, -1.04)
                // Side thickness walls for Top Plate
                panel(canvas, paint, 0xff465561.toInt(), 0xff1f2b34.toInt(),
                    1.84f, -1.98f, 1.02f, -1.04f, 0.7f, -0.6f, 1.3f, -1.15f)
                panel(canvas, paint, 0xff2a363f.toInt(), 0xff10171d.toInt(),
                    -1.84f, -1.98f, -1.02f, -1.04f, -0.7f, -0.6f, -1.3f, -1.15f)
            } else {
                // Side thickness walls for Bottom Plate
                panel(canvas, paint, 0xff465561.toInt(), 0xff1f2b34.toInt(),
                    1.84f, 1.98f, 1.02f, 1.04f, 0.7f, 0.6f, 1.3f, 1.15f)
                panel(canvas, paint, 0xff2a363f.toInt(), 0xff10171d.toInt(),
                    -1.84f, 1.98f, -1.02f, 1.04f, -0.7f, 0.6f, -1.3f, 1.15f)
            }

            val plate = if (isTop) {
                polygon(-0.43f, -3.65f, 0.43f, -3.65f, 1.84f, -1.98f,
                    1.02f, -1.04f, 0f, -1.35f, -1.02f, -1.04f, -1.84f, -1.98f)
            } else {
                polygon(-1.02f, 1.04f, 0f, 1.35f, 1.02f, 1.04f,
                    1.84f, 1.98f, 0.43f, 3.65f, -0.43f, 3.65f, -1.84f, 1.98f)
            }
            tintedPanel(
                canvas, paint, plate,
                if (isTop) 0xfff9fafb.toInt() else 0xffe6ecf1.toInt(),
                if (isTop) 0xffa8b4bf.toInt() else 0xff8998a5.toInt(),
                primaryColor,
                rustLevel,
                frostLevel,
            )
            if (isTop) {
                tintedPanel(canvas, paint, primaryColor, rustLevel, frostLevel, 0xfff9fafc.toInt(), 0xffc7d0d8.toInt(),
                    0f, -3.38f, 0.43f, -3.65f, 1.84f, -1.98f, 1.02f, -1.04f, 0f, -1.35f)
                panel(canvas, paint, 0xff607785.toInt(), 0xff263c4b.toInt(),
                    -1.02f, -1.04f, 0f, -1.35f, 1.02f, -1.04f,
                    0.91f, -0.99f, 0f, -1.4f, -0.91f, -0.99f)
            } else {
                tintedPanel(canvas, paint, primaryColor, rustLevel, frostLevel, 0xffd5dee6.toInt(), 0xfff5f8fa.toInt(),
                    -1.02f, 1.04f, 0f, 1.35f, 0f, 3.38f, -0.43f, 3.65f, -1.84f, 1.98f)
                tintedPanel(canvas, paint, primaryColor, rustLevel, frostLevel, 0xfff4f8fa.toInt(), 0xff9baebb.toInt(),
                    -1.02f, 1.04f, 0f, 1.35f, 1.02f, 1.04f,
                    0.93f, 1.22f, 0f, 1.8f, -0.93f, 1.22f)
            }
            if (cosmicLevel > 0.01f) {
                drawPlateCosmic(canvas, paint, plate, isTop, shimmer, primaryColor, cosmicLevel, cosmicFlare)
            }
            for (side in listOf(-1f, 1f)) {
                canvas.withScale(side, 1f) {
                    if (isTop) {
                        val bevelLight = if (cosmicLevel > 0.01f) {
                            blendColor(0xfffbfdff.toInt(), 0xff93d8fa.toInt(), cosmicLevel * 0.85f)
                        } else {
                            0xfffbfdff.toInt()
                        }
                        val bevelDark = if (cosmicLevel > 0.01f) {
                            blendColor(0xffc2cdd8.toInt(), 0xff1e4d78.toInt(), cosmicLevel * 0.88f)
                        } else {
                            0xffc2cdd8.toInt()
                        }
                        val bevelPath = polygon(0.43f, -3.65f, 1.84f, -1.98f, 1.75f, -1.98f, 0.34f, -3.55f)
                        tintedPanel(this, paint, bevelPath, bevelLight, bevelDark, primaryColor, rustLevel, frostLevel)
                        if (cosmicLevel > 0.01f) {
                            drawCosmicTrimWeather(this, paint, bevelPath, cosmicLevel, seedOffset = if (side > 0f) 11 else 29)
                        }
                        panel(
                            this, paint, 0xff44515a.toInt(), 0xff18252d.toInt(),
                            1.28f, -1.69f, 1.56f, -1.99f, 1.64f, -1.91f, 1.36f, -1.62f
                        )
                    } else {
                        val bevelLight = if (cosmicLevel > 0.01f) {
                            blendColor(0xffdbe4ed.toInt(), 0xff7ec8f2.toInt(), cosmicLevel * 0.85f)
                        } else {
                            0xffdbe4ed.toInt()
                        }
                        val bevelDark = if (cosmicLevel > 0.01f) {
                            blendColor(0xff879aa9.toInt(), 0xff15385a.toInt(), cosmicLevel * 0.9f)
                        } else {
                            0xff879aa9.toInt()
                        }
                        val bevelPath = polygon(1.84f, 1.98f, 0.43f, 3.65f, 0.34f, 3.55f, 1.75f, 1.98f)
                        tintedPanel(this, paint, bevelPath, bevelLight, bevelDark, primaryColor, rustLevel, frostLevel)
                        if (cosmicLevel > 0.01f) {
                            drawCosmicTrimWeather(this, paint, bevelPath, cosmicLevel, seedOffset = if (side > 0f) 41 else 59)
                        }
                        panel(
                            this, paint, 0xff44515a.toInt(), 0xff18252d.toInt(),
                            1.28f, 1.69f, 1.56f, 1.99f, 1.64f, 1.91f, 1.36f, 1.62f
                        )
                    }
                }
            }
            if (isTop) {
                drawTipPanel(
                    canvas, paint, secondaryColor, rustLevel, frostLevel, cosmicLevel,
                    -0.43f, -3.65f, 0.43f, -3.65f, 0.53f, -3.48f, 0f, -3.11f, -0.53f, -3.48f
                )
                if (cosmicLevel <= 0.25f) {
                    weatherPlate(canvas, paint, plate, 0.35f, -2.05f, 0.4f)
                }
            } else {
                drawTipPanel(
                    canvas, paint, secondaryColor, rustLevel, frostLevel, cosmicLevel,
                    -0.43f, 3.65f, 0.43f, 3.65f, 0.53f, 3.48f, 0f, 3.11f, -0.53f, 3.48f
                )
                if (cosmicLevel <= 0.25f) {
                    weatherPlate(canvas, paint, plate, -0.95f, 2.15f, 0.5f)
                }
            }
            if (rustLevel > 0.01f) {
                drawPlateRust(canvas, paint, plate, isTop, rustLevel)
            }
            if (frostLevel > 0.01f) {
                drawPlateFrost(canvas, paint, plate, isTop, frostLevel)
            }
            if (surgeLevel > 0.01f) {
                drawSurgeRim(canvas, paint, plate, surgeColor, surgeLevel, surgeFlare)
            }
            if (floraLevel > 0.01f) {
                drawPlateFlora(canvas, paint, plate, isTop, shimmer, floraLevel, floraFlare)
            }
            if (solarLevel > 0.01f) {
                drawPlateSolar(canvas, paint, plate, solarLevel, solarFlare, scorchMarks)
            }
        } finally {
            canvas.restore()
        }
    }

    private fun drawWing(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        depth: Float,
        shimmer: Float = 0f,
        flare: Float = 0f,
        primaryColor: Int = GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR,
        rustLevel: Float = 0f,
        frostLevel: Float = 0f,
        surgeColor: Int = GhostSettings.DEFAULT_EYE_COLOR,
        surgeLevel: Float = 0f,
        surgeFlare: Float = 0f,
        cosmicLevel: Float = 0f,
        cosmicFlare: Float = 0f,
        floraLevel: Float = 0f,
        floraFlare: Float = 0f,
        solarLevel: Float = 0f,
        solarFlare: Float = 0f,
        scorchMarks: List<ScorchMark> = emptyList(),
        chargingSurgeFlare: Float = 0f,
    ) {
        canvas.withScale(side, 1f) {
            try {
                val buildup = maxOf(rustLevel, frostLevel)
                val stiffness = 1f - buildup * 0.62f
                val effectiveDepth = depth * stiffness
                val effectiveFlare = flare * (1f - buildup * 0.35f)
                val dynamoBuzz = if (chargingSurgeFlare > 0.01f) {
                    sin(shimmer * 48.0 * PI + side).toFloat() * 0.035f * chargingSurgeFlare
                } else {
                    0f
                }
                val dynamoPush = chargingSurgeFlare * 0.30f
                translate(effectiveDepth * 0.12f + effectiveFlare * 0.45f + dynamoPush, dynamoBuzz)
                scale(
                    1f + effectiveDepth * 0.06f + effectiveFlare * 0.08f + chargingSurgeFlare * 0.06f,
                    1f + effectiveDepth * 0.035f + effectiveFlare * 0.05f + chargingSurgeFlare * 0.04f,
                    1.1f,
                    0f
                )
                val sweepDeg = effectiveDepth * 2f + effectiveFlare * 5f +
                    chargingSurgeFlare * (13.5f + sin(shimmer * 22.0 * PI).toFloat() * 2.5f)
                rotate(sweepDeg, 1.1f, 0f)
                // Main Wing Faces
                val upperWing = polygon(
                    1.02f, -1.04f, 1.84f, -1.98f, 3.8f, -0.39f,
                    3.8f, -0.19f, 1.73f, -0.19f
                )
                val lowerWing = polygon(
                    1.73f, 0.19f, 3.8f, 0.19f, 3.8f, 0.39f,
                    1.84f, 1.98f, 1.02f, 1.04f
                )
                tintedPanel(
                    this, paint, upperWing, 0xfff9fafb.toInt(), 0xffbac5ce.toInt(),
                    primaryColor, rustLevel, frostLevel
                )
                tintedPanel(
                    this, paint, lowerWing, 0xffa2adb7.toInt(), 0xff46545f.toInt(),
                    primaryColor, rustLevel, frostLevel
                )
                if (cosmicLevel > 0.01f) {
                    drawWingCosmic(this, paint, side, upperWing, lowerWing, shimmer, primaryColor, cosmicLevel, cosmicFlare)
                }
                val upperCollarLight = if (cosmicLevel > 0.01f) blendColor(0xffb7c5cf.toInt(), 0xff8ed6fa.toInt(), cosmicLevel * 0.85f) else 0xffb7c5cf.toInt()
                val upperCollarDark = if (cosmicLevel > 0.01f) blendColor(0xff566b78.toInt(), 0xff1e4e7a.toInt(), cosmicLevel * 0.88f) else 0xff566b78.toInt()
                tintedPanel(
                    this, paint, primaryColor, rustLevel, frostLevel, upperCollarLight, upperCollarDark,
                    1.02f, -1.04f, 1.73f, -0.19f, 1.55f, -0.19f, 0.92f, -0.93f
                )
                val lowerCollarLight = if (cosmicLevel > 0.01f) blendColor(0xffdbe5ed.toInt(), 0xff73bee8.toInt(), cosmicLevel * 0.85f) else 0xffdbe5ed.toInt()
                val lowerCollarDark = if (cosmicLevel > 0.01f) blendColor(0xff8396a4.toInt(), 0xff15395b.toInt(), cosmicLevel * 0.88f) else 0xff8396a4.toInt()
                tintedPanel(
                    this, paint, primaryColor, rustLevel, frostLevel, lowerCollarLight, lowerCollarDark,
                    0.92f, 0.93f, 1.55f, 0.19f, 1.73f, 0.19f, 1.02f, 1.04f
                )
                val wingBadgeLight = if (cosmicLevel > 0.01f) blendColor(0xffe1e9ee.toInt(), 0xff7dc7f0.toInt(), cosmicLevel * 0.85f) else 0xffe1e9ee.toInt()
                val wingBadgeDark = if (cosmicLevel > 0.01f) blendColor(0xff97a8b4.toInt(), 0xff1a4268.toInt(), cosmicLevel * 0.88f) else 0xff97a8b4.toInt()
                tintedPanel(
                    this, paint, primaryColor, rustLevel, frostLevel, wingBadgeLight, wingBadgeDark,
                    2.68f, -1.28f, 2.86f, -1.13f, 2.51f, -0.85f, 2.33f, -1f
                )
                paint.style = Paint.Style.FILL
                paint.color = chillColor(
                    oxidizeColor(tintPrimary(0xff7c8c96.toInt(), primaryColor), rustLevel),
                    frostLevel
                )
                drawCircle(2.72f, -1.18f, 0.025f, paint)
                drawCircle(2.48f, -0.98f, 0.025f, paint)
                if (rustLevel > 0.01f) {
                    drawWingRust(this, paint, upperWing, lowerWing, rustLevel)
                }
                if (frostLevel > 0.01f) {
                    drawWingFrost(this, paint, side, upperWing, lowerWing, frostLevel)
                }
                if (surgeLevel > 0.01f) {
                    drawSurgeRim(this, paint, upperWing, surgeColor, surgeLevel, surgeFlare)
                    drawSurgeRim(this, paint, lowerWing, surgeColor, surgeLevel, surgeFlare)
                }
                if (floraLevel > 0.01f) {
                    drawWingFlora(this, paint, side, upperWing, lowerWing, shimmer, floraLevel, floraFlare)
                }
                if (solarLevel > 0.01f) {
                    drawWingSolar(this, paint, upperWing, lowerWing, solarLevel, solarFlare, scorchMarks)
                }
            } finally {
            }
        }
    }

    private fun polygon(vararg points: Float): Path = Path().apply {
        moveTo(points[0], points[1])
        for (index in 2 until points.size step 2) lineTo(points[index], points[index + 1])
        close()
    }

    private fun panel(canvas: Canvas, paint: Paint, light: Int, dark: Int, vararg points: Float) {
        fillPanel(canvas, paint, polygon(*points), light, dark)
    }

    private fun tintedPanel(
        canvas: Canvas,
        paint: Paint,
        tintColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        light: Int,
        dark: Int,
        vararg points: Float,
    ) {
        tintedPanel(canvas, paint, polygon(*points), light, dark, tintColor, rustLevel, frostLevel)
    }

    private fun tintedPanel(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        light: Int,
        dark: Int,
        tintColor: Int,
        rustLevel: Float = 0f,
        frostLevel: Float = 0f,
    ) {
        val shadedLight = chillColor(oxidizeColor(tintPrimary(light, tintColor), rustLevel), frostLevel)
        val shadedDark = chillColor(oxidizeColor(tintPrimary(dark, tintColor), rustLevel), frostLevel)
        val stroke = if (tintColor == GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR && rustLevel <= 0.01f && frostLevel <= 0.01f) {
            0xff77848d.toInt()
        } else if (frostLevel > 0.2f && rustLevel <= 0.01f) {
            blendColor(panelStrokeFor(shadedDark), 0xffa8e8ff.toInt(), (frostLevel * 0.45f).coerceIn(0f, 0.5f))
        } else {
            panelStrokeFor(shadedDark)
        }
        fillPanel(canvas, paint, path, shadedLight, shadedDark, stroke)
    }

    private fun fillPanel(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        light: Int,
        dark: Int,
        strokeColor: Int = 0xff77848d.toInt(),
    ) {
        val bounds = RectF()
        path.computeBounds(bounds, true)
        paint.style = Paint.Style.FILL
        paint.color = 0xffffffff.toInt()
        paint.shader = LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom, light, dark, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.016f
        paint.color = strokeColor
        canvas.drawPath(path, paint)
    }

    private fun tintPrimary(baseColor: Int, primaryColor: Int): Int {
        if (primaryColor == GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR) return baseColor
        val br = android.graphics.Color.red(baseColor) / 255f
        val bg = android.graphics.Color.green(baseColor) / 255f
        val bb = android.graphics.Color.blue(baseColor) / 255f

        val pr = android.graphics.Color.red(primaryColor) / 255f
        val pg = android.graphics.Color.green(primaryColor) / 255f
        val pb = android.graphics.Color.blue(primaryColor) / 255f

        val baseLum = 0.299f * br + 0.587f * bg + 0.114f * bb
        val tintLum = 0.299f * pr + 0.587f * pg + 0.114f * pb
        val sheen = (baseLum - 0.35f).coerceAtLeast(0f) * 0.18f * (1f - tintLum)

        val r = ((br * pr + sheen) * 255f).toInt().coerceIn(0, 255)
        val g = ((bg * pg + sheen) * 255f).toInt().coerceIn(0, 255)
        val b = ((bb * pb + sheen) * 255f).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(r, g, b)
    }

    private fun drawTipPanel(
        canvas: Canvas,
        paint: Paint,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        cosmicLevel: Float,
        vararg points: Float,
    ) {
        val tipPath = polygon(*points)
        var light: Int
        var dark: Int
        var stroke: Int
        if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
            light = chillColor(oxidizeColor(0xffd88b3b.toInt(), rustLevel * 0.7f), frostLevel * 0.75f)
            dark = chillColor(oxidizeColor(0xff934d23.toInt(), rustLevel * 0.7f), frostLevel * 0.75f)
            stroke = if (rustLevel <= 0.01f && frostLevel <= 0.01f) 0xff77848d.toInt() else panelStrokeFor(dark)
        } else {
            val lum = luminance(secondaryColor)
            val baseLight = if (lum < 0.12f) {
                blendColor(secondaryColor, android.graphics.Color.WHITE, 0.14f)
            } else {
                secondaryColor
            }
            val baseDark = if (lum < 0.12f) {
                secondaryColor
            } else {
                blendColor(secondaryColor, 0xff160d08.toInt(), 0.42f)
            }
            light = chillColor(oxidizeColor(baseLight, rustLevel * 0.7f), frostLevel * 0.75f)
            dark = chillColor(oxidizeColor(baseDark, rustLevel * 0.7f), frostLevel * 0.75f)
            stroke = panelStrokeFor(dark)
        }
        if (cosmicLevel > 0.01f) {
            val cosmicMetalLight = if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
                0xff8fd4f8.toInt()
            } else {
                blendColor(0xff8fd4f8.toInt(), light, 0.28f)
            }
            val cosmicMetalDark = if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
                0xff163a5c.toInt()
            } else {
                blendColor(0xff163a5c.toInt(), dark, 0.28f)
            }
            light = blendColor(light, cosmicMetalLight, (cosmicLevel * 0.92f).coerceIn(0f, 1f))
            dark = blendColor(dark, cosmicMetalDark, (cosmicLevel * 0.92f).coerceIn(0f, 1f))
            stroke = blendColor(stroke, 0xff8ed6fb.toInt(), (cosmicLevel * 0.65f).coerceIn(0f, 0.8f))
        }
        fillPanel(canvas, paint, tipPath, light, dark, stroke)
        if (cosmicLevel > 0.05f) {
            drawCosmicTrimWeather(canvas, paint, tipPath, cosmicLevel, seedOffset = 73)
        }
    }

    private fun oxidizeColor(color: Int, rustLevel: Float): Int {
        if (rustLevel <= 0.001f) return color
        return blendColor(color, 0xff6b3316.toInt(), (rustLevel * 0.28f).coerceIn(0f, 0.45f))
    }

    private fun chillColor(color: Int, frostLevel: Float): Int {
        if (frostLevel <= 0.001f) return color
        return blendColor(color, 0xffccefff.toInt(), (frostLevel * 0.28f).coerceIn(0f, 0.42f))
    }

    private fun drawFrostAura(canvas: Canvas, paint: Paint, shimmer: Float, frostLevel: Float) {
        val baseAngle = shimmer * 2.0 * kotlin.math.PI
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            0.35f, 0.1f, 3.1f,
            intArrayOf(
                android.graphics.Color.argb((82f * frostLevel).toInt().coerceIn(0, 255), 0x8a, 0xe8, 0xff),
                android.graphics.Color.argb((38f * frostLevel).toInt().coerceIn(0, 255), 0x3b, 0xaf, 0xe0),
                android.graphics.Color.argb(0, 0x3b, 0xaf, 0xe0),
            ),
            floatArrayOf(0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0.35f, 0.1f, 3.1f, paint)

        // Wispy cold vapor drifting upward/leftward off the chilled shell
        for (i in 0 until 5) {
            val angle = baseAngle * (if (i % 2 == 0) 0.45 else -0.45) + i * (2.0 * kotlin.math.PI / 5.0) - 0.65
            val r = 1.75f + 0.38f * kotlin.math.sin(baseAngle + i * 1.3).toFloat()
            val cx = (r * kotlin.math.cos(angle)).toFloat() - 0.25f * frostLevel
            val cy = (r * kotlin.math.sin(angle)).toFloat() - 0.18f * frostLevel
            val puffR = 0.95f + 0.35f * frostLevel
            val puffAlpha = (56f * frostLevel * (0.72f + 0.28f * kotlin.math.cos(baseAngle * 2.0 + i).toFloat())).toInt().coerceIn(0, 255)
            paint.shader = android.graphics.RadialGradient(
                cx, cy, puffR,
                intArrayOf(
                    android.graphics.Color.argb(puffAlpha, 0xdc, 0xf6, 0xff),
                    android.graphics.Color.argb((puffAlpha * 0.35f).toInt(), 0x70, 0xd6, 0xff),
                    android.graphics.Color.argb(0, 0x70, 0xd6, 0xff),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, puffR, paint)
        }
        paint.shader = null
    }

    private fun drawCoreFrost(canvas: Canvas, paint: Paint, coreRadius: Float, frostLevel: Float) {
        val growth = ((frostLevel - 0.08f) / 0.92f).coerceIn(0f, 1f)
        if (growth <= 0.01f) return
        paint.shader = null
        // Subtle cyan ice sheen & bristling rime crystals creeping up the right/bottom core housing
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.042f + 0.04f * growth
        paint.color = android.graphics.Color.argb((175f * growth).toInt().coerceIn(0, 255), 0xc8, 0xf5, 0xff)
        canvas.drawArc(-coreRadius * 0.85f, -coreRadius * 0.85f, coreRadius * 0.85f, coreRadius * 0.85f, -35f, 125f * growth, false, paint)
        paint.color = android.graphics.Color.argb((115f * growth).toInt().coerceIn(0, 255), 0x6c, 0xdc, 0xff)
        canvas.drawArc(-coreRadius * 0.85f, -coreRadius * 0.85f, coreRadius * 0.85f, coreRadius * 0.85f, 185f, 75f * growth, false, paint)

        // Small frost needles encroaching onto the right/bottom rim of the eye recess
        drawCoreRimFrostNeedles(canvas, paint, coreRadius * 0.72f, growth)
        paint.style = Paint.Style.FILL
    }

    private fun drawPlateFrost(canvas: Canvas, paint: Paint, plate: Path, isTop: Boolean, frostLevel: Float) {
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

    private fun drawWingFrost(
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
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            cx, cy, r,
            intArrayOf(
                android.graphics.Color.argb((175f * growth).toInt().coerceIn(0, 255), 0x86, 0xee, 0xff),
                android.graphics.Color.argb((125f * growth).toInt().coerceIn(0, 255), 0x3b, 0xb8, 0xe8),
                android.graphics.Color.argb(0, 0x3b, 0xb8, 0xe8),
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
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            cx, cy, r,
            intArrayOf(
                android.graphics.Color.argb((215f * growth).toInt().coerceIn(0, 255), 0xf2, 0xfc, 0xff),
                android.graphics.Color.argb((140f * growth).toInt().coerceIn(0, 255), 0x99, 0xe5, 0xff),
                android.graphics.Color.argb(0, 0x99, 0xe5, 0xff),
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
        val len = kotlin.math.hypot(dx, dy)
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
            val hash = kotlin.math.sin((i * 19.73 + x1 * 7.1 + y1 * 11.3)).toFloat()
            val spike = maxSpikeLen * growth * (0.45f + 0.55f * kotlin.math.abs(hash))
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
        paint.color = android.graphics.Color.argb((195f * growth).toInt().coerceIn(0, 255), 0xb4, 0xec, 0xff)
        canvas.drawPath(rimePath, paint)
        paint.color = android.graphics.Color.argb((220f * growth).toInt().coerceIn(0, 255), 0xf4, 0xfc, 0xff)
        canvas.drawPath(highlightPath, paint)
    }

    private fun drawEyeOverhangFrost(canvas: Canvas, paint: Paint, frostLevel: Float) {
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
                paint.color = android.graphics.Color.argb((185f * crackGrowth).toInt().coerceIn(0, 255), 0xe6, 0xfb, 0xff)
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
            val cos = kotlin.math.cos(rad).toFloat()
            val sin = kotlin.math.sin(rad).toFloat()
            val hash = kotlin.math.sin(i * 17.3 + startDeg * 0.3).toFloat()
            val spike = maxSpikeLen * growth * (0.42f + 0.58f * kotlin.math.abs(hash))
            val bx = radius * cos
            val by = radius * sin
            val halfW = 0.055f + 0.025f * growth
            val tx = -sin * halfW
            val ty = cos * halfW
            val tipX = bx - cos * spike + (-sin) * hash * 0.06f
            val tipY = by - sin * spike + cos * hash * 0.06f

            basePath.moveTo(bx - tx + cos * 0.04f, by - ty + sin * 0.04f)
            basePath.lineTo(tipX, tipY)
            basePath.lineTo(bx + tx + cos * 0.04f, by + ty + sin * 0.04f)
            basePath.close()

            if (i % 2 == 0) {
                tipPath.moveTo(bx - tx * 0.45f, by - ty * 0.45f)
                tipPath.lineTo(bx - cos * spike * 1.15f + (-sin) * hash * 0.06f, by - sin * spike * 1.15f + cos * hash * 0.06f)
                tipPath.lineTo(bx + tx * 0.4f, by + ty * 0.4f)
                tipPath.close()
            }
        }
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.argb((195f * growth).toInt().coerceIn(0, 255), 0x9c, 0xe5, 0xff)
        canvas.drawPath(basePath, paint)
        paint.color = android.graphics.Color.argb((225f * growth).toInt().coerceIn(0, 255), 0xf4, 0xfd, 0xff)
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
            val crystal = polygon(
                0f, -s * 1.22f,
                s * 0.48f, -s * 0.30f,
                s * 0.34f, s * 0.62f,
                -s * 0.36f, s * 0.58f,
                -s * 0.52f, -s * 0.24f,
            )
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = LinearGradient(
                -s * 0.45f, -s, s * 0.45f, s * 0.65f,
                android.graphics.Color.argb(alpha, 0xf2, 0xfd, 0xff),
                android.graphics.Color.argb((alpha * 0.92f).toInt(), 0x4b, 0xbc, 0xeb),
                Shader.TileMode.CLAMP
            )
            drawPath(crystal, paint)
            paint.shader = null

            // Shadowed right bevel
            paint.color = android.graphics.Color.argb((135f * growth).toInt().coerceIn(0, 255), 0x2d, 0x89, 0xbd)
            drawPath(polygon(0f, -s * 1.22f, s * 0.48f, -s * 0.30f, s * 0.34f, s * 0.62f, 0f, s * 0.22f), paint)

            // Crisp bright specular left/top facet
            paint.color = android.graphics.Color.argb((175f * growth).toInt().coerceIn(0, 255), 0xff, 0xff, 0xff)
            drawPath(polygon(0f, -s * 1.18f, -s * 0.48f, -s * 0.24f, -s * 0.04f, s * 0.14f), paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.013f
            paint.color = android.graphics.Color.argb((225f * growth).toInt().coerceIn(0, 255), 0xe8, 0xfc, 0xff)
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
            val spike = polygon(
                0f, -l,
                w, 0f,
                0f, l * 0.25f,
                -w, 0f,
            )
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = LinearGradient(
                -w, -l, w, 0f,
                android.graphics.Color.argb(alpha, 0xff, 0xff, 0xff),
                android.graphics.Color.argb(alpha, 0x6c, 0xd8, 0xfc),
                Shader.TileMode.CLAMP
            )
            drawPath(spike, paint)
            paint.shader = null
            paint.color = android.graphics.Color.argb((170f * growth).toInt().coerceIn(0, 255), 0xff, 0xff, 0xff)
            drawPath(polygon(0f, -l, 0f, l * 0.22f, -w * 0.9f, 0f), paint)
        }
    }

    private fun drawFrostParticles(canvas: Canvas, paint: Paint, particles: List<FrostParticle>) {
        paint.shader = null
        for (particle in particles) {
            val alpha = (particle.alpha * 255f).toInt().coerceIn(0, 255)
            if (particle.kind == FrostParticleKind.MIST) {
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.WHITE
                paint.shader = android.graphics.RadialGradient(
                    particle.x, particle.y, particle.size,
                    intArrayOf(
                        android.graphics.Color.argb(alpha, 0xd8, 0xf7, 0xff),
                        android.graphics.Color.argb(0, 0xd8, 0xf7, 0xff),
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
                paint.color = android.graphics.Color.argb(
                    alpha,
                    android.graphics.Color.red(baseColor),
                    android.graphics.Color.green(baseColor),
                    android.graphics.Color.blue(baseColor)
                )
                canvas.withSave {
                    translate(particle.x, particle.y)
                    rotate(particle.rotation)
                    val s = particle.size
                    val shard = polygon(
                        0f, -s * 1.1f,
                        s * 0.55f, -s * 0.15f,
                        s * 0.25f, s * 0.9f,
                        -s * 0.5f, s * 0.3f,
                    )
                    drawPath(shard, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 0.012f
                    paint.color = android.graphics.Color.argb(alpha, 0xff, 0xff, 0xff)
                    drawPath(shard, paint)
                }
            }
        }
        paint.shader = null
    }

    private fun drawPlateRust(canvas: Canvas, paint: Paint, plate: Path, isTop: Boolean, rustLevel: Float) {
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

    private fun drawWingRust(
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

    private fun drawCoreRust(canvas: Canvas, paint: Paint, coreRadius: Float, rustLevel: Float) {
        val growth = ((rustLevel - 0.15f) / 0.85f).coerceIn(0f, 1f)
        if (growth <= 0.01f) return
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.055f + 0.045f * growth
        paint.color = android.graphics.Color.argb((170f * growth).toInt().coerceIn(0, 255), 0x8a, 0x38, 0x14)
        canvas.drawArc(-coreRadius * 0.86f, -coreRadius * 0.86f, coreRadius * 0.86f, coreRadius * 0.86f, 20f, 85f * growth, false, paint)
        canvas.drawArc(-coreRadius * 0.86f, -coreRadius * 0.86f, coreRadius * 0.86f, coreRadius * 0.86f, 195f, 95f * growth, false, paint)
        paint.style = Paint.Style.FILL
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
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            cx, cy, r * 1.15f,
            intArrayOf(
                android.graphics.Color.argb((195f * growth).toInt().coerceIn(0, 255), 0xb8, 0x57, 0x1e),
                android.graphics.Color.argb((110f * growth).toInt().coerceIn(0, 255), 0x8c, 0x39, 0x14),
                android.graphics.Color.argb(0, 0x8c, 0x39, 0x14),
            ),
            floatArrayOf(0.15f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 1.15f, paint)
        paint.shader = null

        // Irregular inner burnt sienna & dark crust blobs
        paint.color = android.graphics.Color.argb((210f * growth).toInt().coerceIn(0, 255), 0x7a, 0x2e, 0x10)
        canvas.drawCircle(cx - r * 0.16f, cy + r * 0.10f, r * 0.44f, paint)
        canvas.drawCircle(cx + r * 0.24f, cy - r * 0.14f, r * 0.36f, paint)
        paint.color = android.graphics.Color.argb((220f * growth).toInt().coerceIn(0, 255), 0x45, 0x1a, 0x09)
        canvas.drawCircle(cx + r * 0.05f, cy + r * 0.04f, r * 0.24f, paint)
        canvas.drawCircle(cx - r * 0.34f, cy - r * 0.18f, r * 0.12f, paint)
        canvas.drawCircle(cx + r * 0.38f, cy + r * 0.22f, r * 0.10f, paint)
    }

    private fun drawRustFlakes(canvas: Canvas, paint: Paint, flakes: List<RustFlake>) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        for (flake in flakes) {
            val baseColor = when (flake.variant) {
                0 -> 0xffb8551f.toInt()
                1 -> 0xff7d3011.toInt()
                else -> 0xff4f1d0a.toInt()
            }
            val alpha = (flake.alpha * 255f).toInt().coerceIn(0, 255)
            paint.color = android.graphics.Color.argb(
                alpha,
                android.graphics.Color.red(baseColor),
                android.graphics.Color.green(baseColor),
                android.graphics.Color.blue(baseColor)
            )
            canvas.withSave {
                translate(flake.x, flake.y)
                rotate(flake.rotation)
                val s = flake.size
                drawPath(
                    polygon(-s, -s * 0.35f, s * 0.4f, -s * 0.85f, s, s * 0.3f, -s * 0.3f, s * 0.75f),
                    paint
                )
            }
        }
    }

    private fun drawSurgeRim(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
    ) {
        val r = android.graphics.Color.red(surgeColor)
        val g = android.graphics.Color.green(surgeColor)
        val b = android.graphics.Color.blue(surgeColor)
        val hotCore = blendColor(surgeColor, android.graphics.Color.WHITE, 0.45f + 0.45f * surgeFlare)

        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.MITER
        // Subtle hairline rim tint at rest; intensifies sharply when shaken
        val rimAlpha = ((44f + 165f * surgeFlare) * surgeLevel).toInt().coerceIn(0, 255)
        paint.strokeWidth = 0.022f + 0.016f * surgeFlare
        paint.color = android.graphics.Color.argb(rimAlpha, r, g, b)
        canvas.drawPath(path, paint)

        if (surgeFlare > 0.08f) {
            val coreAlpha = ((175f * surgeFlare) * surgeLevel).toInt().coerceIn(0, 255)
            paint.strokeWidth = 0.008f + 0.006f * surgeFlare
            paint.color = android.graphics.Color.argb(
                coreAlpha,
                android.graphics.Color.red(hotCore),
                android.graphics.Color.green(hotCore),
                android.graphics.Color.blue(hotCore),
            )
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawCoreSurge(
        canvas: Canvas,
        paint: Paint,
        coreRadius: Float,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        arcs: List<SurgeArc>,
    ) {
        val r = android.graphics.Color.red(surgeColor)
        val g = android.graphics.Color.green(surgeColor)
        val b = android.graphics.Color.blue(surgeColor)

        // Smooth ambient glow inside the core socket with subtle modulation from nearby arcs
        val nearCoreHeat = arcs.maxOfOrNull { arc ->
            val midX = (arc.x1 + arc.x2) * 0.5f
            val midY = (arc.y1 + arc.y2) * 0.5f
            if (kotlin.math.hypot(midX, midY) < 2.2f) arc.alpha * arc.intensity else 0f
        } ?: 0f
        val glowStrength = (0.18f + nearCoreHeat * 0.22f + surgeFlare * 0.72f).coerceIn(0f, 1f) * surgeLevel
        if (glowStrength > 0.01f) {
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = android.graphics.RadialGradient(
                0f, 0f, coreRadius * 1.12f,
                intArrayOf(
                    android.graphics.Color.argb((68f * glowStrength).toInt().coerceIn(0, 255), r, g, b),
                    android.graphics.Color.argb(0, r, g, b),
                ),
                floatArrayOf(0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(0f, 0f, coreRadius * 1.12f, paint)
            paint.shader = null
        }
    }

    private fun drawSurgeBackStatic(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        backgroundArcs: List<SurgeArc>,
    ) {
        val r = android.graphics.Color.red(surgeColor)
        val g = android.graphics.Color.green(surgeColor)
        val b = android.graphics.Color.blue(surgeColor)

        // Smooth, continuous ambient aura behind the shell (no binary on/off popping when arcs spawn/expire)
        val idleBreath = 0.85f + 0.15f * sin(shimmer * 2.0 * PI).toFloat()
        val glowAlpha = ((14f * idleBreath + 64f * surgeFlare) * surgeLevel).toInt().coerceIn(0, 255)
        if (glowAlpha > 1) {
            val auraRadius = 3.2f + 1.2f * surgeFlare
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = android.graphics.RadialGradient(
                0f, 0f, auraRadius,
                intArrayOf(
                    android.graphics.Color.argb(glowAlpha, r, g, b),
                    android.graphics.Color.argb((glowAlpha * 0.35f).toInt(), r, g, b),
                    android.graphics.Color.argb(0, r, g, b),
                ),
                floatArrayOf(0.25f, 0.65f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(0f, 0f, auraRadius, paint)
            paint.shader = null
        }

        if (backgroundArcs.isNotEmpty()) {
            drawStaticArcs(canvas, paint, surgeColor, surgeLevel, surgeFlare, backgroundArcs)
        }
    }

    /**
     * Distinct overcharged dynamo flare backdrop when Electrical Surge is active while charging:
     * pulsing electrified shockwave rings + 4 high-voltage Tesla conduit beams bridging core to plates.
     */
    private fun drawChargingSurgeBackField(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        surgeColor: Int,
        chargingSurgeFlare: Float,
        flare: Float,
    ) {
        val r = android.graphics.Color.red(surgeColor)
        val g = android.graphics.Color.green(surgeColor)
        val b = android.graphics.Color.blue(surgeColor)
        val plasmaCore = blendColor(surgeColor, 0xffd8fff4.toInt(), 0.72f)
        val pr = android.graphics.Color.red(plasmaCore)
        val pg = android.graphics.Color.green(plasmaCore)
        val pb = android.graphics.Color.blue(plasmaCore)
        val seedTick = (shimmer * 32f).toInt()

        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.BEVEL

        // 1. Two expanding electrified shockwave rings pulsing outward from the core
        for (ringIdx in 0 until 2) {
            val cycle = (shimmer * 2.6f + ringIdx * 0.5f) % 1f
            val ringRadius = 1.65f + cycle * (2.15f + 0.65f * chargingSurgeFlare)
            val ringEnv = kotlin.math.sin(cycle * PI).toFloat().coerceIn(0f, 1f) * chargingSurgeFlare
            if (ringEnv <= 0.04f) continue

            val ringPath = Path()
            val steps = 28
            for (s in 0..steps) {
                val t = s / steps.toFloat()
                val ang = t * 2.0 * PI + shimmer * 1.6 * PI * (if (ringIdx == 0) 1.0 else -1.0)
                val jag = (surgeHash(seedTick + ringIdx * 17, s % steps, 19) - 0.5f) * 0.22f * chargingSurgeFlare
                val rr = ringRadius + jag
                val px = (rr * cos(ang)).toFloat()
                val py = (rr * sin(ang)).toFloat()
                if (s == 0) ringPath.moveTo(px, py) else ringPath.lineTo(px, py)
            }
            ringPath.close()

            paint.strokeWidth = 0.095f * (0.6f + 0.4f * ringEnv)
            paint.color = android.graphics.Color.argb((85f * ringEnv).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(ringPath, paint)

            paint.strokeWidth = 0.026f
            paint.color = android.graphics.Color.argb((220f * ringEnv).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(ringPath, paint)

            paint.strokeWidth = 0.010f
            paint.color = android.graphics.Color.argb((235f * ringEnv).toInt().coerceIn(0, 255), pr, pg, pb)
            canvas.drawPath(ringPath, paint)
        }

        // 2. Four cardinal Tesla conduit beams bridging the core socket to each flared plate
        val reach = 2.45f + flare * 0.55f + chargingSurgeFlare * 0.55f
        val cardinalDirs = arrayOf(
            0f to -1f,
            1f to 0f,
            0f to 1f,
            -1f to 0f,
        )
        for ((idx, dir) in cardinalDirs.withIndex()) {
            val (dx, dy) = dir
            val startX = dx * 1.18f
            val startY = dy * 1.18f
            val endX = dx * reach
            val endY = dy * reach
            val conduitPath = Path()
            appendJaggedBolt(
                conduitPath,
                startX, startY, endX, endY,
                segments = 5,
                jitter = 0.14f + 0.12f * chargingSurgeFlare,
                seed = seedTick * 13 + idx * 31,
            )

            paint.strokeWidth = 0.09f * chargingSurgeFlare + 0.03f
            paint.color = android.graphics.Color.argb((95f * chargingSurgeFlare).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(conduitPath, paint)

            paint.strokeWidth = 0.026f
            paint.color = android.graphics.Color.argb((235f * chargingSurgeFlare).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(conduitPath, paint)

            paint.strokeWidth = 0.011f
            paint.color = android.graphics.Color.argb((245f * chargingSurgeFlare).toInt().coerceIn(0, 255), pr, pg, pb)
            canvas.drawPath(conduitPath, paint)
        }

        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
        paint.style = Paint.Style.FILL
    }

    /**
     * Orbital electric diamond cage arcing between the 4 flared armor tips while charging.
     */
    private fun drawChargingSurgeForegroundCage(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        surgeColor: Int,
        chargingSurgeFlare: Float,
        flare: Float,
    ) {
        val r = android.graphics.Color.red(surgeColor)
        val g = android.graphics.Color.green(surgeColor)
        val b = android.graphics.Color.blue(surgeColor)
        val plasmaCore = blendColor(surgeColor, android.graphics.Color.WHITE, 0.80f)
        val pr = android.graphics.Color.red(plasmaCore)
        val pg = android.graphics.Color.green(plasmaCore)
        val pb = android.graphics.Color.blue(plasmaCore)
        val seedTick = (shimmer * 28f).toInt()

        val tipReach = 3.55f + flare * 0.45f + chargingSurgeFlare * 0.38f
        val spinRad = Math.toRadians((10.0 * chargingSurgeFlare) + sin(shimmer * 22.0 * PI) * 2.5 * chargingSurgeFlare)
        val tips = Array(4) { i ->
            val angle = -PI / 2.0 + i * (PI / 2.0) + spinRad
            PointF(
                (tipReach * cos(angle)).toFloat(),
                (tipReach * sin(angle)).toFloat(),
            )
        }

        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.BEVEL

        for (i in 0 until 4) {
            val from = tips[i]
            val to = tips[(i + 1) % 4]
            val pulse = 0.55f + 0.45f * sin(shimmer * 20.0 * PI + i * 1.57).toFloat()
            val strength = (chargingSurgeFlare * pulse).coerceIn(0f, 1f)
            if (strength <= 0.05f) continue

            val arcPath = Path()
            appendJaggedBolt(
                arcPath,
                from.x, from.y, to.x, to.y,
                segments = 6,
                jitter = 0.24f + 0.16f * chargingSurgeFlare,
                seed = seedTick * 19 + i * 47,
            )

            paint.strokeWidth = 0.075f * strength + 0.02f
            paint.color = android.graphics.Color.argb((80f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(arcPath, paint)

            paint.strokeWidth = 0.020f
            paint.color = android.graphics.Color.argb((225f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(arcPath, paint)

            paint.strokeWidth = 0.008f
            paint.color = android.graphics.Color.argb((240f * strength).toInt().coerceIn(0, 255), pr, pg, pb)
            canvas.drawPath(arcPath, paint)
        }

        // Glowing discharge nodes at the 4 flared armor tips
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        for (i in 0 until 4) {
            val tip = tips[i]
            val nodeRadius = 0.26f + 0.18f * chargingSurgeFlare
            paint.shader = android.graphics.RadialGradient(
                tip.x, tip.y, nodeRadius,
                intArrayOf(
                    android.graphics.Color.argb((195f * chargingSurgeFlare).toInt().coerceIn(0, 255), pr, pg, pb),
                    android.graphics.Color.argb((110f * chargingSurgeFlare).toInt().coerceIn(0, 255), r, g, b),
                    android.graphics.Color.argb(0, r, g, b),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(tip.x, tip.y, nodeRadius, paint)
        }
        paint.shader = null
        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
    }

    private fun drawStaticArcs(
        canvas: Canvas,
        paint: Paint,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        arcs: List<SurgeArc>,
    ) {
        if (arcs.isEmpty()) return
        val r = android.graphics.Color.red(surgeColor)
        val g = android.graphics.Color.green(surgeColor)
        val b = android.graphics.Color.blue(surgeColor)
        val hotCore = blendColor(surgeColor, android.graphics.Color.WHITE, 0.72f + 0.22f * surgeFlare)
        val hr = android.graphics.Color.red(hotCore)
        val hg = android.graphics.Color.green(hotCore)
        val hb = android.graphics.Color.blue(hotCore)

        for (arc in arcs) {
            val strength = (arc.alpha * arc.intensity * surgeLevel).coerceIn(0f, 1f)
            if (strength <= 0.02f) continue

            // Tight, subtle discharge glow right along the arc without strobing the backdrop
            val midX = (arc.x1 + arc.x2) * 0.5f
            val midY = (arc.y1 + arc.y2) * 0.5f
            val flashRadius = 0.45f + 0.32f * surgeFlare
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = android.graphics.RadialGradient(
                midX, midY, flashRadius,
                intArrayOf(
                    android.graphics.Color.argb((22f * strength).toInt().coerceIn(0, 255), r, g, b),
                    android.graphics.Color.argb(0, r, g, b),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(midX, midY, flashRadius, paint)
            paint.shader = null

            val mainPath = Path()
            val bendPoint = appendJaggedBolt(
                mainPath,
                arc.x1, arc.y1,
                arc.x2, arc.y2,
                segments = arc.segments,
                jitter = arc.jitter,
                seed = arc.seed,
            )

            // Crisp geometric secondary whiskers/forks snapping off vertices
            val forkPath = Path()
            if (arc.hasFork) {
                val dx = arc.x2 - arc.x1
                val dy = arc.y2 - arc.y1
                val baseAngle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
                val len = kotlin.math.hypot(dx, dy)
                val sign = if ((arc.seed and 1) == 0) 1.0 else -1.0
                val forkAngle = baseAngle + sign * Math.toRadians(34.0 + 26.0 * surgeHash(arc.seed, 1, 5))
                val forkLen = len * (0.38f + 0.25f * surgeHash(arc.seed, 2, 7))
                val fx = bendPoint.x + (kotlin.math.cos(forkAngle) * forkLen).toFloat()
                val fy = bendPoint.y + (kotlin.math.sin(forkAngle) * forkLen).toFloat()
                appendJaggedBolt(
                    forkPath,
                    bendPoint.x, bendPoint.y, fx, fy,
                    segments = 2,
                    jitter = arc.jitter * 0.55f,
                    seed = arc.seed + 97,
                )

                // Tiny crisp cross-filament creating SIVA-like angular intersection
                if (surgeHash(arc.seed, 3, 11) > 0.45f) {
                    val altAngle = baseAngle - sign * Math.toRadians(42.0 + 20.0 * surgeHash(arc.seed, 4, 13))
                    val altLen = len * 0.30f
                    val ax = bendPoint.x + (kotlin.math.cos(altAngle) * altLen).toFloat()
                    val ay = bendPoint.y + (kotlin.math.sin(altAngle) * altLen).toFloat()
                    forkPath.moveTo(bendPoint.x, bendPoint.y)
                    forkPath.lineTo(ax, ay)
                }
            }

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.BEVEL

            // Outer soft glow
            paint.strokeWidth = 0.048f + 0.036f * surgeFlare
            paint.color = android.graphics.Color.argb((65f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(mainPath, paint)
            if (arc.hasFork) canvas.drawPath(forkPath, paint)

            // Razor-thin colored filament
            paint.strokeWidth = 0.016f + 0.010f * surgeFlare
            paint.color = android.graphics.Color.argb((225f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(mainPath, paint)
            if (arc.hasFork) {
                paint.strokeWidth = 0.011f + 0.007f * surgeFlare
                canvas.drawPath(forkPath, paint)
            }

            // Hairline white-hot core
            paint.strokeWidth = 0.006f + 0.005f * surgeFlare
            paint.color = android.graphics.Color.argb((235f * strength).toInt().coerceIn(0, 255), hr, hg, hb)
            canvas.drawPath(mainPath, paint)
            if (arc.hasFork) {
                paint.strokeWidth = 0.0045f + 0.004f * surgeFlare
                canvas.drawPath(forkPath, paint)
            }
        }

        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeJoin = Paint.Join.MITER
        paint.style = Paint.Style.FILL
    }

    private fun drawSurgeSparks(
        canvas: Canvas,
        paint: Paint,
        surgeColor: Int,
        sparks: List<SurgeSpark>,
    ) {
        val r = android.graphics.Color.red(surgeColor)
        val g = android.graphics.Color.green(surgeColor)
        val b = android.graphics.Color.blue(surgeColor)
        val hotCore = blendColor(surgeColor, android.graphics.Color.WHITE, 0.72f)
        val hr = android.graphics.Color.red(hotCore)
        val hg = android.graphics.Color.green(hotCore)
        val hb = android.graphics.Color.blue(hotCore)

        paint.shader = null
        paint.style = Paint.Style.FILL
        for (spark in sparks) {
            val alpha = (spark.alpha * 255f).toInt().coerceIn(0, 255)
            canvas.withSave {
                translate(spark.x, spark.y)
                rotate(spark.rotation)
                val s = spark.size
                val shape = if (spark.isTriangle) {
                    polygon(0f, -s * 1.25f, s * 0.85f, s * 0.75f, -s * 0.85f, s * 0.75f)
                } else {
                    polygon(0f, -s * 1.35f, s * 0.45f, 0f, 0f, s * 1.35f, -s * 0.45f, 0f)
                }
                paint.color = android.graphics.Color.argb((alpha * 0.45f).toInt(), r, g, b)
                drawCircle(0f, 0f, s * 1.6f, paint)
                paint.color = android.graphics.Color.argb(alpha, hr, hg, hb)
                drawPath(shape, paint)
            }
        }
    }

    private fun appendJaggedBolt(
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
        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len
        var midX = (x1 + x2) * 0.5f
        var midY = (y1 + y2) * 0.5f
        val midStep = segments / 2

        path.moveTo(x1, y1)
        for (step in 1 until segments) {
            val t = step.toFloat() / segments
            val envelope = kotlin.math.sin(t * kotlin.math.PI).toFloat()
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

    private fun surgeHash(a: Int, b: Int, c: Int): Float {
        val raw = kotlin.math.sin(a * 12.9898 + b * 78.233 + c * 37.719) * 43758.5453
        return (raw - kotlin.math.floor(raw)).toFloat()
    }

    private fun cosmicSpaceColor(primaryColor: Int, baseColor: Int, blendRatio: Float): Int {
        return if (primaryColor == GhostSettings.DEFAULT_SHELL_PRIMARY_COLOR) {
            baseColor
        } else {
            blendColor(baseColor, primaryColor, blendRatio)
        }
    }

    private fun drawCosmicAura(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        val cobalt = cosmicSpaceColor(primaryColor, 0xff0b376b.toInt(), 0.22f)
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val pulse = 0.5f + 0.5f * kotlin.math.sin(shimmer * 2.0 * kotlin.math.PI).toFloat()
        val alpha = ((46f + 16f * pulse + 78f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255)
        val auraRadius = 3.65f + 0.65f * cosmicFlare
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            0f, 0f, auraRadius,
            intArrayOf(
                android.graphics.Color.argb(alpha, android.graphics.Color.red(cerulean), android.graphics.Color.green(cerulean), android.graphics.Color.blue(cerulean)),
                android.graphics.Color.argb((alpha * 0.45f).toInt(), android.graphics.Color.red(cobalt), android.graphics.Color.green(cobalt), android.graphics.Color.blue(cobalt)),
                android.graphics.Color.argb(0, 4, 18, 38),
            ),
            floatArrayOf(0.28f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, auraRadius, paint)
        paint.shader = null
    }

    private fun drawCoreCosmic(
        canvas: Canvas,
        paint: Paint,
        coreRadius: Float,
        shimmer: Float,
        primaryColor: Int,
        cosmicLevel: Float,
        cosmicFlare: Float,
    ) {
        val cerulean = cosmicSpaceColor(primaryColor, 0xff1e78b8.toInt(), 0.24f)
        val pulse = 0.5f + 0.5f * kotlin.math.sin(shimmer * 2.0 * kotlin.math.PI).toFloat()
        val coronaAlpha = ((135f + 24f * pulse + 85f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255)
        val outerGlow = coreRadius * (1.18f + 0.14f * cosmicFlare)
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            0f, 0f, outerGlow,
            intArrayOf(
                android.graphics.Color.argb((coronaAlpha * 0.9f).toInt().coerceIn(0, 255), 0xd8, 0xf6, 0xff),
                android.graphics.Color.argb((coronaAlpha * 0.55f).toInt().coerceIn(0, 255), android.graphics.Color.red(cerulean), android.graphics.Color.green(cerulean), android.graphics.Color.blue(cerulean)),
                android.graphics.Color.argb(0, 4, 18, 38),
            ),
            floatArrayOf(0.58f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, outerGlow, paint)
        paint.shader = null
    }

    private fun drawPlateCosmic(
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
        val phaseAngle = shimmer * 2.0 * kotlin.math.PI
        val driftX = kotlin.math.sin(phaseAngle).toFloat() * 0.08f
        val driftY = kotlin.math.cos(phaseAngle).toFloat() * 0.06f

        canvas.withClip(plate) {
            // 1. Deep cosmos window gradient radiating from inner bezel outward
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = android.graphics.RadialGradient(
                0f, dir * 1.15f, 2.75f,
                intArrayOf(
                    applyCosmicAlpha(blendColor(cerulean, 0xff70d4ff.toInt(), 0.25f + 0.35f * cosmicFlare), cosmicLevel),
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
                midColor = blendColor(cerulean, 0xff5fd0ff.toInt(), 0.42f),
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
            paint.color = android.graphics.Color.argb((140f * cosmicLevel).toInt().coerceIn(0, 255), 0x80, 0xd4, 0xff)
            drawLine(-0.55f, dir * 1.45f, -1.22f, dir * 2.28f, paint)
            drawLine(0.55f, dir * 1.45f, 1.22f, dir * 2.28f, paint)

            val coronaPath = Path().apply {
                moveTo(-1.02f, dir * 1.04f)
                lineTo(0f, dir * 1.35f)
                lineTo(1.02f, dir * 1.04f)
            }
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.12f + 0.05f * cosmicFlare
            paint.color = android.graphics.Color.argb(((120f + 95f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0x73, 0xd7, 0xff)
            drawPath(coronaPath, paint)
            paint.strokeWidth = 0.038f + 0.02f * cosmicFlare
            paint.color = android.graphics.Color.argb(((195f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0xec, 0xfb, 0xff)
            drawPath(coronaPath, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }

        // Crisp cosmic outer border stroke
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = android.graphics.Color.argb((190f * cosmicLevel).toInt().coerceIn(0, 255), 0x7d, 0xcf, 0xf6)
        canvas.drawPath(plate, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawWingCosmic(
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
        val phaseAngle = shimmer * 2.0 * kotlin.math.PI
        val driftX = kotlin.math.sin(phaseAngle + side).toFloat() * 0.08f
        val driftY = kotlin.math.cos(phaseAngle).toFloat() * 0.05f
        val wingSeed = if (side > 0f) 503 else 607

        val combinedWings = Path().apply {
            addPath(upperWing)
            addPath(lowerWing)
        }
        canvas.withClip(combinedWings) {
            // 1. Deep cosmos gradient sweeping from eye core to wing tip
            paint.style = Paint.Style.FILL
            paint.color = android.graphics.Color.WHITE
            paint.shader = android.graphics.RadialGradient(
                1.28f, 0f, 2.85f,
                intArrayOf(
                    applyCosmicAlpha(blendColor(cerulean, 0xff70d4ff.toInt(), 0.28f + 0.35f * cosmicFlare), cosmicLevel),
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
                midColor = blendColor(cerulean, 0xff6ad5ff.toInt(), 0.48f),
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
            paint.color = android.graphics.Color.argb((135f * cosmicLevel).toInt().coerceIn(0, 255), 0x80, 0xd4, 0xff)
            drawLine(1.86f, -0.78f, 2.74f, -0.45f, paint)
            drawLine(1.86f, 0.78f, 2.74f, 0.45f, paint)

            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.11f + 0.045f * cosmicFlare
            paint.color = android.graphics.Color.argb(((115f + 95f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0x73, 0xd7, 0xff)
            drawLine(1.02f, -1.04f, 1.73f, -0.19f, paint)
            drawLine(1.02f, 1.04f, 1.73f, 0.19f, paint)
            paint.strokeWidth = 0.036f + 0.02f * cosmicFlare
            paint.color = android.graphics.Color.argb(((195f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255), 0xec, 0xfb, 0xff)
            drawLine(1.02f, -1.04f, 1.73f, -0.19f, paint)
            drawLine(1.02f, 1.04f, 1.73f, 0.19f, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }

        // Cosmic steel rim outlines
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = android.graphics.Color.argb((190f * cosmicLevel).toInt().coerceIn(0, 255), 0x7d, 0xcf, 0xf6)
        canvas.drawPath(upperWing, paint)
        canvas.drawPath(lowerWing, paint)
        paint.style = Paint.Style.FILL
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
            paint.color = android.graphics.Color.WHITE
            paint.shader = android.graphics.RadialGradient(
                0f, 0f, 1f,
                intArrayOf(
                    android.graphics.Color.argb(coreAlpha, android.graphics.Color.red(coreColor), android.graphics.Color.green(coreColor), android.graphics.Color.blue(coreColor)),
                    android.graphics.Color.argb(midAlpha, android.graphics.Color.red(midColor), android.graphics.Color.green(midColor), android.graphics.Color.blue(midColor)),
                    android.graphics.Color.argb(0, android.graphics.Color.red(midColor), android.graphics.Color.green(midColor), android.graphics.Color.blue(midColor)),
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
            val sx = xMin + (xMax - xMin) * surgeHash(seedBase, i, 3)
            val sy = yMin + (yMax - yMin) * surgeHash(seedBase, i, 7)
            val angle = surgeHash(seedBase, i, 13) * kotlin.math.PI.toFloat() * 2f
            val len = 0.28f + 0.48f * surgeHash(seedBase, i, 19)
            val ex = sx + kotlin.math.cos(angle) * len
            val ey = sy + kotlin.math.sin(angle) * len
            val path = Path()
            appendJaggedBolt(path, sx, sy, ex, ey, segments = 4, jitter = 0.08f, seed = seedBase + i * 17)
            val alpha = ((52f + 55f * cosmicFlare) * cosmicLevel).toInt().coerceIn(0, 255)
            paint.strokeWidth = 0.012f
            paint.color = android.graphics.Color.argb(alpha, 0xb8, 0xea, 0xff)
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
        val phaseBase = shimmer * 2.0 * kotlin.math.PI
        for (i in 0 until starCount) {
            val sx = xMin + (xMax - xMin) * surgeHash(seedBase, i, 11)
            val sy = yMin + (yMax - yMin) * surgeHash(seedBase, i, 23)
            val twinklePhase = surgeHash(seedBase, i, 31) * 2.0 * kotlin.math.PI
            val twinkle = 0.55f + 0.45f * kotlin.math.sin(phaseBase + twinklePhase).toFloat()
            val radius = (0.008f + 0.022f * surgeHash(seedBase, i, 41)) * (1f + 0.25f * cosmicFlare)
            val alpha = ((125f + 125f * twinkle) * cosmicLevel).toInt().coerceIn(0, 255)
            val tint = surgeHash(seedBase, i, 53)
            paint.color = when {
                tint > 0.72f -> android.graphics.Color.argb(alpha, 0xff, 0xff, 0xff)
                tint > 0.35f -> android.graphics.Color.argb(alpha, 0xc4, 0xee, 0xff)
                else -> android.graphics.Color.argb(alpha, 0x73, 0xcc, 0xff)
            }
            canvas.drawCircle(sx, sy, radius, paint)
        }

        for (i in 0 until glintCount) {
            val gx = xMin + (xMax - xMin) * (0.15f + 0.70f * surgeHash(seedBase + 900, i, 17))
            val gy = yMin + (yMax - yMin) * (0.15f + 0.70f * surgeHash(seedBase + 900, i, 29))
            val twinklePhase = surgeHash(seedBase + 900, i, 47) * 2.0 * kotlin.math.PI
            val twinkle = 0.5f + 0.5f * kotlin.math.sin(phaseBase + twinklePhase).toFloat()
            val size = (0.055f + 0.045f * twinkle) * (1f + 0.55f * cosmicFlare)
            val alpha = ((150f + 105f * twinkle) * cosmicLevel).toInt().coerceIn(0, 255)
            drawFourPointStar(canvas, paint, gx, gy, size, alpha)
        }
    }

    private fun drawCosmicTrimWeather(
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
                val px = bounds.left + bounds.width() * surgeHash(seedOffset, i, 5)
                val py = bounds.top + bounds.height() * surgeHash(seedOffset, i, 13)
                val r = 0.012f + 0.020f * surgeHash(seedOffset, i, 21)
                val bright = surgeHash(seedOffset, i, 37) > 0.52f
                val alpha = ((if (bright) 88f else 75f) * cosmicLevel).toInt().coerceIn(0, 255)
                paint.color = if (bright) {
                    android.graphics.Color.argb(alpha, 0xb8, 0xeb, 0xff)
                } else {
                    android.graphics.Color.argb(alpha, 0x0b, 0x26, 0x42)
                }
                drawCircle(px, py, r, paint)
            }
        }
    }

    private fun drawCosmicMotes(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        motes: List<CosmicMote>,
        cosmicFlare: Float,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        val phaseBase = shimmer * 2.0 * kotlin.math.PI
        for (mote in motes) {
            val twinkle = 0.55f + 0.45f * kotlin.math.sin(phaseBase + mote.twinkleOffset).toFloat()
            val alpha = (mote.alpha * twinkle * 255f).toInt().coerceIn(0, 255)
            if (alpha <= 2) continue
            if (mote.isFourPoint) {
                drawFourPointStar(canvas, paint, mote.x, mote.y, mote.size * (2.6f + 0.8f * cosmicFlare), alpha)
            } else {
                paint.color = android.graphics.Color.argb((alpha * 0.38f).toInt(), 0x5c, 0xc8, 0xff)
                canvas.drawCircle(mote.x, mote.y, mote.size * 2.1f, paint)
                paint.color = android.graphics.Color.argb(alpha, 0xe8, 0xf9, 0xff)
                canvas.drawCircle(mote.x, mote.y, mote.size, paint)
            }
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
        paint.color = android.graphics.Color.argb((alpha * 0.38f).toInt(), 0x62, 0xcc, 0xff)
        canvas.drawCircle(cx, cy, size * 0.55f, paint)
        val inner = size * 0.16f
        val star = polygon(
            cx, cy - size,
            cx + inner, cy - inner,
            cx + size, cy,
            cx + inner, cy + inner,
            cx, cy + size,
            cx - inner, cy + inner,
            cx - size, cy,
            cx - inner, cy - inner,
        )
        paint.color = android.graphics.Color.argb(alpha, 0xf2, 0xfb, 0xff)
        canvas.drawPath(star, paint)
    }

    private fun applyCosmicAlpha(color: Int, cosmicLevel: Float): Int {
        val alpha = (242f * cosmicLevel).toInt().coerceIn(0, 255)
        return android.graphics.Color.argb(
            alpha,
            android.graphics.Color.red(color),
            android.graphics.Color.green(color),
            android.graphics.Color.blue(color),
        )
    }

    private fun drawFloraAura(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val pulse = 0.5f + 0.5f * kotlin.math.sin(shimmer * 2.0 * kotlin.math.PI).toFloat()
        val alpha = ((32f + 12f * pulse + 46f * floraFlare) * floraLevel).toInt().coerceIn(0, 255)
        val auraRadius = 3.45f + 0.55f * floraFlare
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            0f, 0f, auraRadius,
            intArrayOf(
                android.graphics.Color.argb(alpha, 0x62, 0xc8, 0x5c),
                android.graphics.Color.argb((alpha * 0.45f).toInt(), 0x26, 0x6b, 0x2c),
                android.graphics.Color.argb(0, 0x16, 0x3a, 0x1a),
            ),
            floatArrayOf(0.25f, 0.65f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, auraRadius, paint)
        paint.shader = null
    }

    private fun drawCoreFlora(
        canvas: Canvas,
        paint: Paint,
        coreRadius: Float,
        shimmer: Float,
        floraLevel: Float,
        floraFlare: Float,
    ) {
        val sway = kotlin.math.sin(shimmer * 2.0 * kotlin.math.PI).toFloat() * (0.02f + 0.055f * floraFlare)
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

    private fun drawPlateFlora(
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
        val sway = kotlin.math.sin(shimmer * 2.0 * kotlin.math.PI + (if (isTop) 0.4 else 2.1)).toFloat() * (0.025f + 0.075f * floraFlare)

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

    private fun drawWingFlora(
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
        val sway = kotlin.math.sin(shimmer * 2.0 * kotlin.math.PI + side * 1.3).toFloat() * (0.025f + 0.075f * floraFlare)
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
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            cx, cy, r,
            intArrayOf(
                android.graphics.Color.argb((195f * growth).toInt().coerceIn(0, 255), 0x26, 0x62, 0x2c),
                android.graphics.Color.argb((130f * growth).toInt().coerceIn(0, 255), 0x1a, 0x45, 0x1f),
                android.graphics.Color.argb(0, 0x1a, 0x45, 0x1f),
            ),
            floatArrayOf(0.2f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null

        for (i in 0 until 5) {
            val ang = surgeHash(seed, i, 7) * 6.283f
            val dist = r * (0.22f + 0.45f * surgeHash(seed, i, 13))
            val tuftR = r * (0.14f + 0.14f * surgeHash(seed, i, 23))
            val px = cx + kotlin.math.cos(ang) * dist
            val py = cy + kotlin.math.sin(ang) * dist
            val bright = i % 2 == 0
            paint.color = if (bright) {
                android.graphics.Color.argb((165f * growth).toInt().coerceIn(0, 255), 0x68, 0xaa, 0x44)
            } else {
                android.graphics.Color.argb((180f * growth).toInt().coerceIn(0, 255), 0x23, 0x54, 0x27)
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
            paint.color = android.graphics.Color.WHITE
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
                        paint.color = android.graphics.Color.WHITE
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

    private fun drawFloraParticles(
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
                paint.color = android.graphics.Color.argb((alpha * 0.35f).toInt(), 0xb8, 0xf2, 0x68)
                canvas.drawCircle(particle.x, particle.y, particle.size * 2.1f, paint)
                paint.color = android.graphics.Color.argb(alpha, 0xff, 0xe8, 0x7d)
                canvas.drawCircle(particle.x, particle.y, particle.size, paint)
            } else {
                val baseColor = when (particle.variant) {
                    0 -> 0xffffb7c5.toInt()
                    1 -> 0xffff82a0.toInt()
                    else -> 0xfffff0f3.toInt()
                }
                val r = android.graphics.Color.red(baseColor)
                val g = android.graphics.Color.green(baseColor)
                val b = android.graphics.Color.blue(baseColor)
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
                    paint.color = android.graphics.Color.argb(alpha, r, g, b)
                    drawPath(petal, paint)
                }
            }
        }
    }

    private fun drawSolarAura(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        solarLevel: Float,
        solarFlare: Float,
    ) {
        val pulse = 0.5f + 0.5f * kotlin.math.sin(shimmer * 4.0 * kotlin.math.PI).toFloat()
        val auraAlpha = ((54f + 16f * pulse + 85f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
        val auraRadius = 4.1f + 0.95f * solarFlare
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        paint.shader = android.graphics.RadialGradient(
            0f, -0.25f, auraRadius,
            intArrayOf(
                android.graphics.Color.argb(auraAlpha, 0x8f, 0x24, 0x07),
                android.graphics.Color.argb((auraAlpha * 0.60f).toInt(), 0x45, 0x0d, 0x03),
                android.graphics.Color.argb(0, 0x16, 0x03, 0x01),
            ),
            floatArrayOf(0.22f, 0.64f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, -0.25f, auraRadius, paint)
        paint.shader = null
    }

    private fun drawSolarBackFlames(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        solarLevel: Float,
        solarFlare: Float,
        solarParticles: List<SolarParticle>,
    ) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        val phaseBase = shimmer * 2.0 * kotlin.math.PI

        // 1. Billowing dark burnt-crimson smoke haze behind the top crown & lower tail (Hearthfire vibe)
        for (cloudIdx in 0 until 5) {
            val driftX = kotlin.math.sin(phaseBase * 1.4 + cloudIdx * 1.9).toFloat() * 0.34f + (cloudIdx - 2) * 0.32f
            val riseY = -3.35f - cloudIdx * 0.38f + kotlin.math.cos(phaseBase * 1.8 + cloudIdx * 1.3).toFloat() * 0.22f
            val r = (1.35f + 0.38f * surgeHash(709, cloudIdx, 5)) * (1f + 0.28f * solarFlare)
            val smokeA = ((68f + 44f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
            paint.shader = android.graphics.RadialGradient(
                driftX, riseY, r,
                intArrayOf(
                    android.graphics.Color.argb(smokeA, 0x4a, 0x11, 0x05),
                    android.graphics.Color.argb((smokeA * 0.65f).toInt(), 0x26, 0x06, 0x02),
                    android.graphics.Color.argb(0, 0x10, 0x02, 0x01),
                ),
                floatArrayOf(0.15f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(driftX, riseY, r, paint)
        }
        // Subtle trailing smoke & warm ember glow under the bottom plate
        for (bIdx in 0 until 2) {
            val bx = kotlin.math.sin(phaseBase * 1.6 + bIdx * 2.4).toFloat() * 0.28f + (bIdx - 0.5f) * 0.35f
            val by = 3.55f + bIdx * 0.48f
            val br = (1.25f + 0.25f * bIdx) * (1f + 0.24f * solarFlare)
            val ba = ((52f + 40f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
            paint.shader = android.graphics.RadialGradient(
                bx, by, br,
                intArrayOf(
                    android.graphics.Color.argb(ba, 0x85, 0x22, 0x07),
                    android.graphics.Color.argb((ba * 0.55f).toInt(), 0x38, 0x0a, 0x02),
                    android.graphics.Color.argb(0, 0x12, 0x02, 0x01),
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
        val pulse = 0.5f + 0.5f * kotlin.math.sin(phaseBase * 4.5).toFloat()
        val apexGlowR = 1.45f + 0.35f * solarFlare
        val apexGlowA = ((110f + 35f * pulse + 85f * solarFlare) * solarLevel).toInt().coerceIn(0, 255)
        paint.shader = android.graphics.RadialGradient(
            0f, -3.1f, apexGlowR,
            intArrayOf(
                android.graphics.Color.argb(apexGlowA, 0xff, 0x9e, 0x38),
                android.graphics.Color.argb((apexGlowA * 0.55f).toInt(), 0xc4, 0x2c, 0x06),
                android.graphics.Color.argb(0, 0x3a, 0x08, 0x01),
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
            val windDrift = (0.35f + 0.45f * p) * (0.6f + 0.6f * surgeHash(particle.seed, 1, 3))
            val flutter = kotlin.math.sin(particle.age * 16f + particle.seed) * particle.size * 0.32f
            val h = particle.size * (2.55f + 0.85f * p) * (1f + 0.35f * solarFlare)
            val w = particle.size * (0.95f - 0.25f * p)
            canvas.withSave {
                translate(particle.x, particle.y)
                rotate(particle.angleDeg)
                drawRealisticFirePlume(
                    this, paint,
                    width = w,
                    height = h,
                    windBend = windDrift + flutter,
                    alphaScale = alpha,
                    hotCoreFactor = (1f - p * 0.55f).coerceIn(0f, 1f),
                    seed = particle.seed,
                    age = particle.age,
                )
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
            paint.color = android.graphics.Color.WHITE
            // 3 overlapping soft billowing smoke lobes with warm firelit ash tones
            for (lobe in 0 until 3) {
                val ang = surgeHash(particle.seed, lobe, 7) * 6.283f
                val dist = baseR * (0.18f + 0.26f * surgeHash(particle.seed, lobe, 13))
                val lx = kotlin.math.cos(ang) * dist
                val ly = kotlin.math.sin(ang) * dist
                val lr = baseR * (0.76f + 0.34f * surgeHash(particle.seed, lobe, 19))

                val smokeA = ((92f + 30f * warmth) * alpha * (1f - lobe * 0.14f)).toInt().coerceIn(0, 255)
                val innerR = (0x44 + (0x4c * warmth).toInt()).coerceIn(0, 255)
                val innerG = (0x2a + (0x16 * warmth).toInt()).coerceIn(0, 255)
                val innerB = (0x28 - (0x12 * warmth).toInt()).coerceIn(0, 255)
                val midR = (0x2c + (0x22 * warmth).toInt()).coerceIn(0, 255)
                val midG = (0x20 + (0x08 * warmth).toInt()).coerceIn(0, 255)
                val midB = 0x20

                paint.shader = android.graphics.RadialGradient(
                    lx, ly, lr,
                    intArrayOf(
                        android.graphics.Color.argb(smokeA, innerR, innerG, innerB),
                        android.graphics.Color.argb((smokeA * 0.62f).toInt(), midR, midG, midB),
                        android.graphics.Color.argb(0, 0x16, 0x10, 0x10),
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
        paint.color = android.graphics.Color.WHITE
        val smokeR = maxOf(width * 1.45f, height * 0.72f)
        val smokeA = (84f * alphaScale).toInt().coerceIn(0, 255)
        paint.shader = android.graphics.RadialGradient(
            windBend * 0.45f, -height * 0.48f, smokeR,
            intArrayOf(
                android.graphics.Color.argb(smokeA, 0x5c, 0x15, 0x05),
                android.graphics.Color.argb((smokeA * 0.55f).toInt(), 0x26, 0x07, 0x02),
                android.graphics.Color.argb(0, 0x10, 0x02, 0x01),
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
            paint.shader = android.graphics.RadialGradient(
                bx, by, br,
                intArrayOf(
                    android.graphics.Color.argb(ba, 0xff, 0x7b, 0x20),
                    android.graphics.Color.argb((ba * 0.45f).toInt(), 0xb8, 0x28, 0x06),
                    android.graphics.Color.argb(0, 0x42, 0x08, 0x01),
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
            val latOffset = (surgeHash(seed, s, 11) - 0.5f) * width * 0.64f
            val sHeight = height * (0.58f + 0.44f * surgeHash(seed, s, 17))
            val sWidth = width * (0.14f + 0.12f * surgeHash(seed, s, 23))
            val curl = windBend * (0.75f + 0.55f * surgeHash(seed, s, 29)) +
                kotlin.math.sin(age * 19f + s * 2.1f + seed) * width * 0.24f
            val midWave = (surgeHash(seed, s, 37) - 0.5f) * width * 0.36f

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
                            android.graphics.Color.argb(baseA, 0xff, 0x7a, 0x1c),
                            android.graphics.Color.argb((baseA * 0.72f).toInt(), 0xc4, 0x2b, 0x06),
                            android.graphics.Color.argb(0, 0x3d, 0x08, 0x02),
                        )
                    } else {
                        intArrayOf(
                            android.graphics.Color.argb(baseA, 0xff, 0xed, 0xc2),
                            android.graphics.Color.argb((baseA * 0.80f).toInt(), 0xff, 0x92, 0x2d),
                            android.graphics.Color.argb(0, 0x8f, 0x1c, 0x04),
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
        paint.shader = android.graphics.RadialGradient(
            0f, -0.22f, 0.62f,
            intArrayOf(
                android.graphics.Color.argb(coreA, 0xff, 0xf8, 0xe2),
                android.graphics.Color.argb((coreA * 0.72f).toInt(), 0xff, 0xb4, 0x52),
                android.graphics.Color.argb(0, 0xff, 0x5e, 0x12),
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

    private fun drawCoreSolar(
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
        paint.color = android.graphics.Color.argb(((85f + 115f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x7b, 0x1a)
        canvas.drawCircle(0f, 0f, 1.21f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawPlateSolar(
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
            paint.color = android.graphics.Color.argb(((24f + 42f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x5c, 0x12)
            drawPath(plate, paint)

            for (mark in scorchMarks) {
                drawScorchMark(this, paint, mark, solarLevel, solarFlare)
            }
        }

        // Heated ember edge glow around the plate perimeter
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.036f + 0.030f * solarFlare
        paint.color = android.graphics.Color.argb(((95f + 125f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x6c, 0x14)
        canvas.drawPath(plate, paint)
        paint.strokeWidth = 0.012f + 0.012f * solarFlare
        paint.color = android.graphics.Color.argb(((120f + 120f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0xe0, 0x82)
        canvas.drawPath(plate, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawWingSolar(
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
            paint.color = android.graphics.Color.argb(((24f + 42f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x5c, 0x12)
            drawPath(upperWing, paint)
            drawPath(lowerWing, paint)

            for (mark in scorchMarks) {
                drawScorchMark(this, paint, mark, solarLevel, solarFlare)
            }
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.034f + 0.028f * solarFlare
        paint.color = android.graphics.Color.argb(((95f + 125f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0x6c, 0x14)
        canvas.drawPath(upperWing, paint)
        canvas.drawPath(lowerWing, paint)
        paint.strokeWidth = 0.012f + 0.010f * solarFlare
        paint.color = android.graphics.Color.argb(((115f + 120f * solarFlare) * solarLevel).toInt().coerceIn(0, 255), 0xff, 0xe0, 0x82)
        canvas.drawPath(upperWing, paint)
        canvas.drawPath(lowerWing, paint)
        paint.style = Paint.Style.FILL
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
                paint.color = android.graphics.Color.WHITE
                paint.shader = android.graphics.RadialGradient(
                    0f, 0f, r * 1.25f,
                    intArrayOf(
                        android.graphics.Color.argb((220f * charStrength).toInt().coerceIn(0, 255), 0x0b, 0x06, 0x05),
                        android.graphics.Color.argb((155f * charStrength).toInt().coerceIn(0, 255), 0x2a, 0x12, 0x07),
                        android.graphics.Color.argb(0, 0x2a, 0x12, 0x07),
                    ),
                    floatArrayOf(0.18f, 0.58f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(0f, 0f, r * 1.25f, paint)
                paint.shader = null

                for (lobe in 0 until 3) {
                    val ang = surgeHash(mark.seed, lobe, 5) * 6.283f
                    val dist = r * (0.25f + 0.35f * surgeHash(mark.seed, lobe, 11))
                    val lr = r * (0.35f + 0.25f * surgeHash(mark.seed, lobe, 17))
                    paint.color = android.graphics.Color.argb((140f * charStrength).toInt().coerceIn(0, 255), 0x12, 0x08, 0x05)
                    drawCircle(kotlin.math.cos(ang) * dist, kotlin.math.sin(ang) * dist, lr, paint)
                }
            }

            // 2. Active burning ember core & glowing heat fissures inside the scorch
            if (emberStrength > 0.01f) {
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.WHITE
                paint.shader = android.graphics.RadialGradient(
                    0f, 0f, r * 0.72f,
                    intArrayOf(
                        android.graphics.Color.argb((240f * emberStrength).toInt().coerceIn(0, 255), 0xff, 0xec, 0x9e),
                        android.graphics.Color.argb((210f * emberStrength).toInt().coerceIn(0, 255), 0xff, 0x6b, 0x14),
                        android.graphics.Color.argb(0, 0xb8, 0x22, 0x06),
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(0f, 0f, r * 0.72f, paint)
                paint.shader = null

                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 0.018f
                paint.color = android.graphics.Color.argb((220f * emberStrength).toInt().coerceIn(0, 255), 0xff, 0x9c, 0x2b)
                for (crack in 0 until 3) {
                    val ang = surgeHash(mark.seed, crack, 23) * 6.283f
                    val len = r * (0.45f + 0.40f * surgeHash(mark.seed, crack, 29))
                    drawLine(0f, 0f, kotlin.math.cos(ang) * len, kotlin.math.sin(ang) * len, paint)
                }
                paint.strokeCap = Paint.Cap.BUTT
                paint.style = Paint.Style.FILL
            }
        }
    }

    private fun drawSolarParticles(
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
                    paint.color = android.graphics.Color.argb((a * 0.45f).toInt(), 0xff, 0x6a, 0x12)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 2.1f, paint)
                    paint.color = android.graphics.Color.argb(a, 0xff, 0xf0, 0xb8)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 0.72f, paint)
                }
                SolarParticleKind.FLAME -> {
                    val p = (particle.age / particle.duration).coerceIn(0f, 1f)
                    val bend = kotlin.math.sin(particle.age * 16f + particle.seed) * particle.size * 0.38f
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

    private fun panelStrokeFor(shadedDark: Int): Int {
        return if (luminance(shadedDark) < 0.08f) {
            0xff36404a.toInt()
        } else {
            blendColor(shadedDark, 0xff090e14.toInt(), 0.38f)
        }
    }

    private fun luminance(color: Int): Float {
        val r = android.graphics.Color.red(color) / 255f
        val g = android.graphics.Color.green(color) / 255f
        val b = android.graphics.Color.blue(color) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    private fun blendColor(from: Int, to: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (android.graphics.Color.red(from) + (android.graphics.Color.red(to) - android.graphics.Color.red(from)) * t).toInt()
        val g = (android.graphics.Color.green(from) + (android.graphics.Color.green(to) - android.graphics.Color.green(from)) * t).toInt()
        val b = (android.graphics.Color.blue(from) + (android.graphics.Color.blue(to) - android.graphics.Color.blue(from)) * t).toInt()
        return android.graphics.Color.rgb(r, g, b)
    }

    private fun weatherPlate(canvas: Canvas, paint: Paint, plate: Path, x: Float, y: Float, size: Float) {
        canvas.withClip(plate) {
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.014f
            paint.color = 0x70687880
            drawLine(x, y, x + size * 0.34f, y - size * 0.07f, paint)
            drawLine(x + size * 0.18f, y + size * 0.06f, x + size * 0.48f, y + size * 0.01f, paint)
            drawLine(x + size * 0.57f, y - size * 0.06f, x + size * 0.77f, y - size * 0.1f, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
            paint.color = 0x66526069
            drawCircle(x + size * 0.08f, y - size * 0.11f, 0.018f, paint)
            drawCircle(x + size * 0.38f, y + size * 0.09f, 0.025f, paint)
            drawCircle(x + size * 0.72f, y + size * 0.03f, 0.015f, paint)
        }
    }
}

@Preview(
    name = "Classic ghost shell",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12
)
@Composable
fun ClassicGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ClassicGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(composeCanvas.nativeCanvas, center, radius, paint, shimmer = 0.35f)
            GhostEye().draw(composeCanvas.nativeCanvas, center, radius, paint, PointF(), phase = 0f)
            shell.drawForeground(composeCanvas.nativeCanvas, center, radius, paint, shimmer = 0.35f)
        }
    }
}
