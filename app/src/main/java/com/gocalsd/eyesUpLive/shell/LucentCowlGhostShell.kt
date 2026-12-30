package com.gocalsd.eyesUpLive.shell

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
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
import com.gocalsd.eyesUpLive.shell.motion.LucentCowlMotion
import com.gocalsd.eyesUpLive.shell.profile.LucentCowlEmitterProfile
import com.gocalsd.eyesUpLive.shellEffects.ShellEdgeSegment
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectUtils
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectsPipeline
import com.gocalsd.eyesUpLive.shellEffects.SolarVentSpec

/**
 * Lucent Cowl Hive-inspired Ghost shell featuring a sculpted bleached-bone V-cowl wrapping
 * tightly around the optical dome, stepped rear chitin shoulder fins, dark inner brow prongs,
 * and a baroque filigree gorget/collar whose luminous inlays sync directly with the Ghost's eye
 * color, flare energy, flashlight beam, and low-battery flicker.
 *
 * ### Internal Architecture
 * - **Kinematics**: Evaluates [LucentCowlMotion.at] for organic carapace breathing with harmonic
 *   phase lag between the main V-cowl halves and stepped rear shoulder fins, outward cowl parting
 *   on flare, gorget drop, and continuous eye-synced `filigreePulse`.
 * - **Two-Pass Layering**:
 *   - [draw] renders flashlight/backdrop auras, solar vents, dark recessed chitin under-cradle,
 *     upper Lucent dome Light-grid arch, stepped rear shoulder fins with exposed flare seams, and
 *     the weathered core optic housing.
 *   - [drawForeground] layers the sculpted V-cowl bone plates with inner synced Light rims,
 *     the synced glowing baroque filigree gorget and bone chin keystone, and foreground particles,
 *     frost overhangs, and charging surge cages.
 */
class LucentCowlGhostShell : GhostShell {
    private val effects = ShellEffectsPipeline()

    // Cached per-frame optic telemetry passed in draw() so foreground filigree stays strictly
    // synchronized with eyeEffect tinting, eyeFlare, eyeFlicker, and flashlight state.
    private var syncedGlowColor: Int = GhostSettings.DEFAULT_EYE_COLOR
    private var syncedEyeFlare: Float = 0f
    private var syncedEyeFlicker: Float = 1f
    private var syncedFlashlight: Float = 0f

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

        val resolvedGlowColor = resolveSyncedGlowColor(
            flareColor = flareColor,
            eyeEffect = eyeEffect,
            eyeEffectColor = eyeEffectColor,
            eyeFlare = clampedEyeFlare,
            flashlightLevel = clampedFlashlight,
        )
        syncedGlowColor = resolvedGlowColor
        syncedEyeFlare = clampedEyeFlare
        syncedEyeFlicker = clampedEyeFlicker
        syncedFlashlight = clampedFlashlight

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = LucentCowlMotion.at(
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
                    val open = (0.48f + motion.filigreePulse * 0.45f + clampedSolarFlare * 0.42f).coerceIn(0.35f, 1.35f)
                    listOf(
                        SolarVentSpec(x = 2.68f + motion.shoulderSpreadX, y = -0.45f, outAngleDeg = -18f, curlSign = -1f, openFactor = open),
                        SolarVentSpec(x = -(2.68f + motion.shoulderSpreadX), y = -0.45f, outAngleDeg = -162f, curlSign = 1f, openFactor = open),
                        SolarVentSpec(x = 1.12f + motion.cowlPartX, y = -1.98f - motion.cowlLiftY, outAngleDeg = -64f, curlSign = -1f, openFactor = open * 0.85f),
                        SolarVentSpec(x = -(1.12f + motion.cowlPartX), y = -1.98f - motion.cowlLiftY, outAngleDeg = -116f, curlSign = 1f, openFactor = open * 0.85f),
                    )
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

                val glowEnergy = computeGlowEnergy(
                    motion = motion,
                    flare = clampedFlare,
                    eyeFlare = clampedEyeFlare,
                    chargingSurgeFlare = clampedChargingSurge,
                    flashlightLevel = clampedFlashlight,
                    eyeFlicker = clampedEyeFlicker,
                )

                // Soft synced Lucent Light halo behind the carapace
                val haloRadius = 3.95f + clampedFlare * 0.55f + clampedFlashlight * 0.55f
                val haloAlpha = (54f + 98f * glowEnergy).toInt().coerceIn(0, 210)
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    0f,
                    0.08f,
                    haloRadius,
                    intArrayOf(
                        withAlpha(resolvedGlowColor, haloAlpha),
                        withAlpha(resolvedGlowColor, (haloAlpha * 0.34f).toInt()),
                        withAlpha(resolvedGlowColor, 0),
                    ),
                    floatArrayOf(0.24f, 0.62f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(0f, 0.08f, haloRadius, paint)
                paint.shader = null

                drawDarkUnderCradle(
                    canvas = this,
                    paint = paint,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    rustLevel = clampedRust,
                    frostLevel = clampedFrost,
                    cosmicLevel = clampedCosmic,
                )

                drawUpperDomeGridArch(
                    canvas = this,
                    paint = paint,
                    motion = motion,
                    glowColor = resolvedGlowColor,
                    glowEnergy = glowEnergy,
                    backgroundSpin = backgroundSpin,
                )

                // Rear overlapping stepped bone shoulder fins
                for (side in floatArrayOf(-1f, 1f)) {
                    val zone = if (side > 0f) ScorchZone.RIGHT_WING else ScorchZone.LEFT_WING
                    val finScorches = scorchMarks.filter { it.zone == zone && it.segmentIndex == 1 }
                    drawRearShoulderFin(
                        canvas = this,
                        paint = paint,
                        side = side,
                        motion = motion,
                        shimmer = shimmer,
                        flare = clampedFlare,
                        flareColor = flareColor,
                        glowColor = resolvedGlowColor,
                        glowEnergy = glowEnergy,
                        primaryColor = primaryColor,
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
                        scorchMarks = finScorches,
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

        val resolvedGlowColor = syncedGlowColor
        val motion = LucentCowlMotion.at(
            phase = motionPhase,
            flare = clampedFlare,
            shimmer = shimmer,
            chargingSurgeFlare = clampedChargingSurge,
            buildup = buildup,
        )
        val glowEnergy = computeGlowEnergy(
            motion = motion,
            flare = clampedFlare,
            eyeFlare = syncedEyeFlare,
            chargingSurgeFlare = clampedChargingSurge,
            flashlightLevel = syncedFlashlight,
            eyeFlicker = syncedEyeFlicker,
        )

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {

                // Sculpted twin V-cowl bone cheeks framing the optical dome
                for (side in floatArrayOf(-1f, 1f)) {
                    val wingZone = if (side > 0f) ScorchZone.RIGHT_WING else ScorchZone.LEFT_WING
                    val topSegIdx = if (side > 0f) 1 else 0
                    val cheekScorches = scorchMarks.filter {
                        (it.zone == wingZone && it.segmentIndex == 0) ||
                            (it.zone == ScorchZone.TOP_PLATE && it.segmentIndex == topSegIdx)
                    }
                    drawCowlCheekPlate(
                        canvas = this,
                        paint = paint,
                        side = side,
                        motion = motion,
                        shimmer = shimmer,
                        flareColor = flareColor,
                        glowColor = resolvedGlowColor,
                        glowEnergy = glowEnergy,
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
                        scorchMarks = cheekScorches,
                    )
                }

                // Baroque synced-glow filigree gorget & bone chin keystone
                drawSyncedFiligreeGorget(
                    canvas = this,
                    paint = paint,
                    motion = motion,
                    shimmer = shimmer,
                    flareColor = flareColor,
                    glowColor = resolvedGlowColor,
                    glowEnergy = glowEnergy,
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
                        LucentCowlEmitterProfile.chargingCageNodes(shimmer, clampedFlare, clampedChargingSurge)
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

    private fun resolveSyncedGlowColor(
        flareColor: Int,
        eyeEffect: EyeEffect,
        eyeEffectColor: Int,
        eyeFlare: Float,
        flashlightLevel: Float,
    ): Int = when {
        flashlightLevel > 0.01f -> ShellEffectUtils.blendColor(
            flareColor,
            0xfffffaf0.toInt(),
            (0.45f + flashlightLevel * 0.42f).coerceIn(0f, 0.88f),
        )
        eyeEffect != EyeEffect.NONE -> ShellEffectUtils.blendColor(
            flareColor,
            eyeEffectColor,
            (0.32f + eyeFlare * 0.25f).coerceIn(0f, 0.65f),
        )
        else -> flareColor
    }

    private fun computeGlowEnergy(
        motion: LucentCowlMotion,
        flare: Float,
        eyeFlare: Float,
        chargingSurgeFlare: Float,
        flashlightLevel: Float,
        eyeFlicker: Float,
    ): Float {
        val raw = maxOf(
            motion.filigreePulse,
            0.38f + flare * 0.62f,
            0.40f + eyeFlare * 0.65f,
            0.45f + chargingSurgeFlare * 0.72f,
            0.55f + flashlightLevel * 0.65f,
        )
        return (raw * eyeFlicker).coerceIn(0.08f, 1.25f)
    }

    private fun drawDarkUnderCradle(
        canvas: Canvas,
        paint: Paint,
        primaryColor: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        cosmicLevel: Float,
    ) {
        val underCradle = Path().apply {
            moveTo(0f, -2.28f)
            cubicTo(1.58f, -2.20f, 2.78f, -1.35f, 2.86f, 0.18f)
            cubicTo(2.74f, 1.68f, 1.52f, 2.72f, 0f, 2.92f)
            cubicTo(-1.52f, 2.72f, -2.74f, 1.68f, -2.86f, 0.18f)
            cubicTo(-2.78f, -1.35f, -1.58f, -2.20f, 0f, -2.28f)
            close()
        }
        val underTop = shadeSecondaryDark(0xff1e252b.toInt(), secondaryColor, rustLevel, frostLevel, cosmicLevel)
        val underMid = shadeBone(0xff0d1115.toInt(), primaryColor, rustLevel, frostLevel)
        fillMultiGrad(
            canvas,
            paint,
            underCradle,
            0f,
            -2.30f,
            0f,
            2.92f,
            intArrayOf(underTop, underMid, 0xff050709.toInt()),
        )
    }

    private fun drawUpperDomeGridArch(
        canvas: Canvas,
        paint: Paint,
        motion: LucentCowlMotion,
        glowColor: Int,
        glowEnergy: Float,
        backgroundSpin: Float,
    ) {
        val archRadius = 1.58f * motion.domeCageScale
        val archAlpha = (74f + 118f * glowEnergy).toInt().coerceIn(22, 235)
        canvas.withSave {
            val spinTwist = (backgroundSpin % 30f) * 0.25f
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.044f
            paint.color = withAlpha(glowColor, archAlpha)
            drawCircle(0f, -0.02f, archRadius, paint)

            paint.strokeWidth = 0.036f
            paint.color = withAlpha(ShellEffectUtils.blendColor(glowColor, Color.WHITE, 0.35f), (archAlpha * 0.85f).toInt())
            for (angle in floatArrayOf(-56f, -28f, 0f, 28f, 56f)) {
                withSave {
                    rotate(angle + spinTwist)
                    drawLine(0f, -archRadius, 0f, -1.14f, paint)
                }
            }
        }
    }

    private fun drawRearShoulderFin(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        motion: LucentCowlMotion,
        shimmer: Float,
        flare: Float,
        flareColor: Int,
        glowColor: Int,
        glowEnergy: Float,
        primaryColor: Int,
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
            withSave {
                translate(motion.shoulderSpreadX * 0.92f + motion.microJitter * side, -motion.shoulderSpreadX * 0.24f)
                rotate(motion.shoulderTiltDeg, 1.35f, 0.2f)

                val rearFin = Path().apply {
                    moveTo(1.25f, -1.52f)
                    cubicTo(2.38f, -2.02f, 3.28f, -1.66f, 3.52f, -0.56f)
                    cubicTo(3.58f, 0.38f, 3.00f, 1.38f, 1.92f, 1.98f)
                    lineTo(1.18f, 1.48f)
                    close()
                }
                val cTop = shadeBone(0xffb4b2a9.toInt(), primaryColor, rustLevel, frostLevel)
                val cMid = shadeBone(0xff6e6d68.toInt(), primaryColor, rustLevel, frostLevel)
                val cDark = shadeBone(0xff2a2e30.toInt(), primaryColor, rustLevel, frostLevel)
                fillMultiGrad(
                    this,
                    paint,
                    rearFin,
                    1.2f,
                    -1.9f,
                    3.5f,
                    1.95f,
                    intArrayOf(cTop, cMid, cDark),
                    floatArrayOf(0f, 0.56f, 1f),
                )

                // Stepped overlapping chitin ridge grooves
                val grooves = Path().apply {
                    moveTo(2.08f, -1.48f); cubicTo(2.78f, -1.18f, 3.16f, -0.52f, 3.08f, 0.34f)
                    moveTo(1.88f, -0.96f); cubicTo(2.48f, -0.68f, 2.78f, -0.14f, 2.70f, 0.68f)
                    moveTo(1.76f, -0.34f); cubicTo(2.24f, -0.04f, 2.46f, 0.48f, 2.34f, 1.15f)
                }
                strokePath(this, paint, grooves, withAlpha(0xff1b1f22.toInt(), 185), 0.088f)
                val hiLine = shadeBone(0xffeae8e1.toInt(), primaryColor, rustLevel, frostLevel)
                strokePath(this, paint, grooves, withAlpha(hiLine, 105), 0.028f)

                val finEdges = listOf(
                    ShellEdgeSegment(1.25f, -1.52f, 3.52f, -0.56f),
                    ShellEdgeSegment(3.52f, -0.56f, 1.92f, 1.98f),
                )
                effects.drawSegmentEffects(
                    canvas = this,
                    paint = paint,
                    segmentPath = rearFin,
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
                    seed = if (side > 0f) 719 else 733,
                    edges = finEdges,
                )

                // Synced glowing seam exposed between rear shoulder fin and main cowl on flare
                val rearVein = Path().apply {
                    moveTo(1.78f, -1.32f)
                    cubicTo(2.25f, -0.65f, 2.32f, 0.35f, 1.86f, 1.35f)
                }
                strokeSyncedGlowFiligree(
                    canvas = this,
                    paint = paint,
                    path = rearVein,
                    glowColor = glowColor,
                    energy = (0.22f + flare * 0.85f) * (glowEnergy / 0.85f).coerceIn(0.25f, 1.35f),
                    baseWidth = 0.046f,
                    withDarkBacking = false,
                )
            }
        }
    }

    private fun drawCowlCheekPlate(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        motion: LucentCowlMotion,
        shimmer: Float,
        flareColor: Int,
        glowColor: Int,
        glowEnergy: Float,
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
            withSave {
                translate(motion.cowlPartX + motion.microJitter * side, -motion.cowlLiftY)
                rotate(motion.cowlTiltDeg, 0.8f, 1.2f)

                val cowlPlate = Path().apply {
                    moveTo(0.45f, -1.24f)
                    cubicTo(0.96f, -1.68f, 1.65f, -2.56f, 2.32f, -2.86f)
                    cubicTo(3.02f, -2.30f, 3.20f, -1.02f, 2.90f, 0.40f)
                    cubicTo(2.60f, 1.56f, 1.74f, 2.42f, 0.52f, 2.76f)
                    lineTo(0.22f, 1.88f)
                    cubicTo(1.06f, 1.48f, 1.42f, 0.68f, 1.36f, -0.18f)
                    cubicTo(1.30f, -0.82f, 0.96f, -1.16f, 0.45f, -1.24f)
                    close()
                }
                drawDropShadow(this, paint, cowlPlate, -0.12f, 0.15f, 170)

                val boneBright = shadeBone(0xfff8f7f2.toInt(), primaryColor, rustLevel, frostLevel)
                val boneLight = shadeBone(0xffdfded6.toInt(), primaryColor, rustLevel, frostLevel)
                val boneMid = shadeBone(0xffa4a39b.toInt(), primaryColor, rustLevel, frostLevel)
                val boneShadow = shadeBone(0xff4b4d4c.toInt(), primaryColor, rustLevel, frostLevel)

                fillMultiGrad(
                    this,
                    paint,
                    cowlPlate,
                    0.45f,
                    -2.86f,
                    3.05f,
                    2.65f,
                    intArrayOf(boneBright, boneLight, boneMid, boneShadow),
                    floatArrayOf(0f, 0.36f, 0.72f, 1f),
                )

                // Crisp inner planar light-break facet along the cheek hood
                val innerFacet = Path().apply {
                    moveTo(2.29f, -2.80f)
                    cubicTo(2.58f, -1.86f, 2.50f, -0.42f, 2.04f, 0.90f)
                    cubicTo(1.68f, 1.74f, 1.14f, 2.26f, 0.54f, 2.66f)
                    lineTo(0.26f, 1.86f)
                    cubicTo(1.08f, 1.44f, 1.42f, 0.66f, 1.36f, -0.18f)
                    cubicTo(1.32f, -0.82f, 0.98f, -1.16f, 0.48f, -1.24f)
                    cubicTo(1.02f, -1.70f, 1.68f, -2.50f, 2.29f, -2.80f)
                    close()
                }
                val facetHi = ShellEffectUtils.blendColor(boneBright, Color.WHITE, 0.22f)
                fillMultiGrad(
                    this,
                    paint,
                    innerFacet,
                    0.5f,
                    -2.65f,
                    2.35f,
                    2.45f,
                    intArrayOf(facetHi, boneLight, boneMid),
                    floatArrayOf(0f, 0.52f, 1f),
                )

                // Specular bone crest ridge
                val crestLine = Path().apply {
                    moveTo(2.25f, -2.66f)
                    cubicTo(2.50f, -1.64f, 2.40f, -0.35f, 1.94f, 0.92f)
                    cubicTo(1.62f, 1.66f, 1.16f, 2.16f, 0.66f, 2.54f)
                }
                val ridgeAlpha = if (ShellEffectUtils.luminance(boneBright) > 0.35f) 185 else 110
                strokePath(this, paint, crestLine, withAlpha(Color.WHITE, ridgeAlpha), 0.052f)

                // Carved chitin fissures along outer bevel
                val fissure = Path().apply {
                    moveTo(2.50f, -1.44f); quadTo(2.76f, -1.04f, 2.88f, -0.62f)
                    moveTo(2.40f, -0.42f); quadTo(2.70f, -0.02f, 2.76f, 0.46f)
                    moveTo(2.14f, 0.64f); quadTo(2.40f, 1.00f, 2.30f, 1.44f)
                }
                strokePath(this, paint, fissure, withAlpha(0xff232729.toInt(), 165), 0.06f)

                // Small dark inner brow prongs tucked inside the top V-cut (tinted by secondaryColor)
                val innerProng = Path().apply {
                    moveTo(0.54f, -1.32f)
                    lineTo(1.14f, -2.22f)
                    lineTo(0.90f, -1.36f)
                    close()
                }
                val prongLight = shadeSecondaryDark(0xff343b42.toInt(), secondaryColor, rustLevel, frostLevel, cosmicLevel)
                val prongDark = shadeSecondaryDark(0xff111518.toInt(), secondaryColor, rustLevel, frostLevel, cosmicLevel)
                fillMultiGrad(
                    this,
                    paint,
                    innerProng,
                    0.54f,
                    -2.22f,
                    1.14f,
                    -1.32f,
                    intArrayOf(prongLight, prongDark),
                )

                // Weathering & active shell effects clipped cleanly to the bone cowl plate
                val cheekEdges = listOf(
                    ShellEdgeSegment(0.45f, -1.24f, 2.32f, -2.86f),
                    ShellEdgeSegment(2.32f, -2.86f, 2.90f, 0.40f),
                    ShellEdgeSegment(2.90f, 0.40f, 0.52f, 2.76f),
                )
                effects.drawSegmentEffects(
                    canvas = this,
                    paint = paint,
                    segmentPath = cowlPlate,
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
                    seed = if (side > 0f) 811 else 827,
                    edges = cheekEdges,
                )

                // Synced glowing filigree vein tracing the inner V-cowl rim (always vivid above weathering)
                val cowlFiligree = Path().apply {
                    moveTo(0.56f, -1.28f)
                    cubicTo(1.00f, -1.20f, 1.32f, -0.84f, 1.38f, -0.18f)
                    cubicTo(1.44f, 0.68f, 1.08f, 1.48f, 0.28f, 1.88f)
                }
                strokeSyncedGlowFiligree(this, paint, cowlFiligree, glowColor, glowEnergy * 0.88f, 0.052f)

                // Subtle carved glowing chevron accent up near the bone brow peak
                val peakAccent = Path().apply {
                    moveTo(1.42f, -2.02f)
                    quadTo(1.85f, -2.26f, 2.12f, -2.56f)
                }
                strokeSyncedGlowFiligree(this, paint, peakAccent, glowColor, glowEnergy * 0.78f, 0.036f)
            }
        }
    }

    private fun drawSyncedFiligreeGorget(
        canvas: Canvas,
        paint: Paint,
        motion: LucentCowlMotion,
        shimmer: Float,
        flareColor: Int,
        glowColor: Int,
        glowEnergy: Float,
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
        canvas.withTranslation(motion.microJitter * 0.5f, motion.gorgetDropY) {
            val gorget = Path().apply {
                moveTo(-1.46f, 1.34f)
                cubicTo(-0.80f, 1.82f, 0.80f, 1.82f, 1.46f, 1.34f)
                cubicTo(1.26f, 2.26f, 0.70f, 2.98f, 0f, 3.34f)
                cubicTo(-0.70f, 2.98f, -1.26f, 2.26f, -1.46f, 1.34f)
                close()
            }
            drawDropShadow(this, paint, gorget, 0f, 0.16f, 185)

            // Recessed dark gorget backing tinted subtly by secondaryColor and internal synced glow
            val gorgetBase = shadeSecondaryDark(0xff1e2226.toInt(), secondaryColor, rustLevel, frostLevel, cosmicLevel)
            val gorgetLit = ShellEffectUtils.blendColor(gorgetBase, glowColor, (0.18f * glowEnergy).coerceIn(0f, 0.34f))
            fillMultiGrad(
                this,
                paint,
                gorget,
                0f,
                1.34f,
                0f,
                3.34f,
                intArrayOf(gorgetLit, 0xff0c0f12.toInt()),
            )

            // Soft synced radial bloom pool radiating from the filigree gorget
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                0f,
                2.25f,
                1.65f,
                intArrayOf(
                    withAlpha(glowColor, (66f + 88f * glowEnergy).toInt().coerceIn(0, 195)),
                    withAlpha(glowColor, 0),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
            drawCircle(0f, 2.25f, 1.65f, paint)
            paint.shader = null

            // Heavy sculpted baroque border molding rendered as a synced luminous Light-conduit
            strokeSyncedGlowFiligree(this, paint, gorget, glowColor, glowEnergy, 0.088f)

            // Twin baroque filigree scrollwork & outer wing scrolls glowing in sync with the eye
            for (side in floatArrayOf(-1f, 1f)) {
                withScale(side, 1f) {
                    val mainScroll = Path().apply {
                        moveTo(0.48f, 1.82f)
                        cubicTo(0.92f, 1.76f, 1.12f, 2.08f, 0.78f, 2.46f)
                        cubicTo(0.55f, 2.68f, 0.36f, 2.42f, 0.62f, 2.16f)
                    }
                    strokeSyncedGlowFiligree(this, paint, mainScroll, glowColor, glowEnergy * 0.95f, 0.055f)

                    val outerWingScroll = Path().apply {
                        moveTo(1.18f, 1.62f)
                        quadTo(1.06f, 2.12f, 0.56f, 2.86f)
                    }
                    strokeSyncedGlowFiligree(this, paint, outerWingScroll, glowColor, glowEnergy * 0.80f, 0.036f)
                }
            }

            // Sculpted central bone chin-keystone overlapping the glowing collar
            val keystone = Path().apply {
                moveTo(-0.56f, 1.48f)
                quadTo(0f, 1.72f, 0.56f, 1.48f)
                lineTo(0.38f, 2.70f)
                lineTo(0f, 3.22f)
                lineTo(-0.38f, 2.70f)
                close()
            }
            drawDropShadow(this, paint, keystone, 0f, 0.08f, 140)
            val ksHi = shadeBone(0xfff8f7f2.toInt(), primaryColor, rustLevel, frostLevel)
            val ksMid = shadeBone(0xffa4a39b.toInt(), primaryColor, rustLevel, frostLevel)
            val ksDark = shadeBone(0xff4b4d4c.toInt(), primaryColor, rustLevel, frostLevel)
            fillMultiGrad(
                this,
                paint,
                keystone,
                -0.52f,
                1.48f,
                0.52f,
                3.22f,
                intArrayOf(ksHi, ksMid, ksDark),
            )

            val keystoneEdges = listOf(
                ShellEdgeSegment(-0.56f, 1.48f, 0f, 3.22f),
                ShellEdgeSegment(0.56f, 1.48f, 0f, 3.22f),
            )
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = keystone,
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
                seed = 907,
                edges = keystoneEdges,
                heavyFrost = true,
            )

            // Synced luminous central spine-slit down the chin keystone
            val keystoneSlit = Path().apply {
                moveTo(0f, 1.78f)
                lineTo(0f, 2.88f)
            }
            strokeSyncedGlowFiligree(this, paint, keystoneSlit, glowColor, glowEnergy * 1.05f, 0.044f)
        }
    }

    private fun shadeBone(base: Int, primaryColor: Int, rustLevel: Float, frostLevel: Float): Int {
        return ShellEffectUtils.chillColor(
            ShellEffectUtils.oxidizeColor(ShellEffectUtils.tintPrimary(base, primaryColor), rustLevel),
            frostLevel,
        )
    }

    private fun shadeSecondaryDark(
        base: Int,
        secondaryColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        cosmicLevel: Float,
    ): Int {
        val tinted = if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
            base
        } else {
            ShellEffectUtils.blendColor(base, secondaryColor, 0.36f)
        }
        val weathered = ShellEffectUtils.chillColor(
            ShellEffectUtils.oxidizeColor(tinted, rustLevel * 0.65f),
            frostLevel * 0.70f,
        )
        return if (cosmicLevel > 0.01f) {
            ShellEffectUtils.blendColor(weathered, 0xff163352.toInt(), (cosmicLevel * 0.65f).coerceIn(0f, 0.7f))
        } else {
            weathered
        }
    }

    private fun fillMultiGrad(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        colors: IntArray,
        stops: FloatArray? = null,
    ) {
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = LinearGradient(x0, y0, x1, y1, colors, stops, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = null
    }

    private fun strokePath(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        color: Int,
        width: Float,
    ) {
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = width
        paint.color = color
        canvas.drawPath(path, paint)
    }

    /**
     * Renders a multi-layered synced glowing filigree stroke:
     * recessed groove backing -> soft colored bloom halo -> saturated conduit -> white-hot filament.
     */
    private fun strokeSyncedGlowFiligree(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        glowColor: Int,
        energy: Float,
        baseWidth: Float,
        withDarkBacking: Boolean = true,
    ) {
        val clamped = energy.coerceIn(0.08f, 1.25f)
        val deepTint = ShellEffectUtils.blendColor(glowColor, 0xff12100d.toInt(), 0.74f)
        val hotCore = ShellEffectUtils.blendColor(glowColor, Color.WHITE, (0.45f + clamped * 0.36f).coerceIn(0f, 0.94f))

        if (withDarkBacking) {
            strokePath(canvas, paint, path, withAlpha(deepTint, 220), baseWidth * 2.25f)
        }
        strokePath(
            canvas,
            paint,
            path,
            withAlpha(glowColor, (52f + 98f * clamped).toInt().coerceIn(0, 210)),
            baseWidth * (3.0f + clamped * 1.35f),
        )
        strokePath(
            canvas,
            paint,
            path,
            withAlpha(glowColor, (150f + 90f * clamped).toInt().coerceIn(0, 255)),
            baseWidth * 1.35f,
        )
        strokePath(
            canvas,
            paint,
            path,
            withAlpha(hotCore, (170f + 78f * clamped).toInt().coerceIn(0, 255)),
            baseWidth * 0.56f,
        )
    }

    private fun drawDropShadow(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        dx: Float,
        dy: Float,
        alpha: Int = 165,
    ) {
        canvas.withTranslation(dx, dy) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(alpha, 4, 7, 10)
            drawPath(path, paint)
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}

@Preview(
    name = "Lucent Cowl shell (Idle)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff050a0e,
)
@Composable
fun LucentCowlGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = LucentCowlGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.112f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.25f,
                motionPhase = 0.18f,
                flare = 0.18f,
                flareColor = 0xff8cf2ff.toInt(),
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = 0xff8cf2ff.toInt(),
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.25f,
                eyeColor = 0xff8cf2ff.toInt(),
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = 0xff8cf2ff.toInt(),
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.25f,
                motionPhase = 0.18f,
                flare = 0.18f,
                flareColor = 0xff8cf2ff.toInt(),
            )
        }
    }
}

@Preview(
    name = "Lucent Cowl shell (Flared Soulfire)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff050a07,
)
@Composable
fun LucentCowlGhostShellFlaredPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = LucentCowlGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.112f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.42f,
                motionPhase = 0.35f,
                flare = 0.90f,
                flareColor = 0xff52ff82.toInt(),
                eyeFlare = 0.80f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.42f,
                eyeColor = 0xff52ff82.toInt(),
                eyeFlare = 0.80f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.42f,
                motionPhase = 0.35f,
                flare = 0.90f,
                flareColor = 0xff52ff82.toInt(),
            )
        }
    }
}
