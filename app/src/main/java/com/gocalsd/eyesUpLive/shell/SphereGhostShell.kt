package com.gocalsd.eyesUpLive.shell

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import com.gocalsd.eyesUpLive.retina.CosmicMote
import com.gocalsd.eyesUpLive.retina.FloraParticle
import com.gocalsd.eyesUpLive.retina.FrostParticle
import com.gocalsd.eyesUpLive.retina.GhostEye
import com.gocalsd.eyesUpLive.retina.RustFlake
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.retina.SurgeSpark
import com.gocalsd.eyesUpLive.settings.EyeEffect
import com.gocalsd.eyesUpLive.settings.GhostSettings
import com.gocalsd.eyesUpLive.shellEffects.CosmicShellEffect
import com.gocalsd.eyesUpLive.shellEffects.FloraShellEffect
import com.gocalsd.eyesUpLive.shellEffects.FrostShellEffect
import com.gocalsd.eyesUpLive.shellEffects.RustShellEffect
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectUtils
import com.gocalsd.eyesUpLive.shellEffects.SolarShellEffect
import com.gocalsd.eyesUpLive.shellEffects.SurgeShellEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Orbital segmented spherical Ghost shell implementation with articulated equatorial quadrants,
 * counter-rotating gimbal rings, and layered top/bottom polar caps.
 *
 * ### Internal Architecture
 * - **Kinematics**: Evaluates [SphereShellMotion.at] so the 4 outer quadrants expand radially and
 *   open/close equatorial seams while the top/bottom polar caps animate strictly along Y on a
 *   staggered upper-layer phase.
 * - **Two-Pass Layering**:
 *   - [draw] paints backdrop flashlight/flare pools, rear orbital fins, rotating gimbal ring, the
 *     4 secondary-inlaid outer quadrants ([drawQuadrant]), solar side-seam plumes, and the inner
 *     optical bezel housing.
 *   - [drawForeground] paints the layered top/bottom polar caps ([drawPolarCap]), frost eye
 *     overhang, foreground surge cage/arcs, and emitted shell particles.
 * - **Secondary Band Eye Lighting**: [drawSecondaryEyeGlowLighting] illuminates the four beveled
 *   secondary bands with dynamic glow, flashlight beam scatter, and active [EyeEffect] animations.
 */
class SphereGhostShell : GhostShell {
    private val rustEffect = RustShellEffect()
    private val frostEffect = FrostShellEffect()
    private val surgeEffect = SurgeShellEffect()
    private val cosmicEffect = CosmicShellEffect()
    private val floraEffect = FloraShellEffect()
    private val solarEffect = SolarShellEffect()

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
        eyeEffect: EyeEffect,
        eyeEffectColor: Int,
        eyeFlare: Float,
        eyeFlicker: Float,
        flashlightLevel: Float,
    ) {
        if (radius <= 0f) return
        val clampedFlare = flare.coerceIn(0f, 1f)
        val clampedFlashlight = flashlightLevel.coerceIn(0f, 1f)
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
        val clampedEyeFlare = eyeFlare.coerceIn(0f, 1f)
        val clampedEyeFlicker = eyeFlicker.coerceIn(0.05f, 1f)
        val buildup = maxOf(clampedRust, clampedFrost)

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = SphereShellMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                if (clampedFlashlight > 0.01f) {
                    val beamRadius = 4.4f + 1.4f * clampedFlashlight
                    val beamTint = ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), 0.72f)
                    val beamAlpha = (112f * clampedFlashlight * clampedEyeFlicker).toInt().coerceIn(0, 185)
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f, 0f, beamRadius,
                        intArrayOf(
                            Color.argb(beamAlpha, Color.red(0xfffffaf0.toInt()), Color.green(0xfffffaf0.toInt()), Color.blue(0xfffffaf0.toInt())),
                            Color.argb((beamAlpha * 0.42f).toInt(), Color.red(beamTint), Color.green(beamTint), Color.blue(beamTint)),
                            Color.argb(0, Color.red(flareColor), Color.green(flareColor), Color.blue(flareColor)),
                        ),
                        floatArrayOf(0.18f, 0.56f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(0f, 0f, beamRadius, paint)
                    paint.shader = null
                }

                if (clampedFrost > 0.02f) {
                    frostEffect.drawAura(this, paint, shimmer, clampedFrost)
                }
                if (clampedCosmic > 0.01f) {
                    cosmicEffect.drawAura(this, paint, shimmer, primaryColor, clampedCosmic, clampedCosmicFlare)
                }
                if (clampedFlora > 0.02f) {
                    floraEffect.drawAura(this, paint, shimmer, clampedFlora, clampedFloraFlare)
                }
                if (clampedSolar > 0.01f) {
                    solarEffect.drawAura(this, paint, shimmer, clampedSolar, clampedSolarFlare)
                    solarEffect.drawSphereSideBackFlames(
                        this,
                        paint,
                        shimmer,
                        clampedSolar,
                        clampedSolarFlare,
                        motion.sideHalfGapDeg,
                        motion.quadrantExpand,
                        solarParticles,
                    )
                }
                if (clampedSurge > 0.01f) {
                    surgeEffect.drawBackStatic(
                        this, paint, shimmer, flareColor, clampedSurge, effectiveSurgeFlare,
                        surgeArcs.filter { !it.foreground },
                    )
                    if (clampedChargingSurge > 0.02f) {
                        surgeEffect.drawChargingBackField(this, paint, shimmer, flareColor, clampedChargingSurge, clampedFlare)
                    }
                }

                // Rear orbital hemisphere silhouette (counter-rotates smoothly rather than flipping)
                withSave {
                    val rearScale = 0.88f + clampedFlare * 0.05f + clampedChargingSurge * 0.06f
                    scale(-rearScale, rearScale)
                    rotate(motion.rearOrbitDeg + backgroundSpin)
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f, 0f, 3.1f,
                        intArrayOf(0xff2c3842.toInt(), 0xff10161c.toInt()),
                        floatArrayOf(0.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    for (q in 0 until 4) {
                        val seg = ShellEffectUtils.buildArcSegmentPath(1.42f, 3.04f, q * 90f + 12f, 66f)
                        drawPath(seg, paint)
                    }
                    paint.shader = null
                }

                // Gyro / unlock / charging / flashlight energy glow through spherical seams
                val seamGlow = maxOf(clampedFlare, clampedChargingSurge * 0.9f, clampedEyeFlare * 0.55f, clampedFlashlight * 0.95f)
                if (seamGlow > 0.01f) {
                    val seamColor = if (clampedFlashlight > 0.01f) {
                        ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), (clampedFlashlight * 0.75f).coerceIn(0f, 0.75f))
                    } else {
                        flareColor
                    }
                    val glowAlpha = (seamGlow * (150f + 50f * clampedChargingSurge + 45f * clampedFlashlight) * clampedEyeFlicker)
                        .toInt().coerceIn(0, 255)
                    val red = Color.red(seamColor)
                    val green = Color.green(seamColor)
                    val blue = Color.blue(seamColor)
                    val glowRadius = 2.65f + 0.65f * clampedChargingSurge + 0.85f * clampedFlashlight
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f, 0f, glowRadius,
                        intArrayOf(
                            Color.argb(glowAlpha, red, green, blue),
                            Color.argb((glowAlpha * 0.45f).toInt(), red, green, blue),
                            Color.argb(0, red, green, blue),
                        ),
                        floatArrayOf(0.40f, 0.72f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(0f, 0f, glowRadius, paint)
                    paint.shader = null
                }

                // Internal rotating titanium gimbal ring revealed during bloom and flare
                withSave {
                    scale(motion.gimbalScale, motion.gimbalScale)
                    rotate(motion.gimbalAngleDeg + backgroundSpin * 0.5f)
                    paint.style = Paint.Style.STROKE
                    paint.color = if (clampedCosmic > 0.01f) {
                        ShellEffectUtils.blendColor(0xff3b4a56.toInt(), 0xff5eb8e8.toInt(), clampedCosmic * 0.55f)
                    } else {
                        0xff3b4a56.toInt()
                    }
                    paint.strokeWidth = 0.14f
                    drawCircle(0f, 0f, 2.02f, paint)
                    paint.color = 0xff1c262e.toInt()
                    paint.strokeWidth = 0.045f
                    drawCircle(0f, 0f, 2.18f, paint)
                    // 4 mechanical gimbal struts linking inner ring to core
                    paint.color = 0xff2b3842.toInt()
                    paint.strokeWidth = 0.08f
                    for (deg in listOf(0f, 90f, 180f, 270f)) {
                        withSave {
                            rotate(deg)
                            drawLine(1.58f, 0f, 2.04f, 0f, paint)
                        }
                    }
                }

                // 4 outer curved sphere quadrants whose equatorial sides animate to enclose the side openings
                val sweepAngle = 83f - motion.sideHalfGapDeg
                val quadrantSpecs = listOf(
                    QuadrantSpec(index = 0, diagAngle = -45f, startAngle = -83f, equatorialIsStart = false, zone = ScorchZone.RIGHT_WING),
                    QuadrantSpec(index = 1, diagAngle = 45f, startAngle = motion.sideHalfGapDeg, equatorialIsStart = true, zone = ScorchZone.RIGHT_WING),
                    QuadrantSpec(index = 2, diagAngle = 135f, startAngle = 97f, equatorialIsStart = false, zone = ScorchZone.LEFT_WING),
                    QuadrantSpec(index = 3, diagAngle = 225f, startAngle = 180f + motion.sideHalfGapDeg, equatorialIsStart = true, zone = ScorchZone.LEFT_WING),
                )
                for (spec in quadrantSpecs) {
                    drawQuadrant(
                        canvas = this,
                        paint = paint,
                        spec = spec,
                        sweepAngle = sweepAngle,
                        motion = motion,
                        shimmer = shimmer,
                        flare = clampedFlare,
                        flareColor = flareColor,
                        eyeEffect = eyeEffect,
                        eyeEffectColor = eyeEffectColor,
                        eyeFlare = clampedEyeFlare,
                        eyeFlicker = clampedEyeFlicker,
                        flashlightLevel = clampedFlashlight,
                        chargingSurgeFlare = clampedChargingSurge,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        rustLevel = clampedRust,
                        frostLevel = clampedFrost,
                        surgeColor = flareColor,
                        surgeLevel = clampedSurge,
                        surgeFlare = effectiveSurgeFlare,
                        cosmicLevel = clampedCosmic,
                        cosmicFlare = clampedCosmicFlare,
                        floraLevel = clampedFlora,
                        floraFlare = clampedFloraFlare,
                        solarLevel = clampedSolar,
                        solarFlare = clampedSolarFlare,
                        scorchMarks = scorchMarks.filter { it.zone == spec.zone },
                    )
                }

                // Core sphere housing
                val coreRadius = 1.6f
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    -coreRadius * 0.3f, -coreRadius * 0.3f, coreRadius * 1.3f,
                    intArrayOf(0xff788b99.toInt(), 0xff25323a.toInt(), 0xff04070a.toInt()),
                    floatArrayOf(0f, 0.4f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(0f, 0f, coreRadius, paint)

                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.color = 0x8004070a.toInt()
                paint.strokeWidth = 0.02f
                drawCircle(0f, 0f, coreRadius * 0.85f, paint)
                drawLine(-coreRadius, 0f, coreRadius, 0f, paint)
                drawLine(0f, -coreRadius, 0f, coreRadius, paint)

                if (clampedRust > 0.01f) {
                    rustEffect.drawCore(this, paint, coreRadius, clampedRust)
                }
                if (clampedFrost > 0.01f) {
                    frostEffect.drawCore(this, paint, coreRadius, clampedFrost)
                }
                if (clampedSurge > 0.01f) {
                    surgeEffect.drawCore(this, paint, coreRadius, flareColor, clampedSurge, effectiveSurgeFlare, surgeArcs)
                }
                if (clampedCosmic > 0.01f) {
                    cosmicEffect.drawCore(this, paint, coreRadius, shimmer, primaryColor, clampedCosmic, clampedCosmicFlare)
                }
                if (clampedFlora > 0.01f) {
                    floraEffect.drawCore(this, paint, coreRadius, shimmer, clampedFlora, clampedFloraFlare)
                }
                if (clampedSolar > 0.01f) {
                    solarEffect.drawCore(this, paint, coreRadius, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.CORE })
                }

                // Ocular bezel
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = 0xff1a222a.toInt()
                drawCircle(0f, 0f, 1.14f, paint)
                paint.style = Paint.Style.STROKE
                paint.color = when {
                    clampedCosmic > 0.01f -> ShellEffectUtils.blendColor(0xff5b6872.toInt(), 0xffa6e4ff.toInt(), clampedCosmic * (0.55f + 0.3f * clampedCosmicFlare))
                    clampedFlora > 0.01f -> ShellEffectUtils.blendColor(0xff5b6872.toInt(), 0xff4b8744.toInt(), clampedFlora * 0.42f)
                    clampedSolar > 0.01f -> ShellEffectUtils.blendColor(0xff5b6872.toInt(), 0xffff922b.toInt(), clampedSolar * (0.35f + 0.45f * clampedSolarFlare))
                    else -> 0xff5b6872.toInt()
                }
                paint.strokeWidth = 0.09f
                drawCircle(0f, 0f, 1.13f, paint)
                paint.color = if (clampedCosmic > 0.01f) {
                    ShellEffectUtils.blendColor(0xff303e48.toInt(), 0xff62b6ea.toInt(), clampedCosmic * 0.45f)
                } else {
                    0xff303e48.toInt()
                }
                paint.strokeWidth = 0.04f
                drawCircle(0f, 0f, 1.02f, paint)
            } finally {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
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
        val buildup = maxOf(clampedRust, clampedFrost)

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = SphereShellMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                drawPolarCap(
                    canvas = this, paint = paint, isTop = true, motion = motion,
                    shimmer = shimmer, primaryColor = primaryColor, secondaryColor = secondaryColor,
                    rustLevel = clampedRust, frostLevel = clampedFrost,
                    surgeColor = flareColor, surgeLevel = clampedSurge, surgeFlare = effectiveSurgeFlare,
                    cosmicLevel = clampedCosmic, cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora, floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar, solarFlare = clampedSolarFlare,
                    scorchMarks = scorchMarks.filter { it.zone == ScorchZone.TOP_PLATE },
                )
                drawPolarCap(
                    canvas = this, paint = paint, isTop = false, motion = motion,
                    shimmer = shimmer, primaryColor = primaryColor, secondaryColor = secondaryColor,
                    rustLevel = clampedRust, frostLevel = clampedFrost,
                    surgeColor = flareColor, surgeLevel = clampedSurge, surgeFlare = effectiveSurgeFlare,
                    cosmicLevel = clampedCosmic, cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora, floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar, solarFlare = clampedSolarFlare,
                    scorchMarks = scorchMarks.filter { it.zone == ScorchZone.BOTTOM_PLATE },
                )

                if (clampedFrost > 0.04f) {
                    frostEffect.drawEyeOverhang(this, paint, clampedFrost)
                }
                if (clampedSurge > 0.01f) {
                    if (clampedChargingSurge > 0.02f) {
                        surgeEffect.drawSphereChargingForegroundCage(this, paint, shimmer, flareColor, clampedChargingSurge, clampedFlare)
                    }
                    surgeEffect.drawStaticArcs(
                        this, paint, flareColor, clampedSurge, effectiveSurgeFlare,
                        surgeArcs.filter { it.foreground },
                    )
                }
                if (rustFlakes.isNotEmpty()) {
                    rustEffect.drawFlakes(this, paint, rustFlakes)
                }
                if (frostParticles.isNotEmpty()) {
                    frostEffect.drawParticles(this, paint, frostParticles)
                }
                if (surgeSparks.isNotEmpty()) {
                    surgeEffect.drawSparks(this, paint, flareColor, surgeSparks)
                }
                if (cosmicMotes.isNotEmpty()) {
                    cosmicEffect.drawMotes(this, paint, shimmer, cosmicMotes, clampedCosmicFlare)
                }
                if (floraParticles.isNotEmpty()) {
                    floraEffect.drawParticles(this, paint, floraParticles)
                }
                if (solarParticles.isNotEmpty()) {
                    solarEffect.drawParticles(this, paint, solarParticles)
                }
            } finally {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.strokeCap = Paint.Cap.BUTT
                paint.strokeJoin = Paint.Join.MITER
            }
        }
    }

    private data class QuadrantSpec(
        val index: Int,
        val diagAngle: Float,
        val startAngle: Float,
        val equatorialIsStart: Boolean,
        val zone: ScorchZone,
    )

    private fun drawQuadrant(
        canvas: Canvas,
        paint: Paint,
        spec: QuadrantSpec,
        sweepAngle: Float,
        motion: SphereShellMotion,
        shimmer: Float,
        flare: Float,
        flareColor: Int,
        eyeEffect: EyeEffect,
        eyeEffectColor: Int,
        eyeFlare: Float,
        eyeFlicker: Float,
        flashlightLevel: Float,
        chargingSurgeFlare: Float,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        val midAngle = spec.startAngle + sweepAngle * 0.5f
        val diagRad = Math.toRadians(spec.diagAngle.toDouble())
        val dx = (cos(diagRad) * motion.quadrantExpand).toFloat()
        val dy = (sin(diagRad) * motion.quadrantExpand).toFloat()

        canvas.withSave {
            translate(dx, dy)

            // Dark inner bevel lip (visible depth wall)
            val innerLip = ShellEffectUtils.buildArcSegmentPath(1.42f, 1.62f, spec.startAngle + 2f, sweepAngle - 4f)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = LinearGradient(
                -1.8f, -1.8f, 1.8f, 1.8f,
                0xff4f5f6b.toInt(), 0xff161f26.toInt(),
                Shader.TileMode.CLAMP,
            )
            drawPath(innerLip, paint)

            // Recessed mechanical side-shutter lip on the equatorial edge so side closure reads crisply
            val shutterStart = if (spec.equatorialIsStart) spec.startAngle - 0.6f else spec.startAngle + sweepAngle - 5.2f
            val sideShutter = ShellEffectUtils.buildArcSegmentPath(1.60f, 2.88f, shutterStart, 5.8f)
            paint.shader = LinearGradient(
                -2.2f, 0f, 2.2f, 0f,
                shadePrimary(0xff72818e.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(0xff2b3640.toInt(), primaryColor, rustLevel, frostLevel),
                Shader.TileMode.CLAMP,
            )
            drawPath(sideShutter, paint)

            // Main curved spherical armor plate
            val plate = ShellEffectUtils.buildArcSegmentPath(1.56f, 2.98f, spec.startAngle, sweepAngle)
            val plateLight = shadePrimary(0xfffafbfd.toInt(), primaryColor, rustLevel, frostLevel)
            val plateMid = shadePrimary(0xffcbd4dc.toInt(), primaryColor, rustLevel, frostLevel)
            val plateDark = shadePrimary(0xff5e6c78.toInt(), primaryColor, rustLevel, frostLevel)
            paint.shader = RadialGradient(
                -0.85f, -0.95f, 3.9f,
                intArrayOf(plateLight, plateMid, plateDark),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawPath(plate, paint)

            // Outer chamfered highlight rim
            val outerRim = ShellEffectUtils.buildArcSegmentPath(2.74f, 2.98f, spec.startAngle + 1f, sweepAngle - 2f)
            paint.shader = LinearGradient(
                -2.5f, -2.5f, 2.5f, 2.5f,
                shadePrimary(0xffffffff.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(0xff8999a6.toInt(), primaryColor, rustLevel, frostLevel),
                Shader.TileMode.CLAMP,
            )
            drawPath(outerRim, paint)

            // Secondary-color inlaid orbital band + eye-glow lighting effects
            val bandSweep = (sweepAngle * 0.54f).coerceIn(28f, 44f)
            val bandStart = midAngle - bandSweep * 0.5f
            val accentBand = ShellEffectUtils.buildArcSegmentPath(2.06f, 2.36f, bandStart, bandSweep)
            drawSecondaryInlay(
                canvas = this,
                paint = paint,
                path = accentBand,
                secondaryColor = secondaryColor,
                rustLevel = rustLevel,
                frostLevel = frostLevel,
                cosmicLevel = cosmicLevel,
                seedOffset = 11 + spec.index * 17,
            )
            drawSecondaryEyeGlowLighting(
                canvas = this,
                paint = paint,
                bandPath = accentBand,
                platePath = plate,
                bandStartDeg = bandStart,
                bandSweepDeg = bandSweep,
                index = spec.index,
                shimmer = shimmer,
                flare = flare,
                flareColor = flareColor,
                eyeEffect = eyeEffect,
                eyeEffectColor = eyeEffectColor,
                eyeFlare = eyeFlare,
                eyeFlicker = eyeFlicker,
                flashlightLevel = flashlightLevel,
                chargingSurgeFlare = chargingSurgeFlare,
                buildup = maxOf(rustLevel, frostLevel),
            )

            if (cosmicLevel > 0.01f) {
                cosmicEffect.drawSphereQuadrant(
                    canvas = this,
                    paint = paint,
                    quadrant = plate,
                    midAngleDeg = midAngle,
                    index = spec.index,
                    shimmer = shimmer,
                    primaryColor = primaryColor,
                    cosmicLevel = cosmicLevel,
                    cosmicFlare = cosmicFlare,
                    sweepAngleDeg = sweepAngle,
                )
            } else if (spec.index % 2 == 0) {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = ShellEffectUtils.chillColor(
                    ShellEffectUtils.oxidizeColor(ShellEffectUtils.tintPrimary(0xff7c8c96.toInt(), primaryColor), rustLevel),
                    frostLevel,
                )
                val pipRad = Math.toRadians((midAngle + 22f).toDouble())
                drawCircle((cos(pipRad) * 2.52f).toFloat(), (sin(pipRad) * 2.52f).toFloat(), 0.042f, paint)
            }

            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.color = ShellEffectUtils.panelStrokeFor(plateDark)
            paint.strokeWidth = 0.024f
            drawPath(plate, paint)
            paint.style = Paint.Style.FILL

            if (rustLevel > 0.01f) {
                rustEffect.drawSphereQuadrant(this, paint, plate, midAngle, spec.index, rustLevel)
            }
            if (frostLevel > 0.01f) {
                frostEffect.drawSphereQuadrant(this, paint, plate, midAngle, spec.index, frostLevel, sweepAngleDeg = sweepAngle)
            }
            if (surgeLevel > 0.01f) {
                surgeEffect.drawRim(this, paint, plate, surgeColor, surgeLevel, surgeFlare)
            }
            if (floraLevel > 0.01f) {
                floraEffect.drawSphereQuadrant(this, paint, plate, midAngle, spec.index, shimmer, floraLevel, floraFlare)
            }
            if (solarLevel > 0.01f) {
                solarEffect.drawSphereQuadrant(this, paint, plate, solarLevel, solarFlare, scorchMarks)
            }
        }
    }

    private fun drawPolarCap(
        canvas: Canvas,
        paint: Paint,
        isTop: Boolean,
        motion: SphereShellMotion,
        shimmer: Float,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        val baseAngle = if (isTop) -90f else 90f
        val dir = if (isTop) -1f else 1f

        canvas.withSave {
            // Polar caps act as an upper floating layer and shift strictly vertically along Y
            translate(0f, dir * motion.capExpand)
            val capScale = 1f + motion.capExpand * 0.032f
            scale(capScale, capScale)

            // Cast drop shadow onto underlying quadrants & core housing to emphasize top-layer depth
            val shadowOffsetY = -dir * (0.045f + motion.capExpand * 0.14f)
            val capShadow = ShellEffectUtils.buildArcSegmentPath(1.22f, 3.12f, baseAngle - 17.8f, 35.6f)
            withSave {
                translate(0f, shadowOffsetY)
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.argb((92f + 42f * motion.capExpand.coerceIn(0f, 1f)).toInt(), 0x04, 0x07, 0x0c)
                drawPath(capShadow, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.08f
                paint.color = Color.argb(46, 0x04, 0x07, 0x0c)
                drawPath(capShadow, paint)
            }

            val cap = ShellEffectUtils.buildArcSegmentPath(1.24f, 3.10f, baseAngle - 17f, 34f)
            val capLight = shadePrimary(if (isTop) 0xfffdfeff.toInt() else 0xffd5dfe8.toInt(), primaryColor, rustLevel, frostLevel)
            val capDark = shadePrimary(if (isTop) 0xff9aa8b4.toInt() else 0xff6d7c89.toInt(), primaryColor, rustLevel, frostLevel)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = LinearGradient(0f, -3.1f, 0f, 3.1f, capLight, capDark, Shader.TileMode.CLAMP)
            drawPath(cap, paint)

            val keystone = ShellEffectUtils.buildArcSegmentPath(2.44f, 3.10f, baseAngle - 9.5f, 19f)
            drawSecondaryInlay(this, paint, keystone, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (isTop) 73 else 97)

            if (cosmicLevel > 0.01f) {
                cosmicEffect.drawSphereCap(this, paint, cap, isTop, shimmer, primaryColor, cosmicLevel, cosmicFlare)
            } else {
                canvas.withClip(cap) {
                    paint.shader = null
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeWidth = 0.013f
                    paint.color = 0x60687880
                    val yMark = dir * 2.05f
                    drawLine(-0.22f, yMark, 0.16f, yMark - dir * 0.04f, paint)
                    paint.strokeCap = Paint.Cap.BUTT
                    paint.style = Paint.Style.FILL
                }
            }

            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.color = ShellEffectUtils.panelStrokeFor(capDark)
            paint.strokeWidth = 0.026f
            drawPath(cap, paint)
            paint.style = Paint.Style.FILL

            if (rustLevel > 0.01f) {
                rustEffect.drawSphereCap(this, paint, cap, isTop, rustLevel)
            }
            if (frostLevel > 0.01f) {
                frostEffect.drawSphereCap(this, paint, cap, isTop, frostLevel)
            }
            if (surgeLevel > 0.01f) {
                surgeEffect.drawRim(this, paint, cap, surgeColor, surgeLevel, surgeFlare)
            }
            if (floraLevel > 0.01f) {
                floraEffect.drawSphereCap(this, paint, cap, isTop, shimmer, floraLevel, floraFlare)
            }
            if (solarLevel > 0.01f) {
                solarEffect.drawPlate(this, paint, cap, solarLevel, solarFlare, scorchMarks)
            }
        }
    }

    private fun shadePrimary(base: Int, primaryColor: Int, rustLevel: Float, frostLevel: Float): Int {
        return ShellEffectUtils.chillColor(
            ShellEffectUtils.oxidizeColor(ShellEffectUtils.tintPrimary(base, primaryColor), rustLevel),
            frostLevel,
        )
    }

    private fun drawSecondaryInlay(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        cosmicLevel: Float,
        seedOffset: Int,
    ) {
        var light: Int
        var dark: Int
        var stroke: Int
        if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
            light = ShellEffectUtils.chillColor(ShellEffectUtils.oxidizeColor(0xffd88b3b.toInt(), rustLevel * 0.7f), frostLevel * 0.75f)
            dark = ShellEffectUtils.chillColor(ShellEffectUtils.oxidizeColor(0xff934d23.toInt(), rustLevel * 0.7f), frostLevel * 0.75f)
            stroke = if (rustLevel <= 0.01f && frostLevel <= 0.01f) 0xff77848d.toInt() else ShellEffectUtils.panelStrokeFor(dark)
        } else {
            val lum = ShellEffectUtils.luminance(secondaryColor)
            val baseLight = if (lum < 0.12f) ShellEffectUtils.blendColor(secondaryColor, Color.WHITE, 0.14f) else secondaryColor
            val baseDark = if (lum < 0.12f) secondaryColor else ShellEffectUtils.blendColor(secondaryColor, 0xff160d08.toInt(), 0.42f)
            light = ShellEffectUtils.chillColor(ShellEffectUtils.oxidizeColor(baseLight, rustLevel * 0.7f), frostLevel * 0.75f)
            dark = ShellEffectUtils.chillColor(ShellEffectUtils.oxidizeColor(baseDark, rustLevel * 0.7f), frostLevel * 0.75f)
            stroke = ShellEffectUtils.panelStrokeFor(dark)
        }
        if (cosmicLevel > 0.01f) {
            val cosmicMetalLight = if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) 0xff8fd4f8.toInt() else ShellEffectUtils.blendColor(0xff8fd4f8.toInt(), light, 0.28f)
            val cosmicMetalDark = if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) 0xff163a5c.toInt() else ShellEffectUtils.blendColor(0xff163a5c.toInt(), dark, 0.28f)
            light = ShellEffectUtils.blendColor(light, cosmicMetalLight, (cosmicLevel * 0.92f).coerceIn(0f, 1f))
            dark = ShellEffectUtils.blendColor(dark, cosmicMetalDark, (cosmicLevel * 0.92f).coerceIn(0f, 1f))
            stroke = ShellEffectUtils.blendColor(stroke, 0xff8ed6fb.toInt(), (cosmicLevel * 0.65f).coerceIn(0f, 0.8f))
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = LinearGradient(-2.2f, -2.2f, 2.2f, 2.2f, light, dark, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.016f
        paint.color = stroke
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        if (cosmicLevel > 0.05f) {
            cosmicEffect.drawTrimWeather(canvas, paint, path, cosmicLevel, seedOffset = seedOffset)
        }
    }

    /**
     * Illuminates the secondary-color orbital bands on the 4 outer sphere quadrants
     * according to the eye's glow settings ([flareColor], [eyeFlare], [flare], [eyeEffect],
     * [eyeEffectColor], and [eyeFlicker]).
     */
    private fun drawSecondaryEyeGlowLighting(
        canvas: Canvas,
        paint: Paint,
        bandPath: Path,
        platePath: Path,
        bandStartDeg: Float,
        bandSweepDeg: Float,
        index: Int,
        shimmer: Float,
        flare: Float,
        flareColor: Int,
        eyeEffect: EyeEffect,
        eyeEffectColor: Int,
        eyeFlare: Float,
        eyeFlicker: Float,
        flashlightLevel: Float,
        chargingSurgeFlare: Float,
        buildup: Float,
    ) {
        val pulse = 0.78f + 0.22f * sin(shimmer * 2.0 * PI + index * 0.45).toFloat()
        val buildupAtten = 1f - buildup * 0.55f
        val boost = maxOf(eyeFlare, flare * 0.78f, chargingSurgeFlare * 0.92f, flashlightLevel * 0.96f)
        val glowStrength = ((0.34f * pulse + 0.66f * boost) * eyeFlicker * buildupAtten).coerceIn(0.02f, 1.25f)
        val effectActive = eyeEffect != EyeEffect.NONE
        val beamFlareColor = if (flashlightLevel > 0.01f) {
            ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), (flashlightLevel * 0.72f).coerceIn(0f, 0.72f))
        } else {
            flareColor
        }
        val primaryGlow = ShellEffectUtils.blendColor(beamFlareColor, Color.WHITE, (boost * 0.38f + flashlightLevel * 0.32f).coerceIn(0f, 0.78f))
        val effectGlow = if (effectActive) eyeEffectColor else beamFlareColor
        val midAngle = bandStartDeg + bandSweepDeg * 0.5f
        val midRad = Math.toRadians(midAngle.toDouble())
        val cx = (cos(midRad) * 2.21f).toFloat()
        val cy = (sin(midRad) * 2.21f).toFloat()

        // 1. Soft colored light spill cast onto the surrounding quadrant armor around the inlay
        canvas.withClip(platePath) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            val spillColor = if (effectActive) {
                ShellEffectUtils.blendColor(beamFlareColor, effectGlow, 0.45f * (1f - flashlightLevel * 0.55f))
            } else {
                beamFlareColor
            }
            val spillAlpha = ((72f + 48f * flashlightLevel) * glowStrength).toInt().coerceIn(0, 190)
            val spillRadius = 0.78f + 0.34f * boost + 0.22f * flashlightLevel
            paint.shader = RadialGradient(
                cx, cy, spillRadius,
                intArrayOf(
                    withAlpha(spillColor, spillAlpha),
                    withAlpha(spillColor, (spillAlpha * 0.35f).toInt()),
                    withAlpha(spillColor, 0),
                ),
                floatArrayOf(0.15f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawCircle(cx, cy, spillRadius, paint)
            paint.shader = null
        }

        // 2. Internal band illumination & eye-effect lighting patterns clipped cleanly to the secondary band
        val centerArcRect = RectF(-2.21f, -2.21f, 2.21f, 2.21f)
        canvas.withClip(bandPath) {
            // Radial glow wash peaking at the inlay center
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            val washAlpha = ((62f + 130f * boost) * glowStrength).toInt().coerceIn(0, 235)
            paint.shader = RadialGradient(
                cx, cy, 0.68f + 0.25f * boost,
                intArrayOf(
                    withAlpha(primaryGlow, washAlpha),
                    withAlpha(beamFlareColor, (washAlpha * 0.52f).toInt()),
                    withAlpha(beamFlareColor, (washAlpha * 0.14f).toInt()),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            drawPath(bandPath, paint)
            paint.shader = null

            // Eye-effect specific lighting inside the 4 orbital inlays
            when (eyeEffect) {
                EyeEffect.NONE -> Unit

                EyeEffect.FOG -> {
                    val driftDeg = sin(shimmer * 2.0 * PI + index * 1.4).toFloat() * (bandSweepDeg * 0.30f)
                    val mistRad = Math.toRadians((midAngle + driftDeg).toDouble())
                    val mx = (cos(mistRad) * 2.21f).toFloat()
                    val my = (sin(mistRad) * 2.21f).toFloat()
                    val mistAlpha = ((105f + 95f * boost) * glowStrength).toInt().coerceIn(0, 230)
                    paint.shader = RadialGradient(
                        mx, my, 0.52f,
                        intArrayOf(
                            withAlpha(ShellEffectUtils.blendColor(effectGlow, Color.WHITE, 0.30f), mistAlpha),
                            withAlpha(effectGlow, (mistAlpha * 0.40f).toInt()),
                            withAlpha(effectGlow, 0),
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(mx, my, 0.52f, paint)
                    paint.shader = null
                }

                EyeEffect.ELECTRICAL_FOG -> {
                    val driftDeg = cos(shimmer * 2.0 * PI + index * 1.7).toFloat() * (bandSweepDeg * 0.28f)
                    val mistRad = Math.toRadians((midAngle + driftDeg).toDouble())
                    val mx = (cos(mistRad) * 2.21f).toFloat()
                    val my = (sin(mistRad) * 2.21f).toFloat()
                    val mistAlpha = ((95f + 95f * boost) * glowStrength).toInt().coerceIn(0, 220)
                    paint.shader = RadialGradient(
                        mx, my, 0.48f,
                        intArrayOf(
                            withAlpha(effectGlow, mistAlpha),
                            withAlpha(effectGlow, 0),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(mx, my, 0.48f, paint)
                    paint.shader = null
                    drawBandElectricArc(this, paint, bandStartDeg, bandSweepDeg, index, shimmer, effectGlow, glowStrength, boost)
                }

                EyeEffect.MESH_CORE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeWidth = 0.022f
                    val seqWave = 0.5f + 0.5f * sin(shimmer * 4.0 * PI - index * PI * 0.5).toFloat()
                    val meshAlpha = ((90f + 135f * maxOf(boost, seqWave * 0.65f)) * glowStrength).toInt().coerceIn(0, 240)
                    paint.color = withAlpha(ShellEffectUtils.blendColor(effectGlow, Color.WHITE, 0.35f), meshAlpha)
                    val step = bandSweepDeg / 4f
                    for (i in 0 until 4) {
                        val a0 = Math.toRadians((bandStartDeg + i * step).toDouble())
                        val a1 = Math.toRadians((bandStartDeg + (i + 1) * step).toDouble())
                        val rIn = 2.07f
                        val rOut = 2.35f
                        val x0i = (cos(a0) * rIn).toFloat()
                        val y0i = (sin(a0) * rIn).toFloat()
                        val x0o = (cos(a0) * rOut).toFloat()
                        val y0o = (sin(a0) * rOut).toFloat()
                        val x1i = (cos(a1) * rIn).toFloat()
                        val y1i = (sin(a1) * rIn).toFloat()
                        val x1o = (cos(a1) * rOut).toFloat()
                        val y1o = (sin(a1) * rOut).toFloat()
                        drawLine(x0i, y0i, x1o, y1o, paint)
                        drawLine(x0o, y0o, x1i, y1i, paint)
                    }
                    paint.strokeCap = Paint.Cap.BUTT
                    paint.style = Paint.Style.FILL
                }

                EyeEffect.ELECTRICAL_FIELD -> {
                    val ripple = ((shimmer * 1.5f + index * 0.25f) % 1f)
                    val rippleRadius = 2.07f + ripple * 0.28f
                    val rippleRect = RectF(-rippleRadius, -rippleRadius, rippleRadius, rippleRadius)
                    val fieldAlpha = ((125f + 110f * boost) * glowStrength * (1f - ripple * 0.45f)).toInt().coerceIn(0, 245)
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeWidth = 0.030f + 0.020f * boost
                    paint.color = withAlpha(ShellEffectUtils.blendColor(effectGlow, Color.WHITE, 0.32f), fieldAlpha)
                    drawArc(rippleRect, bandStartDeg + 2f, bandSweepDeg - 4f, false, paint)
                    drawBandElectricArc(this, paint, bandStartDeg, bandSweepDeg, index + 7, shimmer, effectGlow, glowStrength, boost)
                    paint.strokeCap = Paint.Cap.BUTT
                    paint.style = Paint.Style.FILL
                }
            }

            // Luminous energized filament running down the center of the secondary band
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.075f + 0.045f * boost
            paint.color = withAlpha(flareColor, ((105f + 115f * boost) * glowStrength).toInt().coerceIn(0, 235))
            drawArc(centerArcRect, bandStartDeg + 4f, bandSweepDeg - 8f, false, paint)

            paint.strokeWidth = 0.024f + 0.018f * boost
            paint.color = withAlpha(
                ShellEffectUtils.blendColor(primaryGlow, Color.WHITE, 0.55f + 0.35f * boost),
                ((110f + 140f * boost) * glowStrength).toInt().coerceIn(0, 255),
            )
            drawArc(centerArcRect, bandStartDeg + 6f, bandSweepDeg - 12f, false, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }

        // 3. Lit edge highlight along the inlay bezel
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.018f
        paint.color = withAlpha(
            if (effectActive) ShellEffectUtils.blendColor(flareColor, effectGlow, 0.5f) else primaryGlow,
            ((75f + 135f * boost) * glowStrength).toInt().coerceIn(0, 225),
        )
        canvas.drawPath(bandPath, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawBandElectricArc(
        canvas: Canvas,
        paint: Paint,
        bandStartDeg: Float,
        bandSweepDeg: Float,
        seed: Int,
        shimmer: Float,
        effectColor: Int,
        glowStrength: Float,
        boost: Float,
    ) {
        val tick = (shimmer * 18f).toInt()
        val arcPath = Path()
        val segments = 5
        for (s in 0..segments) {
            val frac = s / segments.toFloat()
            val angle = bandStartDeg + 3f + (bandSweepDeg - 6f) * frac
            val jitter = if (s == 0 || s == segments) 0f else {
                (ShellEffectUtils.surgeHash(tick, seed, s) - 0.5f) * 0.19f
            }
            val r = 2.21f + jitter
            val rad = Math.toRadians(angle.toDouble())
            val px = (cos(rad) * r).toFloat()
            val py = (sin(rad) * r).toFloat()
            if (s == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 0.044f + 0.022f * boost
        paint.color = withAlpha(effectColor, ((110f + 110f * boost) * glowStrength).toInt().coerceIn(0, 235))
        canvas.drawPath(arcPath, paint)
        paint.strokeWidth = 0.016f + 0.010f * boost
        paint.color = withAlpha(ShellEffectUtils.blendColor(effectColor, Color.WHITE, 0.7f), ((140f + 110f * boost) * glowStrength).toInt().coerceIn(0, 255))
        canvas.drawPath(arcPath, paint)
        paint.strokeCap = Paint.Cap.BUTT
        paint.style = Paint.Style.FILL
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}

@Preview(
    name = "Orbital sphere ghost shell (Enclosed)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun SphereGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = SphereGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                flare = 0.0f,
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = 0xff59eaff.toInt(),
                eyeFlare = 0.45f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0.15f, -0.08f),
                phase = 0.35f,
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = 0xff59eaff.toInt(),
                eyeFlare = 0.45f,
            )
            shell.drawForeground(composeCanvas.nativeCanvas, center, radius, paint, shimmer = 0.35f, flare = 0.0f)
        }
    }
}

@Preview(
    name = "Orbital sphere ghost shell (Flared)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun SphereGhostShellFlaredPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = SphereGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.65f,
                motionPhase = 0.19f,
                flare = 0.55f,
                flareColor = 0xffffb347.toInt(),
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = 0xffffb347.toInt(),
                eyeFlare = 0.85f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(-0.10f, 0.06f),
                phase = 0.65f,
                eyeColor = 0xffffb347.toInt(),
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = 0xffffb347.toInt(),
                eyeFlare = 0.85f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.65f,
                motionPhase = 0.19f,
                flare = 0.55f,
                flareColor = 0xffffb347.toInt(),
            )
        }
    }
}

@Preview(
    name = "Orbital sphere ghost shell (Solar Side Flames)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun SphereGhostShellSolarPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = SphereGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                motionPhase = 0.19f,
                flare = 0.45f,
                flareColor = 0xffffb347.toInt(),
                solarLevel = 1f,
                solarFlare = 0.65f,
                eyeFlare = 0.65f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.35f,
                eyeColor = 0xffffb347.toInt(),
                eyeFlare = 0.65f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                motionPhase = 0.19f,
                flare = 0.45f,
                flareColor = 0xffffb347.toInt(),
                solarLevel = 1f,
                solarFlare = 0.65f,
            )
        }
    }
}

@Preview(
    name = "Orbital sphere ghost shell (Flashlight Mimic)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun SphereGhostShellFlashlightPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = SphereGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                motionPhase = 0.18f,
                flare = 0.92f,
                eyeFlare = 0.92f,
                flashlightLevel = 1f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0.08f, -0.05f),
                phase = 0.35f,
                focusScale = 1.1f,
                eyeFlare = 0.92f,
                flashlightLevel = 1f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                motionPhase = 0.18f,
                flare = 0.92f,
            )
        }
    }
}
