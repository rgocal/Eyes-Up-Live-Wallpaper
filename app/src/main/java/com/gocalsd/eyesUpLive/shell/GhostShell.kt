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
import com.gocalsd.eyesUpLive.settings.EyeEffect
import com.gocalsd.eyesUpLive.settings.GhostSettings
import com.gocalsd.eyesUpLive.settings.GhostShellStyle
import com.gocalsd.eyesUpLive.retina.RustFlake
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.shellEffects.CosmicShellEffect
import com.gocalsd.eyesUpLive.shellEffects.FloraShellEffect
import com.gocalsd.eyesUpLive.shellEffects.FrostShellEffect
import com.gocalsd.eyesUpLive.shellEffects.RustShellEffect
import com.gocalsd.eyesUpLive.shellEffects.ShellEffectUtils
import com.gocalsd.eyesUpLive.shellEffects.SolarShellEffect
import com.gocalsd.eyesUpLive.shellEffects.SurgeShellEffect
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.retina.SurgeSpark
import kotlin.math.PI
import kotlin.math.sin

/**
 * Two-pass rendering contract for articulated Ghost shell geometries.
 *
 * Render hosts ([com.gocalsd.eyesUpLive.MainActivity] `GhostEyePreview` and
 * [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService]) always invoke the pipeline in three
 * sandwiched passes per frame:
 * 1. [draw] — renders background auras, back-side energy/flames, rear structural arms, outer wings
 *    or quadrants, and the core eye housing.
 * 2. [GhostEye.draw] — draws the recessed eye lens, retina, and blink shutter inside the housing.
 * 3. [drawForeground] — layers front-most plates/caps, frost eye overhangs, foreground arcs, and
 *    emitted particle systems in front of the lens plane.
 */
interface GhostShell {
    /** Renders background aura, rear silhouette, outer shell segments, and central core housing. */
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
        eyeEffect: EyeEffect = EyeEffect.NONE,
        eyeEffectColor: Int = GhostSettings.DEFAULT_EFFECT_COLOR,
        eyeFlare: Float = 0f,
        eyeFlicker: Float = 1f,
        flashlightLevel: Float = 0f,
    )

    /** Renders foreground shell plates/caps, eye-edge frost, and floating shell-effect particles. */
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

/**
 * Factory selecting the active [GhostShell] implementation for the user's chosen [GhostShellStyle].
 */
fun createGhostShell(style: GhostShellStyle): GhostShell = when (style) {
    GhostShellStyle.CLASSIC -> ClassicGhostShell()
    GhostShellStyle.SPHERE -> SphereGhostShell()
}

/**
 * Iconic winged diamond-plate Ghost shell implementation.
 *
 * ### Internal Architecture
 * - **Kinematics**: Evaluates [ShellMotion.at] along `motionPhase` and scales plate flare/wing
 *   separation and background spin from [com.gocalsd.eyesUpLive.retina.EyeMotion] outputs.
 * - **Two-Pass Layering**:
 *   - [draw] paints the backdrop flare/flashlight aura, spinning rear silhouette points, left/right
 *     floating diamond wings ([drawWing]), and the central metallic optical housing.
 *   - [drawForeground] paints the top and bottom vertical diamond plates ([drawVerticalPlate]),
 *     front surge cage/arcs, eye frost overhang, and active particle emitters.
 * - **Effect Composition**: Delegates environmental build-up, vines, cosmic nebulae, flames, and
 *   electrical arcs to dedicated `com.gocalsd.eyesUpLive.shellEffects.*` renderers while using
 *   shared panel weathering helpers ([weatherPlate], [oxidizeColor], [chillColor]).
 */
class ClassicGhostShell : GhostShell {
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

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = ShellMotion.at(motionPhase)

                if (clampedFlashlight > 0.01f) {
                    val beamRadius = 4.2f + 1.4f * clampedFlashlight
                    val beamTint = ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), 0.72f)
                    val beamAlpha = (108f * clampedFlashlight * clampedEyeFlicker).toInt().coerceIn(0, 180)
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
                    solarEffect.drawBackFlames(this, paint, shimmer, clampedSolar, clampedSolarFlare, solarParticles)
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

                // Energy flare radiating from behind the core when gyro movement or flashlight excites the shell
                val seamFlare = maxOf(clampedFlare, clampedFlashlight * 0.92f)
                if (seamFlare > 0.01f) {
                    val seamColor = if (clampedFlashlight > 0.01f) {
                        ShellEffectUtils.blendColor(flareColor, 0xfffffaf0.toInt(), (clampedFlashlight * 0.72f).coerceIn(0f, 0.72f))
                    } else {
                        flareColor
                    }
                    val glowAlpha = (seamFlare * (135f + 55f * clampedChargingSurge + 45f * clampedFlashlight) * clampedEyeFlicker)
                        .toInt().coerceIn(0, 255)
                    val red = Color.red(seamColor)
                    val green = Color.green(seamColor)
                    val blue = Color.blue(seamColor)
                    val glowRadius = 2.35f + 0.85f * clampedChargingSurge + 0.75f * clampedFlashlight
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    paint.shader = RadialGradient(
                        0f, 0f, glowRadius,
                        intArrayOf(
                            Color.argb(glowAlpha, red, green, blue),
                            Color.argb((glowAlpha * 0.45f).toInt(), red, green, blue),
                            Color.argb(0, red, green, blue)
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
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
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

        canvas.withTranslation(center.x, center.y) {
            scale(radius, radius)
            try {
                val motion = ShellMotion.at(motionPhase)
                drawVerticalPlate(this, paint, isTop = true, motion.top, shimmer, clampedFlare, primaryColor, secondaryColor, clampedRust, clampedFrost, flareColor, clampedSurge, effectiveSurgeFlare, clampedCosmic, clampedCosmicFlare, clampedFlora, clampedFloraFlare, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.TOP_PLATE }, clampedChargingSurge)
                drawVerticalPlate(this, paint, isTop = false, motion.bottom, shimmer, clampedFlare, primaryColor, secondaryColor, clampedRust, clampedFrost, flareColor, clampedSurge, effectiveSurgeFlare, clampedCosmic, clampedCosmicFlare, clampedFlora, clampedFloraFlare, clampedSolar, clampedSolarFlare, scorchMarks.filter { it.zone == ScorchZone.BOTTOM_PLATE }, clampedChargingSurge)
                if (clampedFrost > 0.04f) {
                    frostEffect.drawEyeOverhang(this, paint, clampedFrost)
                }
                if (clampedSurge > 0.01f) {
                    if (clampedChargingSurge > 0.02f) {
                        surgeEffect.drawChargingForegroundCage(this, paint, shimmer, flareColor, clampedChargingSurge, clampedFlare)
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
                ShellEffectUtils.polygon(-0.43f, -3.65f, 0.43f, -3.65f, 1.84f, -1.98f,
                    1.02f, -1.04f, 0f, -1.35f, -1.02f, -1.04f, -1.84f, -1.98f)
            } else {
                ShellEffectUtils.polygon(-1.02f, 1.04f, 0f, 1.35f, 1.02f, 1.04f,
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
                cosmicEffect.drawPlate(canvas, paint, plate, isTop, shimmer, primaryColor, cosmicLevel, cosmicFlare)
            }
            for (side in listOf(-1f, 1f)) {
                canvas.withScale(side, 1f) {
                    if (isTop) {
                        val bevelLight = if (cosmicLevel > 0.01f) {
                            ShellEffectUtils.blendColor(0xfffbfdff.toInt(), 0xff93d8fa.toInt(), cosmicLevel * 0.85f)
                        } else {
                            0xfffbfdff.toInt()
                        }
                        val bevelDark = if (cosmicLevel > 0.01f) {
                            ShellEffectUtils.blendColor(0xffc2cdd8.toInt(), 0xff1e4d78.toInt(), cosmicLevel * 0.88f)
                        } else {
                            0xffc2cdd8.toInt()
                        }
                        val bevelPath = ShellEffectUtils.polygon(0.43f, -3.65f, 1.84f, -1.98f, 1.75f, -1.98f, 0.34f, -3.55f)
                        tintedPanel(this, paint, bevelPath, bevelLight, bevelDark, primaryColor, rustLevel, frostLevel)
                        if (cosmicLevel > 0.01f) {
                            cosmicEffect.drawTrimWeather(this, paint, bevelPath, cosmicLevel, seedOffset = if (side > 0f) 11 else 29)
                        }
                        panel(
                            this, paint, 0xff44515a.toInt(), 0xff18252d.toInt(),
                            1.28f, -1.69f, 1.56f, -1.99f, 1.64f, -1.91f, 1.36f, -1.62f
                        )
                    } else {
                        val bevelLight = if (cosmicLevel > 0.01f) {
                            ShellEffectUtils.blendColor(0xffdbe4ed.toInt(), 0xff7ec8f2.toInt(), cosmicLevel * 0.85f)
                        } else {
                            0xffdbe4ed.toInt()
                        }
                        val bevelDark = if (cosmicLevel > 0.01f) {
                            ShellEffectUtils.blendColor(0xff879aa9.toInt(), 0xff15385a.toInt(), cosmicLevel * 0.9f)
                        } else {
                            0xff879aa9.toInt()
                        }
                        val bevelPath = ShellEffectUtils.polygon(1.84f, 1.98f, 0.43f, 3.65f, 0.34f, 3.55f, 1.75f, 1.98f)
                        tintedPanel(this, paint, bevelPath, bevelLight, bevelDark, primaryColor, rustLevel, frostLevel)
                        if (cosmicLevel > 0.01f) {
                            cosmicEffect.drawTrimWeather(this, paint, bevelPath, cosmicLevel, seedOffset = if (side > 0f) 41 else 59)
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
                rustEffect.drawPlate(canvas, paint, plate, isTop, rustLevel)
            }
            if (frostLevel > 0.01f) {
                frostEffect.drawPlate(canvas, paint, plate, isTop, frostLevel)
            }
            if (surgeLevel > 0.01f) {
                surgeEffect.drawRim(canvas, paint, plate, surgeColor, surgeLevel, surgeFlare)
            }
            if (floraLevel > 0.01f) {
                floraEffect.drawPlate(canvas, paint, plate, isTop, shimmer, floraLevel, floraFlare)
            }
            if (solarLevel > 0.01f) {
                solarEffect.drawPlate(canvas, paint, plate, solarLevel, solarFlare, scorchMarks)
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
                val upperWing = ShellEffectUtils.polygon(
                    1.02f, -1.04f, 1.84f, -1.98f, 3.8f, -0.39f,
                    3.8f, -0.19f, 1.73f, -0.19f
                )
                val lowerWing = ShellEffectUtils.polygon(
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
                    cosmicEffect.drawWing(this, paint, side, upperWing, lowerWing, shimmer, primaryColor, cosmicLevel, cosmicFlare)
                }
                val upperCollarLight = if (cosmicLevel > 0.01f) ShellEffectUtils.blendColor(0xffb7c5cf.toInt(), 0xff8ed6fa.toInt(), cosmicLevel * 0.85f) else 0xffb7c5cf.toInt()
                val upperCollarDark = if (cosmicLevel > 0.01f) ShellEffectUtils.blendColor(0xff566b78.toInt(), 0xff1e4e7a.toInt(), cosmicLevel * 0.88f) else 0xff566b78.toInt()
                tintedPanel(
                    this, paint, primaryColor, rustLevel, frostLevel, upperCollarLight, upperCollarDark,
                    1.02f, -1.04f, 1.73f, -0.19f, 1.55f, -0.19f, 0.92f, -0.93f
                )
                val lowerCollarLight = if (cosmicLevel > 0.01f) ShellEffectUtils.blendColor(0xffdbe5ed.toInt(), 0xff73bee8.toInt(), cosmicLevel * 0.85f) else 0xffdbe5ed.toInt()
                val lowerCollarDark = if (cosmicLevel > 0.01f) ShellEffectUtils.blendColor(0xff8396a4.toInt(), 0xff15395b.toInt(), cosmicLevel * 0.88f) else 0xff8396a4.toInt()
                tintedPanel(
                    this, paint, primaryColor, rustLevel, frostLevel, lowerCollarLight, lowerCollarDark,
                    0.92f, 0.93f, 1.55f, 0.19f, 1.73f, 0.19f, 1.02f, 1.04f
                )
                val wingBadgeLight = if (cosmicLevel > 0.01f) ShellEffectUtils.blendColor(0xffe1e9ee.toInt(), 0xff7dc7f0.toInt(), cosmicLevel * 0.85f) else 0xffe1e9ee.toInt()
                val wingBadgeDark = if (cosmicLevel > 0.01f) ShellEffectUtils.blendColor(0xff97a8b4.toInt(), 0xff1a4268.toInt(), cosmicLevel * 0.88f) else 0xff97a8b4.toInt()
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
                    rustEffect.drawWing(this, paint, upperWing, lowerWing, rustLevel)
                }
                if (frostLevel > 0.01f) {
                    frostEffect.drawWing(this, paint, side, upperWing, lowerWing, frostLevel)
                }
                if (surgeLevel > 0.01f) {
                    surgeEffect.drawRim(this, paint, upperWing, surgeColor, surgeLevel, surgeFlare)
                    surgeEffect.drawRim(this, paint, lowerWing, surgeColor, surgeLevel, surgeFlare)
                }
                if (floraLevel > 0.01f) {
                    floraEffect.drawWing(this, paint, side, upperWing, lowerWing, shimmer, floraLevel, floraFlare)
                }
                if (solarLevel > 0.01f) {
                    solarEffect.drawWing(this, paint, upperWing, lowerWing, solarLevel, solarFlare, scorchMarks)
                }
            } finally {
            }
        }
    }

    private fun panel(canvas: Canvas, paint: Paint, light: Int, dark: Int, vararg points: Float) {
        fillPanel(canvas, paint, ShellEffectUtils.polygon(*points), light, dark)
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
        tintedPanel(canvas, paint, ShellEffectUtils.polygon(*points), light, dark, tintColor, rustLevel, frostLevel)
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
            ShellEffectUtils.blendColor(panelStrokeFor(shadedDark), 0xffa8e8ff.toInt(), (frostLevel * 0.45f).coerceIn(0f, 0.5f))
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
        val br = Color.red(baseColor) / 255f
        val bg = Color.green(baseColor) / 255f
        val bb = Color.blue(baseColor) / 255f

        val pr = Color.red(primaryColor) / 255f
        val pg = Color.green(primaryColor) / 255f
        val pb = Color.blue(primaryColor) / 255f

        val baseLum = 0.299f * br + 0.587f * bg + 0.114f * bb
        val tintLum = 0.299f * pr + 0.587f * pg + 0.114f * pb
        val sheen = (baseLum - 0.35f).coerceAtLeast(0f) * 0.18f * (1f - tintLum)

        val r = ((br * pr + sheen) * 255f).toInt().coerceIn(0, 255)
        val g = ((bg * pg + sheen) * 255f).toInt().coerceIn(0, 255)
        val b = ((bb * pb + sheen) * 255f).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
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
        val tipPath = ShellEffectUtils.polygon(*points)
        var light: Int
        var dark: Int
        var stroke: Int
        if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
            light = chillColor(oxidizeColor(0xffd88b3b.toInt(), rustLevel * 0.7f), frostLevel * 0.75f)
            dark = chillColor(oxidizeColor(0xff934d23.toInt(), rustLevel * 0.7f), frostLevel * 0.75f)
            stroke = if (rustLevel <= 0.01f && frostLevel <= 0.01f) 0xff77848d.toInt() else panelStrokeFor(dark)
        } else {
            val lum = ShellEffectUtils.luminance(secondaryColor)
            val baseLight = if (lum < 0.12f) {
                ShellEffectUtils.blendColor(secondaryColor, Color.WHITE, 0.14f)
            } else {
                secondaryColor
            }
            val baseDark = if (lum < 0.12f) {
                secondaryColor
            } else {
                ShellEffectUtils.blendColor(secondaryColor, 0xff160d08.toInt(), 0.42f)
            }
            light = chillColor(oxidizeColor(baseLight, rustLevel * 0.7f), frostLevel * 0.75f)
            dark = chillColor(oxidizeColor(baseDark, rustLevel * 0.7f), frostLevel * 0.75f)
            stroke = panelStrokeFor(dark)
        }
        if (cosmicLevel > 0.01f) {
            val cosmicMetalLight = if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
                0xff8fd4f8.toInt()
            } else {
                ShellEffectUtils.blendColor(0xff8fd4f8.toInt(), light, 0.28f)
            }
            val cosmicMetalDark = if (secondaryColor == GhostSettings.DEFAULT_SHELL_SECONDARY_COLOR) {
                0xff163a5c.toInt()
            } else {
                ShellEffectUtils.blendColor(0xff163a5c.toInt(), dark, 0.28f)
            }
            light = ShellEffectUtils.blendColor(light, cosmicMetalLight, (cosmicLevel * 0.92f).coerceIn(0f, 1f))
            dark = ShellEffectUtils.blendColor(dark, cosmicMetalDark, (cosmicLevel * 0.92f).coerceIn(0f, 1f))
            stroke = ShellEffectUtils.blendColor(stroke, 0xff8ed6fb.toInt(), (cosmicLevel * 0.65f).coerceIn(0f, 0.8f))
        }
        fillPanel(canvas, paint, tipPath, light, dark, stroke)
        if (cosmicLevel > 0.05f) {
            cosmicEffect.drawTrimWeather(canvas, paint, tipPath, cosmicLevel, seedOffset = 73)
        }
    }

    private fun oxidizeColor(color: Int, rustLevel: Float): Int {
        if (rustLevel <= 0.001f) return color
        return ShellEffectUtils.blendColor(color, 0xff6b3316.toInt(), (rustLevel * 0.28f).coerceIn(0f, 0.45f))
    }

    private fun chillColor(color: Int, frostLevel: Float): Int {
        if (frostLevel <= 0.001f) return color
        return ShellEffectUtils.blendColor(color, 0xffccefff.toInt(), (frostLevel * 0.28f).coerceIn(0f, 0.42f))
    }

    private fun panelStrokeFor(shadedDark: Int): Int {
        return if (ShellEffectUtils.luminance(shadedDark) < 0.08f) {
            0xff36404a.toInt()
        } else {
            ShellEffectUtils.blendColor(shadedDark, 0xff090e14.toInt(), 0.38f)
        }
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
    name = "Classic ghost shell (Enclosed)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun ClassicGhostShellPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ClassicGhostShell()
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
    name = "Classic ghost shell (Flared)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun ClassicGhostShellFlaredPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ClassicGhostShell()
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
    name = "Classic ghost shell (Solar Flames)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun ClassicGhostShellSolarPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ClassicGhostShell()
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
    name = "Classic ghost shell (Flashlight Mimic)",
    widthDp = 360,
    heightDp = 360,
    showBackground = true,
    backgroundColor = 0xff040a12,
)
@Composable
fun ClassicGhostShellFlashlightPreview() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val shell = ClassicGhostShell()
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
