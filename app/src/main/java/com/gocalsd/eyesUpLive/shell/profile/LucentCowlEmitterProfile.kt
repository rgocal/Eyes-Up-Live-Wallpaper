package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.shell.motion.LucentCowlMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Emitter anchors and particle strategies for [com.gocalsd.eyesUpLive.shell.LucentCowlGhostShell]. */
internal object LucentCowlEmitterProfile : ShellEmitterProfile {
    override fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val (ax, ay, bx, by) = when (random.nextInt(4)) {
            // Swept upper V-cowl rim from inner brow to sculpted cowl peak
            0 -> arrayOf(sx * 0.56f, -1.28f, sx * 2.32f, -2.86f)
            // Outer sculpted bone cheek contour
            1 -> arrayOf(sx * 2.32f, -2.86f, sx * 2.90f, 0.40f)
            // Lower cheek sweep into baroque gorget junction
            2 -> arrayOf(sx * 2.90f, 0.40f, sx * 1.46f, 1.34f)
            // Baroque filigree gorget edge down to central chin keystone
            else -> arrayOf(sx * 1.46f, 1.34f, 0f, 3.34f)
        }
        val t1 = random.nextFloat() * 0.62f
        val t2 = (t1 + 0.24f + random.nextFloat() * 0.36f).coerceAtMost(1f)
        val x1 = ax + (bx - ax) * t1
        val y1 = ay + (by - ay) * t1
        val x2 = ax + (bx - ax) * t2 + sx * (random.nextFloat() - 0.35f) * 0.18f
        val y2 = ay + (by - ay) * t2 + sy * (random.nextFloat() - 0.35f) * 0.18f
        return SurgeArc(
            x1 = x1,
            y1 = y1,
            x2 = x2,
            y2 = y2,
            jitter = 0.14f + 0.18f * burst + random.nextFloat() * 0.08f,
            segments = 2 + random.nextInt(3),
            alpha = 0f,
            intensity = 0.74f + 0.26f * burst,
            seed = random.nextInt(),
            foreground = true,
            hasFork = random.nextFloat() < (0.35f + 0.45f * burst),
            age = 0f,
            duration = 0.12f + random.nextFloat() * 0.16f,
        )
    }

    override fun createOutwardSpikeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val anchor = when (random.nextInt(4)) {
            // Swept upper V-cowl brow peaks
            0 -> Triple(sx * 2.30f, -2.84f, if (sx > 0f) -52f else -128f)
            // Stepped rear chitin shoulder fins
            1 -> Triple(sx * 3.45f, -0.52f, if (sx > 0f) -8f else 188f)
            // Lower cheek bone sweeps
            2 -> Triple(sx * 2.60f, 1.38f, if (sx > 0f) 32f else 148f)
            // Baroque gorget chin keystone tip
            else -> Triple(sx * 0.18f, 3.28f, 90f - sx * 16f)
        }
        return buildOutwardArc(anchor.first, anchor.second, anchor.third, burst, random)
    }

    override fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int> {
        return when (zone) {
            ScorchZone.TOP_PLATE -> {
                val side = if (random.nextBoolean()) 1f else -1f
                val t = random.nextFloat()
                Triple(side * (0.95f + t * 1.25f), -(1.45f + t * 1.15f), if (side > 0f) 1 else 0)
            }
            ScorchZone.BOTTOM_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                val y = 1.62f + random.nextFloat() * 1.35f * (1f - abs(u) * 0.52f)
                Triple(u * 0.92f, y, 0)
            }
            ScorchZone.LEFT_WING -> {
                val y = -2.15f + random.nextFloat() * 3.55f
                val x = -(1.55f + random.nextFloat() * 1.25f)
                Triple(x, y, if (random.nextFloat() < 0.7f) 0 else 1)
            }
            ScorchZone.RIGHT_WING -> {
                val y = -2.15f + random.nextFloat() * 3.55f
                val x = 1.55f + random.nextFloat() * 1.25f
                Triple(x, y, if (random.nextFloat() < 0.7f) 0 else 1)
            }
            ScorchZone.CORE -> {
                val ang = random.nextFloat() * (2f * PI.toFloat())
                val r = 1.18f + random.nextFloat() * 0.24f
                Triple(cos(ang) * r, sin(ang) * r, 0)
            }
        }
    }

    override fun spawnSolarPlume(
        random: Random,
        burst: Boolean,
        shellPhase: Float,
        flare: Float,
        shimmer: Float,
        chargingSurgeFlare: Float,
        buildup: Float,
    ): SolarParticle {
        val motion = LucentCowlMotion.at(shellPhase, flare, shimmer, chargingSurgeFlare, buildup)
        val side = if (random.nextBoolean()) 1f else -1f
        val ventIdx = random.nextInt(3)
        val (sx, sy, outDeg) = when (ventIdx) {
            // Upper V-brow gap beside inner prongs
            0 -> Triple(side * (0.95f + motion.cowlPartX * 0.8f), -(1.95f + motion.cowlLiftY), if (side > 0f) -64f else -116f)
            // Stepped rear shoulder fin seam
            1 -> Triple(side * (2.65f + motion.shoulderSpreadX), -0.42f, if (side > 0f) -18f else -162f)
            // Lower baroque gorget flank
            else -> Triple(side * (1.35f + motion.cowlPartX * 0.6f), 1.85f + motion.gorgetDropY, if (side > 0f) 32f else 148f)
        }
        val rad = Math.toRadians((outDeg + (random.nextFloat() * 2f - 1f) * 14f).toDouble())
        val spd = if (burst) 2.0f + random.nextFloat() * 1.7f else 1.05f + random.nextFloat() * 0.95f
        val vx = (cos(rad) * spd).toFloat()
        val vy = (sin(rad) * spd).toFloat() - 0.42f
        return SolarParticle(
            x = sx,
            y = sy,
            vx = vx,
            vy = vy,
            size = (if (burst) 0.76f else 0.54f) + random.nextFloat() * 0.30f,
            angleDeg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f,
            alpha = if (burst) 0.94f else 0.76f + random.nextFloat() * 0.18f,
            age = 0f,
            duration = if (burst) 0.50f + random.nextFloat() * 0.36f else 0.46f + random.nextFloat() * 0.38f,
            kind = SolarParticleKind.TOP_PLUME,
            seed = random.nextInt(),
        )
    }

    override fun spawnSolarParticle(random: Random, burst: Boolean, isFlame: Boolean): SolarParticle {
        val ang = random.nextFloat() * (2f * PI.toFloat())
        val r = if (isFlame) 1.95f + random.nextFloat() * 0.85f else 1.35f + random.nextFloat() * 1.85f
        val spd = if (isFlame) {
            if (burst) 1.9f + random.nextFloat() * 1.7f else 1.0f + random.nextFloat() * 1.0f
        } else {
            if (burst) 2.0f + random.nextFloat() * 2.8f else 0.85f + random.nextFloat() * 1.45f
        }
        return buildSolarParticle(
            spawnX = cos(ang) * r,
            spawnY = sin(ang) * r,
            vx = cos(ang) * spd,
            vy = sin(ang) * spd - 0.68f,
            burst = burst,
            isFlame = isFlame,
            random = random,
        )
    }

    override fun spawnSmokePuff(random: Random, burst: Boolean, scorchMarks: List<ScorchMark>): SolarParticle {
        return if (random.nextFloat() < 0.65f) {
            val side = if (random.nextBoolean()) 1f else -1f
            val spawnX = side * (1.25f + random.nextFloat() * 1.45f)
            val spawnY = -2.25f + random.nextFloat() * 3.15f
            buildSmokeParticle(
                spawnX = spawnX,
                spawnY = spawnY,
                vx = side * (0.35f + random.nextFloat() * 0.55f),
                vy = -(if (burst) 1.35f + random.nextFloat() * 1.05f else 0.72f + random.nextFloat() * 0.75f),
                burst = burst,
                random = random,
            )
        } else {
            ClassicEmitterProfile.spawnSmokePuff(random, burst, scorchMarks)
        }
    }

    override fun chargingCageNodes(shimmer: Float, flare: Float, chargingSurgeFlare: Float): List<PointF> {
        val open = flare * 0.30f + chargingSurgeFlare * 0.18f
        val finSpread = flare * 0.42f + chargingSurgeFlare * 0.26f
        val gorgetDrop = flare * 0.28f + chargingSurgeFlare * 0.16f
        val buzz = sin(shimmer * 24.0 * PI).toFloat() * 0.06f * chargingSurgeFlare
        return listOf(
            PointF(-(2.32f + open) + buzz, -(2.84f + open * 0.32f)),
            PointF(2.32f + open + buzz, -(2.84f + open * 0.32f)),
            PointF(3.48f + finSpread, -0.52f + buzz),
            PointF(1.46f + open * 0.4f, 1.85f + gorgetDrop),
            PointF(0f, 3.34f + gorgetDrop),
            PointF(-(1.46f + open * 0.4f), 1.85f + gorgetDrop),
            PointF(-(3.48f + finSpread), -0.52f - buzz),
        )
    }
}
