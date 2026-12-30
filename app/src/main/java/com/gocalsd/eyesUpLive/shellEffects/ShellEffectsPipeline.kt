package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Shader
import com.gocalsd.eyesUpLive.retina.CosmicMote
import com.gocalsd.eyesUpLive.retina.FloraParticle
import com.gocalsd.eyesUpLive.retina.FrostParticle
import com.gocalsd.eyesUpLive.retina.RustFlake
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.retina.SurgeSpark

/**
 * Shared six-effect orchestration pipeline consumed by [com.gocalsd.eyesUpLive.shell.GhostShell]
 * implementations.
 *
 * Centralizes background auras, mechanical core housing + core weathering, generic segment-level
 * effect layering ([drawSegmentEffects]), and foreground particle/cage emitters so new shell
 * models inherit every [com.gocalsd.eyesUpLive.settings.ShellEffect] without duplicating render
 * boilerplate.
 */
internal class ShellEffectsPipeline {
    val rust = RustShellEffect()
    val frost = FrostShellEffect()
    val surge = SurgeShellEffect()
    val cosmic = CosmicShellEffect()
    val flora = FloraShellEffect()
    val solar = SolarShellEffect()

    fun drawBackAurasAndStatic(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        flare: Float,
        flareColor: Int,
        primaryColor: Int,
        frostLevel: Float,
        surgeLevel: Float,
        effectiveSurgeFlare: Float,
        chargingSurgeFlare: Float,
        surgeArcs: List<SurgeArc>,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        solarVents: List<SolarVentSpec> = emptyList(),
        solarParticles: List<SolarParticle> = emptyList(),
    ) {
        if (frostLevel > 0.02f) {
            frost.drawAura(canvas, paint, shimmer, frostLevel)
        }
        if (cosmicLevel > 0.01f) {
            cosmic.drawAura(canvas, paint, shimmer, primaryColor, cosmicLevel, cosmicFlare)
        }
        if (floraLevel > 0.02f) {
            flora.drawAura(canvas, paint, shimmer, floraLevel, floraFlare)
        }
        if (solarLevel > 0.01f) {
            solar.drawAura(canvas, paint, shimmer, solarLevel, solarFlare)
            if (solarVents.isNotEmpty()) {
                solar.drawSeamPlumes(canvas, paint, shimmer, solarLevel, solarFlare, solarVents, solarParticles)
            }
        }
        if (surgeLevel > 0.01f) {
            surge.drawBackStatic(
                canvas,
                paint,
                shimmer,
                flareColor,
                surgeLevel,
                effectiveSurgeFlare,
                surgeArcs.filter { !it.foreground },
            )
            if (chargingSurgeFlare > 0.02f) {
                surge.drawChargingBackField(canvas, paint, shimmer, flareColor, chargingSurgeFlare, flare)
            }
        }
    }

    fun drawCoreHousingWithEffects(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        primaryColor: Int,
        flareColor: Int,
        rustLevel: Float,
        frostLevel: Float,
        surgeLevel: Float,
        effectiveSurgeFlare: Float,
        surgeArcs: List<SurgeArc>,
        cosmicLevel: Float,
        cosmicFlare: Float,
        floraLevel: Float,
        floraFlare: Float,
        solarLevel: Float,
        solarFlare: Float,
        scorchMarks: List<ScorchMark>,
        coreRadius: Float = 1.6f,
    ) {
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            -coreRadius * 0.3f,
            -coreRadius * 0.3f,
            coreRadius * 1.3f,
            intArrayOf(0xff788b99.toInt(), 0xff25323a.toInt(), 0xff04070a.toInt()),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 0f, coreRadius, paint)

        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = 0x8004070a.toInt()
        paint.strokeWidth = 0.02f
        canvas.drawCircle(0f, 0f, coreRadius * 0.85f, paint)
        canvas.drawLine(-coreRadius, 0f, coreRadius, 0f, paint)
        canvas.drawLine(0f, -coreRadius, 0f, coreRadius, paint)

        if (rustLevel > 0.01f) {
            rust.drawCore(canvas, paint, coreRadius, rustLevel)
        }
        if (frostLevel > 0.01f) {
            frost.drawCore(canvas, paint, coreRadius, frostLevel)
        }
        if (surgeLevel > 0.01f) {
            surge.drawCore(canvas, paint, coreRadius, flareColor, surgeLevel, effectiveSurgeFlare, surgeArcs)
        }
        if (cosmicLevel > 0.01f) {
            cosmic.drawCore(canvas, paint, coreRadius, shimmer, primaryColor, cosmicLevel, cosmicFlare)
        }
        if (floraLevel > 0.01f) {
            flora.drawCore(canvas, paint, coreRadius, shimmer, floraLevel, floraFlare)
        }
        if (solarLevel > 0.01f) {
            solar.drawCore(
                canvas,
                paint,
                coreRadius,
                solarLevel,
                solarFlare,
                scorchMarks.filter { it.zone == ScorchZone.CORE },
            )
        }

        // Ocular bezel
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = 0xff1a222a.toInt()
        canvas.drawCircle(0f, 0f, 1.14f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = when {
            cosmicLevel > 0.01f -> ShellEffectUtils.blendColor(0xff5b6872.toInt(), 0xffa6e4ff.toInt(), cosmicLevel * (0.55f + 0.3f * cosmicFlare))
            floraLevel > 0.01f -> ShellEffectUtils.blendColor(0xff5b6872.toInt(), 0xff4b8744.toInt(), floraLevel * 0.42f)
            solarLevel > 0.01f -> ShellEffectUtils.blendColor(0xff5b6872.toInt(), 0xffff922b.toInt(), solarLevel * (0.35f + 0.45f * solarFlare))
            else -> 0xff5b6872.toInt()
        }
        paint.strokeWidth = 0.09f
        canvas.drawCircle(0f, 0f, 1.13f, paint)
        paint.color = if (cosmicLevel > 0.01f) {
            ShellEffectUtils.blendColor(0xff303e48.toInt(), 0xff62b6ea.toInt(), cosmicLevel * 0.45f)
        } else {
            0xff303e48.toInt()
        }
        paint.strokeWidth = 0.04f
        canvas.drawCircle(0f, 0f, 1.02f, paint)
    }

    /**
     * Applies all active surface effects to an arbitrary shell segment [segmentPath] in canonical
     * order (Cosmic -> Rust -> Frost -> Surge Rim -> Flora -> Solar).
     */
    fun drawSegmentEffects(
        canvas: Canvas,
        paint: Paint,
        segmentPath: Path,
        shimmer: Float,
        primaryColor: Int,
        flareColor: Int,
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
        edges: List<ShellEdgeSegment> = emptyList(),
        heavyFrost: Boolean = false,
        cosmicFocalX: Float? = null,
        cosmicFocalY: Float? = null,
        cosmicInnerRim: Path? = null,
        floraVinePath: Path? = null,
    ) {
        if (cosmicLevel > 0.01f) {
            cosmic.drawSegment(
                canvas = canvas,
                paint = paint,
                segmentPath = segmentPath,
                shimmer = shimmer,
                primaryColor = primaryColor,
                cosmicLevel = cosmicLevel,
                cosmicFlare = cosmicFlare,
                seed = seed,
                focalX = cosmicFocalX,
                focalY = cosmicFocalY,
                innerRimPath = cosmicInnerRim,
            )
        }
        if (rustLevel > 0.01f) {
            rust.drawSegment(canvas, paint, segmentPath, rustLevel, seed = seed + 3)
        }
        if (frostLevel > 0.01f) {
            frost.drawSegment(canvas, paint, segmentPath, frostLevel, seed = seed + 7, edges = edges, heavyCrust = heavyFrost)
        }
        if (surgeLevel > 0.01f) {
            surge.drawRim(canvas, paint, segmentPath, flareColor, surgeLevel, effectiveSurgeFlare)
        }
        if (floraLevel > 0.01f) {
            flora.drawSegment(canvas, paint, segmentPath, shimmer, floraLevel, floraFlare, seed = seed + 11, vinePath = floraVinePath)
        }
        if (solarLevel > 0.01f) {
            solar.drawSegment(canvas, paint, segmentPath, solarLevel, solarFlare, scorchMarks)
        }
    }

    fun drawForegroundParticlesAndArcs(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        flareColor: Int,
        rustFlakes: List<RustFlake>,
        frostLevel: Float,
        frostParticles: List<FrostParticle>,
        surgeLevel: Float,
        effectiveSurgeFlare: Float,
        chargingSurgeFlare: Float,
        chargingCageNodes: List<PointF>,
        surgeSparks: List<SurgeSpark>,
        surgeArcs: List<SurgeArc>,
        cosmicFlare: Float,
        cosmicMotes: List<CosmicMote>,
        floraParticles: List<FloraParticle>,
        solarParticles: List<SolarParticle>,
        cageSegments: Int = 5,
    ) {
        if (frostLevel > 0.04f) {
            frost.drawEyeOverhang(canvas, paint, frostLevel)
        }
        if (surgeLevel > 0.01f) {
            if (chargingSurgeFlare > 0.02f && chargingCageNodes.size >= 2) {
                surge.drawChargingNodeCage(
                    canvas = canvas,
                    paint = paint,
                    shimmer = shimmer,
                    surgeColor = flareColor,
                    chargingSurgeFlare = chargingSurgeFlare,
                    nodes = chargingCageNodes,
                    segments = cageSegments,
                )
            }
            surge.drawStaticArcs(
                canvas,
                paint,
                flareColor,
                surgeLevel,
                effectiveSurgeFlare,
                surgeArcs.filter { it.foreground },
            )
        }
        if (rustFlakes.isNotEmpty()) {
            rust.drawFlakes(canvas, paint, rustFlakes)
        }
        if (frostParticles.isNotEmpty()) {
            frost.drawParticles(canvas, paint, frostParticles)
        }
        if (surgeSparks.isNotEmpty()) {
            surge.drawSparks(canvas, paint, flareColor, surgeSparks)
        }
        if (cosmicMotes.isNotEmpty()) {
            cosmic.drawMotes(canvas, paint, shimmer, cosmicMotes, cosmicFlare)
        }
        if (floraParticles.isNotEmpty()) {
            flora.drawParticles(canvas, paint, floraParticles)
        }
        if (solarParticles.isNotEmpty()) {
            solar.drawParticles(canvas, paint, solarParticles)
        }
    }
}
