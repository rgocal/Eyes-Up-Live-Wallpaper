package com.gocalsd.eyesUpLive.shellEffects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.withSave
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.retina.SurgeSpark
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Renders electric arc fields, panel rim energized highlights, dynamo charging cages, and flying
 * sparks tinted to the active Ghost eye color.
 *
 * ### Internal Mechanics & Communication
 * - Consumes `SurgeArc` and `SurgeSpark` pools plus `surgeFlare` / `chargingSurgeFlare` intensities
 *   simulated by [com.gocalsd.eyesUpLive.retina.EyeMotion] on shake, unlock, or USB charging.
 * - [com.gocalsd.eyesUpLive.shell.ClassicGhostShell] and
 *   [com.gocalsd.eyesUpLive.shell.SphereGhostShell] invoke [drawBackStatic] and
 *   [drawChargingBackField] behind the shell, [drawRim] / [drawCore] on panels and housing, and
 *   [drawChargingForegroundCage] / [drawSphereChargingForegroundCage] / [drawStaticArcs] /
 *   [drawSparks] in the foreground pass.
 */
class SurgeShellEffect {
    fun drawRim(
        canvas: Canvas,
        paint: Paint,
        path: Path,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
    ) {
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)
        val hotCore = ShellEffectUtils.blendColor(surgeColor, Color.WHITE, 0.45f + 0.45f * surgeFlare)

        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.MITER
        // Subtle hairline rim tint at rest; intensifies sharply when shaken
        val rimAlpha = ((44f + 165f * surgeFlare) * surgeLevel).toInt().coerceIn(0, 255)
        paint.strokeWidth = 0.022f + 0.016f * surgeFlare
        paint.color = Color.argb(rimAlpha, r, g, b)
        canvas.drawPath(path, paint)

        if (surgeFlare > 0.08f) {
            val coreAlpha = ((175f * surgeFlare) * surgeLevel).toInt().coerceIn(0, 255)
            paint.strokeWidth = 0.008f + 0.006f * surgeFlare
            paint.color = Color.argb(
                coreAlpha,
                Color.red(hotCore),
                Color.green(hotCore),
                Color.blue(hotCore),
            )
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
    }

    fun drawCore(
        canvas: Canvas,
        paint: Paint,
        coreRadius: Float,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        arcs: List<SurgeArc>,
    ) {
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)

        // Smooth ambient glow inside the core socket with subtle modulation from nearby arcs
        val nearCoreHeat = arcs.maxOfOrNull { arc ->
            val midX = (arc.x1 + arc.x2) * 0.5f
            val midY = (arc.y1 + arc.y2) * 0.5f
            if (hypot(midX, midY) < 2.2f) arc.alpha * arc.intensity else 0f
        } ?: 0f
        val glowStrength = (0.18f + nearCoreHeat * 0.22f + surgeFlare * 0.72f).coerceIn(0f, 1f) * surgeLevel
        if (glowStrength > 0.01f) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                0f, 0f, coreRadius * 1.12f,
                intArrayOf(
                    Color.argb((68f * glowStrength).toInt().coerceIn(0, 255), r, g, b),
                    Color.argb(0, r, g, b),
                ),
                floatArrayOf(0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(0f, 0f, coreRadius * 1.12f, paint)
            paint.shader = null
        }
    }

    fun drawBackStatic(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        backgroundArcs: List<SurgeArc>,
    ) {
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)

        // Smooth, continuous ambient aura behind the shell (no binary on/off popping when arcs spawn/expire)
        val idleBreath = 0.85f + 0.15f * sin(shimmer * 2.0 * PI).toFloat()
        val glowAlpha = ((14f * idleBreath + 64f * surgeFlare) * surgeLevel).toInt().coerceIn(0, 255)
        if (glowAlpha > 1) {
            val auraRadius = 3.2f + 1.2f * surgeFlare
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                0f, 0f, auraRadius,
                intArrayOf(
                    Color.argb(glowAlpha, r, g, b),
                    Color.argb((glowAlpha * 0.35f).toInt(), r, g, b),
                    Color.argb(0, r, g, b),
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
    fun drawChargingBackField(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        surgeColor: Int,
        chargingSurgeFlare: Float,
        flare: Float,
    ) {
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)
        val plasmaCore = ShellEffectUtils.blendColor(surgeColor, 0xffd8fff4.toInt(), 0.72f)
        val pr = Color.red(plasmaCore)
        val pg = Color.green(plasmaCore)
        val pb = Color.blue(plasmaCore)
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
            val ringEnv = sin(cycle * PI).toFloat().coerceIn(0f, 1f) * chargingSurgeFlare
            if (ringEnv <= 0.04f) continue

            val ringPath = Path()
            val steps = 28
            for (s in 0..steps) {
                val t = s / steps.toFloat()
                val ang = t * 2.0 * PI + shimmer * 1.6 * PI * (if (ringIdx == 0) 1.0 else -1.0)
                val jag = (ShellEffectUtils.surgeHash(seedTick + ringIdx * 17, s % steps, 19) - 0.5f) * 0.22f * chargingSurgeFlare
                val rr = ringRadius + jag
                val px = (rr * cos(ang)).toFloat()
                val py = (rr * sin(ang)).toFloat()
                if (s == 0) ringPath.moveTo(px, py) else ringPath.lineTo(px, py)
            }
            ringPath.close()

            paint.strokeWidth = 0.095f * (0.6f + 0.4f * ringEnv)
            paint.color = Color.argb((85f * ringEnv).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(ringPath, paint)

            paint.strokeWidth = 0.026f
            paint.color = Color.argb((220f * ringEnv).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(ringPath, paint)

            paint.strokeWidth = 0.010f
            paint.color = Color.argb((235f * ringEnv).toInt().coerceIn(0, 255), pr, pg, pb)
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
            ShellEffectUtils.appendJaggedBolt(
                conduitPath,
                startX, startY, endX, endY,
                segments = 5,
                jitter = 0.14f + 0.12f * chargingSurgeFlare,
                seed = seedTick * 13 + idx * 31,
            )

            paint.strokeWidth = 0.09f * chargingSurgeFlare + 0.03f
            paint.color = Color.argb((95f * chargingSurgeFlare).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(conduitPath, paint)

            paint.strokeWidth = 0.026f
            paint.color = Color.argb((235f * chargingSurgeFlare).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(conduitPath, paint)

            paint.strokeWidth = 0.011f
            paint.color = Color.argb((245f * chargingSurgeFlare).toInt().coerceIn(0, 255), pr, pg, pb)
            canvas.drawPath(conduitPath, paint)
        }

        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
        paint.style = Paint.Style.FILL
    }

    /**
     * Orbital electric diamond cage arcing between the 4 flared armor tips while charging.
     */
    fun drawChargingForegroundCage(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        surgeColor: Int,
        chargingSurgeFlare: Float,
        flare: Float,
    ) {
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)
        val plasmaCore = ShellEffectUtils.blendColor(surgeColor, Color.WHITE, 0.80f)
        val pr = Color.red(plasmaCore)
        val pg = Color.green(plasmaCore)
        val pb = Color.blue(plasmaCore)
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
            ShellEffectUtils.appendJaggedBolt(
                arcPath,
                from.x, from.y, to.x, to.y,
                segments = 6,
                jitter = 0.24f + 0.16f * chargingSurgeFlare,
                seed = seedTick * 19 + i * 47,
            )

            paint.strokeWidth = 0.075f * strength + 0.02f
            paint.color = Color.argb((80f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(arcPath, paint)

            paint.strokeWidth = 0.020f
            paint.color = Color.argb((225f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(arcPath, paint)

            paint.strokeWidth = 0.008f
            paint.color = Color.argb((240f * strength).toInt().coerceIn(0, 255), pr, pg, pb)
            canvas.drawPath(arcPath, paint)
        }

        // Glowing discharge nodes at the 4 flared armor tips
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        for (i in 0 until 4) {
            val tip = tips[i]
            val nodeRadius = 0.26f + 0.18f * chargingSurgeFlare
            paint.shader = RadialGradient(
                tip.x, tip.y, nodeRadius,
                intArrayOf(
                    Color.argb((195f * chargingSurgeFlare).toInt().coerceIn(0, 255), pr, pg, pb),
                    Color.argb((110f * chargingSurgeFlare).toInt().coerceIn(0, 255), r, g, b),
                    Color.argb(0, r, g, b),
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

    /**
     * Orbital plasma ring arcing between the 6 spherical armor gaps while charging.
     */
    fun drawSphereChargingForegroundCage(
        canvas: Canvas,
        paint: Paint,
        shimmer: Float,
        surgeColor: Int,
        chargingSurgeFlare: Float,
        flare: Float,
    ) {
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)
        val plasmaCore = ShellEffectUtils.blendColor(surgeColor, Color.WHITE, 0.80f)
        val pr = Color.red(plasmaCore)
        val pg = Color.green(plasmaCore)
        val pb = Color.blue(plasmaCore)
        val seedTick = (shimmer * 28f).toInt()

        val nodeReach = 3.08f + flare * 0.36f + chargingSurgeFlare * 0.30f
        val nodeAngles = listOf(-90f, -15f, 15f, 90f, 165f, 195f)
        val spinOffset = 10f * chargingSurgeFlare + sin(shimmer * 22.0 * PI).toFloat() * 2.5f * chargingSurgeFlare
        val nodes = nodeAngles.map { deg ->
            val rad = Math.toRadians((deg + spinOffset).toDouble())
            PointF((nodeReach * cos(rad)).toFloat(), (nodeReach * sin(rad)).toFloat())
        }

        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.BEVEL

        for (i in nodes.indices) {
            val from = nodes[i]
            val to = nodes[(i + 1) % nodes.size]
            val pulse = 0.55f + 0.45f * sin(shimmer * 20.0 * PI + i * 1.05).toFloat()
            val strength = (chargingSurgeFlare * pulse).coerceIn(0f, 1f)
            if (strength <= 0.05f) continue

            val arcPath = Path()
            ShellEffectUtils.appendJaggedBolt(
                arcPath,
                from.x, from.y, to.x, to.y,
                segments = 5,
                jitter = 0.18f + 0.14f * chargingSurgeFlare,
                seed = seedTick * 19 + i * 47,
            )

            paint.strokeWidth = 0.070f * strength + 0.02f
            paint.color = Color.argb((80f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(arcPath, paint)

            paint.strokeWidth = 0.019f
            paint.color = Color.argb((225f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(arcPath, paint)

            paint.strokeWidth = 0.008f
            paint.color = Color.argb((240f * strength).toInt().coerceIn(0, 255), pr, pg, pb)
            canvas.drawPath(arcPath, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        for (node in nodes) {
            val nodeRadius = 0.22f + 0.16f * chargingSurgeFlare
            paint.shader = RadialGradient(
                node.x, node.y, nodeRadius,
                intArrayOf(
                    Color.argb((195f * chargingSurgeFlare).toInt().coerceIn(0, 255), pr, pg, pb),
                    Color.argb((110f * chargingSurgeFlare).toInt().coerceIn(0, 255), r, g, b),
                    Color.argb(0, r, g, b),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(node.x, node.y, nodeRadius, paint)
        }
        paint.shader = null
        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
    }

    fun drawStaticArcs(
        canvas: Canvas,
        paint: Paint,
        surgeColor: Int,
        surgeLevel: Float,
        surgeFlare: Float,
        arcs: List<SurgeArc>,
    ) {
        if (arcs.isEmpty()) return
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)
        val hotCore = ShellEffectUtils.blendColor(surgeColor, Color.WHITE, 0.72f + 0.22f * surgeFlare)
        val hr = Color.red(hotCore)
        val hg = Color.green(hotCore)
        val hb = Color.blue(hotCore)

        for (arc in arcs) {
            val strength = (arc.alpha * arc.intensity * surgeLevel).coerceIn(0f, 1f)
            if (strength <= 0.02f) continue

            // Tight, subtle discharge glow right along the arc without strobing the backdrop
            val midX = (arc.x1 + arc.x2) * 0.5f
            val midY = (arc.y1 + arc.y2) * 0.5f
            val flashRadius = 0.45f + 0.32f * surgeFlare
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = RadialGradient(
                midX, midY, flashRadius,
                intArrayOf(
                    Color.argb((22f * strength).toInt().coerceIn(0, 255), r, g, b),
                    Color.argb(0, r, g, b),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(midX, midY, flashRadius, paint)
            paint.shader = null

            val mainPath = Path()
            val bendPoint = ShellEffectUtils.appendJaggedBolt(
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
                val baseAngle = atan2(dy.toDouble(), dx.toDouble())
                val len = hypot(dx, dy)
                val sign = if ((arc.seed and 1) == 0) 1.0 else -1.0
                val forkAngle = baseAngle + sign * Math.toRadians(34.0 + 26.0 * ShellEffectUtils.surgeHash(arc.seed, 1, 5))
                val forkLen = len * (0.38f + 0.25f * ShellEffectUtils.surgeHash(arc.seed, 2, 7))
                val fx = bendPoint.x + (cos(forkAngle) * forkLen).toFloat()
                val fy = bendPoint.y + (sin(forkAngle) * forkLen).toFloat()
                ShellEffectUtils.appendJaggedBolt(
                    forkPath,
                    bendPoint.x, bendPoint.y, fx, fy,
                    segments = 2,
                    jitter = arc.jitter * 0.55f,
                    seed = arc.seed + 97,
                )

                // Tiny crisp cross-filament creating SIVA-like angular intersection
                if (ShellEffectUtils.surgeHash(arc.seed, 3, 11) > 0.45f) {
                    val altAngle = baseAngle - sign * Math.toRadians(42.0 + 20.0 * ShellEffectUtils.surgeHash(arc.seed, 4, 13))
                    val altLen = len * 0.30f
                    val ax = bendPoint.x + (cos(altAngle) * altLen).toFloat()
                    val ay = bendPoint.y + (sin(altAngle) * altLen).toFloat()
                    forkPath.moveTo(bendPoint.x, bendPoint.y)
                    forkPath.lineTo(ax, ay)
                }
            }

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.BEVEL

            // Outer soft glow
            paint.strokeWidth = 0.048f + 0.036f * surgeFlare
            paint.color = Color.argb((65f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(mainPath, paint)
            if (arc.hasFork) canvas.drawPath(forkPath, paint)

            // Razor-thin colored filament
            paint.strokeWidth = 0.016f + 0.010f * surgeFlare
            paint.color = Color.argb((225f * strength).toInt().coerceIn(0, 255), r, g, b)
            canvas.drawPath(mainPath, paint)
            if (arc.hasFork) {
                paint.strokeWidth = 0.011f + 0.007f * surgeFlare
                canvas.drawPath(forkPath, paint)
            }

            // Hairline white-hot core
            paint.strokeWidth = 0.006f + 0.005f * surgeFlare
            paint.color = Color.argb((235f * strength).toInt().coerceIn(0, 255), hr, hg, hb)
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

    fun drawSparks(
        canvas: Canvas,
        paint: Paint,
        surgeColor: Int,
        sparks: List<SurgeSpark>,
    ) {
        val r = Color.red(surgeColor)
        val g = Color.green(surgeColor)
        val b = Color.blue(surgeColor)
        val hotCore = ShellEffectUtils.blendColor(surgeColor, Color.WHITE, 0.72f)
        val hr = Color.red(hotCore)
        val hg = Color.green(hotCore)
        val hb = Color.blue(hotCore)

        paint.shader = null
        paint.style = Paint.Style.FILL
        for (spark in sparks) {
            val alpha = (spark.alpha * 255f).toInt().coerceIn(0, 255)
            canvas.withSave {
                translate(spark.x, spark.y)
                rotate(spark.rotation)
                val s = spark.size
                val shape = if (spark.isTriangle) {
                    ShellEffectUtils.polygon(0f, -s * 1.25f, s * 0.85f, s * 0.75f, -s * 0.85f, s * 0.75f)
                } else {
                    ShellEffectUtils.polygon(0f, -s * 1.35f, s * 0.45f, 0f, 0f, s * 1.35f, -s * 0.45f, 0f)
                }
                paint.color = Color.argb((alpha * 0.45f).toInt(), r, g, b)
                drawCircle(0f, 0f, s * 1.6f, paint)
                paint.color = Color.argb(alpha, hr, hg, hb)
                drawPath(shape, paint)
            }
        }
    }
}
