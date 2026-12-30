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
import androidx.core.graphics.withSave
import androidx.core.graphics.withScale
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
import com.gocalsd.eyesUpLive.shell.motion.AstrolabeMotion
import com.gocalsd.eyesUpLive.shell.profile.AstrolabeEmitterProfile
import com.gocalsd.eyesUpLive.shellEffects.ShellEdgeSegment
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectUtils
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectsPipeline
import com.gocalsd.eyesUpLive.shellEffects.SolarVentSpec
import kotlin.math.cos
import kotlin.math.sin

/**
 * Astrolabe Halo Ghost shell implementation featuring telescope-targeting counter-oscillating
 * celestial rings, a vibrant retina-colored inner optical ring, telescoping cardinal spires and
 * lateral fins, and diagonal orbital crescent brackets.
 *
 * ### Internal Architecture
 * - **Kinematics**: Evaluates [com.gocalsd.eyesUpLive.shell.motion.AstrolabeMotion.at] so the outer and inner rings perform smooth
 *   bidirectional rack-focus sweeps (spinning one direction, reversing past focal lock, and
 *   settling cleanly on target) while the inner optical ring zooms inward on [com.gocalsd.eyesUpLive.shell.motion.AstrolabeMotion.focusLock].
 * - **Two-Pass Layering**:
 *   - [draw] renders backdrop auras, orbital solar vents, rear meridian skeleton, vibrant
 *     retina-lit inner targeting ring, outer celestial ring, lateral fins, and the core eye housing.
 *   - [drawForeground] renders 4 radial crescent brackets, top/bottom cardinal spires, frost eye
 *     overhang, an 8-node celestial surge cage, and emitted particle systems.
 */
class AstrolabeGhostShell : GhostShell {
    private val effects = ShellEffectsPipeline()

    override fun draw(
        canvas: Canvas,
        center: PointF,
        radius: Float,
        paint: Paint,
        shimmer: Float,
        motionPhase: Float,
        flare: Float,
        backgroundSpin: Float,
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
        val clampedEyeFlicker = eyeFlicker.coerceIn(0.05f, 1f)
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
        val buildup = maxOf(clampedRust, clampedFrost)

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = AstrolabeMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                if (clampedFlashlight > 0.01f) {
                    val beamRadius = 4.5f + 1.4f * clampedFlashlight
                    val beamTint = ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), 0.72f)
                    val beamAlpha = (112f * clampedFlashlight * clampedEyeFlicker).toInt().coerceIn(0, 185)
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f,
                        0f,
                        beamRadius,
                        intArrayOf(
                            Color.argb(beamAlpha, 0xff, 0xfa, 0xf0),
                            Color.argb((beamAlpha * 0.42f).toInt(), Color.red(beamTint), Color.green(beamTint), Color.blue(beamTint)),
                            Color.argb(0, Color.red(flareColor), Color.green(flareColor), Color.blue(flareColor)),
                        ),
                        floatArrayOf(0.18f, 0.56f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(0f, 0f, beamRadius, paint)
                    paint.shader = null
                }

                val solarVents = if (clampedSolar > 0.01f) {
                    val open = (0.48f + clampedFlare * 0.5f + clampedSolarFlare * 0.45f).coerceIn(0.35f, 1.35f)
                    listOf(-45f, 45f, 135f, 225f).mapIndexed { idx, deg ->
                        val rad = Math.toRadians(deg.toDouble())
                        val r = 2.66f * motion.ringScale
                        SolarVentSpec(
                            x = (cos(rad) * r).toFloat(),
                            y = (sin(rad) * r).toFloat(),
                            outAngleDeg = deg,
                            curlSign = if (idx % 2 == 0) -1f else 1f,
                            openFactor = open,
                        )
                    }
                } else {
                    emptyList()
                }

                effects.drawBackAurasAndStatic(
                    canvas = this,
                    paint = paint,
                    shimmer = shimmer,
                    flare = clampedFlare,
                    flareColor = flareColor,
                    primaryColor = primaryColor,
                    frostLevel = clampedFrost,
                    surgeLevel = clampedSurge,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    chargingSurgeFlare = clampedChargingSurge,
                    surgeArcs = surgeArcs,
                    cosmicLevel = clampedCosmic,
                    cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora,
                    floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar,
                    solarFlare = clampedSolarFlare,
                    solarVents = solarVents,
                    solarParticles = solarParticles,
                )

                // Rear meridian skeleton ring for deep celestial parallax (45° uniform symmetry -> 0.5x backgroundSpin wraps seamlessly)
                withSave {
                    val rearScale = (0.90f + (motion.ringScale - 1f) * 0.55f + clampedFlare * 0.03f)
                    scale(rearScale, rearScale)
                    rotate(motion.rearMeridianDeg + backgroundSpin * 0.5f)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 0.12f
                    paint.color = 0xff1c2731.toInt()
                    drawCircle(0f, 0f, 3.04f, paint)
                    paint.strokeWidth = 0.022f
                    paint.color = 0xff2f404d.toInt()
                    drawCircle(0f, 0f, 2.86f, paint)
                    paint.strokeWidth = 0.03f
                    paint.color = 0xff3b4c5a.toInt()
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val c = cos(a).toFloat()
                        val s = sin(a).toFloat()
                        drawLine(c * 2.75f, s * 2.75f, c * 3.24f, s * 3.24f, paint)
                    }
                    paint.style = Paint.Style.FILL
                }

                // Luminous seam pool radiating through the orbital rings
                val seamEnergy = maxOf(
                    clampedFlare,
                    motion.focusLock * 0.48f,
                    clampedChargingSurge * 0.9f,
                    clampedEyeFlare * 0.55f,
                    clampedFlashlight * 0.92f,
                )
                if (seamEnergy > 0.01f) {
                    val seamColor = when {
                        clampedFlashlight > 0.01f -> ShellEffectUtils.blendColor(
                            flareColor,
                            0xfffffaf0.toInt(),
                            (clampedFlashlight * 0.72f).coerceIn(0f, 0.72f),
                        )
                        eyeEffect != EyeEffect.NONE && clampedEyeFlare > 0.10f -> ShellEffectUtils.blendColor(
                            flareColor,
                            eyeEffectColor,
                            0.42f,
                        )
                        else -> flareColor
                    }
                    val glowAlpha = (seamEnergy * (135f + 50f * clampedChargingSurge + 45f * clampedFlashlight) * clampedEyeFlicker)
                        .toInt().coerceIn(0, 255)
                    val r = Color.red(seamColor)
                    val g = Color.green(seamColor)
                    val b = Color.blue(seamColor)
                    val glowR = 2.85f + 0.70f * clampedChargingSurge + 0.80f * clampedFlashlight
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f,
                        0f,
                        glowR,
                        intArrayOf(
                            Color.argb(glowAlpha, r, g, b),
                            Color.argb((glowAlpha * 0.42f).toInt(), r, g, b),
                            Color.argb(0, r, g, b),
                        ),
                        floatArrayOf(0.40f, 0.72f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(0f, 0f, glowR, paint)
                    paint.shader = null
                }

                // Inner vibrant retina-lit telescope targeting ring (-1.0x backgroundSpin wraps cleanly at -360° with zero flip)
                drawAstrolabeRing(
                    canvas = this,
                    paint = paint,
                    innerR = 1.66f,
                    outerR = 1.98f,
                    rotationDeg = motion.innerRingDeg - backgroundSpin,
                    ringScale = motion.innerRingScale,
                    focusLock = motion.focusLock,
                    flare = clampedFlare,
                    chargingSurgeFlare = clampedChargingSurge,
                    flashlightLevel = clampedFlashlight,
                    tickCount = 16,
                    shimmer = shimmer,
                    flareColor = flareColor,
                    eyeEffect = eyeEffect,
                    eyeEffectColor = eyeEffectColor,
                    eyeFlare = clampedEyeFlare,
                    eyeFlicker = clampedEyeFlicker,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    rustLevel = clampedRust,
                    frostLevel = clampedFrost,
                    surgeLevel = clampedSurge,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    cosmicLevel = clampedCosmic,
                    cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora,
                    floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar,
                    solarFlare = clampedSolarFlare,
                    scorchMarks = scorchMarks.filter { it.zone == ScorchZone.CORE },
                    seedBase = 100,
                    isOuter = false,
                )

                // Outer rotating celestial halo ring (+1.0x backgroundSpin wraps cleanly at +360° with zero flip)
                drawAstrolabeRing(
                    canvas = this,
                    paint = paint,
                    innerR = 2.48f,
                    outerR = 2.86f,
                    rotationDeg = motion.outerRingDeg + backgroundSpin,
                    ringScale = motion.ringScale,
                    focusLock = motion.focusLock,
                    flare = clampedFlare,
                    chargingSurgeFlare = clampedChargingSurge,
                    flashlightLevel = clampedFlashlight,
                    tickCount = 24,
                    shimmer = shimmer,
                    flareColor = flareColor,
                    eyeEffect = eyeEffect,
                    eyeEffectColor = eyeEffectColor,
                    eyeFlare = clampedEyeFlare,
                    eyeFlicker = clampedEyeFlicker,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    rustLevel = clampedRust,
                    frostLevel = clampedFrost,
                    surgeLevel = clampedSurge,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    cosmicLevel = clampedCosmic,
                    cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora,
                    floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar,
                    solarFlare = clampedSolarFlare,
                    scorchMarks = scorchMarks.filter { it.zone == ScorchZone.LEFT_WING || it.zone == ScorchZone.RIGHT_WING },
                    seedBase = 200,
                    isOuter = true,
                )

                // Left & right telescoping lateral fins
                for (side in floatArrayOf(-1f, 1f)) {
                    drawLateralFin(
                        canvas = this,
                        paint = paint,
                        side = side,
                        motion = motion,
                        shimmer = shimmer,
                        flareColor = flareColor,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        rustLevel = clampedRust,
                        frostLevel = clampedFrost,
                        surgeLevel = clampedSurge,
                        effectiveSurgeFlare = effectiveSurgeFlare,
                        cosmicLevel = clampedCosmic,
                        cosmicFlare = clampedCosmicFlare,
                        floraLevel = clampedFlora,
                        floraFlare = clampedFloraFlare,
                        solarLevel = clampedSolar,
                        solarFlare = clampedSolarFlare,
                        scorchMarks = scorchMarks.filter {
                            it.zone == if (side > 0f) ScorchZone.RIGHT_WING else ScorchZone.LEFT_WING
                        },
                    )
                }

                effects.drawCoreHousingWithEffects(
                    canvas = this,
                    paint = paint,
                    shimmer = shimmer,
                    primaryColor = primaryColor,
                    flareColor = flareColor,
                    rustLevel = clampedRust,
                    frostLevel = clampedFrost,
                    surgeLevel = clampedSurge,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    surgeArcs = surgeArcs,
                    cosmicLevel = clampedCosmic,
                    cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora,
                    floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar,
                    solarFlare = clampedSolarFlare,
                    scorchMarks = scorchMarks,
                )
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
        canvas: Canvas,
        center: PointF,
        radius: Float,
        paint: Paint,
        shimmer: Float,
        motionPhase: Float,
        flare: Float,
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
                val motion = AstrolabeMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                // 4 diagonal crescent brackets breathing radially around the mid-ring
                val bracketAngles = listOf(-45f, 45f, 135f, 225f)
                for ((idx, deg) in bracketAngles.withIndex()) {
                    val zone = if (deg == -45f || deg == 45f) ScorchZone.RIGHT_WING else ScorchZone.LEFT_WING
                    drawCrescentBracket(
                        canvas = this,
                        paint = paint,
                        midAngleDeg = deg,
                        index = idx,
                        motion = motion,
                        shimmer = shimmer,
                        flareColor = flareColor,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        rustLevel = clampedRust,
                        frostLevel = clampedFrost,
                        surgeLevel = clampedSurge,
                        effectiveSurgeFlare = effectiveSurgeFlare,
                        cosmicLevel = clampedCosmic,
                        cosmicFlare = clampedCosmicFlare,
                        floraLevel = clampedFlora,
                        floraFlare = clampedFloraFlare,
                        solarLevel = clampedSolar,
                        solarFlare = clampedSolarFlare,
                        scorchMarks = scorchMarks.filter { it.zone == zone && it.segmentIndex == idx },
                    )
                }

                // Top & bottom vertical cardinal spires
                drawCardinalSpire(
                    canvas = this,
                    paint = paint,
                    isTop = true,
                    motion = motion,
                    shimmer = shimmer,
                    flareColor = flareColor,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    rustLevel = clampedRust,
                    frostLevel = clampedFrost,
                    surgeLevel = clampedSurge,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    cosmicLevel = clampedCosmic,
                    cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora,
                    floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar,
                    solarFlare = clampedSolarFlare,
                    scorchMarks = scorchMarks.filter { it.zone == ScorchZone.TOP_PLATE },
                )
                drawCardinalSpire(
                    canvas = this,
                    paint = paint,
                    isTop = false,
                    motion = motion,
                    shimmer = shimmer,
                    flareColor = flareColor,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    rustLevel = clampedRust,
                    frostLevel = clampedFrost,
                    surgeLevel = clampedSurge,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    cosmicLevel = clampedCosmic,
                    cosmicFlare = clampedCosmicFlare,
                    floraLevel = clampedFlora,
                    floraFlare = clampedFloraFlare,
                    solarLevel = clampedSolar,
                    solarFlare = clampedSolarFlare,
                    scorchMarks = scorchMarks.filter { it.zone == ScorchZone.BOTTOM_PLATE },
                )

                effects.drawForegroundParticlesAndArcs(
                    canvas = this,
                    paint = paint,
                    shimmer = shimmer,
                    flareColor = flareColor,
                    rustFlakes = rustFlakes,
                    frostLevel = clampedFrost,
                    frostParticles = frostParticles,
                    surgeLevel = clampedSurge,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    chargingSurgeFlare = clampedChargingSurge,
                    chargingCageNodes = if (clampedSurge > 0.01f && clampedChargingSurge > 0.02f) {
                        AstrolabeEmitterProfile.chargingCageNodes(shimmer, clampedFlare, clampedChargingSurge)
                    } else {
                        emptyList()
                    },
                    surgeSparks = surgeSparks,
                    surgeArcs = surgeArcs,
                    cosmicFlare = clampedCosmicFlare,
                    cosmicMotes = cosmicMotes,
                    floraParticles = floraParticles,
                    solarParticles = solarParticles,
                    cageSegments = 4,
                )
            } finally {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.strokeCap = Paint.Cap.BUTT
                paint.strokeJoin = Paint.Join.MITER
            }
        }
    }

    private fun drawAstrolabeRing(
        canvas: Canvas,
        paint: Paint,
        innerR: Float,
        outerR: Float,
        rotationDeg: Float,
        ringScale: Float,
        focusLock: Float,
        flare: Float,
        chargingSurgeFlare: Float,
        flashlightLevel: Float,
        tickCount: Int,
        shimmer: Float,
        flareColor: Int,
        eyeEffect: EyeEffect,
        eyeEffectColor: Int,
        eyeFlare: Float,
        eyeFlicker: Float,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeLevel: Float,
        effectiveSurgeFlare: Float,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
        seedBase: Int,
        isOuter: Boolean,
    ) {
        val retinaColor = when {
            flashlightLevel > 0.01f -> ShellEffectUtils.blendColor(
                flareColor,
                0xfffffaf0.toInt(),
                (flashlightLevel * 0.72f).coerceIn(0f, 0.72f),
            )
            eyeEffect != EyeEffect.NONE && eyeFlare > 0.08f -> ShellEffectUtils.blendColor(
                flareColor,
                eyeEffectColor,
                0.48f,
            )
            else -> flareColor
        }
        val retinaHot = ShellEffectUtils.blendColor(retinaColor, Color.WHITE, 0.58f)
        val rRet = Color.red(retinaColor)
        val gRet = Color.green(retinaColor)
        val bRet = Color.blue(retinaColor)
        val rMid = (innerR + outerR) * 0.5f

        val shimmerBreath = 0.5f + 0.5f * sin(shimmer * 2.0 * kotlin.math.PI).toFloat()
        val innerGlowEnergy = (
            0.46f +
                shimmerBreath * 0.14f +
                focusLock * 0.44f +
                flare * 0.30f +
                eyeFlare * 0.34f +
                chargingSurgeFlare * 0.38f +
                flashlightLevel * 0.35f
            ).coerceIn(0.32f, 1.0f) * eyeFlicker

        canvas.withSave {
            scale(ringScale, ringScale)

            // Vibrant retina-colored halo aura radiating from the inner targeting ring
            if (!isOuter) {
                val auraOuter = outerR + 0.36f + focusLock * 0.14f
                val peakStop = (rMid / auraOuter).coerceIn(0.45f, 0.85f)
                val innerFadeStop = ((innerR - 0.24f) / auraOuter).coerceIn(0.25f, peakStop - 0.08f)
                val haloPeakAlpha = (150f * innerGlowEnergy).toInt().coerceIn(45, 225)
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    0f,
                    0f,
                    auraOuter,
                    intArrayOf(
                        Color.argb(0, rRet, gRet, bRet),
                        Color.argb((haloPeakAlpha * 0.45f).toInt(), rRet, gRet, bRet),
                        Color.argb(haloPeakAlpha, rRet, gRet, bRet),
                        Color.argb((haloPeakAlpha * 0.38f).toInt(), rRet, gRet, bRet),
                        Color.argb(0, rRet, gRet, bRet),
                    ),
                    floatArrayOf(innerFadeStop, innerFadeStop + (peakStop - innerFadeStop) * 0.55f, peakStop, peakStop + (1f - peakStop) * 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(0f, 0f, auraOuter, paint)
                paint.shader = null
            }

            rotate(rotationDeg)

            // Keep upper-left metallic light source stationary in world space across all ring rotations
            val invLightRad = Math.toRadians(-rotationDeg.toDouble())
            val cosL = cos(invLightRad).toFloat()
            val sinL = sin(invLightRad).toFloat()
            val lightX = -0.75f * cosL - (-0.75f) * sinL
            val lightY = -0.75f * sinL + (-0.75f) * cosL

            val quadStarts = floatArrayOf(-38f, 52f, 142f, 232f)
            val sweep = 76f
            val baseLight = shadePrimary(if (isOuter) 0xfff8fafc.toInt() else 0xffd7e1ea.toInt(), primaryColor, rustLevel, frostLevel)
            val baseDark = shadePrimary(if (isOuter) 0xff8f9fae.toInt() else 0xff5a6c7b.toInt(), primaryColor, rustLevel, frostLevel)

            for (qIdx in quadStarts.indices) {
                val startDeg = quadStarts[qIdx]
                val seg = ShellEffectUtils.buildArcSegmentPath(innerR, outerR, startDeg, sweep)
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    lightX,
                    lightY,
                    outerR * 1.45f,
                    intArrayOf(baseLight, baseDark),
                    floatArrayOf(0.25f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawPath(seg, paint)
                paint.shader = null

                val inlayInner = innerR + (outerR - innerR) * 0.24f
                val inlayOuter = innerR + (outerR - innerR) * 0.76f
                if (isOuter) {
                    // Secondary-color celestial arc band inlaid inside the outer ring
                    val inlay = ShellEffectUtils.buildArcSegmentPath(inlayInner, inlayOuter, startDeg + 14f, sweep - 28f)
                    drawSecondaryInlay(this, paint, inlay, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = seedBase + qIdx * 11)
                } else {
                    // Vibrant retina-lit optical conduit track recessed into the inner targeting ring
                    val conduit = ShellEffectUtils.buildArcSegmentPath(inlayInner, inlayOuter, startDeg + 8f, sweep - 16f)
                    val trackDark = ShellEffectUtils.blendColor(0xff0b131b.toInt(), retinaColor, (0.55f + 0.35f * innerGlowEnergy).coerceIn(0f, 1f))
                    val trackBright = ShellEffectUtils.blendColor(retinaColor, retinaHot, (0.35f + 0.45f * innerGlowEnergy).coerceIn(0f, 1f))
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f,
                        0f,
                        inlayOuter,
                        intArrayOf(trackDark, trackBright, trackDark),
                        floatArrayOf(inlayInner / inlayOuter, rMid / inlayOuter, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawPath(conduit, paint)
                    paint.shader = null

                    // Crisp white-hot core optical filament tracing the center of the conduit
                    val filamentRect = RectF(-rMid, -rMid, rMid, rMid)
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeWidth = 0.042f + 0.020f * focusLock
                    paint.color = Color.argb((215f * innerGlowEnergy).toInt().coerceIn(70, 255), Color.red(retinaHot), Color.green(retinaHot), Color.blue(retinaHot))
                    drawArc(filamentRect, startDeg + 11f, sweep - 22f, false, paint)
                    paint.strokeCap = Paint.Cap.BUTT
                    paint.style = Paint.Style.FILL
                }

                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.020f
                paint.color = if (isOuter) {
                    ShellEffectUtils.panelStrokeFor(baseDark)
                } else {
                    ShellEffectUtils.blendColor(ShellEffectUtils.panelStrokeFor(baseDark), retinaColor, (0.48f * innerGlowEnergy).coerceIn(0f, 0.72f))
                }
                drawPath(seg, paint)
                paint.style = Paint.Style.FILL

                val midDeg = startDeg + sweep * 0.5f
                val e1Rad = Math.toRadians((startDeg + 4f).toDouble())
                val e2Rad = Math.toRadians((startDeg + sweep - 4f).toDouble())
                val edges = listOf(
                    ShellEdgeSegment(
                        (cos(e1Rad) * outerR).toFloat(),
                        (sin(e1Rad) * outerR).toFloat(),
                        (cos(e2Rad) * outerR).toFloat(),
                        (sin(e2Rad) * outerR).toFloat(),
                        spikeLength = if (isOuter) 0.22f else 0.14f,
                        needleCount = if (isOuter) 10 else 6,
                        threshold = 0.14f,
                    ),
                )
                effects.drawSegmentEffects(
                    canvas = this,
                    paint = paint,
                    segmentPath = seg,
                    shimmer = shimmer,
                    primaryColor = primaryColor,
                    flareColor = flareColor,
                    rustLevel = rustLevel,
                    frostLevel = frostLevel,
                    surgeLevel = surgeLevel,
                    effectiveSurgeFlare = effectiveSurgeFlare,
                    cosmicLevel = cosmicLevel,
                    cosmicFlare = cosmicFlare,
                    floraLevel = floraLevel,
                    floraFlare = floraFlare,
                    solarLevel = solarLevel,
                    solarFlare = solarFlare,
                    scorchMarks = scorchMarks,
                    seed = seedBase + qIdx * 19,
                    edges = edges,
                    heavyFrost = isOuter && qIdx % 2 == 0,
                    cosmicFocalX = (cos(Math.toRadians(midDeg.toDouble())) * rMid).toFloat(),
                    cosmicFocalY = (sin(Math.toRadians(midDeg.toDouble())) * rMid).toFloat(),
                )
            }

            // Precision engraved degree tick marks around the astrolabe ring
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.016f
            paint.color = if (isOuter) {
                ShellEffectUtils.blendColor(baseDark, 0xff0d141a.toInt(), 0.55f)
            } else {
                ShellEffectUtils.blendColor(0xff0d141a.toInt(), retinaHot, (0.52f * innerGlowEnergy).coerceIn(0.2f, 0.78f))
            }
            for (t in 0 until tickCount) {
                val deg = t * (360f / tickCount)
                val rad = Math.toRadians(deg.toDouble())
                val c = cos(rad).toFloat()
                val s = sin(rad).toFloat()
                val r0 = innerR + 0.04f
                val r1 = outerR - 0.04f
                drawLine(c * r0, s * r0, c * r1, s * r1, paint)
            }

            if (isOuter) {
                // 4 luminous celestial node pips at cardinal joints
                val glowAlpha = ((145f + 75f * eyeFlare + 55f * focusLock) * eyeFlicker).toInt().coerceIn(70, 255)
                paint.style = Paint.Style.FILL
                for (deg in listOf(0f, 90f, 180f, 270f)) {
                    val rad = Math.toRadians(deg.toDouble())
                    val px = (cos(rad) * rMid).toFloat()
                    val py = (sin(rad) * rMid).toFloat()
                    paint.color = Color.argb(glowAlpha, rRet, gRet, bRet)
                    drawCircle(px, py, 0.105f + 0.018f * focusLock, paint)
                    paint.color = Color.argb(235, 0xff, 0xff, 0xff)
                    drawCircle(px, py, 0.045f, paint)
                }
            } else {
                // Vibrant inner retina rim-light + animated optical scan sweep + 4 inward rangefinder reticles
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.032f + 0.016f * focusLock
                paint.color = Color.argb((195f * innerGlowEnergy).toInt().coerceIn(60, 245), rRet, gRet, bRet)
                drawCircle(0f, 0f, innerR + 0.015f, paint)

                // Twin sweeping optical scan highlights orbiting smoothly with shimmer
                val scanRect = RectF(-rMid, -rMid, rMid, rMid)
                val scanStart = (shimmer * 360f) % 360f
                val scanSpan = 42f + 26f * focusLock
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 0.075f + 0.025f * focusLock
                paint.color = Color.argb((155f * innerGlowEnergy).toInt().coerceIn(55, 225), Color.red(retinaHot), Color.green(retinaHot), Color.blue(retinaHot))
                drawArc(scanRect, scanStart, scanSpan, false, paint)
                drawArc(scanRect, (scanStart + 180f) % 360f, scanSpan, false, paint)
                paint.strokeCap = Paint.Cap.BUTT

                // 4 glowing inward-pointing telescope rangefinder chevrons at cardinal joints
                val pipAlpha = ((180f + 75f * focusLock) * eyeFlicker).toInt().coerceIn(85, 255)
                paint.style = Paint.Style.FILL
                for (deg in listOf(0f, 90f, 180f, 270f)) {
                    withSave {
                        rotate(deg)
                        val chevron = ShellEffectUtils.polygon(
                            innerR - 0.06f, 0f,
                            innerR + 0.14f, -0.075f,
                            outerR - 0.02f, 0f,
                            innerR + 0.14f, 0.075f,
                        )
                        paint.color = Color.argb(pipAlpha, rRet, gRet, bRet)
                        drawPath(chevron, paint)
                        paint.color = Color.argb((235f * eyeFlicker).toInt().coerceIn(110, 255), Color.red(retinaHot), Color.green(retinaHot), Color.blue(retinaHot))
                        drawCircle(rMid, 0f, 0.052f + 0.015f * focusLock, paint)
                    }
                }
            }
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawLateralFin(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        motion: AstrolabeMotion,
        shimmer: Float,
        flareColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeLevel: Float,
        effectiveSurgeFlare: Float,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        canvas.withScale(side, 1f) {
            translate(motion.lateralFinOffset, 0f)

            val fin = ShellEffectUtils.polygon(
                1.84f, -0.34f,
                2.84f, -0.44f,
                3.86f, 0f,
                2.84f, 0.44f,
                1.84f, 0.34f,
                1.98f, 0f,
            )
            val light = shadePrimary(0xfff6f9fb.toInt(), primaryColor, rustLevel, frostLevel)
            val dark = shadePrimary(0xff778794.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, fin, light, dark, ShellEffectUtils.panelStrokeFor(dark), strokeWidth = 0.020f)

            // Secondary-color astrolabe spear inlay
            val spear = ShellEffectUtils.polygon(
                2.42f, -0.18f,
                3.56f, 0f,
                2.42f, 0.18f,
                2.58f, 0f,
            )
            drawSecondaryInlay(this, paint, spear, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (side > 0f) 43 else 89)

            val edges = listOf(
                ShellEdgeSegment(2.84f, -0.44f, 3.86f, 0f, spikeLength = 0.22f, needleCount = 8, threshold = 0.10f),
                ShellEdgeSegment(3.86f, 0f, 2.84f, 0.44f, spikeLength = 0.22f, needleCount = 8, threshold = 0.12f),
            )
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = fin,
                shimmer = shimmer,
                primaryColor = primaryColor,
                flareColor = flareColor,
                rustLevel = rustLevel,
                frostLevel = frostLevel,
                surgeLevel = surgeLevel,
                effectiveSurgeFlare = effectiveSurgeFlare,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
                floraLevel = floraLevel,
                floraFlare = floraFlare,
                solarLevel = solarLevel,
                solarFlare = solarFlare,
                scorchMarks = scorchMarks,
                seed = if (side > 0f) 307 else 353,
                edges = edges,
                heavyFrost = side > 0f,
            )
        }
    }

    private fun drawCrescentBracket(
        canvas: Canvas,
        paint: Paint,
        midAngleDeg: Float,
        index: Int,
        motion: AstrolabeMotion,
        shimmer: Float,
        flareColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeLevel: Float,
        effectiveSurgeFlare: Float,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        val rad = Math.toRadians(midAngleDeg.toDouble())
        val dx = (cos(rad) * motion.bracketRadiusOffset).toFloat()
        val dy = (sin(rad) * motion.bracketRadiusOffset).toFloat()
        canvas.withSave {
            translate(dx, dy)
            val sweep = 42f
            val startDeg = midAngleDeg - sweep * 0.5f
            val bracket = ShellEffectUtils.buildArcSegmentPath(1.98f, 2.40f, startDeg, sweep)

            // Drop shadow onto the rings underneath
            withSave {
                translate(-dx * 0.15f + 0.03f, -dy * 0.15f + 0.04f)
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(95, 0x04, 0x08, 0x0d)
                drawPath(bracket, paint)
            }

            val light = shadePrimary(if (sin(rad) < 0.0) 0xfffafcfd.toInt() else 0xffd0dae2.toInt(), primaryColor, rustLevel, frostLevel)
            val dark = shadePrimary(if (sin(rad) < 0.0) 0xff93a2b0.toInt() else 0xff627381.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, bracket, light, dark, ShellEffectUtils.panelStrokeFor(dark), strokeWidth = 0.022f)

            val trimArc = ShellEffectUtils.buildArcSegmentPath(2.10f, 2.28f, midAngleDeg - 11f, 22f)
            drawSecondaryInlay(this, paint, trimArc, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = 131 + index * 19)

            val eStart = Math.toRadians(startDeg.toDouble())
            val eEnd = Math.toRadians((startDeg + sweep).toDouble())
            val edges = listOf(
                ShellEdgeSegment(
                    (cos(eStart) * 2.40f).toFloat(),
                    (sin(eStart) * 2.40f).toFloat(),
                    (cos(eEnd) * 2.40f).toFloat(),
                    (sin(eEnd) * 2.40f).toFloat(),
                    spikeLength = 0.20f,
                    needleCount = 8,
                    threshold = 0.14f,
                ),
            )
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = bracket,
                shimmer = shimmer,
                primaryColor = primaryColor,
                flareColor = flareColor,
                rustLevel = rustLevel,
                frostLevel = frostLevel,
                surgeLevel = surgeLevel,
                effectiveSurgeFlare = effectiveSurgeFlare,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
                floraLevel = floraLevel,
                floraFlare = floraFlare,
                solarLevel = solarLevel,
                solarFlare = solarFlare,
                scorchMarks = scorchMarks,
                seed = 419 + index * 29,
                edges = edges,
                heavyFrost = cos(rad) > 0.0,
                cosmicFocalX = (cos(rad) * 2.2f).toFloat(),
                cosmicFocalY = (sin(rad) * 2.2f).toFloat(),
            )
        }
    }

    private fun drawCardinalSpire(
        canvas: Canvas,
        paint: Paint,
        isTop: Boolean,
        motion: AstrolabeMotion,
        shimmer: Float,
        flareColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeLevel: Float,
        effectiveSurgeFlare: Float,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
    ) {
        val dir = if (isTop) -1f else 1f
        canvas.withSave {
            translate(0f, dir * motion.verticalSpireOffset)
            val spireScale = 1f + motion.verticalSpireOffset * 0.028f
            scale(spireScale, spireScale)

            val spire = ShellEffectUtils.polygon(
                0f, dir * 3.92f,
                0.38f, dir * 3.55f,
                0.96f, dir * 1.88f,
                0.76f, dir * 1.12f,
                0f, dir * 1.32f,
                -0.76f, dir * 1.12f,
                -0.96f, dir * 1.88f,
                -0.38f, dir * 3.55f,
            )

            // Drop shadow over rings & bezel
            withSave {
                translate(0f, -dir * (0.048f + motion.verticalSpireOffset * 0.12f))
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.argb((92f + 38f * motion.verticalSpireOffset.coerceIn(0f, 1f)).toInt(), 0x04, 0x07, 0x0c)
                drawPath(spire, paint)
            }

            val light = shadePrimary(if (isTop) 0xfffdfeff.toInt() else 0xffd7e1ea.toInt(), primaryColor, rustLevel, frostLevel)
            val dark = shadePrimary(if (isTop) 0xff98a7b4.toInt() else 0xff6b7a87.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, spire, light, dark, ShellEffectUtils.panelStrokeFor(dark), strokeWidth = 0.024f)

            // Right-half chamfer highlight facet
            val facet = ShellEffectUtils.polygon(
                0f, dir * 3.92f,
                0.38f, dir * 3.55f,
                0.96f, dir * 1.88f,
                0.76f, dir * 1.12f,
                0f, dir * 1.32f,
            )
            fillShadedPath(
                this,
                paint,
                facet,
                shadePrimary(if (isTop) 0xffffffff.toInt() else 0xffe4ecf3.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(if (isTop) 0xffc4cfd8.toInt() else 0xff8d9da9.toInt(), primaryColor, rustLevel, frostLevel),
                ShellEffectUtils.panelStrokeFor(dark),
                strokeWidth = 0.014f,
            )

            // Secondary-color astrolabe needle inlay
            val finial = ShellEffectUtils.polygon(
                0f, dir * 3.82f,
                0.28f, dir * 3.40f,
                0f, dir * 2.58f,
                -0.28f, dir * 3.40f,
            )
            drawSecondaryInlay(this, paint, finial, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (isTop) 53 else 97)

            val edges = if (isTop) {
                listOf(
                    ShellEdgeSegment(0f, -3.92f, 0.96f, -1.88f, spikeLength = 0.26f, needleCount = 12, threshold = 0.08f),
                    ShellEdgeSegment(-0.96f, -1.88f, 0f, -3.92f, spikeLength = 0.20f, needleCount = 9, threshold = 0.22f),
                )
            } else {
                listOf(
                    ShellEdgeSegment(0.96f, 1.88f, 0f, 3.92f, spikeLength = 0.28f, needleCount = 12, threshold = 0.08f),
                    ShellEdgeSegment(0f, 3.92f, -0.96f, 1.88f, spikeLength = 0.24f, needleCount = 10, threshold = 0.18f),
                )
            }
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = spire,
                shimmer = shimmer,
                primaryColor = primaryColor,
                flareColor = flareColor,
                rustLevel = rustLevel,
                frostLevel = frostLevel,
                surgeLevel = surgeLevel,
                effectiveSurgeFlare = effectiveSurgeFlare,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
                floraLevel = floraLevel,
                floraFlare = floraFlare,
                solarLevel = solarLevel,
                solarFlare = solarFlare,
                scorchMarks = scorchMarks,
                seed = if (isTop) 601 else 709,
                edges = edges,
                heavyFrost = !isTop,
            )
        }
    }

    private fun shadePrimary(base: Int, primaryColor: Int, rustLevel: Float, frostLevel: Float): Int {
        return ShellEffectUtils.chillColor(
            ShellEffectUtils.oxidizeColor(ShellEffectUtils.tintPrimary(base, primaryColor), rustLevel),
            frostLevel,
        )
    }

    private fun fillShadedPath(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        light: Int,
        dark: Int,
        strokeColor: Int,
        strokeWidth: Float = 0.016f,
    ) {
        val bounds = RectF()
        path.computeBounds(bounds, true)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom, light, dark, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeWidth
        paint.color = strokeColor
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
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
        fillShadedPath(canvas, paint, path, light, dark, stroke, strokeWidth = 0.016f)
        if (cosmicLevel > 0.05f) {
            effects.cosmic.drawTrimWeather(canvas, paint, path, cosmicLevel, seedOffset = seedOffset)
        }
    }
}

@Preview(
    name = "Astrolabe Halo shell (Default)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun AstrolabeGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = AstrolabeGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.2f,
                motionPhase = 0.15f,
                flare = 0f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.2f,
                eyeColor = GhostSettings.DEFAULT_EYE_COLOR,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.2f,
                motionPhase = 0.15f,
                flare = 0f,
            )
        }
    }
}

@Preview(
    name = "Astrolabe Halo shell (Flared)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun AstrolabeGhostShellFlaredPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = AstrolabeGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.4f,
                motionPhase = 0.42f,
                flare = 0.85f,
                primaryColor = 0xff3b76e1.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeFlare = 0.7f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0.18f, -0.1f),
                phase = 0.4f,
                eyeColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeFlare = 0.7f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.4f,
                motionPhase = 0.42f,
                flare = 0.85f,
                primaryColor = 0xff3b76e1.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
            )
        }
    }
}

@Preview(
    name = "Astrolabe Halo shell (Cosmic + Surge)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun AstrolabeGhostShellCosmicPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = AstrolabeGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.55f,
                motionPhase = 0.3f,
                flare = 0.55f,
                cosmicLevel = 0.95f,
                cosmicFlare = 0.7f,
                surgeLevel = 0.7f,
                chargingSurgeFlare = 0.8f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.55f,
                eyeColor = 0xff8c52ff.toInt(),
                eyeFlare = 0.65f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.55f,
                motionPhase = 0.3f,
                flare = 0.55f,
                cosmicLevel = 0.95f,
                cosmicFlare = 0.7f,
                surgeLevel = 0.7f,
                chargingSurgeFlare = 0.8f,
            )
        }
    }
}

@Preview(
    name = "Astrolabe Halo shell (Flora)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun AstrolabeGhostShellFloraPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = AstrolabeGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.3f,
                motionPhase = 0.2f,
                flare = 0.35f,
                floraLevel = 0.9f,
                floraFlare = 0.6f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.3f,
                eyeColor = 0xff4cff9f.toInt(),
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.3f,
                motionPhase = 0.2f,
                flare = 0.35f,
                floraLevel = 0.9f,
                floraFlare = 0.6f,
            )
        }
    }
}
