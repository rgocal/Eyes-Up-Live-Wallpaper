package com.gocalsd.eyesUpLive.retina

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Shader
import com.gocalsd.eyesUpLive.listeners.BatteryState
import com.gocalsd.eyesUpLive.settings.EyeEffect
import com.gocalsd.eyesUpLive.settings.GhostSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Renders the central Ghost lens, optical effects, retina, and blink shutter inside a normalized
 * coordinate space (`1f == lens radius`), independent of the surrounding shell style.
 *
 * ### Render Layering inside [draw]
 * 1. **Reactive Auras & Optics**: Renders optional flashlight bloom ([drawFlashlightEyeBloom]),
 *    thermal heat aura ([drawThermalEyeAura]), and low-battery glitch aura
 *    ([drawLowBatteryEyeEffect]) around the housing.
 * 2. **Recessed Cavity & [EyeEffect]**: Clips to the circular lens cavity and draws the dark iris
 *    depth gradient, optional charging charge ring ([drawChargingIndicator]), and active [EyeEffect]
 *    (`FOG`, `ELECTRICAL_FOG`, `MESH_CORE`, or `ELECTRICAL_FIELD`).
 * 3. **Gaze-Translated Retina & Specular**: Draws the luminous diamond/split Ghost retina
 *    ([drawRetinaGhost]) modulated by `focusScale`, `retinaStretch`, thermal distortion
 *    ([drawRetinaThermalStress]), glitch tear overlays ([drawRetinaGlitchOverlay]), and
 *    [drawFlashlightLensEmitter] / [drawFlashlightForwardBeam] when the device torch is active.
 * 4. **Iris Shutter & Bezel**: Closes top/bottom eyelid shutters according to `blink` and frames
 *    the outer dark metallic rim.
 *
 * ### Inter-Class Communication
 * - Invoked as pass 2 (between [com.gocalsd.eyesUpLive.shell.GhostShell.draw] and
 *   [com.gocalsd.eyesUpLive.shell.GhostShell.drawForeground]) by
 *   [com.gocalsd.eyesUpLive.MainActivity] (`GhostEyePreview`) and
 *   [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 * - Consumes simulation telemetry computed by [EyeMotion] and visual presets from [GhostSettings].
 */
class GhostEye {
    private val clipPath = Path()
    private val glyphPath = Path()
    private val shutterPath = Path()
    private val arcPath = Path()

    fun draw(
        canvas: Canvas, center: PointF, radius: Float, paint: Paint, gaze: PointF,
        phase: Float, blink: Float = 0f,
        eyeColor: Int = GhostSettings.DEFAULT_EYE_COLOR,
        eyeEffect: EyeEffect = EyeEffect.NONE,
        eyeEffectColor: Int = GhostSettings.DEFAULT_EFFECT_COLOR,
        focusScale: Float = 1f,
        eyeFlare: Float = 0f,
        retinaStretch: Float = 0f,
        vitality: Float = 1f,
        batteryCharging: Boolean = false,
        batteryLevel: Float = 1f,
        lowBatterySeverity: Float = 0f,
        eyeFlicker: Float = 1f,
        glitchIntensity: Float = 0f,
        glitchOffsetX: Float = 0f,
        glitchOffsetY: Float = 0f,
        glitchSeed: Int = 0,
        thermalStress: Float = 0f,
        thermalJitterX: Float = 0f,
        thermalJitterY: Float = 0f,
        flashlightLevel: Float = 0f,
    ) {
        if (radius <= 0f) return

        val clampedBatteryLevel = batteryLevel.coerceIn(0f, 1f)
        val clampedLowBattery = if (batteryCharging) 0f else lowBatterySeverity.coerceIn(0f, 1f)
        val clampedFlicker = if (batteryCharging) 1f else eyeFlicker.coerceIn(0.02f, 1f)
        val clampedGlitch = if (batteryCharging) 0f else glitchIntensity.coerceIn(0f, 1f)
        val clampedThermalStress = thermalStress.coerceIn(0f, 1f)
        val clampedFlashlight = flashlightLevel.coerceIn(0f, 1f)
        val stressTintColor = blendColor(THERMAL_STRESS_WARM, THERMAL_STRESS_HOT, clampedThermalStress)
        val baseEyeColor = if (batteryCharging) {
            BatteryState.CHARGING_EYE_COLOR
        } else if (clampedLowBattery > 0.05f && clampedGlitch > 0.25f) {
            blendColor(eyeColor, LOW_BATTERY_WARN_COLOR, (clampedLowBattery * clampedGlitch * 0.48f).coerceIn(0f, 0.55f))
        } else {
            eyeColor
        }
        val thermalOrBaseColor = if (!batteryCharging && clampedThermalStress > 0.06f) {
            blendColor(baseEyeColor, stressTintColor, (clampedThermalStress * 0.42f).coerceIn(0f, 0.42f))
        } else {
            baseEyeColor
        }
        val activeEyeColor = if (clampedFlashlight > 0.01f) {
            blendColor(thermalOrBaseColor, FLASHLIGHT_BEAM_WHITE, (clampedFlashlight * 0.78f).coerceIn(0f, 0.78f))
        } else {
            thermalOrBaseColor
        }

        canvas.save()
        canvas.translate(center.x, center.y)
        canvas.scale(radius, radius)
        try {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            if (clampedFlashlight > 0.01f) {
                drawFlashlightEyeBloom(canvas, paint, thermalOrBaseColor, clampedFlashlight, clampedFlicker, blink.coerceIn(0f, 1f))
            }
            if (clampedThermalStress > 0.22f) {
                drawThermalEyeAura(canvas, paint, phase, clampedThermalStress, clampedFlicker)
            }
            if (clampedLowBattery > 0.04f) {
                drawLowBatteryEyeEffect(
                    canvas, paint, phase, clampedLowBattery, clampedFlicker, clampedGlitch, glitchSeed
                )
            }

            // When low battery flickers out heavily, the background eye effect also sputters/glitches
            val drawEffect = clampedLowBattery <= 0.02f || clampedFlicker > 0.16f
            if (drawEffect && eyeEffect != EyeEffect.NONE) {
                paint.color = Color.WHITE
                val effectJitterX = if (clampedGlitch > 0.12f) glitchOffsetX * 1.4f else 0f
                val effectJitterY = if (clampedGlitch > 0.12f) glitchOffsetY * 1.4f else 0f
                val effectPhase = if (clampedGlitch > 0.15f) {
                    (phase + sin(glitchSeed.toDouble()).toFloat() * 0.08f * clampedGlitch + 1f) % 1f
                } else {
                    phase
                }
                val activeEffectColor = if (batteryCharging) {
                    blendColor(eyeEffectColor, BatteryState.CHARGING_EYE_COLOR, 0.35f)
                } else if (clampedLowBattery > 0.05f) {
                    blendColor(eyeEffectColor, LOW_BATTERY_WARN_COLOR, clampedLowBattery * 0.35f)
                } else {
                    eyeEffectColor
                }
                canvas.save()
                if (effectJitterX != 0f || effectJitterY != 0f) {
                    canvas.translate(effectJitterX, effectJitterY)
                }
                when (eyeEffect) {
                    EyeEffect.NONE -> Unit
                    EyeEffect.FOG -> drawFog(canvas, paint, effectPhase, activeEffectColor)
                    EyeEffect.ELECTRICAL_FOG -> drawElectricalFog(canvas, paint, effectPhase, activeEffectColor)
                    EyeEffect.MESH_CORE -> drawMeshCoreField(canvas, paint, effectPhase, activeEffectColor)
                    EyeEffect.ELECTRICAL_FIELD -> drawElectricalField(canvas, paint, effectPhase, activeEffectColor)
                }
                canvas.restore()
            }

            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                -0.2f, -0.27f, 1.05f,
                intArrayOf(0xff263744.toInt(), 0xff0a121b.toInt(), 0xff03070c.toInt()),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(0f, 0f, 0.96f, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.shader = LinearGradient(
                -0.7f, -0.8f, 0.7f, 0.9f,
                intArrayOf(0xffe6edf0.toInt(), 0xff687982.toInt(), 0xff212d37.toInt()),
                null, Shader.TileMode.CLAMP
            )
            paint.strokeWidth = 0.095f
            canvas.drawCircle(0f, 0f, 0.9f, paint)
            paint.shader = null
            paint.color = 0xff16232b.toInt()
            paint.strokeWidth = 0.035f
            canvas.drawCircle(0f, 0f, 0.81f, paint)

            val lensShadowTint = blendColor(0xff101c26.toInt(), activeEyeColor, 0.14f * clampedFlicker)
            paint.style = Paint.Style.FILL
            paint.shader = RadialGradient(
                -0.25f, -0.3f, 0.95f,
                intArrayOf(lensShadowTint, 0xff080d16.toInt(), Color.BLACK),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(0f, 0f, 0.78f, paint)
            paint.shader = null

            val clampedFocus = (focusScale + clampedFlashlight * 0.16f).coerceIn(0.65f, 1.38f)
            val clampedFlare = maxOf(eyeFlare.coerceIn(0f, 1f), clampedFlashlight * 0.92f)
            val clampedStretch = retinaStretch.coerceIn(0f, 1f)
            val clampedVitality = vitality.coerceIn(0.35f, 1f)
            val effectiveBrightness = (clampedVitality * clampedFlicker).coerceIn(0.02f, 1f)
            val pulse = (0.8 + 0.1 * sin(phase * 2.0 * PI)).toFloat()
            val haloColor = blendColor(activeEyeColor, Color.WHITE, clampedFlare * 0.55f)
            val haloInner = withAlpha(haloColor, ((0x88 + 0x68 * clampedFlare) * effectiveBrightness).toInt().coerceIn(0, 255))
            val haloMid = withAlpha(
                blendColor(activeEyeColor, 0xff000000.toInt(), 0.12f),
                ((0x30 + 0x55 * clampedFlare) * effectiveBrightness).toInt().coerceIn(0, 255)
            )
            val haloOuter = withAlpha(activeEyeColor, 0x00)
            val haloRadius = (0.66f + clampedFlare * 0.16f) * (0.85f + 0.15f * clampedVitality) * (0.70f + 0.30f * clampedFlicker)
            val glyphFill = withAlpha(
                blendColor(activeEyeColor, Color.WHITE, (0.32f + clampedFlare * 0.48f) * effectiveBrightness),
                (255 * (pulse + clampedFlare * (1f - pulse)) * effectiveBrightness).toInt().coerceIn(0, 255)
            )
            val glyphDetail = withAlpha(
                blendColor(activeEyeColor, 0xff09131c.toInt(), 0.76f),
                (255f * (0.20f + 0.80f * clampedFlicker)).toInt().coerceIn(0, 255)
            )
            val coreDot = withAlpha(
                blendColor(activeEyeColor, Color.WHITE, 0.78f + clampedFlare * 0.22f),
                (255f * (0.6f + 0.4f * clampedVitality) * clampedFlicker).toInt().coerceIn(0, 255)
            )
            val arcHighlight = withAlpha(
                blendColor(activeEyeColor, Color.WHITE, 0.28f + clampedFlare * 0.35f),
                ((0x66 + 0x44 * clampedFlare) * (0.28f + 0.72f * clampedFlicker)).toInt().coerceIn(0, 255)
            )

            canvas.save()
            clipPath.reset()
            clipPath.addCircle(0f, 0f, 0.78f, Path.Direction.CW)
            canvas.clipPath(clipPath)

            // Chromatic RGB ghosting behind retina during low-battery glitch spikes
            if (clampedGlitch > 0.08f && clampedFlicker > 0.08f) {
                val sepX = (0.045f + 0.085f * clampedGlitch) * (if (glitchSeed % 2 == 0) 1f else -1f)
                val sepY = glitchOffsetY * 0.65f
                drawRetinaGhost(
                    canvas, paint,
                    gaze.x + glitchOffsetX - sepX, gaze.y + glitchOffsetY - sepY,
                    clampedFocus,
                    withAlpha(0xff3ef0ff.toInt(), (115f * clampedGlitch * clampedFlicker).toInt().coerceIn(0, 255)),
                )
                drawRetinaGhost(
                    canvas, paint,
                    gaze.x + glitchOffsetX + sepX, gaze.y + glitchOffsetY + sepY,
                    clampedFocus,
                    withAlpha(LOW_BATTERY_WARN_COLOR, (135f * clampedGlitch * clampedFlicker).toInt().coerceIn(0, 255)),
                )
            }

            canvas.save()
            canvas.translate(
                gaze.x + glitchOffsetX + thermalJitterX,
                gaze.y + glitchOffsetY + thermalJitterY,
            )
            canvas.scale(clampedFocus, clampedFocus)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                0f, 0f, haloRadius,
                intArrayOf(haloInner, haloMid, haloOuter),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(0f, 0f, haloRadius, paint)
            paint.shader = null

            if (clampedStretch <= 0.001f) {
                paint.color = glyphFill
                glyphPath.reset()
                glyphPath.moveTo(0f, -0.48f)
                glyphPath.lineTo(0.35f, -0.12f)
                glyphPath.lineTo(0.35f, 0.12f)
                glyphPath.lineTo(0f, 0.48f)
                glyphPath.lineTo(-0.35f, 0.12f)
                glyphPath.lineTo(-0.35f, -0.12f)
                glyphPath.close()
                canvas.drawPath(glyphPath, paint)
                paint.color = glyphDetail
                paint.strokeWidth = 0.025f
                paint.style = Paint.Style.STROKE
                canvas.drawLine(0f, -0.48f, 0f, -0.12f, paint)
                canvas.drawLine(0f, 0.12f, 0f, 0.48f, paint)
                canvas.drawCircle(0f, 0f, 0.12f, paint)
            } else {
                val split = clampedStretch * 0.135f
                val stretchY = 1f + clampedStretch * 0.16f
                val compressX = 1f - clampedStretch * 0.05f

                // Tension filaments bridging the split retina gap
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.014f
                paint.color = withAlpha(haloColor, (150f * clampedStretch * clampedFlicker).toInt().coerceIn(0, 255))
                canvas.drawLine(-split, -0.095f, split, -0.095f, paint)
                canvas.drawLine(-split, 0f, split, 0f, paint)
                canvas.drawLine(-split, 0.095f, split, 0.095f, paint)

                // Separated left & right retina halves stretching outward
                for (side in floatArrayOf(-1f, 1f)) {
                    canvas.save()
                    canvas.translate(side * split, 0f)
                    canvas.scale(side * compressX, stretchY)
                    glyphPath.reset()
                    glyphPath.moveTo(0f, -0.48f)
                    glyphPath.lineTo(0.35f, -0.12f)
                    glyphPath.lineTo(0.35f, 0.12f)
                    glyphPath.lineTo(0f, 0.48f)
                    glyphPath.close()
                    paint.style = Paint.Style.FILL
                    paint.color = glyphFill
                    canvas.drawPath(glyphPath, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 0.025f
                    paint.color = glyphDetail
                    canvas.drawLine(0f, -0.48f, 0f, 0.48f, paint)
                    canvas.restore()
                }

                // Suspended central pupil housing
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(glyphDetail, (0xcc * clampedFlicker).toInt().coerceIn(0, 255))
                canvas.drawCircle(0f, 0f, 0.12f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.025f
                paint.color = glyphDetail
                canvas.drawCircle(0f, 0f, 0.12f, paint)
            }

            paint.style = Paint.Style.FILL
            paint.color = coreDot
            canvas.drawCircle(0f, 0f, 0.075f, paint)
            if (clampedFlare > 0.04f) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.016f
                paint.color = withAlpha(coreDot, (175f * clampedFlare).toInt().coerceIn(0, 255))
                canvas.drawCircle(0f, 0f, 0.22f + clampedFlare * 0.34f, paint)
            }
            if (clampedThermalStress > 0.06f) {
                drawRetinaThermalStress(canvas, paint, clampedThermalStress, clampedFlicker, phase)
            }
            if (clampedFlashlight > 0.01f) {
                drawFlashlightLensEmitter(canvas, paint, thermalOrBaseColor, clampedFlashlight, clampedFlicker)
            }
            canvas.restore()

            // Horizontal tear slices & dead-signal scanlines inside the lens during low-battery glitches
            if (clampedGlitch > 0.08f || clampedLowBattery > 0.25f) {
                drawRetinaGlitchOverlay(
                    canvas, paint, gaze, clampedFocus,
                    activeEyeColor, clampedLowBattery, clampedFlicker, clampedGlitch, glitchSeed,
                )
            }

            // Circular charging progress indicator around the retina when device is charging
            if (batteryCharging) {
                drawChargingIndicator(canvas, paint, clampedBatteryLevel, phase)
            } else if (clampedLowBattery > 0.04f) {
                drawLowBatteryWarningRim(canvas, paint, clampedLowBattery, clampedFlicker, clampedGlitch, phase, glitchSeed)
            }

            canvas.restore()

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.025f
            paint.color = arcHighlight
            canvas.drawArc(-0.7f, -0.7f, 0.7f, 0.7f, 207f, 72f, false, paint)

            val closure = blink.coerceIn(0f, 1f)
            if (closure > 0f) {
                val aperture = 0.78f * (1f - closure)
                shutterPath.reset()
                shutterPath.fillType = Path.FillType.EVEN_ODD
                shutterPath.addCircle(0f, 0f, 0.78f, Path.Direction.CW)
                if (aperture > 0f) shutterPath.addCircle(0f, 0f, aperture, Path.Direction.CW)
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.shader = RadialGradient(
                    -0.2f, -0.25f, 1.1f,
                    intArrayOf(0xff405663.toInt(), 0xff16232d.toInt(), 0xff0a131b.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawPath(shutterPath, paint)
                paint.shader = null
                canvas.save()
                canvas.clipPath(shutterPath)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.018f
                paint.color = 0xff536c79.toInt()
                for (blade in 0 until 8) {
                    val angle = blade * PI / 4.0
                    val outerAngle = angle + closure * 0.45
                    canvas.drawLine(
                        (aperture * cos(angle)).toFloat(), (aperture * sin(angle)).toFloat(),
                        (0.78f * cos(outerAngle)).toFloat(), (0.78f * sin(outerAngle)).toFloat(), paint
                    )
                }
                canvas.restore()
                if (aperture > 0f) {
                    paint.strokeWidth = 0.018f
                    paint.color = 0xff536c79.toInt()
                    canvas.drawCircle(0f, 0f, aperture, paint)
                }
            }
            if (clampedFlashlight > 0.01f && closure < 0.96f) {
                drawFlashlightForwardBeam(
                    canvas = canvas,
                    paint = paint,
                    gazeX = gaze.x + glitchOffsetX + thermalJitterX,
                    gazeY = gaze.y + glitchOffsetY + thermalJitterY,
                    tintColor = thermalOrBaseColor,
                    flashlightLevel = clampedFlashlight,
                    eyeFlicker = clampedFlicker,
                    apertureFactor = 1f - closure,
                    phase = phase,
                )
            }
        } finally {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.restore()
        }
    }

    private fun drawElectricalFog(canvas: Canvas, paint: Paint, phase: Float, fogColor: Int) {
        val baseAngle = phase * 2.0 * PI
        val pulse = 0.85f + 0.15f * sin(baseAngle * 2.0).toFloat()

        // Base foggy glare corona radiating from behind the eye housing
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            0f, 0f, 2.05f,
            intArrayOf(
                withAlpha(fogColor, (150 * pulse).toInt()),
                withAlpha(fogColor, (72 * pulse).toInt()),
                withAlpha(fogColor, 0)
            ),
            floatArrayOf(0.42f, 0.7f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, 2.05f, paint)

        // Drifting misty fog clouds orbiting behind the eye
        for (i in 0 until 4) {
            val orbitAngle = baseAngle * (if (i % 2 == 0) 1.0 else -1.0) + i * (PI / 2.0)
            val orbitRadius = 0.72f + 0.14f * sin(baseAngle * 3.0 + i).toFloat()
            val puffX = (orbitRadius * cos(orbitAngle)).toFloat()
            val puffY = (orbitRadius * sin(orbitAngle)).toFloat()
            val puffRadius = 0.95f + 0.15f * cos(baseAngle * 2.0 + i * 1.4).toFloat()
            val puffAlpha = (85f * (0.75f + 0.25f * sin(baseAngle * 4.0 + i * 1.7).toFloat())).toInt()
            paint.shader = RadialGradient(
                puffX, puffY, puffRadius,
                intArrayOf(withAlpha(fogColor, puffAlpha), withAlpha(fogColor, puffAlpha / 3), withAlpha(fogColor, 0)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(puffX, puffY, puffRadius, paint)
        }
        paint.shader = null

        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        val coreHighlight = blendColor(fogColor, Color.WHITE, 0.72f)
        val arcCount = 5
        val flickerStep = (phase * 24f).toInt()
        for (arcIndex in 0 until arcCount) {
            val flicker = 0.55f + 0.45f * sin(flickerStep * 1.9 + arcIndex * 2.3).toFloat()
            if (flicker < 0.35f) continue

            val startAngle = baseAngle + arcIndex * (2.0 * PI / arcCount) + 0.2 * sin(flickerStep * 0.7 + arcIndex)
            val sweep = 0.45 + 0.25 * cos(flickerStep * 1.1 + arcIndex * 1.3)
            arcPath.reset()
            val segments = 5
            for (step in 0..segments) {
                val t = step / segments.toFloat()
                val angle = startAngle + sweep * t
                val jitter = if (step == 0 || step == segments) 0f else {
                    0.16f * sin(flickerStep * 3.7 + arcIndex * 5.1 + step * 2.9).toFloat()
                }
                val r = 0.92f + t * 0.68f + jitter
                val px = (r * cos(angle)).toFloat()
                val py = (r * sin(angle)).toFloat()
                if (step == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
            }

            paint.color = withAlpha(fogColor, (130f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.085f
            canvas.drawPath(arcPath, paint)

            paint.color = withAlpha(coreHighlight, (220f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.024f
            canvas.drawPath(arcPath, paint)
        }

        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
    }

    private fun drawMeshCoreField(canvas: Canvas, paint: Paint, phase: Float, fieldColor: Int) {
        val baseAngle = phase * 2.0 * PI
        val pulse = 0.85f + 0.15f * sin(baseAngle * 2.0).toFloat()

        // Tight core energy corona hugging the sphere behind the eye
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            0f, 0f, 1.82f,
            intArrayOf(
                withAlpha(fieldColor, (110 * pulse).toInt()),
                withAlpha(fieldColor, (40 * pulse).toInt()),
                withAlpha(fieldColor, 0)
            ),
            floatArrayOf(0.48f, 0.76f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, 1.82f, paint)
        paint.shader = null

        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        val count = 12
        val sector = 2.0 * PI / count
        val midTwist = phase * sector
        val outerTwist = -phase * sector
        val rInner = 0.98f
        val rMid = 1.28f + 0.03f * sin(baseAngle * 2.0).toFloat()
        val rOuter = 1.62f + 0.03f * cos(baseAngle * 2.0).toFloat()
        val brightField = blendColor(fieldColor, Color.WHITE, 0.55f)
        val coreHighlight = blendColor(fieldColor, Color.WHITE, 0.82f)

        for (i in 0 until count) {
            val next = (i + 1) % count
            val innerAngle = i * sector
            val midAngle = i * sector + sector * 0.5 + midTwist
            val prevMidAngle = ((i - 1 + count) % count) * sector + sector * 0.5 + midTwist
            val nextMidAngle = next * sector + sector * 0.5 + midTwist
            val outerAngle = i * sector + outerTwist
            val nextOuterAngle = next * sector + outerTwist

            val ix = (rInner * cos(innerAngle)).toFloat()
            val iy = (rInner * sin(innerAngle)).toFloat()
            val mx = (rMid * cos(midAngle)).toFloat()
            val my = (rMid * sin(midAngle)).toFloat()
            val pmx = (rMid * cos(prevMidAngle)).toFloat()
            val pmy = (rMid * sin(prevMidAngle)).toFloat()
            val nmx = (rMid * cos(nextMidAngle)).toFloat()
            val nmy = (rMid * sin(nextMidAngle)).toFloat()
            val ox = (rOuter * cos(outerAngle)).toFloat()
            val oy = (rOuter * sin(outerAngle)).toFloat()
            val nox = (rOuter * cos(nextOuterAngle)).toFloat()
            val noy = (rOuter * sin(nextOuterAngle)).toFloat()

            val wave = 0.5f + 0.5f * sin(baseAngle * 2.0 + i * 0.85).toFloat()
            val meshAlpha = (80f + 100f * wave).toInt().coerceIn(0, 255)

            paint.style = Paint.Style.STROKE
            paint.color = withAlpha(fieldColor, meshAlpha)
            paint.strokeWidth = 0.018f
            canvas.drawLine(ix, iy, mx, my, paint)
            canvas.drawLine(ix, iy, pmx, pmy, paint)
            canvas.drawLine(mx, my, nmx, nmy, paint)
            canvas.drawLine(mx, my, ox, oy, paint)
            canvas.drawLine(mx, my, nox, noy, paint)

            paint.color = withAlpha(fieldColor, (meshAlpha * 0.7f).toInt())
            paint.strokeWidth = 0.014f
            canvas.drawLine(ox, oy, nox, noy, paint)

            paint.style = Paint.Style.FILL
            paint.color = withAlpha(brightField, (115f + 130f * wave).toInt().coerceIn(0, 255))
            canvas.drawCircle(mx, my, 0.025f, paint)
            paint.color = withAlpha(fieldColor, (75f + 95f * wave).toInt().coerceIn(0, 255))
            canvas.drawCircle(ox, oy, 0.020f, paint)
        }

        paint.style = Paint.Style.STROKE
        val arcCount = 4
        val flickerStep = (phase * 24f).toInt()
        for (arcIndex in 0 until arcCount) {
            val flicker = 0.55f + 0.45f * sin(flickerStep * 2.1 + arcIndex * 2.7).toFloat()
            if (flicker < 0.4f) continue

            val nodeIndex = ((flickerStep * 3 + arcIndex * 3) % count + count) % count
            val span = if (arcIndex % 2 == 0) 2 else 1
            val startAngle = nodeIndex * sector + sector * 0.5 + midTwist
            val endAngle = (nodeIndex + span) * sector + outerTwist
            val startR = rMid
            val endR = if (arcIndex % 2 == 0) rOuter else rMid

            val sx = (startR * cos(startAngle)).toFloat()
            val sy = (startR * sin(startAngle)).toFloat()
            val ex = (endR * cos(endAngle)).toFloat()
            val ey = (endR * sin(endAngle)).toFloat()

            arcPath.reset()
            arcPath.moveTo(sx, sy)
            val segments = 4
            for (step in 1 until segments) {
                val t = step / segments.toFloat()
                val bx = sx + (ex - sx) * t
                val by = sy + (ey - sy) * t
                val nx = -(ey - sy)
                val ny = ex - sx
                val jitter = 0.14f * sin(flickerStep * 4.3 + arcIndex * 5.7 + step * 3.1).toFloat()
                arcPath.lineTo(bx + nx * jitter, by + ny * jitter)
            }
            arcPath.lineTo(ex, ey)

            paint.color = withAlpha(fieldColor, (135f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.055f
            canvas.drawPath(arcPath, paint)

            paint.color = withAlpha(coreHighlight, (235f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.018f
            canvas.drawPath(arcPath, paint)
        }

        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
    }

    private fun drawElectricalField(canvas: Canvas, paint: Paint, phase: Float, fieldColor: Int) {
        val baseAngle = phase * 2.0 * PI
        val pulse = 0.85f + 0.15f * sin(baseAngle * 3.0).toFloat()
        val coreHighlight = blendColor(fieldColor, Color.WHITE, 0.84f)

        // Subtle high-energy plasma aura around the core housing
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            0f, 0f, 1.92f,
            intArrayOf(
                withAlpha(fieldColor, (95 * pulse).toInt()),
                withAlpha(fieldColor, (32 * pulse).toInt()),
                withAlpha(fieldColor, 0)
            ),
            floatArrayOf(0.45f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, 1.92f, paint)
        paint.shader = null

        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        // Rippling concentric electromagnetic field rings
        val ringRadii = floatArrayOf(1.16f, 1.44f, 1.72f)
        val ringSteps = 36
        ringRadii.forEachIndexed { ringIdx, baseRadius ->
            arcPath.reset()
            val ringSpeed = if (ringIdx % 2 == 0) 2.0 else -3.0
            val ringAlpha = (145 - ringIdx * 32).coerceAtLeast(45)
            for (step in 0..ringSteps) {
                val theta = step * (2.0 * PI / ringSteps)
                val ripple = 0.032f * sin(theta * (5 + ringIdx * 2) + baseAngle * ringSpeed + ringIdx).toFloat()
                val r = baseRadius + ripple
                val px = (r * cos(theta)).toFloat()
                val py = (r * sin(theta)).toFloat()
                if (step == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
            }
            arcPath.close()
            paint.color = withAlpha(fieldColor, ringAlpha / 2)
            paint.strokeWidth = 0.048f
            canvas.drawPath(arcPath, paint)

            paint.color = withAlpha(coreHighlight, ringAlpha)
            paint.strokeWidth = 0.015f
            canvas.drawPath(arcPath, paint)
        }

        // Branching radial plasma discharge bolts firing outward through the field
        val boltCount = 7
        val flickerStep = (phase * 28f).toInt()
        for (boltIndex in 0 until boltCount) {
            val flicker = 0.55f + 0.45f * sin(flickerStep * 2.3 + boltIndex * 1.9).toFloat()
            if (flicker < 0.38f) continue

            val baseBoltAngle = baseAngle + boltIndex * (2.0 * PI / boltCount) +
                0.18 * sin(flickerStep * 0.9 + boltIndex * 1.4)
            val endR = 1.62f + 0.28f * (0.5f + 0.5f * cos(flickerStep * 1.7 + boltIndex).toFloat())

            arcPath.reset()
            var branchStartX = 0f
            var branchStartY = 0f
            var branchAngle = baseBoltAngle
            val segments = 5
            for (step in 0..segments) {
                val t = step / segments.toFloat()
                val angleJitter = if (step == 0) 0.0 else {
                    0.16 * sin(flickerStep * 3.9 + boltIndex * 4.7 + step * 2.6)
                }
                val angle = baseBoltAngle + angleJitter
                val r = 0.94f + (endR - 0.94f) * t
                val px = (r * cos(angle)).toFloat()
                val py = (r * sin(angle)).toFloat()
                if (step == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
                if (step == 2) {
                    branchStartX = px
                    branchStartY = py
                    branchAngle = angle + if (boltIndex % 2 == 0) 0.34 else -0.34
                }
            }

            paint.color = withAlpha(fieldColor, (150f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.062f
            canvas.drawPath(arcPath, paint)

            paint.color = withAlpha(coreHighlight, (240f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.020f
            canvas.drawPath(arcPath, paint)

            // Secondary fork off the bolt
            arcPath.reset()
            arcPath.moveTo(branchStartX, branchStartY)
            val midBranchR = 1.46f
            val endBranchR = 1.74f
            val midJitter = 0.08 * sin(flickerStep * 5.1 + boltIndex)
            arcPath.lineTo(
                (midBranchR * cos(branchAngle + midJitter)).toFloat(),
                (midBranchR * sin(branchAngle + midJitter)).toFloat()
            )
            arcPath.lineTo(
                (endBranchR * cos(branchAngle)).toFloat(),
                (endBranchR * sin(branchAngle)).toFloat()
            )
            paint.color = withAlpha(fieldColor, (115f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.040f
            canvas.drawPath(arcPath, paint)

            paint.color = withAlpha(coreHighlight, (195f * flicker).toInt().coerceIn(0, 255))
            paint.strokeWidth = 0.014f
            canvas.drawPath(arcPath, paint)
        }

        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
    }

    private fun drawFog(canvas: Canvas, paint: Paint, phase: Float, fogColor: Int) {
        val baseAngle = phase * 2.0 * PI
        val pulse = 0.86f + 0.14f * sin(baseAngle).toFloat()

        paint.style = Paint.Style.FILL

        // Ambient misty glow behind the eye housing
        paint.shader = RadialGradient(
            0f, 0f, 2.2f,
            intArrayOf(
                withAlpha(fogColor, (108 * pulse).toInt()),
                withAlpha(fogColor, (48 * pulse).toInt()),
                withAlpha(fogColor, 0)
            ),
            floatArrayOf(0.38f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, 2.2f, paint)

        // Outer slow-drifting volumetric fog banks
        for (i in 0 until 6) {
            val orbitAngle = baseAngle + i * (2.0 * PI / 6.0)
            val orbitRadius = 0.72f + 0.22f * sin(baseAngle * 2.0 + i * 1.1).toFloat()
            val puffX = (orbitRadius * cos(orbitAngle)).toFloat()
            val puffY = (orbitRadius * sin(orbitAngle)).toFloat()
            val puffRadius = 1.05f + 0.2f * cos(baseAngle + i * 1.3).toFloat()
            val puffAlpha = (68f * (0.76f + 0.24f * sin(baseAngle * 2.0 + i * 1.6).toFloat())).toInt()
            paint.shader = RadialGradient(
                puffX, puffY, puffRadius,
                intArrayOf(
                    withAlpha(fogColor, puffAlpha),
                    withAlpha(fogColor, (puffAlpha * 0.42f).toInt()),
                    withAlpha(fogColor, 0)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(puffX, puffY, puffRadius, paint)
        }

        // Inner counter-drifting soft mist highlights for layered depth
        val innerMistColor = blendColor(fogColor, Color.WHITE, 0.24f)
        for (i in 0 until 4) {
            val orbitAngle = -baseAngle + i * (PI / 2.0) + 0.4
            val orbitRadius = 0.48f + 0.16f * cos(baseAngle * 2.0 + i * 1.7).toFloat()
            val puffX = (orbitRadius * cos(orbitAngle)).toFloat()
            val puffY = (orbitRadius * sin(orbitAngle)).toFloat()
            val puffRadius = 0.78f + 0.14f * sin(baseAngle + i * 1.9).toFloat()
            val puffAlpha = (54f * (0.75f + 0.25f * cos(baseAngle * 2.0 + i * 1.3).toFloat())).toInt()
            paint.shader = RadialGradient(
                puffX, puffY, puffRadius,
                intArrayOf(
                    withAlpha(innerMistColor, puffAlpha),
                    withAlpha(fogColor, (puffAlpha * 0.35f).toInt()),
                    withAlpha(fogColor, 0)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(puffX, puffY, puffRadius, paint)
        }
        paint.shader = null
    }

    private fun drawChargingIndicator(
        canvas: Canvas,
        paint: Paint,
        level: Float,
        phase: Float,
    ) {
        val ringRadius = 0.685f
        val progress = level.coerceIn(0f, 1f)
        val sweepDeg = progress * 360f
        val chargeColor = BatteryState.CHARGING_EYE_COLOR
        val brightCharge = blendColor(chargeColor, Color.WHITE, 0.62f)
        val pulse = 0.75f + 0.25f * sin(phase * 4.0 * PI).toFloat()

        val prevCap = paint.strokeCap
        paint.shader = null
        paint.style = Paint.Style.STROKE

        // Recessed circular track around the retina
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeWidth = 0.048f
        paint.color = withAlpha(0xff06190d.toInt(), 185)
        canvas.drawCircle(0f, 0f, ringRadius, paint)

        paint.strokeWidth = 0.026f
        paint.color = withAlpha(chargeColor, 58)
        canvas.drawCircle(0f, 0f, ringRadius, paint)

        // 10 crisp radial calibration ticks around the progress ring (every 10%)
        paint.strokeWidth = 0.012f
        paint.color = withAlpha(chargeColor, 95)
        for (tick in 0 until 10) {
            val ang = -PI / 2.0 + tick * (2.0 * PI / 10.0)
            val cosA = cos(ang).toFloat()
            val sinA = sin(ang).toFloat()
            canvas.drawLine(
                cosA * (ringRadius - 0.036f), sinA * (ringRadius - 0.036f),
                cosA * (ringRadius + 0.036f), sinA * (ringRadius + 0.036f),
                paint,
            )
        }

        if (sweepDeg > 0.5f) {
            paint.strokeCap = if (progress >= 0.995f) Paint.Cap.BUTT else Paint.Cap.ROUND

            // Soft luminous emerald halo along the charged arc
            paint.strokeWidth = 0.088f
            paint.color = withAlpha(chargeColor, (78f * pulse).toInt().coerceIn(0, 255))
            canvas.drawArc(
                -ringRadius, -ringRadius, ringRadius, ringRadius,
                -90f, sweepDeg, false, paint,
            )

            // Main bright charging progress arc
            paint.strokeWidth = 0.038f
            paint.color = withAlpha(chargeColor, 238)
            canvas.drawArc(
                -ringRadius, -ringRadius, ringRadius, ringRadius,
                -90f, sweepDeg, false, paint,
            )

            // Crisp inner highlight filament
            paint.strokeWidth = 0.014f
            paint.color = withAlpha(brightCharge, (195f * pulse).toInt().coerceIn(0, 255))
            canvas.drawArc(
                -ringRadius, -ringRadius, ringRadius, ringRadius,
                -90f, sweepDeg, false, paint,
            )

            if (progress < 0.995f) {
                // Animated energy pulse gliding along the charged arc toward the tip
                val travelProgress = (phase * 2f) % 1f
                val pulseStart = -90f + sweepDeg * travelProgress * 0.85f
                val pulseSpan = (sweepDeg * 0.22f).coerceIn(4f, 44f)
                val clampedSpan = minOf(pulseSpan, (-90f + sweepDeg) - pulseStart).coerceAtLeast(0f)
                if (clampedSpan > 1f) {
                    paint.strokeWidth = 0.044f
                    paint.color = withAlpha(brightCharge, 190)
                    canvas.drawArc(
                        -ringRadius, -ringRadius, ringRadius, ringRadius,
                        pulseStart, clampedSpan, false, paint,
                    )
                }

                // Glowing leading tip beacon marking current charge level
                val tipRad = Math.toRadians((-90f + sweepDeg).toDouble())
                val tipX = (ringRadius * cos(tipRad)).toFloat()
                val tipY = (ringRadius * sin(tipRad)).toFloat()
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(chargeColor, (135f * pulse).toInt().coerceIn(0, 255))
                canvas.drawCircle(tipX, tipY, 0.068f, paint)
                paint.color = Color.WHITE
                canvas.drawCircle(tipX, tipY, 0.026f, paint)
            }
        }
        paint.strokeCap = prevCap
    }

    private fun drawRetinaGhost(
        canvas: Canvas,
        paint: Paint,
        x: Float,
        y: Float,
        focusScale: Float,
        color: Int,
    ) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(focusScale, focusScale)
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = color
        glyphPath.reset()
        glyphPath.moveTo(0f, -0.48f)
        glyphPath.lineTo(0.35f, -0.12f)
        glyphPath.lineTo(0.35f, 0.12f)
        glyphPath.lineTo(0f, 0.48f)
        glyphPath.lineTo(-0.35f, 0.12f)
        glyphPath.lineTo(-0.35f, -0.12f)
        glyphPath.close()
        canvas.drawPath(glyphPath, paint)
        canvas.restore()
    }

    private fun drawRetinaGlitchOverlay(
        canvas: Canvas,
        paint: Paint,
        gaze: PointF,
        focusScale: Float,
        activeEyeColor: Int,
        lowBatterySeverity: Float,
        eyeFlicker: Float,
        glitchIntensity: Float,
        glitchSeed: Int,
    ) {
        paint.shader = null

        // Horizontal tear slices displacing bands of the retina sideways
        if (glitchIntensity > 0.10f) {
            val sliceCount = 2 + (glitchIntensity * 2.5f).toInt()
            for (i in 0 until sliceCount) {
                val bandY = (glitchHash(glitchSeed, i, 1) * 2f - 1f) * 0.52f
                val bandH = 0.045f + glitchHash(glitchSeed, i, 2) * 0.085f
                val shiftX = (glitchHash(glitchSeed, i, 3) * 2f - 1f) * (0.09f + 0.16f * glitchIntensity)
                canvas.save()
                canvas.clipRect(-0.78f, bandY - bandH * 0.5f, 0.78f, bandY + bandH * 0.5f)
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(Color.BLACK, (145f * glitchIntensity).toInt().coerceIn(0, 255))
                canvas.drawRect(-0.78f, bandY - bandH * 0.5f, 0.78f, bandY + bandH * 0.5f, paint)
                if (eyeFlicker > 0.06f) {
                    val sliceColor = if (i % 2 == 0) activeEyeColor else LOW_BATTERY_WARN_COLOR
                    drawRetinaGhost(
                        canvas, paint,
                        gaze.x + shiftX, gaze.y,
                        focusScale,
                        withAlpha(blendColor(sliceColor, Color.WHITE, 0.45f), (175f * glitchIntensity * eyeFlicker).toInt().coerceIn(0, 255)),
                    )
                }
                canvas.restore()
            }
        }

        // Faint horizontal interference scanlines across the glass
        val scanAlpha = ((28f + 56f * lowBatterySeverity + 70f * glitchIntensity)).toInt().coerceIn(0, 180)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.011f
        val lineCount = 5 + (lowBatterySeverity * 4f).toInt()
        for (idx in 0 until lineCount) {
            val y = (glitchHash(glitchSeed, idx, 7) * 2f - 1f) * 0.70f
            val xSpan = 0.35f + glitchHash(glitchSeed, idx, 11) * 0.42f
            val xOff = (glitchHash(glitchSeed, idx, 13) * 2f - 1f) * 0.25f
            paint.color = withAlpha(
                if (idx % 3 == 0) LOW_BATTERY_WARN_COLOR else Color.WHITE,
                (scanAlpha * (0.4f + 0.6f * glitchHash(glitchSeed, idx, 17))).toInt().coerceIn(0, 255),
            )
            canvas.drawLine(xOff - xSpan, y, xOff + xSpan, y, paint)
        }
    }

    private fun drawLowBatteryWarningRim(
        canvas: Canvas,
        paint: Paint,
        lowBatterySeverity: Float,
        eyeFlicker: Float,
        glitchIntensity: Float,
        phase: Float,
        glitchSeed: Int,
    ) {
        val pulse = 0.45f + 0.55f * sin(phase * 8.0 * PI).toFloat()
        val alpha = ((42f + 135f * lowBatterySeverity) * pulse * (0.35f + 0.65f * eyeFlicker)).toInt().coerceIn(0, 230)
        if (alpha <= 6) return
        val prevCap = paint.strokeCap
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 0.022f + 0.014f * lowBatterySeverity
        paint.color = withAlpha(LOW_BATTERY_WARN_COLOR, alpha)
        val r = 0.715f
        val segCount = 4
        for (i in 0 until segCount) {
            if (glitchIntensity > 0.25f && glitchHash(glitchSeed, i, 23) < 0.35f) continue
            val start = -90f + i * 90f + 12f
            canvas.drawArc(-r, -r, r, r, start, 64f, false, paint)
        }
        paint.strokeCap = prevCap
    }

    private fun drawLowBatteryEyeEffect(
        canvas: Canvas,
        paint: Paint,
        phase: Float,
        lowBatterySeverity: Float,
        eyeFlicker: Float,
        glitchIntensity: Float,
        glitchSeed: Int,
    ) {
        // Sputtering low-power red/amber corona behind the eye housing
        val sputter = (0.35f + 0.65f * (1f - eyeFlicker) + 0.55f * glitchIntensity).coerceIn(0f, 1.2f)
        val coronaAlpha = (95f * lowBatterySeverity * sputter).toInt().coerceIn(0, 210)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, 0f, 1.65f,
            intArrayOf(
                withAlpha(LOW_BATTERY_WARN_COLOR, coronaAlpha),
                withAlpha(0xff9c1b12.toInt(), (coronaAlpha * 0.42f).toInt()),
                withAlpha(LOW_BATTERY_WARN_COLOR, 0),
            ),
            floatArrayOf(0.45f, 0.76f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, 1.65f, paint)
        paint.shader = null

        // Short-circuit power-failure sparks sputtering off the housing during glitches
        if (glitchIntensity > 0.14f) {
            val prevCap = paint.strokeCap
            val prevJoin = paint.strokeJoin
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            val sparkCount = 2 + (lowBatterySeverity * 3f).toInt()
            val coreColor = blendColor(LOW_BATTERY_WARN_COLOR, Color.WHITE, 0.72f)
            for (i in 0 until sparkCount) {
                val baseAngle = glitchHash(glitchSeed, i, 31) * 2.0 * PI + phase * 1.5
                val reach = 1.25f + (0.38f + 0.42f * lowBatterySeverity) * glitchHash(glitchSeed, i, 37)
                arcPath.reset()
                for (step in 0..4) {
                    val t = step / 4f
                    val angJitter = if (step == 0) 0.0 else (glitchHash(glitchSeed, i * 7 + step, 41) - 0.5) * 0.36
                    val r = 0.94f + (reach - 0.94f) * t
                    val px = (r * cos(baseAngle + angJitter)).toFloat()
                    val py = (r * sin(baseAngle + angJitter)).toFloat()
                    if (step == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
                }
                paint.color = withAlpha(LOW_BATTERY_WARN_COLOR, (165f * glitchIntensity).toInt().coerceIn(0, 255))
                paint.strokeWidth = 0.052f
                canvas.drawPath(arcPath, paint)
                paint.color = withAlpha(coreColor, (235f * glitchIntensity).toInt().coerceIn(0, 255))
                paint.strokeWidth = 0.016f
                canvas.drawPath(arcPath, paint)
            }
            paint.strokeCap = prevCap
            paint.strokeJoin = prevJoin
        }
    }

    private fun drawThermalEyeAura(
        canvas: Canvas,
        paint: Paint,
        phase: Float,
        thermalStress: Float,
        eyeFlicker: Float,
    ) {
        val intensity = ((thermalStress - 0.22f) / 0.78f).coerceIn(0f, 1f)
        val pulse = 0.72f + 0.28f * sin(phase * (6.0 + intensity * 8.0) * PI).toFloat()
        val auraColor = blendColor(THERMAL_STRESS_WARM, THERMAL_STRESS_HOT, intensity)
        val alpha = (82f * intensity * pulse * eyeFlicker).toInt().coerceIn(0, 170)
        if (alpha <= 4) return

        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, 0f, 1.48f,
            intArrayOf(
                withAlpha(auraColor, alpha),
                withAlpha(THERMAL_STRESS_HOT, (alpha * 0.38f).toInt()),
                withAlpha(auraColor, 0),
            ),
            floatArrayOf(0.48f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, 1.48f, paint)
        paint.shader = null
    }

    private fun drawRetinaThermalStress(
        canvas: Canvas,
        paint: Paint,
        thermalStress: Float,
        eyeFlicker: Float,
        phase: Float,
    ) {
        val stress = thermalStress.coerceIn(0f, 1f)
        val pulseFreq = 6.0 + stress * 10.0
        val pulse = 0.58f + 0.42f * sin(phase * pulseFreq * PI).toFloat()
        val warmColor = blendColor(THERMAL_STRESS_WARM, THERMAL_STRESS_HOT, stress)
        val coreHotColor = blendColor(warmColor, Color.WHITE, 0.65f)

        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        // 1. Strained hairline thermal stress veins radiating from the pupil outward across the retina
        val veinCount = 4 + (stress * 5f).toInt()
        for (i in 0 until veinCount) {
            val baseAngle = i * (2.0 * PI / veinCount) + 0.35 + sin(phase * 4.0 * PI + i * 1.7) * 0.04 * stress
            val reach = 0.34f + (0.24f + 0.14f * ((i * 37) % 5) / 4f) * stress
            val localPulse = 0.65f + 0.35f * sin(phase * (pulseFreq + 2.0) * PI + i * 1.3).toFloat()
            arcPath.reset()
            val segments = 3
            for (step in 0..segments) {
                val t = step / segments.toFloat()
                val r = 0.145f + (reach - 0.145f) * t
                val kink = if (step == 0) 0.0 else {
                    val sign = if ((i + step) % 2 == 0) 1.0 else -1.0
                    sign * (0.07 + 0.06 * stress) * t
                }
                val px = (r * cos(baseAngle + kink)).toFloat()
                val py = (r * sin(baseAngle + kink)).toFloat()
                if (step == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
            }
            paint.color = withAlpha(warmColor, (125f * stress * localPulse * eyeFlicker).toInt().coerceIn(0, 230))
            paint.strokeWidth = 0.020f + 0.012f * stress
            canvas.drawPath(arcPath, paint)

            paint.color = withAlpha(coreHotColor, (165f * stress * localPulse * eyeFlicker).toInt().coerceIn(0, 245))
            paint.strokeWidth = 0.008f + 0.004f * stress
            canvas.drawPath(arcPath, paint)
        }

        // 2. Taut inner pupil stress ring pulsing tightly around the core
        val innerR = 0.155f + 0.014f * pulse * stress
        paint.strokeWidth = 0.012f + 0.010f * stress
        paint.color = withAlpha(coreHotColor, (150f * stress * pulse * eyeFlicker).toInt().coerceIn(0, 235))
        canvas.drawCircle(0f, 0f, innerR, paint)

        // 3. Strained segmented thermal-pressure collar inside the lens perimeter
        val ringR = 0.565f - 0.015f * pulse * stress
        val segCount = 6
        val arcSpan = 26f + 16f * stress
        val rotationDeg = (phase * (35f + 55f * stress)) % 360f
        paint.strokeWidth = 0.016f + 0.014f * stress
        paint.color = withAlpha(warmColor, (135f * stress * pulse * eyeFlicker).toInt().coerceIn(0, 225))
        for (s in 0 until segCount) {
            val startDeg = rotationDeg + s * (360f / segCount)
            canvas.drawArc(-ringR, -ringR, ringR, ringR, startDeg, arcSpan, false, paint)
        }

        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
    }

    private fun drawFlashlightEyeBloom(
        canvas: Canvas,
        paint: Paint,
        tintColor: Int,
        flashlightLevel: Float,
        eyeFlicker: Float,
        closure: Float,
    ) {
        val strength = (flashlightLevel * eyeFlicker * (1f - closure * 0.72f)).coerceIn(0f, 1f)
        if (strength <= 0.01f) return
        val bloomRadius = 2.15f + flashlightLevel * 0.75f
        val innerColor = blendColor(tintColor, FLASHLIGHT_BEAM_WHITE, 0.85f)
        val midColor = blendColor(tintColor, FLASHLIGHT_BEAM_WHITE, 0.45f)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, 0f, bloomRadius,
            intArrayOf(
                withAlpha(innerColor, (150f * strength).toInt().coerceIn(0, 220)),
                withAlpha(midColor, (72f * strength).toInt().coerceIn(0, 140)),
                withAlpha(tintColor, 0),
            ),
            floatArrayOf(0.28f, 0.62f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, bloomRadius, paint)
        paint.shader = null
    }

    private fun drawFlashlightLensEmitter(
        canvas: Canvas,
        paint: Paint,
        tintColor: Int,
        flashlightLevel: Float,
        eyeFlicker: Float,
    ) {
        val strength = (flashlightLevel * eyeFlicker).coerceIn(0f, 1f)
        if (strength <= 0.01f) return

        // High-output white-hot LED diode emitter bloom inside the lens
        val hotspotRadius = 0.30f + flashlightLevel * 0.16f
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            0f, 0f, hotspotRadius,
            intArrayOf(
                withAlpha(Color.WHITE, (245f * strength).toInt().coerceIn(0, 255)),
                withAlpha(FLASHLIGHT_BEAM_WHITE, (190f * strength).toInt().coerceIn(0, 240)),
                withAlpha(tintColor, (65f * strength).toInt().coerceIn(0, 130)),
                withAlpha(tintColor, 0),
            ),
            floatArrayOf(0f, 0.38f, 0.76f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, hotspotRadius, paint)
        paint.shader = null

        // Reflector bowl rim highlight inside the retina aperture
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.022f + 0.014f * flashlightLevel
        paint.color = withAlpha(FLASHLIGHT_BEAM_WHITE, (165f * strength).toInt().coerceIn(0, 220))
        canvas.drawCircle(0f, 0f, 0.56f + 0.08f * flashlightLevel, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawFlashlightForwardBeam(
        canvas: Canvas,
        paint: Paint,
        gazeX: Float,
        gazeY: Float,
        tintColor: Int,
        flashlightLevel: Float,
        eyeFlicker: Float,
        apertureFactor: Float,
        phase: Float,
    ) {
        val strength = (flashlightLevel * eyeFlicker * apertureFactor).coerceIn(0f, 1f)
        if (strength <= 0.01f) return

        val beamX = gazeX * 1.9f
        val beamY = gazeY * 1.9f
        val shimmer = 0.94f + 0.06f * sin(phase * 6.0 * PI).toFloat()

        // 1. Soft forward projector beam pool aimed gently along the eye's gaze vector
        val projectorRadius = (1.55f + flashlightLevel * 0.85f) * shimmer
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            beamX, beamY, projectorRadius,
            intArrayOf(
                withAlpha(Color.WHITE, (148f * strength).toInt().coerceIn(0, 210)),
                withAlpha(FLASHLIGHT_BEAM_WHITE, (86f * strength).toInt().coerceIn(0, 155)),
                withAlpha(blendColor(tintColor, FLASHLIGHT_BEAM_WHITE, 0.55f), (26f * strength).toInt().coerceIn(0, 70)),
                withAlpha(tintColor, 0),
            ),
            floatArrayOf(0f, 0.24f, 0.58f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(beamX, beamY, projectorRadius, paint)
        paint.shader = null

        // 2. Crisp optical lens-flare star rays radiating from the emitter center
        val prevCap = paint.strokeCap
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val rayAngles = floatArrayOf(0f, 90f, 45f, 135f)
        for (i in rayAngles.indices) {
            val isAxis = i < 2
            val rayLength = (if (isAxis) 1.38f else 0.92f) * (0.65f + 0.35f * flashlightLevel) * shimmer
            val rad = Math.toRadians(rayAngles[i].toDouble())
            val dx = (cos(rad) * rayLength).toFloat()
            val dy = (sin(rad) * rayLength).toFloat()
            val rayAlpha = ((if (isAxis) 128f else 82f) * strength).toInt().coerceIn(0, 185)
            paint.shader = LinearGradient(
                gazeX - dx, gazeY - dy,
                gazeX + dx, gazeY + dy,
                intArrayOf(
                    withAlpha(FLASHLIGHT_BEAM_WHITE, 0),
                    withAlpha(Color.WHITE, rayAlpha),
                    withAlpha(FLASHLIGHT_BEAM_WHITE, 0),
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            paint.strokeWidth = if (isAxis) 0.055f + 0.025f * flashlightLevel else 0.036f
            canvas.drawLine(gazeX - dx, gazeY - dy, gazeX + dx, gazeY + dy, paint)
        }
        paint.shader = null
        paint.strokeCap = prevCap
        paint.style = Paint.Style.FILL
    }

    private companion object {
        const val LOW_BATTERY_WARN_COLOR: Int = 0xffff3d2e.toInt()
        const val THERMAL_STRESS_WARM: Int = 0xffff8a2b.toInt()
        const val THERMAL_STRESS_HOT: Int = 0xffff331f.toInt()
        const val FLASHLIGHT_BEAM_WHITE: Int = 0xfffffaf0.toInt()

        fun glitchHash(seed: Int, a: Int, b: Int): Float {
            val raw = sin(seed * 0.0137 + a * 12.9898 + b * 78.233) * 43758.5453
            return (raw - floor(raw)).toFloat()
        }

        fun withAlpha(color: Int, alpha: Int): Int =
            Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

        fun blendColor(from: Int, to: Int, ratio: Float): Int {
            val t = ratio.coerceIn(0f, 1f)
            val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt()
            val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt()
            val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt()
            return Color.rgb(r, g, b)
        }
    }
}
