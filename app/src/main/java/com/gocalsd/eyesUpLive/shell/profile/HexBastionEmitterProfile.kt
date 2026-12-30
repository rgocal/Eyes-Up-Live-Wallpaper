package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.shell.motion.HexBastionMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Emitter anchors and particle strategies for [com.gocalsd.eyesUpLive.shell.HexBastionGhostShell]. */
internal object HexBastionEmitterProfile : ShellEmitterProfile {
    override fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val (ax, ay, bx, by) = when (random.nextInt(3)) {
            0 -> arrayOf(sx * 0.62f, sy * 3.32f, sx * 1.66f, sy * 2.04f)
            1 -> arrayOf(sx * 1.74f, sy * 2.02f, sx * 2.88f, sy * 1.38f)
            else -> arrayOf(sx * 2.88f, sy * 1.38f, sx * 3.32f, sy * 0.20f)
        }
        val t1 = random.nextFloat() * 0.62f
        val t2 = (t1 + 0.24f + random.nextFloat() * 0.34f).coerceAtMost(1f)
        return SurgeArc(
            x1 = ax + (bx - ax) * t1,
            y1 = ay + (by - ay) * t1,
            x2 = ax + (bx - ax) * t2 + sx * (random.nextFloat() - 0.3f) * 0.18f,
            y2 = ay + (by - ay) * t2 + sy * (random.nextFloat() - 0.3f) * 0.18f,
            jitter = 0.14f + 0.18f * burst + random.nextFloat() * 0.08f,
            segments = 2 + random.nextInt(3),
            alpha = 0f,
            intensity = 0.72f + 0.28f * burst,
            seed = random.nextInt(),
            foreground = true,
            hasFork = random.nextFloat() < (0.35f + 0.45f * burst),
            age = 0f,
            duration = 0.12f + random.nextFloat() * 0.16f,
        )
    }

    override fun createOutwardSpikeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val anchor = when (random.nextInt(3)) {
            0 -> Triple(sx * 0.62f, sy * 3.32f, if (sy < 0f) -90f + sx * 18f else 90f - sx * 18f)
            1 -> Triple(sx * 2.88f, sy * 1.38f, atan2(sy.toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat()))
            else -> Triple(sx * 3.32f, sy * 0.20f, if (sx > 0f) sy * 10f else 180f - sy * 10f)
        }
        return buildOutwardArc(anchor.first, anchor.second, anchor.third, burst, random)
    }

    override fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int> {
        return when (zone) {
            ScorchZone.TOP_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 1.05f, -(1.46f + random.nextFloat() * 1.55f * (1f - abs(u) * 0.35f)), 0)
            }
            ScorchZone.BOTTOM_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 1.05f, 1.46f + random.nextFloat() * 1.55f * (1f - abs(u) * 0.35f), 0)
            }
            ScorchZone.LEFT_WING, ScorchZone.RIGHT_WING -> {
                val isUpper = random.nextBoolean()
                val x = 1.48f + random.nextFloat() * 1.48f
                val y = (if (isUpper) -1f else 1f) * (0.38f + random.nextFloat() * 0.95f * (1f - (x - 1.48f) / 2.2f))
                Triple(x, y, if (isUpper) 0 else 1)
            }
            ScorchZone.CORE -> {
                val ang = random.nextFloat() * 6.283f
                val r = 1.24f + random.nextFloat() * 0.25f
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
        val motion = HexBastionMotion.at(shellPhase, flare, shimmer, chargingSurgeFlare, buildup)
        return if (random.nextFloat() < 0.72f) {
            val side = if (random.nextBoolean()) 1f else -1f
            val x = side * (2.82f + motion.flankExpand * 0.65f)
            val y = (random.nextFloat() * 2f - 1f) * 0.22f
            val vx = side * (if (burst) 2.2f + random.nextFloat() * 1.8f else 1.2f + random.nextFloat() * 1.0f)
            val vy = -0.35f - random.nextFloat() * 0.65f
            val deg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f
            SolarParticle(
                x = x,
                y = y,
                vx = vx,
                vy = vy,
                size = (if (burst) 0.78f else 0.56f) + random.nextFloat() * 0.32f,
                angleDeg = deg,
                alpha = if (burst) 0.94f else 0.78f + random.nextFloat() * 0.18f,
                age = 0f,
                duration = if (burst) 0.52f + random.nextFloat() * 0.38f else 0.48f + random.nextFloat() * 0.40f,
                kind = SolarParticleKind.TOP_PLUME,
                seed = random.nextInt(),
            )
        } else {
            val side = if (random.nextBoolean()) 1f else -1f
            val x = side * (0.55f + random.nextFloat() * 0.55f)
            val y = -(2.72f + motion.keystoneSlide * 0.5f)
            val vx = side * (0.45f + random.nextFloat() * 0.55f)
            val vy = -(if (burst) 1.8f + random.nextFloat() * 1.6f else 1.0f + random.nextFloat() * 0.9f)
            SolarParticle(
                x = x,
                y = y,
                vx = vx,
                vy = vy,
                size = (if (burst) 0.72f else 0.52f) + random.nextFloat() * 0.30f,
                angleDeg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f,
                alpha = if (burst) 0.92f else 0.76f + random.nextFloat() * 0.18f,
                age = 0f,
                duration = if (burst) 0.50f + random.nextFloat() * 0.38f else 0.46f + random.nextFloat() * 0.40f,
                kind = SolarParticleKind.TOP_PLUME,
                seed = random.nextInt(),
            )
        }
    }

    override fun spawnSolarParticle(random: Random, burst: Boolean, isFlame: Boolean): SolarParticle {
        val side = if (random.nextBoolean()) 1f else -1f
        return if (isFlame) {
            val x = side * (2.65f + random.nextFloat() * 0.45f)
            val y = (random.nextFloat() * 2f - 1f) * 0.36f
            val vx = side * (if (burst) 2.1f + random.nextFloat() * 1.9f else 1.2f + random.nextFloat() * 1.1f)
            val vy = -0.28f - random.nextFloat() * 0.72f
            buildSolarParticle(x, y, vx, vy, burst, isFlame = true, random = random)
        } else {
            val ang = random.nextFloat() * (2f * PI.toFloat())
            val r = 1.45f + random.nextFloat() * 1.85f
            val spd = if (burst) 2.0f + random.nextFloat() * 2.8f else 0.85f + random.nextFloat() * 1.4f
            buildSolarParticle(
                cos(ang) * r,
                sin(ang) * r,
                cos(ang) * spd + 0.15f,
                sin(ang) * spd - 0.85f,
                burst,
                isFlame = false,
                random = random,
            )
        }
    }

    override fun spawnSmokePuff(random: Random, burst: Boolean, scorchMarks: List<ScorchMark>): SolarParticle {
        return if (random.nextFloat() < 0.65f) {
            val side = if (random.nextBoolean()) 1f else -1f
            buildSmokeParticle(
                spawnX = side * (2.75f + random.nextFloat() * 0.5f),
                spawnY = (random.nextFloat() * 2f - 1f) * 0.4f,
                vx = side * (0.9f + random.nextFloat() * (if (burst) 1.4f else 0.8f)),
                vy = -(if (burst) 1.3f + random.nextFloat() * 1.2f else 0.7f + random.nextFloat() * 0.8f),
                burst = burst,
                random = random,
            )
        } else {
            ClassicEmitterProfile.spawnSmokePuff(random, burst, scorchMarks)
        }
    }

    override fun chargingCageNodes(shimmer: Float, flare: Float, chargingSurgeFlare: Float): List<PointF> {
        val reach = 3.38f + flare * 0.40f + chargingSurgeFlare * 0.34f
        val spinOffset = 8f * chargingSurgeFlare + sin(shimmer * 22.0 * PI).toFloat() * 2.0f * chargingSurgeFlare
        val angles = listOf(-90f, -30f, 30f, 90f, 150f, 210f)
        return angles.map { deg ->
            val rad = Math.toRadians((deg + spinOffset).toDouble())
            PointF((reach * cos(rad)).toFloat(), (reach * sin(rad)).toFloat())
        }
    }
}
