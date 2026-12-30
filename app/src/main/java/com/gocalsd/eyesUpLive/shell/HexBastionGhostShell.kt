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
import com.gocalsd.eyesUpLive.shell.motion.HexBastionMotion
import com.gocalsd.eyesUpLive.shell.profile.HexBastionEmitterProfile
import com.gocalsd.eyesUpLive.shellEffects.ShellEdgeSegment
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectUtils
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectsPipeline
import com.gocalsd.eyesUpLive.shellEffects.SolarVentSpec

/**
 * Hex-Bastion Ghost shell implementation featuring a heavy tactical hexagonal carapace,
 * four diagonal hydraulic flank plates with illuminated intake louvers, and interlocking vertical
 * keystone wedges.
 *
 * ### Internal Architecture
 * - **Kinematics**: Evaluates [com.gocalsd.eyesUpLive.shell.motion.HexBastionMotion.at] so flank plates expand on hydraulic diagonals
 *   and vertical keystones slide on alternating cycle windows, damped by `buildup`.
 * - **Two-Pass Layering**:
 *   - [draw] renders backdrop auras, side/crown solar vents, an open 6-lug armored turbine gear
 *     ring, hydraulic seam energy glow, 4 armored flank plates, and the central eye housing.
 *   - [drawForeground] renders the top/bottom interlocking keystone armor wedges, frost eye
 *     overhang, 6-node hexagonal surge cage, and active particle emitters.
 */
class HexBastionGhostShell : GhostShell {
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
                val motion = HexBastionMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                if (clampedFlashlight > 0.01f) {
                    val beamRadius = 4.35f + 1.4f * clampedFlashlight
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
                    val open = (0.45f + motion.flankExpand * 1.4f + clampedSolarFlare * 0.4f).coerceIn(0.35f, 1.35f)
                    listOf(
                        SolarVentSpec(x = 2.88f + motion.flankExpand * 0.65f, y = 0f, outAngleDeg = 0f, curlSign = -1f, openFactor = open),
                        SolarVentSpec(x = -(2.88f + motion.flankExpand * 0.65f), y = 0f, outAngleDeg = 180f, curlSign = 1f, openFactor = open),
                        SolarVentSpec(x = 0.85f, y = -(2.72f + motion.keystoneSlide * 0.5f), outAngleDeg = -64f, curlSign = -1f, openFactor = open * 0.8f),
                        SolarVentSpec(x = -0.85f, y = -(2.72f + motion.keystoneSlide * 0.5f), outAngleDeg = -116f, curlSign = 1f, openFactor = open * 0.8f),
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

                // Rear 6-lug armored turbine gear ring (60° symmetry -> 0.5x backgroundSpin wraps at 180° = 3 teeth)
                drawRearTurbineRing(
                    canvas = this,
                    paint = paint,
                    motion = motion,
                    flare = clampedFlare,
                    backgroundSpin = backgroundSpin,
                    chargingSurgeFlare = clampedChargingSurge,
                    flareColor = flareColor,
                    eyeEffect = eyeEffect,
                    eyeEffectColor = eyeEffectColor,
                    eyeFlare = clampedEyeFlare,
                    eyeFlicker = clampedEyeFlicker,
                    flashlightLevel = clampedFlashlight,
                    rustLevel = clampedRust,
                    frostLevel = clampedFrost,
                    cosmicLevel = clampedCosmic,
                    floraLevel = clampedFlora,
                    solarLevel = clampedSolar,
                )

                // Hydraulic seam & intake energy glow
                val seamEnergy = maxOf(
                    clampedFlare,
                    motion.ventGlowBoost * 0.62f,
                    clampedChargingSurge * 0.92f,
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
                        eyeEffect != EyeEffect.NONE && clampedEyeFlare > 0.12f -> ShellEffectUtils.blendColor(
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
                    val glowR = 2.65f + 0.75f * clampedChargingSurge + 0.80f * clampedFlashlight
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f,
                        0f,
                        glowR,
                        intArrayOf(
                            Color.argb(glowAlpha, r, g, b),
                            Color.argb((glowAlpha * 0.44f).toInt(), r, g, b),
                            Color.argb(0, r, g, b),
                        ),
                        floatArrayOf(0.42f, 0.74f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    drawCircle(0f, 0f, glowR, paint)
                    paint.shader = null
                }

                // 4 hydraulic armored flank plates
                for (side in floatArrayOf(-1f, 1f)) {
                    val zone = if (side > 0f) ScorchZone.RIGHT_WING else ScorchZone.LEFT_WING
                    val zoneScorches = scorchMarks.filter { it.zone == zone }
                    for (vert in floatArrayOf(-1f, 1f)) {
                        val segIdx = if (vert < 0f) 0 else 1
                        drawFlankPlate(
                            canvas = this,
                            paint = paint,
                            side = side,
                            vert = vert,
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
                            scorchMarks = zoneScorches.filter { it.segmentIndex == segIdx },
                            seed = (if (side > 0f) 100 else 200) + segIdx * 37,
                        )
                    }
                }

                // Armored octagonal core collar + optical bezel
                val collarHex = ShellEffectUtils.polygon(
                    -0.78f, -1.78f,
                    0.78f, -1.78f,
                    1.78f, -0.78f,
                    1.78f, 0.78f,
                    0.78f, 1.78f,
                    -0.78f, 1.78f,
                    -1.78f, 0.78f,
                    -1.78f, -0.78f,
                )
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = LinearGradient(-1.8f, -1.8f, 1.8f, 1.8f, 0xff465460.toInt(), 0xff161e25.toInt(), Shader.TileMode.CLAMP)
                drawPath(collarHex, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.024f
                paint.color = 0xff6e7d8a.toInt()
                drawPath(collarHex, paint)
                paint.style = Paint.Style.FILL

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
                val motion = HexBastionMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                drawKeystoneWedge(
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
                drawKeystoneWedge(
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
                        HexBastionEmitterProfile.chargingCageNodes(shimmer, clampedFlare, clampedChargingSurge)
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

    private fun drawRearTurbineRing(
        canvas: Canvas,
        paint: Paint,
        motion: HexBastionMotion,
        flare: Float,
        backgroundSpin: Float,
        chargingSurgeFlare: Float,
        flareColor: Int,
        eyeEffect: EyeEffect,
        eyeEffectColor: Int,
        eyeFlare: Float,
        eyeFlicker: Float,
        flashlightLevel: Float,
        rustLevel: Float,
        frostLevel: Float,
        cosmicLevel: Float,
        floraLevel: Float,
        solarLevel: Float,
    ) {
        fun weatherMetal(base: Int): Int {
            var color = ShellEffectUtils.chillColor(
                ShellEffectUtils.oxidizeColor(base, rustLevel * 0.85f),
                frostLevel * 0.85f,
            )
            if (cosmicLevel > 0.01f) {
                color = ShellEffectUtils.blendColor(color, 0xff224e7a.toInt(), cosmicLevel * 0.35f)
            }
            if (solarLevel > 0.01f) {
                color = ShellEffectUtils.blendColor(color, 0xff4a2310.toInt(), solarLevel * 0.25f)
            }
            return color
        }

        val ringFill = weatherMetal(0xff1a242d.toInt())
        val ringTrim = weatherMetal(0xff506270.toInt())
        val lugLight = weatherMetal(0xff465665.toInt())
        val lugDark = weatherMetal(0xff18222b.toInt())
        val lugStroke = weatherMetal(0xff627484.toInt())
        val faceLight = weatherMetal(0xff2b3844.toInt())
        val faceDark = weatherMetal(0xff121920.toInt())
        val faceStroke = weatherMetal(0xff485866.toInt())
        val spokeLight = weatherMetal(0xff3c4c5a.toInt())
        val spokeDark = weatherMetal(0xff161f27.toInt())
        val boltColor = weatherMetal(0xff647786.toInt())

        val ventColor = when {
            flashlightLevel > 0.01f -> ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), (flashlightLevel * 0.72f).coerceIn(0f, 0.72f))
            solarLevel > 0.25f -> ShellEffectUtils.blendColor(flareColor, 0xffff9632.toInt(), (solarLevel * 0.55f).coerceIn(0f, 0.55f))
            cosmicLevel > 0.25f -> ShellEffectUtils.blendColor(flareColor, 0xff7ce2ff.toInt(), (cosmicLevel * 0.45f).coerceIn(0f, 0.45f))
            floraLevel > 0.25f -> ShellEffectUtils.blendColor(flareColor, 0xff62d488.toInt(), (floraLevel * 0.40f).coerceIn(0f, 0.40f))
            eyeEffect != EyeEffect.NONE && eyeFlare > 0.12f -> ShellEffectUtils.blendColor(flareColor, eyeEffectColor, 0.45f)
            else -> flareColor
        }
        val ventPower = maxOf(
            0.22f,
            motion.ventGlowBoost * 0.85f,
            flare * 0.85f,
            chargingSurgeFlare * 0.95f,
            eyeFlare * 0.65f,
            flashlightLevel * 0.95f,
        ).coerceIn(0f, 1f)
        val ventAlpha = ((60f + 165f * ventPower) * eyeFlicker).toInt().coerceIn(28, 240)
        val haloAlpha = (ventAlpha * 0.42f).toInt().coerceIn(0, 120)
        val rGlow = Color.red(ventColor)
        val gGlow = Color.green(ventColor)
        val bGlow = Color.blue(ventColor)

        canvas.withSave {
            val ringScale = (0.94f + motion.flankExpand * 0.14f + flare * 0.05f + chargingSurgeFlare * 0.05f)
                .coerceAtMost(1.08f)
            scale(ringScale, ringScale)
            rotate(motion.rearChassisDeg + backgroundSpin * 0.5f + 30f * chargingSurgeFlare)

            // Open machined carrier ring with dual beveled rims
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.36f
            paint.color = ringFill
            drawCircle(0f, 0f, 2.38f, paint)
            paint.strokeWidth = 0.030f
            paint.color = ringTrim
            drawCircle(0f, 0f, 2.56f, paint)
            drawCircle(0f, 0f, 2.20f, paint)

            // 6 heavy interlocking beveled turbine lugs + radial hydraulic spokes (exact 60° symmetry)
            for (i in 0 until 6) {
                withSave {
                    rotate(i * 60f)

                    // Tapered radial hydraulic spoke tying carrier ring to core housing
                    val spoke = ShellEffectUtils.polygon(
                        -0.14f, -2.26f,
                        0.14f, -2.26f,
                        0.18f, -1.56f,
                        -0.18f, -1.56f,
                    )
                    fillShadedPath(this, paint, spoke, spokeLight, spokeDark, faceStroke, strokeWidth = 0.015f)

                    // Outer beveled armor lug
                    val lug = ShellEffectUtils.polygon(
                        -0.52f, -3.28f,
                        0.52f, -3.28f,
                        0.78f, -2.50f,
                        -0.78f, -2.50f,
                    )
                    fillShadedPath(this, paint, lug, lugLight, lugDark, lugStroke, strokeWidth = 0.022f)

                    // Recessed inner chamfer pocket
                    val innerFace = ShellEffectUtils.polygon(
                        -0.36f, -3.14f,
                        0.36f, -3.14f,
                        0.48f, -2.68f,
                        -0.48f, -2.68f,
                    )
                    fillShadedPath(this, paint, innerFace, faceLight, faceDark, faceStroke, strokeWidth = 0.015f)

                    // Illuminated turbine vent notch + soft energy bloom
                    val notch = ShellEffectUtils.polygon(
                        -0.22f, -2.96f,
                        0.22f, -2.96f,
                        0.26f, -2.84f,
                        -0.26f, -2.84f,
                    )
                    paint.shader = null
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb(haloAlpha, rGlow, gGlow, bGlow)
                    drawOval(-0.34f, -3.02f, 0.34f, -2.78f, paint)
                    paint.color = Color.argb(ventAlpha, rGlow, gGlow, bGlow)
                    drawPath(notch, paint)

                    // Inter-lug carrier locking bolt at +30° midpoint
                    rotate(30f)
                    paint.color = faceDark
                    drawCircle(0f, -2.38f, 0.085f, paint)
                    paint.color = boltColor
                    drawCircle(0f, -2.38f, 0.052f, paint)
                }
            }
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawFlankPlate(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        vert: Float,
        motion: HexBastionMotion,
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
        seed: Int,
    ) {
        canvas.withScale(side, vert) {
            translate(
                motion.flankExpand * 0.85f + motion.microJitter,
                motion.flankExpand * 0.56f,
            )
            scale(motion.chassisScale, motion.chassisScale, 1.3f, 0.4f)

            // Recessed hydraulic strut & inner bevel wall
            val innerWall = ShellEffectUtils.polygon(
                1.18f, 0.24f,
                1.68f, 0.24f,
                1.48f, 0.88f,
                1.04f, 0.96f,
            )
            fillShadedPath(this, paint, innerWall, 0xff3b4955.toInt(), 0xff161f26.toInt(), 0xff222c34.toInt())

            // Main heavy hexagonal flank armor plate
            val plate = ShellEffectUtils.polygon(
                1.18f, 0.26f,
                3.32f, 0.20f,
                2.88f, 1.38f,
                1.74f, 2.02f,
                1.12f, 1.04f,
            )
            val isUpper = vert < 0f
            val baseLight = shadePrimary(if (isUpper) 0xfff8fafc.toInt() else 0xffcdd6de.toInt(), primaryColor, rustLevel, frostLevel)
            val baseDark = shadePrimary(if (isUpper) 0xffacb8c2.toInt() else 0xff52616e.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, plate, baseLight, baseDark, ShellEffectUtils.panelStrokeFor(baseDark), strokeWidth = 0.022f)

            // Outer chamfered highlight bevel
            val chamfer = ShellEffectUtils.polygon(
                3.32f, 0.20f,
                2.88f, 1.38f,
                2.72f, 1.28f,
                3.12f, 0.30f,
            )
            fillShadedPath(
                this,
                paint,
                chamfer,
                shadePrimary(if (isUpper) 0xffffffff.toInt() else 0xffdbe3eb.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(if (isUpper) 0xffc6d1db.toInt() else 0xff7b8b98.toInt(), primaryColor, rustLevel, frostLevel),
                ShellEffectUtils.panelStrokeFor(baseDark),
            )

            // Secondary-color armored flank bracket
            val bracket = ShellEffectUtils.polygon(
                2.44f, 0.34f,
                2.94f, 0.32f,
                2.66f, 1.04f,
                2.24f, 0.88f,
            )
            drawSecondaryPlate(this, paint, bracket, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = seed + 5)

            // Illuminated tactical intake louver slot
            val louver = ShellEffectUtils.polygon(
                1.62f, 0.56f,
                2.18f, 0.54f,
                2.04f, 0.72f,
                1.52f, 0.74f,
            )
            val ventPower = maxOf(motion.ventGlowBoost * 0.75f, eyeFlare * 0.65f, 0.14f)
            val louverGlowColor = when {
                eyeEffect != EyeEffect.NONE && eyeFlare > 0.12f -> ShellEffectUtils.blendColor(flareColor, eyeEffectColor, 0.45f)
                else -> flareColor
            }
            val louverLit = ShellEffectUtils.blendColor(0xff141d24.toInt(), louverGlowColor, (ventPower * eyeFlicker).coerceIn(0.12f, 0.92f))
            fillShadedPath(this, paint, louver, louverLit, 0xff0c1218.toInt(), 0xff4c5a66.toInt(), strokeWidth = 0.014f)

            // Subtle armor rivet & scratch detail
            if (cosmicLevel <= 0.25f) {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = shadePrimary(0xff6b7a86.toInt(), primaryColor, rustLevel, frostLevel)
                drawCircle(2.12f, 1.32f, 0.032f, paint)
                drawCircle(1.88f, 1.56f, 0.026f, paint)
            }

            val edges = listOf(
                ShellEdgeSegment(3.32f, 0.20f, 2.88f, 1.38f, spikeLength = 0.26f, needleCount = 10, threshold = 0.08f),
                ShellEdgeSegment(2.88f, 1.38f, 1.74f, 2.02f, spikeLength = 0.26f, needleCount = 10, threshold = 0.12f),
            )
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = plate,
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
                seed = seed,
                edges = edges,
                heavyFrost = side > 0f,
            )
        }
    }

    private fun drawKeystoneWedge(
        canvas: Canvas,
        paint: Paint,
        isTop: Boolean,
        motion: HexBastionMotion,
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
            translate(0f, dir * motion.keystoneSlide)
            val wedgeScale = 1f + motion.keystoneSlide * 0.032f
            scale(wedgeScale, wedgeScale)

            val plate = ShellEffectUtils.polygon(
                -0.62f, dir * 3.32f,
                0.62f, dir * 3.32f,
                1.66f, dir * 2.04f,
                1.04f, dir * 1.06f,
                0f, dir * 1.32f,
                -1.04f, dir * 1.06f,
                -1.66f, dir * 2.04f,
            )

            // Drop shadow onto core and flank armor
            withSave {
                translate(0f, -dir * (0.05f + motion.keystoneSlide * 0.14f))
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.argb((96f + 42f * motion.keystoneSlide.coerceIn(0f, 1f)).toInt(), 0x04, 0x07, 0x0c)
                drawPath(plate, paint)
            }

            // Inner brow bevel wall
            val browWall = ShellEffectUtils.polygon(
                -1.04f, dir * 1.06f,
                0f, dir * 1.32f,
                1.04f, dir * 1.06f,
                0.92f, dir * 0.99f,
                0f, dir * 1.24f,
                -0.92f, dir * 0.99f,
            )
            fillShadedPath(this, paint, browWall, 0xff5a6d7a.toInt(), 0xff212e38.toInt(), 0xff161f26.toInt())

            val baseLight = shadePrimary(if (isTop) 0xfffcfdfe.toInt() else 0xffd7e1e9.toInt(), primaryColor, rustLevel, frostLevel)
            val baseDark = shadePrimary(if (isTop) 0xff9eabba.toInt() else 0xff6e7e8b.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, plate, baseLight, baseDark, ShellEffectUtils.panelStrokeFor(baseDark), strokeWidth = 0.024f)

            // Asymmetric center spine facet for machined 3D plane separation
            val spineFacet = ShellEffectUtils.polygon(
                0f, dir * 1.32f,
                1.04f, dir * 1.06f,
                1.66f, dir * 2.04f,
                0.62f, dir * 3.32f,
                0f, dir * 3.06f,
            )
            fillShadedPath(
                this,
                paint,
                spineFacet,
                shadePrimary(if (isTop) 0xffffffff.toInt() else 0xffe4ecf2.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(if (isTop) 0xffc4cfd8.toInt() else 0xff8f9fab.toInt(), primaryColor, rustLevel, frostLevel),
                ShellEffectUtils.panelStrokeFor(baseDark),
                strokeWidth = 0.014f,
            )

            // Secondary-color interlocking crown hex crest
            val crownCrest = ShellEffectUtils.polygon(
                -0.54f, dir * 3.24f,
                0.54f, dir * 3.24f,
                0.74f, dir * 2.86f,
                0f, dir * 2.46f,
                -0.74f, dir * 2.86f,
            )
            drawSecondaryPlate(this, paint, crownCrest, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (isTop) 31 else 67)

            // Subtle weathering marks
            if (cosmicLevel <= 0.25f) {
                withClip(plate) {
                    paint.shader = null
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeWidth = 0.014f
                    paint.color = 0x65687880
                    drawLine(-0.48f, dir * 1.88f, 0.22f, dir * 1.78f, paint)
                    paint.strokeCap = Paint.Cap.BUTT
                    paint.style = Paint.Style.FILL
                }
            }

            val edges = if (isTop) {
                listOf(
                    ShellEdgeSegment(-0.62f, -3.32f, 0.62f, -3.32f, spikeLength = 0.24f, needleCount = 9, threshold = 0.12f),
                    ShellEdgeSegment(0.62f, -3.32f, 1.66f, -2.04f, spikeLength = 0.26f, needleCount = 11, threshold = 0.08f),
                    ShellEdgeSegment(-1.66f, -2.04f, -0.62f, -3.32f, spikeLength = 0.18f, needleCount = 8, threshold = 0.24f),
                )
            } else {
                listOf(
                    ShellEdgeSegment(1.66f, 2.04f, 0.62f, 3.32f, spikeLength = 0.28f, needleCount = 11, threshold = 0.08f),
                    ShellEdgeSegment(0.62f, 3.32f, -0.62f, 3.32f, spikeLength = 0.28f, needleCount = 10, threshold = 0.12f),
                    ShellEdgeSegment(-0.62f, 3.32f, -1.66f, 2.04f, spikeLength = 0.22f, needleCount = 10, threshold = 0.20f),
                )
            }
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = plate,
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
                seed = if (isTop) 409 else 521,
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

    private fun drawSecondaryPlate(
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
    name = "Hex-Bastion shell (Default)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun HexBastionGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = HexBastionGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.25f,
                motionPhase = 0.12f,
                flare = 0f,
                primaryColor = 0xff6b7785.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.25f,
                eyeColor = GhostSettings.DEFAULT_EYE_COLOR,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.25f,
                motionPhase = 0.12f,
                flare = 0f,
                primaryColor = 0xff6b7785.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
            )
        }
    }
}

@Preview(
    name = "Hex-Bastion shell (Flared)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun HexBastionGhostShellFlaredPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = HexBastionGhostShell()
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
                motionPhase = 0.38f,
                flare = 0.85f,
                backgroundSpin = 18f,
                primaryColor = 0xff1c2128.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeFlare = 0.55f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0.2f, -0.15f),
                phase = 0.35f,
                eyeColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeEffect = EyeEffect.MESH_CORE,
                eyeEffectColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeFlare = 0.55f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.35f,
                motionPhase = 0.38f,
                flare = 0.85f,
                primaryColor = 0xff1c2128.toInt(),
                secondaryColor = 0xffd88b3b.toInt(),
            )
        }
    }
}

@Preview(
    name = "Hex-Bastion shell (Solar)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun HexBastionGhostShellSolarPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = HexBastionGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.45f,
                motionPhase = 0.36f,
                flare = 0.65f,
                flareColor = 0xffffb347.toInt(),
                solarLevel = 0.9f,
                solarFlare = 0.7f,
                eyeFlare = 0.45f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.45f,
                eyeColor = 0xffffb347.toInt(),
                eyeFlare = 0.45f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.45f,
                motionPhase = 0.36f,
                flare = 0.65f,
                flareColor = 0xffffb347.toInt(),
                solarLevel = 0.9f,
                solarFlare = 0.7f,
            )
        }
    }
}

@Preview(
    name = "Hex-Bastion shell (Frost + Surge)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun HexBastionGhostShellFrostPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = HexBastionGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.11f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.4f,
                motionPhase = 0.25f,
                flare = 0.45f,
                frostLevel = 0.85f,
                surgeLevel = 0.7f,
                chargingSurgeFlare = 0.75f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(-0.1f, 0.05f),
                phase = 0.4f,
                eyeColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeFlare = 0.45f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.4f,
                motionPhase = 0.25f,
                flare = 0.45f,
                frostLevel = 0.85f,
                surgeLevel = 0.7f,
                chargingSurgeFlare = 0.75f,
            )
        }
    }
}
