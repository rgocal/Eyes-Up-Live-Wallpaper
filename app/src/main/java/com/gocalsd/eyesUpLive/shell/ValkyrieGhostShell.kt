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
import com.gocalsd.eyesUpLive.shell.motion.ValkyrieMotion
import com.gocalsd.eyesUpLive.shell.profile.ValkyrieEmitterProfile
import com.gocalsd.eyesUpLive.shellEffects.ShellEdgeSegment
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectUtils
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectsPipeline
import com.gocalsd.eyesUpLive.shellEffects.SolarVentSpec

/**
 * Valkyrie Chevron Ghost shell implementation featuring swept aerospace delta wings,
 * feathered lower stabilizer blades, a three-tier feathered fairy-wing background fan,
 * a split visor brow, and a sharp ventral keel.
 *
 * ### Internal Architecture
 * - **Kinematics**: Evaluates [ValkyrieMotion.at] for organic fairy-wing flutter (variable-speed
 *   background feathered wings paired with hinged 3D foreshortening on front and rear wings, plus
 *   rapid excited flutter bursts during flares), lateral `wingSpread`, expressive horizontal and
 *   vertical brow parting (`browSplitX`, `browLiftY`), and ventral `keelDropY`.
 * - **Two-Pass Layering**:
 *   - [draw] renders backdrop auras, wing-root solar thruster vents, three-tier feathered
 *     background wings, thruster seam glow, fluttering upper/lower delta wings, and the core
 *     eye housing.
 *   - [drawForeground] renders the twin split brow horns, ventral keel fin, frost eye overhang,
 *     6-node delta surge cage, and active particle emitters.
 */
class ValkyrieGhostShell : GhostShell {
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
                val motion = ValkyrieMotion.at(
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
                    val open = (0.45f + motion.thrusterPulse * 0.65f + clampedSolarFlare * 0.4f).coerceIn(0.35f, 1.35f)
                    listOf(
                        SolarVentSpec(x = 2.48f + motion.wingSpread, y = -0.32f, outAngleDeg = -18f, curlSign = -1f, openFactor = open),
                        SolarVentSpec(x = -(2.48f + motion.wingSpread), y = -0.32f, outAngleDeg = -162f, curlSign = 1f, openFactor = open),
                        SolarVentSpec(x = 2.18f + motion.wingSpread * 0.8f, y = 0.72f, outAngleDeg = 28f, curlSign = -1f, openFactor = open * 0.82f),
                        SolarVentSpec(x = -(2.18f + motion.wingSpread * 0.8f), y = 0.72f, outAngleDeg = 152f, curlSign = 1f, openFactor = open * 0.82f),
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

                val afterburnerColor = when {
                    clampedFlashlight > 0.01f -> ShellEffectUtils.blendColor(
                        flareColor,
                        0xfffffaf0.toInt(),
                        (clampedFlashlight * 0.72f).coerceIn(0f, 0.72f),
                    )
                    eyeEffect != EyeEffect.NONE && clampedEyeFlare > 0.12f -> ShellEffectUtils.blendColor(
                        flareColor,
                        eyeEffectColor,
                        0.45f,
                    )
                    else -> flareColor
                }

                // Three-tier rear feathered background wings (upper dorsal pinion, mid plasma feather,
                // lower ventral pinion) fluttering at organically varying speeds & getting excited on flare
                for (side in floatArrayOf(-1f, 1f)) {
                    drawRearFeatherFan(
                        canvas = this,
                        paint = paint,
                        side = side,
                        motion = motion,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        afterburnerColor = afterburnerColor,
                        eyeFlicker = clampedEyeFlicker,
                        flashlightLevel = clampedFlashlight,
                        rustLevel = clampedRust,
                        frostLevel = clampedFrost,
                        cosmicLevel = clampedCosmic,
                        solarLevel = clampedSolar,
                        solarFlare = clampedSolarFlare,
                    )
                }

                // Afterburner & seam energy radiance
                val seamEnergy = maxOf(
                    clampedFlare,
                    motion.thrusterPulse * 0.58f,
                    clampedChargingSurge * 0.90f,
                    clampedEyeFlare * 0.55f,
                    clampedFlashlight * 0.92f,
                )
                if (seamEnergy > 0.01f) {
                    val seamColor = when {
                        clampedFlashlight > 0.01f -> ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), (clampedFlashlight * 0.72f).coerceIn(0f, 0.72f))
                        eyeEffect != EyeEffect.NONE && clampedEyeFlare > 0.12f -> ShellEffectUtils.blendColor(flareColor, eyeEffectColor, 0.42f)
                        else -> flareColor
                    }
                    val glowAlpha = (seamEnergy * (135f + 50f * clampedChargingSurge + 45f * clampedFlashlight) * clampedEyeFlicker)
                        .toInt().coerceIn(0, 255)
                    val r = Color.red(seamColor)
                    val g = Color.green(seamColor)
                    val b = Color.blue(seamColor)
                    val glowR = 2.70f + 0.70f * clampedChargingSurge + 0.80f * clampedFlashlight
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
                        floatArrayOf(0.42f, 0.74f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(0f, 0f, glowR, paint)
                    paint.shader = null
                }

                // Swept left & right feathered delta wings
                for (side in floatArrayOf(-1f, 1f)) {
                    val zone = if (side > 0f) ScorchZone.RIGHT_WING else ScorchZone.LEFT_WING
                    val zoneScorches = scorchMarks.filter { it.zone == zone }
                    drawDeltaWings(
                        canvas = this,
                        paint = paint,
                        side = side,
                        motion = motion,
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
                        upperScorches = zoneScorches.filter { it.segmentIndex == 0 },
                        lowerScorches = zoneScorches.filter { it.segmentIndex == 1 },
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
                val motion = ValkyrieMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                val topScorches = scorchMarks.filter { it.zone == ScorchZone.TOP_PLATE }
                for (side in floatArrayOf(-1f, 1f)) {
                    drawSplitBrowHorn(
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
                        scorchMarks = topScorches,
                    )
                }

                drawVentralKeel(
                    canvas = this,
                    paint = paint,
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
                        ValkyrieEmitterProfile.chargingCageNodes(shimmer, clampedFlare, clampedChargingSurge)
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

    private fun drawRearFeatherFan(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        motion: ValkyrieMotion,
        primaryColor: Int,
        secondaryColor: Int,
        afterburnerColor: Int,
        eyeFlicker: Float,
        flashlightLevel: Float,
        rustLevel: Float,
        frostLevel: Float,
        cosmicLevel: Float,
        solarLevel: Float,
        solarFlare: Float,
    ) {
        var featherLight = shadePrimary(0xff526476.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)
        var featherMid = shadePrimary(0xff2c3a48.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)
        var featherDark = shadePrimary(0xff121a22.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)
        var bevelLight = shadePrimary(0xff7e92a6.toInt(), primaryColor, rustLevel * 0.80f, frostLevel * 0.80f)
        var edgeStroke = shadePrimary(0xff697d90.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)

        if (cosmicLevel > 0.01f) {
            val ct = (cosmicLevel * 0.72f).coerceIn(0f, 0.78f)
            featherLight = ShellEffectUtils.blendColor(featherLight, 0xff5a8ec0.toInt(), ct)
            featherMid = ShellEffectUtils.blendColor(featherMid, 0xff224268.toInt(), ct)
            featherDark = ShellEffectUtils.blendColor(featherDark, 0xff0d1c32.toInt(), ct)
            bevelLight = ShellEffectUtils.blendColor(bevelLight, 0xff9bd8fc.toInt(), ct * 0.85f)
            edgeStroke = ShellEffectUtils.blendColor(edgeStroke, 0xff8ed6fb.toInt(), ct * 0.75f)
        }
        if (solarLevel > 0.01f) {
            val st = (solarLevel * 0.28f + solarFlare * 0.24f).coerceIn(0f, 0.52f)
            featherLight = ShellEffectUtils.blendColor(featherLight, 0xff7b4226.toInt(), st)
            edgeStroke = ShellEffectUtils.blendColor(edgeStroke, 0xffd4793c.toInt(), st * 0.85f)
        }

        val plasmaIntensity = (
            (0.28f + motion.thrusterPulse * 0.68f + motion.excitement * 0.36f + flashlightLevel * 0.45f) *
                eyeFlicker
            ).coerceIn(0.18f, 1f)
        val plasmaR = Color.red(afterburnerColor)
        val plasmaG = Color.green(afterburnerColor)
        val plasmaB = Color.blue(afterburnerColor)
        val hotCore = ShellEffectUtils.blendColor(afterburnerColor, Color.WHITE, (0.45f + plasmaIntensity * 0.35f).coerceIn(0f, 0.82f))

        canvas.withScale(side, 1f) {
            // Tier 1: Upper dorsal pinion feather rooted behind the core sphere & framing the upper wing gap
            withSave {
                translate(
                    motion.wingSpread * 0.42f + motion.featherFan * 0.07f,
                    -motion.wingSpread * 0.18f - motion.featherFan * 0.05f,
                )
                translate(1.06f, -0.78f)
                rotate(-motion.upperFeatherSweepDeg)
                scale(motion.pinionScaleX, 1f + (1f - motion.pinionScaleX) * 0.14f)
                translate(-1.06f, 0.78f)

                val dorsalFeather = ShellEffectUtils.polygon(
                    0.86f, -0.78f,
                    1.18f, -1.04f,
                    2.06f, -2.62f,
                    3.16f, -2.06f,
                    2.42f, -1.24f,
                    0.96f, -0.56f,
                )
                fillShadedPath(this, paint, dorsalFeather, featherLight, featherDark, edgeStroke, strokeWidth = 0.020f)

                val dorsalBevel = ShellEffectUtils.polygon(
                    2.06f, -2.62f,
                    3.16f, -2.06f,
                    2.90f, -1.96f,
                    2.02f, -2.40f,
                )
                fillShadedPath(this, paint, dorsalBevel, bevelLight, featherMid, edgeStroke, strokeWidth = 0.012f)

                // Subtle fairy-vein energy ridge along the dorsal pinion
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 0.055f
                paint.color = Color.argb((95f * plasmaIntensity).toInt().coerceIn(0, 155), plasmaR, plasmaG, plasmaB)
                drawLine(1.48f, -1.22f, 2.76f, -1.96f, paint)
                paint.strokeWidth = 0.022f
                paint.color = Color.argb((210f * plasmaIntensity).toInt().coerceIn(0, 245), Color.red(hotCore), Color.green(hotCore), Color.blue(hotCore))
                drawLine(1.52f, -1.24f, 2.72f, -1.94f, paint)
                paint.strokeCap = Paint.Cap.BUTT
                paint.style = Paint.Style.FILL
            }

            // Tier 2: Mid-gap primary afterburner feather peeking cleanly between upper & lower delta wings
            withSave {
                translate(motion.wingSpread * 0.64f + motion.featherFan * 0.14f, 0f)
                translate(1.22f, 0f)
                rotate(motion.midFeatherFlutterDeg)
                scale(motion.midFeatherScaleX, 1f + (1f - motion.midFeatherScaleX) * 0.18f)
                translate(-1.22f, 0f)

                val midFeather = ShellEffectUtils.polygon(
                    0.88f, -0.26f,
                    1.40f, -0.34f,
                    3.62f, -0.24f,
                    4.12f, 0.04f,
                    3.44f, 0.36f,
                    1.40f, 0.30f,
                    0.88f, 0.24f,
                )
                fillShadedPath(this, paint, midFeather, featherMid, featherDark, edgeStroke, strokeWidth = 0.020f)

                // Upper bevel facet for crisp aerospace dimension
                val midTopFacet = ShellEffectUtils.polygon(
                    0.96f, -0.24f,
                    1.42f, -0.32f,
                    3.60f, -0.22f,
                    4.04f, 0.03f,
                    0.96f, 0.00f,
                )
                fillShadedPath(this, paint, midTopFacet, featherLight, featherMid, edgeStroke, strokeWidth = 0.012f)

                // Soft ethereal plasma sheen over the feather center (brightens when excited on flare)
                val haloRadius = 1.25f + 0.42f * plasmaIntensity
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    2.68f,
                    0.02f,
                    haloRadius,
                    intArrayOf(
                        Color.argb((135f * plasmaIntensity).toInt().coerceIn(0, 190), plasmaR, plasmaG, plasmaB),
                        Color.argb((46f * plasmaIntensity).toInt().coerceIn(0, 92), plasmaR, plasmaG, plasmaB),
                        Color.argb(0, plasmaR, plasmaG, plasmaB),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(2.68f, 0.02f, haloRadius, paint)
                paint.shader = null

                // Glowing backlit plasma core channel
                val plasmaCore = ShellEffectUtils.polygon(
                    1.68f, -0.11f,
                    3.60f, -0.02f,
                    3.18f, 0.14f,
                    1.68f, 0.11f,
                )
                val coreFillLight = ShellEffectUtils.blendColor(afterburnerColor, Color.WHITE, (0.34f * plasmaIntensity).coerceIn(0f, 0.48f))
                val coreFillDark = ShellEffectUtils.blendColor(0xff121a22.toInt(), afterburnerColor, (0.55f + 0.45f * plasmaIntensity).coerceIn(0.35f, 1f))
                fillShadedPath(this, paint, plasmaCore, coreFillLight, coreFillDark, edgeStroke, strokeWidth = 0.012f)

                // White-hot inner energy filament
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 0.034f
                paint.color = Color.argb((225f * plasmaIntensity).toInt().coerceIn(0, 252), Color.red(hotCore), Color.green(hotCore), Color.blue(hotCore))
                drawLine(1.82f, 0.00f, 3.38f, 0.03f, paint)
                paint.strokeCap = Paint.Cap.BUTT
                paint.style = Paint.Style.FILL
            }

            // Tier 3: Lower ventral pinion feather rooted behind the core sphere & framing the lower wing gap
            withSave {
                translate(
                    motion.wingSpread * 0.40f + motion.featherFan * 0.06f,
                    motion.wingSpread * 0.20f + motion.featherFan * 0.05f,
                )
                translate(1.04f, 0.84f)
                rotate(motion.lowerFeatherSweepDeg)
                scale(motion.pinionScaleX, 1f + (1f - motion.pinionScaleX) * 0.14f)
                translate(-1.04f, -0.84f)

                val ventralFeather = ShellEffectUtils.polygon(
                    0.86f, 0.68f,
                    1.16f, 0.86f,
                    2.72f, 1.48f,
                    2.56f, 2.52f,
                    1.62f, 2.28f,
                    0.92f, 1.04f,
                )
                fillShadedPath(this, paint, ventralFeather, featherLight, featherDark, edgeStroke, strokeWidth = 0.020f)

                // Secondary-color chevron accent at the ventral pinion tip
                val ventralAccent = ShellEffectUtils.polygon(
                    2.04f, 1.62f,
                    2.50f, 2.38f,
                    1.84f, 2.18f,
                    1.76f, 1.80f,
                )
                drawSecondaryInlay(
                    this,
                    paint,
                    ventralAccent,
                    secondaryColor,
                    rustLevel,
                    frostLevel,
                    cosmicLevel,
                    seedOffset = if (side > 0f) 131 else 167,
                )

                // Subtle fairy-vein energy ridge along ventral pinion
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 0.048f
                paint.color = Color.argb((85f * plasmaIntensity).toInt().coerceIn(0, 140), plasmaR, plasmaG, plasmaB)
                drawLine(1.34f, 1.24f, 2.32f, 2.18f, paint)
                paint.strokeWidth = 0.020f
                paint.color = Color.argb((195f * plasmaIntensity).toInt().coerceIn(0, 235), Color.red(hotCore), Color.green(hotCore), Color.blue(hotCore))
                drawLine(1.38f, 1.28f, 2.28f, 2.14f, paint)
                paint.strokeCap = Paint.Cap.BUTT
                paint.style = Paint.Style.FILL
            }
        }
    }

    private fun drawDeltaWings(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        motion: ValkyrieMotion,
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
        upperScorches: List<ScorchMark>,
        lowerScorches: List<ScorchMark>,
    ) {
        canvas.withScale(side, 1f) {
            // Upper primary swept delta wing (leads the fairy-wing flutter stroke)
            withSave {
                translate(motion.wingSpread, -motion.wingSpread * 0.25f + motion.upperWingLiftY)
                translate(1.12f, -0.45f)
                rotate(-motion.upperWingSweepDeg)
                scale(motion.upperWingScaleX, 1f + (1f - motion.upperWingScaleX) * 0.16f)
                translate(-1.12f, 0.45f)

                val upperWing = ShellEffectUtils.polygon(
                    1.04f, -1.00f,
                    2.26f, -2.06f,
                    3.94f, -0.84f,
                    3.16f, -0.18f,
                    1.66f, -0.18f,
                )
                val uLight = shadePrimary(0xfffafcfd.toInt(), primaryColor, rustLevel, frostLevel)
                val uDark = shadePrimary(0xffa3b0bc.toInt(), primaryColor, rustLevel, frostLevel)
                fillShadedPath(this, paint, upperWing, uLight, uDark, ShellEffectUtils.panelStrokeFor(uDark), strokeWidth = 0.022f)

                // Leading-edge highlight bevel
                val leadingBevel = ShellEffectUtils.polygon(
                    2.26f, -2.06f,
                    3.94f, -0.84f,
                    3.68f, -0.78f,
                    2.18f, -1.86f,
                )
                fillShadedPath(
                    this,
                    paint,
                    leadingBevel,
                    shadePrimary(0xffffffff.toInt(), primaryColor, rustLevel, frostLevel),
                    shadePrimary(0xffcad4de.toInt(), primaryColor, rustLevel, frostLevel),
                    ShellEffectUtils.panelStrokeFor(uDark),
                )

                // Secondary-color interceptor wing stripe
                val wingStripe = ShellEffectUtils.polygon(
                    2.14f, -1.48f,
                    3.52f, -0.78f,
                    3.14f, -0.44f,
                    1.94f, -1.08f,
                )
                drawSecondaryInlay(this, paint, wingStripe, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (side > 0f) 17 else 53)

                // Glowing wing-root thruster slit
                val ventSlot = ShellEffectUtils.polygon(
                    1.52f, -0.48f,
                    2.12f, -0.44f,
                    2.04f, -0.28f,
                    1.46f, -0.32f,
                )
                val ventColor = if (eyeEffect != EyeEffect.NONE && eyeFlare > 0.12f) {
                    ShellEffectUtils.blendColor(flareColor, eyeEffectColor, 0.45f)
                } else {
                    flareColor
                }
                val ventLit = ShellEffectUtils.blendColor(0xff141d24.toInt(), ventColor, (motion.thrusterPulse * eyeFlicker).coerceIn(0.15f, 0.95f))
                fillShadedPath(this, paint, ventSlot, ventLit, 0xff0a1015.toInt(), 0xff465460.toInt(), strokeWidth = 0.014f)

                val upperEdges = listOf(
                    ShellEdgeSegment(2.26f, -2.06f, 3.94f, -0.84f, spikeLength = 0.28f, needleCount = 14, threshold = 0.08f),
                    ShellEdgeSegment(3.94f, -0.84f, 3.16f, -0.18f, spikeLength = 0.22f, needleCount = 7, threshold = 0.14f),
                )
                effects.drawSegmentEffects(
                    canvas = this,
                    paint = paint,
                    segmentPath = upperWing,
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
                    scorchMarks = upperScorches,
                    seed = if (side > 0f) 103 else 211,
                    edges = upperEdges,
                    heavyFrost = side > 0f,
                )
            }

            // Lower phase-lagged stabilizer blade (trails the upper wing in fairy-wing flutter)
            withSave {
                translate(motion.wingSpread * 0.88f, motion.wingSpread * 0.25f + motion.lowerWingLiftY)
                translate(1.10f, 0.45f)
                rotate(motion.lowerWingSweepDeg)
                scale(motion.lowerWingScaleX, 1f + (1f - motion.lowerWingScaleX) * 0.14f)
                translate(-1.10f, -0.45f)

                val lowerWing = ShellEffectUtils.polygon(
                    1.64f, 0.22f,
                    3.26f, 0.26f,
                    3.58f, 0.94f,
                    1.88f, 1.96f,
                    1.04f, 1.02f,
                )
                val lLight = shadePrimary(0xffb8c3cd.toInt(), primaryColor, rustLevel, frostLevel)
                val lDark = shadePrimary(0xff4a5864.toInt(), primaryColor, rustLevel, frostLevel)
                fillShadedPath(this, paint, lowerWing, lLight, lDark, ShellEffectUtils.panelStrokeFor(lDark), strokeWidth = 0.022f)

                // Secondary-color stabilizer fin tip
                val stabTrim = ShellEffectUtils.polygon(
                    2.68f, 0.48f,
                    3.46f, 0.90f,
                    2.78f, 1.32f,
                    2.42f, 0.84f,
                )
                drawSecondaryInlay(this, paint, stabTrim, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (side > 0f) 79 else 113)

                val lowerEdges = listOf(
                    ShellEdgeSegment(3.58f, 0.94f, 1.88f, 1.96f, spikeLength = 0.26f, needleCount = 12, threshold = 0.10f),
                    ShellEdgeSegment(3.26f, 0.26f, 3.58f, 0.94f, spikeLength = 0.20f, needleCount = 6, threshold = 0.16f),
                )
                effects.drawSegmentEffects(
                    canvas = this,
                    paint = paint,
                    segmentPath = lowerWing,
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
                    scorchMarks = lowerScorches,
                    seed = if (side > 0f) 317 else 421,
                    edges = lowerEdges,
                    heavyFrost = side > 0f,
                )
            }
        }
    }

    private fun drawSplitBrowHorn(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        motion: ValkyrieMotion,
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
            translate(motion.browSplitX, -motion.browLiftY)
            rotate(-motion.browSplitX * 14f, 0.22f, -1.25f)

            val horn = ShellEffectUtils.polygon(
                0.12f, -1.30f,
                1.04f, -1.04f,
                1.64f, -2.18f,
                0.76f, -3.62f,
                0.14f, -2.56f,
            )

            // Drop shadow over eye housing & upper wing roots
            withSave {
                translate(-0.04f, 0.06f + motion.browLiftY * 0.14f)
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(95, 0x04, 0x07, 0x0c)
                drawPath(horn, paint)
            }

            // Inner visor shadow bevel
            val innerRim = ShellEffectUtils.polygon(
                0.12f, -1.30f,
                1.04f, -1.04f,
                0.94f, -0.96f,
                0.14f, -1.21f,
            )
            fillShadedPath(this, paint, innerRim, 0xff526472.toInt(), 0xff1e2932.toInt(), 0xff141c23.toInt())

            val light = shadePrimary(0xfffdfeff.toInt(), primaryColor, rustLevel, frostLevel)
            val dark = shadePrimary(0xff9aa8b6.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, horn, light, dark, ShellEffectUtils.panelStrokeFor(dark), strokeWidth = 0.022f)

            // Secondary-color chevron crest stripe
            val crest = ShellEffectUtils.polygon(
                0.74f, -3.52f,
                1.12f, -2.84f,
                0.68f, -2.42f,
                0.38f, -2.88f,
            )
            drawSecondaryInlay(this, paint, crest, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (side > 0f) 41 else 83)

            val edges = listOf(
                ShellEdgeSegment(0.76f, -3.62f, 1.64f, -2.18f, spikeLength = 0.24f, needleCount = 10, threshold = 0.08f),
                ShellEdgeSegment(0.14f, -2.56f, 0.76f, -3.62f, spikeLength = 0.20f, needleCount = 8, threshold = 0.16f),
            )
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = horn,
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
                seed = if (side > 0f) 509 else 563,
                edges = edges,
                heavyFrost = side > 0f,
            )
        }
    }

    private fun drawVentralKeel(
        canvas: Canvas,
        paint: Paint,
        motion: ValkyrieMotion,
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
        canvas.withSave {
            translate(0f, motion.keelDropY)
            val keelScale = 1f + motion.keelDropY * 0.028f
            scale(keelScale, keelScale)

            val keel = ShellEffectUtils.polygon(
                -1.02f, 1.06f,
                0f, 1.34f,
                1.02f, 1.06f,
                1.36f, 1.98f,
                0f, 3.84f,
                -1.36f, 1.98f,
            )

            withSave {
                translate(0f, -(0.048f + motion.keelDropY * 0.14f))
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(96, 0x04, 0x07, 0x0c)
                drawPath(keel, paint)
            }

            val light = shadePrimary(0xffdbe4ec.toInt(), primaryColor, rustLevel, frostLevel)
            val dark = shadePrimary(0xff6b7a87.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, keel, light, dark, ShellEffectUtils.panelStrokeFor(dark), strokeWidth = 0.024f)

            val rightFacet = ShellEffectUtils.polygon(
                0f, 1.34f,
                1.02f, 1.06f,
                1.36f, 1.98f,
                0f, 3.84f,
            )
            fillShadedPath(
                this,
                paint,
                rightFacet,
                shadePrimary(0xffeef3f7.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(0xff94a3af.toInt(), primaryColor, rustLevel, frostLevel),
                ShellEffectUtils.panelStrokeFor(dark),
                strokeWidth = 0.014f,
            )

            val daggerTip = ShellEffectUtils.polygon(
                0f, 3.74f,
                0.38f, 3.04f,
                0f, 2.52f,
                -0.38f, 3.04f,
            )
            drawSecondaryInlay(this, paint, daggerTip, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = 97)

            val edges = listOf(
                ShellEdgeSegment(1.36f, 1.98f, 0f, 3.84f, spikeLength = 0.28f, needleCount = 12, threshold = 0.08f),
                ShellEdgeSegment(0f, 3.84f, -1.36f, 1.98f, spikeLength = 0.24f, needleCount = 12, threshold = 0.14f),
            )
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = keel,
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
                seed = 733,
                edges = edges,
                heavyFrost = true,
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
    name = "Valkyrie Chevron shell (Default)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun ValkyrieGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ValkyrieGhostShell()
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
                motionPhase = 0.12f,
                flare = 0f,
                primaryColor = 0xffd63447.toInt(),
                secondaryColor = 0xffffb347.toInt(),
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.2f,
                eyeColor = 0xffffb347.toInt(),
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.2f,
                motionPhase = 0.12f,
                flare = 0f,
                primaryColor = 0xffd63447.toInt(),
                secondaryColor = 0xffffb347.toInt(),
            )
        }
    }
}

@Preview(
    name = "Valkyrie Chevron shell (Flared)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun ValkyrieGhostShellFlaredPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ValkyrieGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.45f,
                motionPhase = 0.38f,
                flare = 0.90f,
                flareColor = 0xffff4757.toInt(),
                primaryColor = 0xff1c2128.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = 0xffff4757.toInt(),
                eyeFlare = 0.75f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0.16f, -0.12f),
                phase = 0.45f,
                eyeColor = 0xffff4757.toInt(),
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = 0xffff4757.toInt(),
                eyeFlare = 0.75f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.45f,
                motionPhase = 0.38f,
                flare = 0.90f,
                flareColor = 0xffff4757.toInt(),
                primaryColor = 0xff1c2128.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
            )
        }
    }
}

@Preview(
    name = "Valkyrie Chevron shell (Solar + Rust)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun ValkyrieGhostShellSolarPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ValkyrieGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                motionPhase = 0.25f,
                flare = 0.55f,
                flareColor = 0xffffb347.toInt(),
                rustLevel = 0.35f,
                solarLevel = 0.9f,
                solarFlare = 0.7f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.35f,
                eyeColor = 0xffffb347.toInt(),
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                motionPhase = 0.25f,
                flare = 0.55f,
                flareColor = 0xffffb347.toInt(),
                rustLevel = 0.35f,
                solarLevel = 0.9f,
                solarFlare = 0.7f,
            )
        }
    }
}
