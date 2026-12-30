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
import com.gocalsd.eyesUpLive.shell.motion.PrismMonolithMotion
import com.gocalsd.eyesUpLive.shell.profile.PrismMonolithEmitterProfile
import com.gocalsd.eyesUpLive.shellEffects.ShellEdgeSegment
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectUtils
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectsPipeline
import com.gocalsd.eyesUpLive.shellEffects.SolarVentSpec
import kotlin.math.cos
import kotlin.math.sin

/**
 * Prism Monolith Ghost shell implementation composed of six telekinetically suspended
 * crystalline shards bound to the core housing by luminous magnetic filaments, backed by
 * fluttering dark obsidian crystal wings.
 *
 * ### Internal Architecture
 * - **Kinematics**: Evaluates [PrismMonolithMotion.at] for staggered harmonic shard bobbing,
 *   precession tilt, filament pulsing, containment polarity inversion (light shards expand on
 *   `flare`, then tighten inward around the core during `chargingSurgeFlare`), and organic
 *   variable-speed wing flutter exclusively on the darker background crystal wings.
 * - **Two-Pass Layering**:
 *   - [draw] renders backdrop auras, crystal-gap solar vents, fluttering dark background crystal
 *     wings, radial magnetic energy filaments, 4 floating lateral faceted shards, and the core
 *     housing.
 *   - [drawForeground] renders the suspended top & bottom monolith obelisks, frost eye overhang,
 *     6-node crystalline containment cage, and active particle emitters.
 */
class PrismMonolithGhostShell : GhostShell {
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
                val motion = PrismMonolithMotion.at(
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
                    val open = (0.48f + (motion.radialExpansion + 0.25f) * 0.8f + clampedSolarFlare * 0.4f).coerceIn(0.35f, 1.35f)
                    listOf(-58f, 0f, 58f, 122f, 180f, 238f).mapIndexed { idx, deg ->
                        val rad = Math.toRadians(deg.toDouble())
                        val r = 2.35f + motion.radialExpansion * 0.5f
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

                // Suspension field aura + magnetic tethers connecting core to floating shards
                val filamentColor = when {
                    clampedFlashlight > 0.01f -> ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), 0.7f)
                    eyeEffect != EyeEffect.NONE && clampedEyeFlare > 0.12f -> ShellEffectUtils.blendColor(flareColor, eyeEffectColor, 0.45f)
                    else -> flareColor
                }

                // Darker background crystalline wings fluttering at organically varying speeds
                // and getting excited on flare (light foreground monolith shards remain telekinetic)
                for (side in floatArrayOf(-1f, 1f)) {
                    drawRearDarkWings(
                        canvas = this,
                        paint = paint,
                        side = side,
                        motion = motion,
                        primaryColor = primaryColor,
                        filamentColor = filamentColor,
                        eyeFlicker = clampedEyeFlicker,
                        flashlightLevel = clampedFlashlight,
                        rustLevel = clampedRust,
                        frostLevel = clampedFrost,
                        cosmicLevel = clampedCosmic,
                        solarLevel = clampedSolar,
                        solarFlare = clampedSolarFlare,
                    )
                }
                val seamEnergy = maxOf(
                    motion.filamentPulse * 0.72f,
                    clampedFlare,
                    clampedChargingSurge * 0.95f,
                    clampedEyeFlare * 0.60f,
                    clampedFlashlight * 0.92f,
                )
                if (seamEnergy > 0.01f) {
                    val glowAlpha = (seamEnergy * (128f + 58f * clampedChargingSurge + 45f * clampedFlashlight) * clampedEyeFlicker)
                        .toInt().coerceIn(0, 255)
                    val r = Color.red(filamentColor)
                    val g = Color.green(filamentColor)
                    val b = Color.blue(filamentColor)
                    val glowR = 2.75f + 0.60f * clampedChargingSurge + 0.80f * clampedFlashlight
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

                drawMagneticFilaments(
                    canvas = this,
                    paint = paint,
                    motion = motion,
                    filamentColor = filamentColor,
                    eyeFlicker = clampedEyeFlicker,
                    chargingSurgeFlare = clampedChargingSurge,
                )

                // 4 floating lateral prism shards (upper & lower pairs)
                for (side in floatArrayOf(-1f, 1f)) {
                    val zone = if (side > 0f) ScorchZone.RIGHT_WING else ScorchZone.LEFT_WING
                    val zoneScorches = scorchMarks.filter { it.zone == zone }
                    drawLateralShard(
                        canvas = this,
                        paint = paint,
                        side = side,
                        isUpper = true,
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
                        scorchMarks = zoneScorches.filter { it.segmentIndex == 0 },
                    )
                    drawLateralShard(
                        canvas = this,
                        paint = paint,
                        side = side,
                        isUpper = false,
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
                        scorchMarks = zoneScorches.filter { it.segmentIndex == 1 },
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
                val motion = PrismMonolithMotion.at(
                    phase = motionPhase,
                    flare = clampedFlare,
                    shimmer = shimmer,
                    chargingSurgeFlare = clampedChargingSurge,
                    buildup = buildup,
                )

                drawVerticalMonolith(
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
                drawVerticalMonolith(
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
                        PrismMonolithEmitterProfile.chargingCageNodes(shimmer, clampedFlare, clampedChargingSurge)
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

    private fun drawRearDarkWings(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        motion: PrismMonolithMotion,
        primaryColor: Int,
        filamentColor: Int,
        eyeFlicker: Float,
        flashlightLevel: Float,
        rustLevel: Float,
        frostLevel: Float,
        cosmicLevel: Float,
        solarLevel: Float,
        solarFlare: Float,
    ) {
        var wingLight = shadePrimary(0xff3b4c5d.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)
        var wingMid = shadePrimary(0xff202c38.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)
        var wingDark = shadePrimary(0xff0b1118.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)
        var bevelHighlight = shadePrimary(0xff5b7084.toInt(), primaryColor, rustLevel * 0.80f, frostLevel * 0.80f)
        var edgeStroke = shadePrimary(0xff4c6073.toInt(), primaryColor, rustLevel * 0.85f, frostLevel * 0.85f)

        if (cosmicLevel > 0.01f) {
            val ct = (cosmicLevel * 0.72f).coerceIn(0f, 0.78f)
            wingLight = ShellEffectUtils.blendColor(wingLight, 0xff4c7eb0.toInt(), ct)
            wingMid = ShellEffectUtils.blendColor(wingMid, 0xff1c385b.toInt(), ct)
            wingDark = ShellEffectUtils.blendColor(wingDark, 0xff091528.toInt(), ct)
            bevelHighlight = ShellEffectUtils.blendColor(bevelHighlight, 0xff8ed6fb.toInt(), ct * 0.82f)
            edgeStroke = ShellEffectUtils.blendColor(edgeStroke, 0xff7cc8f4.toInt(), ct * 0.75f)
        }
        if (solarLevel > 0.01f) {
            val st = (solarLevel * 0.28f + solarFlare * 0.24f).coerceIn(0f, 0.52f)
            wingLight = ShellEffectUtils.blendColor(wingLight, 0xff6e3b23.toInt(), st)
            edgeStroke = ShellEffectUtils.blendColor(edgeStroke, 0xffcc743a.toInt(), st * 0.82f)
        }

        val veinIntensity = (
            (0.24f + motion.filamentPulse * 0.56f + motion.darkWingExcitement * 0.34f + flashlightLevel * 0.42f) *
                eyeFlicker
            ).coerceIn(0.14f, 1f)
        val veinR = Color.red(filamentColor)
        val veinG = Color.green(filamentColor)
        val veinB = Color.blue(filamentColor)
        val veinCore = ShellEffectUtils.blendColor(
            filamentColor,
            Color.WHITE,
            (0.45f + veinIntensity * 0.35f).coerceIn(0f, 0.82f),
        )

        canvas.withScale(side, 1f) {
            // Tier 1: Upper diagonal dark crystal wing peeking cleanly between top obelisk & upper lateral shard
            drawDarkCrystalWingBlade(
                canvas = this,
                paint = paint,
                baseAngleDeg = -48f,
                flutterDeg = -motion.upperDarkWingFlutterDeg,
                spanScale = motion.upperDarkWingScale,
                radialOffset = motion.darkWingSpread * 0.55f,
                tipLength = 3.58f,
                halfWidth = 0.44f,
                wingLight = wingLight,
                wingMid = wingMid,
                wingDark = wingDark,
                bevelHighlight = bevelHighlight,
                edgeStroke = edgeStroke,
                veinR = veinR,
                veinG = veinG,
                veinB = veinB,
                veinCore = veinCore,
                veinIntensity = veinIntensity,
            )

            // Tier 2: Mid horizontal dark crystal wing peeking cleanly between upper & lower lateral shards
            drawDarkCrystalWingBlade(
                canvas = this,
                paint = paint,
                baseAngleDeg = 0f,
                flutterDeg = motion.midDarkWingFlutterDeg,
                spanScale = motion.midDarkWingScale,
                radialOffset = motion.darkWingSpread * 0.72f,
                tipLength = 3.84f,
                halfWidth = 0.36f,
                wingLight = wingLight,
                wingMid = wingMid,
                wingDark = wingDark,
                bevelHighlight = bevelHighlight,
                edgeStroke = edgeStroke,
                veinR = veinR,
                veinG = veinG,
                veinB = veinB,
                veinCore = veinCore,
                veinIntensity = veinIntensity * 1.08f,
            )

            // Tier 3: Lower diagonal dark crystal wing peeking cleanly between lower lateral shard & bottom obelisk
            drawDarkCrystalWingBlade(
                canvas = this,
                paint = paint,
                baseAngleDeg = 48f,
                flutterDeg = -motion.lowerDarkWingFlutterDeg,
                spanScale = motion.lowerDarkWingScale,
                radialOffset = motion.darkWingSpread * 0.55f,
                tipLength = 3.58f,
                halfWidth = 0.44f,
                wingLight = wingLight,
                wingMid = wingMid,
                wingDark = wingDark,
                bevelHighlight = bevelHighlight,
                edgeStroke = edgeStroke,
                veinR = veinR,
                veinG = veinG,
                veinB = veinB,
                veinCore = veinCore,
                veinIntensity = veinIntensity,
            )
        }
    }

    private fun drawDarkCrystalWingBlade(
        canvas: Canvas,
        paint: Paint,
        baseAngleDeg: Float,
        flutterDeg: Float,
        spanScale: Float,
        radialOffset: Float,
        tipLength: Float,
        halfWidth: Float,
        wingLight: Int,
        wingMid: Int,
        wingDark: Int,
        bevelHighlight: Int,
        edgeStroke: Int,
        veinR: Int,
        veinG: Int,
        veinB: Int,
        veinCore: Int,
        veinIntensity: Float,
    ) {
        val hingeX = 1.18f
        val shoulderX = tipLength * 0.64f
        val rootBackX = 0.84f
        val clampedVein = veinIntensity.coerceIn(0.14f, 1f)

        canvas.withSave {
            rotate(baseAngleDeg)
            translate(radialOffset, 0f)
            // Hinge flap & 3D perspective foreshortening along the wing's radial span
            translate(hingeX, 0f)
            rotate(flutterDeg)
            scale(spanScale, 1f + (1f - spanScale) * 0.16f)
            translate(-hingeX, 0f)

            val blade = ShellEffectUtils.polygon(
                rootBackX, 0f,
                shoulderX, -halfWidth,
                tipLength, 0f,
                shoulderX, halfWidth,
            )
            fillShadedPath(this, paint, blade, wingMid, wingDark, edgeStroke, strokeWidth = 0.020f)

            // Upper crystalline ridge plane matching the monolith's faceted geometry
            val upperFacet = ShellEffectUtils.polygon(
                rootBackX + 0.08f, 0f,
                shoulderX, -halfWidth,
                tipLength, 0f,
                shoulderX - 0.14f, 0f,
            )
            fillShadedPath(this, paint, upperFacet, wingLight, wingMid, edgeStroke, strokeWidth = 0.012f)

            // Crisp outer leading-edge crystal chamfer
            val tipBevel = ShellEffectUtils.polygon(
                shoulderX, -halfWidth,
                tipLength, 0f,
                tipLength - 0.34f, -0.02f,
                shoulderX + 0.04f, -halfWidth * 0.72f,
            )
            fillShadedPath(this, paint, tipBevel, bevelHighlight, wingLight, edgeStroke, strokeWidth = 0.010f)

            // Subtle luminous crystalline signal vein along the center ridge (glows eagerly on flare)
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 0.062f
            paint.color = Color.argb((88f * clampedVein).toInt().coerceIn(0, 145), veinR, veinG, veinB)
            drawLine(hingeX + 0.36f, 0f, tipLength - 0.42f, 0f, paint)
            paint.strokeWidth = 0.022f
            paint.color = Color.argb(
                (205f * clampedVein).toInt().coerceIn(0, 242),
                Color.red(veinCore),
                Color.green(veinCore),
                Color.blue(veinCore),
            )
            drawLine(hingeX + 0.44f, 0f, tipLength - 0.46f, 0f, paint)
            paint.strokeCap = Paint.Cap.BUTT
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawMagneticFilaments(
        canvas: Canvas,
        paint: Paint,
        motion: PrismMonolithMotion,
        filamentColor: Int,
        eyeFlicker: Float,
        chargingSurgeFlare: Float,
    ) {
        val alpha = ((85f + 135f * motion.filamentPulse + 35f * chargingSurgeFlare) * eyeFlicker)
            .toInt().coerceIn(45, 255)
        val r = Color.red(filamentColor)
        val g = Color.green(filamentColor)
        val b = Color.blue(filamentColor)
        val coreTint = ShellEffectUtils.blendColor(filamentColor, Color.WHITE, 0.72f)
        val cr = Color.red(coreTint)
        val cg = Color.green(coreTint)
        val cb = Color.blue(coreTint)

        val anchors = listOf(
            0f to -(1.68f + motion.radialExpansion + motion.topBobY),
            0f to (1.68f + motion.radialExpansion + motion.bottomBobY),
            (1.62f + motion.radialExpansion * 0.9f) to (-0.65f + motion.upperShardBobY),
            -(1.62f + motion.radialExpansion * 0.9f) to (-0.65f + motion.upperShardBobY),
            (1.62f + motion.radialExpansion * 0.9f) to (0.65f + motion.lowerShardBobY),
            -(1.62f + motion.radialExpansion * 0.9f) to (0.65f + motion.lowerShardBobY),
        )
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for ((tx, ty) in anchors) {
            val len = kotlin.math.hypot(tx, ty).coerceAtLeast(0.001f)
            val sx = (tx / len) * 1.46f
            val sy = (ty / len) * 1.46f
            paint.strokeWidth = 0.095f + 0.055f * motion.filamentPulse
            paint.color = Color.argb((alpha * 0.42f).toInt(), r, g, b)
            canvas.drawLine(sx, sy, tx, ty, paint)
            paint.strokeWidth = 0.028f + 0.018f * motion.filamentPulse
            paint.color = Color.argb(alpha, cr, cg, cb)
            canvas.drawLine(sx, sy, tx, ty, paint)
        }
        paint.strokeCap = Paint.Cap.BUTT
        paint.style = Paint.Style.FILL
    }

    private fun drawLateralShard(
        canvas: Canvas,
        paint: Paint,
        side: Float,
        isUpper: Boolean,
        motion: PrismMonolithMotion,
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
        val dirY = if (isUpper) -1f else 1f
        val bobY = if (isUpper) motion.upperShardBobY else motion.lowerShardBobY
        val tilt = if (isUpper) motion.shardTiltDeg else -motion.shardTiltDeg * 0.8f

        canvas.withScale(side, 1f) {
            translate(motion.radialExpansion * 0.90f, dirY * motion.radialExpansion * 0.55f + bobY)
            rotate(tilt, 2.35f, dirY * 0.88f)

            val shard = ShellEffectUtils.polygon(
                1.48f, dirY * 0.36f,
                2.28f, dirY * 1.56f,
                3.78f, dirY * 0.62f,
                2.98f, dirY * 0.16f,
            )
            val light = shadePrimary(if (isUpper) 0xfffbfdfe.toInt() else 0xffcdd6de.toInt(), primaryColor, rustLevel, frostLevel)
            val dark = shadePrimary(if (isUpper) 0xff9eabba.toInt() else 0xff4c5b68.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, shard, light, dark, ShellEffectUtils.panelStrokeFor(dark), strokeWidth = 0.022f)

            // Faceted crystal bevel plane dividing the prism along its ridge
            val topFacet = ShellEffectUtils.polygon(
                1.48f, dirY * 0.36f,
                2.28f, dirY * 1.56f,
                3.78f, dirY * 0.62f,
                2.58f, dirY * 0.68f,
            )
            fillShadedPath(
                this,
                paint,
                topFacet,
                shadePrimary(if (isUpper) 0xffffffff.toInt() else 0xffe2eaf1.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(if (isUpper) 0xffcad5df.toInt() else 0xff81919f.toInt(), primaryColor, rustLevel, frostLevel),
                ShellEffectUtils.panelStrokeFor(dark),
                strokeWidth = 0.013f,
            )

            // Secondary-color inlaid prism diamond
            val coreDiamond = ShellEffectUtils.polygon(
                2.24f, dirY * 0.62f,
                2.56f, dirY * 1.12f,
                3.24f, dirY * 0.66f,
                2.64f, dirY * 0.44f,
            )
            drawSecondaryInlay(
                this,
                paint,
                coreDiamond,
                secondaryColor,
                rustLevel,
                frostLevel,
                cosmicLevel,
                seedOffset = (if (side > 0f) 17 else 53) + (if (isUpper) 0 else 19),
            )

            val edges = listOf(
                ShellEdgeSegment(2.28f, dirY * 1.56f, 3.78f, dirY * 0.62f, spikeLength = 0.26f, needleCount = 11, threshold = 0.08f),
                ShellEdgeSegment(3.78f, dirY * 0.62f, 2.98f, dirY * 0.16f, spikeLength = 0.20f, needleCount = 7, threshold = 0.14f),
            )
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = shard,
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
                seed = (if (side > 0f) 109 else 223) + (if (isUpper) 0 else 41),
                edges = edges,
                heavyFrost = side > 0f,
            )
        }
    }

    private fun drawVerticalMonolith(
        canvas: Canvas,
        paint: Paint,
        isTop: Boolean,
        motion: PrismMonolithMotion,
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
        val bobY = if (isTop) motion.topBobY else motion.bottomBobY
        canvas.withSave {
            translate(0f, dir * motion.radialExpansion + bobY)
            rotate(motion.shardTiltDeg * (if (isTop) 0.45f else -0.45f), 0f, dir * 2.4f)

            val monolith = ShellEffectUtils.polygon(
                0f, dir * 3.88f,
                1.04f, dir * 2.18f,
                0.76f, dir * 1.24f,
                0f, dir * 1.46f,
                -0.76f, dir * 1.24f,
                -1.04f, dir * 2.18f,
            )

            // Drop shadow onto core & magnetic filaments
            withSave {
                translate(0f, -dir * (0.048f + (motion.radialExpansion + 0.25f) * 0.12f))
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(92, 0x04, 0x07, 0x0c)
                drawPath(monolith, paint)
            }

            val light = shadePrimary(if (isTop) 0xfffcfdfe.toInt() else 0xffd7e1e9.toInt(), primaryColor, rustLevel, frostLevel)
            val dark = shadePrimary(if (isTop) 0xff98a7b4.toInt() else 0xff6b7a87.toInt(), primaryColor, rustLevel, frostLevel)
            fillShadedPath(this, paint, monolith, light, dark, ShellEffectUtils.panelStrokeFor(dark), strokeWidth = 0.024f)

            // Crystalline ridge bevel split
            val rightPlane = ShellEffectUtils.polygon(
                0f, dir * 3.88f,
                1.04f, dir * 2.18f,
                0.76f, dir * 1.24f,
                0f, dir * 1.46f,
            )
            fillShadedPath(
                this,
                paint,
                rightPlane,
                shadePrimary(if (isTop) 0xffffffff.toInt() else 0xffe4ecf2.toInt(), primaryColor, rustLevel, frostLevel),
                shadePrimary(if (isTop) 0xffc3cfd9.toInt() else 0xff8c9ca8.toInt(), primaryColor, rustLevel, frostLevel),
                ShellEffectUtils.panelStrokeFor(dark),
                strokeWidth = 0.014f,
            )

            // Secondary-color floating crystal inlay diamond
            val gem = ShellEffectUtils.polygon(
                0f, dir * 3.36f,
                0.42f, dir * 2.48f,
                0f, dir * 1.94f,
                -0.42f, dir * 2.48f,
            )
            drawSecondaryInlay(this, paint, gem, secondaryColor, rustLevel, frostLevel, cosmicLevel, seedOffset = if (isTop) 43 else 89)

            val edges = if (isTop) {
                listOf(
                    ShellEdgeSegment(0f, -3.88f, 1.04f, -2.18f, spikeLength = 0.26f, needleCount = 11, threshold = 0.08f),
                    ShellEdgeSegment(-1.04f, -2.18f, 0f, -3.88f, spikeLength = 0.20f, needleCount = 9, threshold = 0.20f),
                )
            } else {
                listOf(
                    ShellEdgeSegment(1.04f, 2.18f, 0f, 3.88f, spikeLength = 0.28f, needleCount = 11, threshold = 0.08f),
                    ShellEdgeSegment(0f, 3.88f, -1.04f, 2.18f, spikeLength = 0.24f, needleCount = 10, threshold = 0.18f),
                )
            }
            effects.drawSegmentEffects(
                canvas = this,
                paint = paint,
                segmentPath = monolith,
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
                seed = if (isTop) 509 else 617,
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
    name = "Prism Monolith shell (Default)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun PrismMonolithGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = PrismMonolithGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.25f,
                motionPhase = 0.18f,
                flare = 0f,
                primaryColor = 0xfff0fbff.toInt(),
                secondaryColor = 0xff8c52ff.toInt(),
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.25f,
                eyeColor = 0xffb366ff.toInt(),
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.25f,
                motionPhase = 0.18f,
                flare = 0f,
                primaryColor = 0xfff0fbff.toInt(),
                secondaryColor = 0xff8c52ff.toInt(),
            )
        }
    }
}

@Preview(
    name = "Prism Monolith shell (Charging Containment)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun PrismMonolithGhostShellChargingPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = PrismMonolithGhostShell()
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
                motionPhase = 0.25f,
                flare = 0.2f,
                surgeLevel = 0.85f,
                chargingSurgeFlare = 0.90f,
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeFlare = 0.8f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0f, 0f),
                phase = 0.45f,
                eyeColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeEffect = EyeEffect.ELECTRICAL_FIELD,
                eyeEffectColor = GhostSettings.DEFAULT_EYE_COLOR,
                eyeFlare = 0.8f,
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.45f,
                motionPhase = 0.25f,
                flare = 0.2f,
                surgeLevel = 0.85f,
                chargingSurgeFlare = 0.90f,
            )
        }
    }
}

@Preview(
    name = "Prism Monolith shell (Cosmic + Solar)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun PrismMonolithGhostShellCosmicPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = PrismMonolithGhostShell()
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.105f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        drawIntoCanvas { composeCanvas ->
            shell.draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.5f,
                motionPhase = 0.3f,
                flare = 0.65f,
                cosmicLevel = 0.9f,
                cosmicFlare = 0.6f,
                solarLevel = 0.65f,
                solarFlare = 0.5f,
            )
            GhostEye().draw(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                PointF(0.15f, -0.1f),
                phase = 0.5f,
                eyeColor = 0xffffb347.toInt(),
            )
            shell.drawForeground(
                composeCanvas.nativeCanvas,
                center,
                radius,
                paint,
                shimmer = 0.5f,
                motionPhase = 0.3f,
                flare = 0.65f,
                cosmicLevel = 0.9f,
                cosmicFlare = 0.6f,
                solarLevel = 0.65f,
                solarFlare = 0.5f,
            )
        }
    }
}
