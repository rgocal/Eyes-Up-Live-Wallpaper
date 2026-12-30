package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.shell.motion.SphereShellMotion
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Emitter anchors and particle strategies for [com.gocalsd.eyesUpLive.shell.SphereGhostShell]. */
internal object SphereEmitterProfile : ShellEmitterProfile {
    override fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val quadrantAngle = when {
            sx > 0f && sy < 0f -> -45f
            sx > 0f && sy > 0f -> 45f
            sx < 0f && sy > 0f -> 135f
            else -> 225f
        }
        val a1 = Math.toRadians((quadrantAngle - 28f + random.nextFloat() * 24f).toDouble())
        val a2 = Math.toRadians((quadrantAngle + 6f + random.nextFloat() * 24f).toDouble())
        val r1 = if (random.nextBoolean()) 2.95f else 1.58f
        val r2 = if (random.nextBoolean()) 2.98f else 2.25f
        return SurgeArc(
            x1 = (cos(a1) * r1).toFloat(),
            y1 = (sin(a1) * r1).toFloat(),
            x2 = (cos(a2) * r2).toFloat(),
            y2 = (sin(a2) * r2).toFloat(),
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
        val anchorDeg = when (random.nextInt(4)) {
            0 -> if (sy < 0f) -90f + sx * 14f else 90f - sx * 14f
            1 -> atan2(sy.toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat())
            2 -> atan2((sy * 0.6f).toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat())
            else -> atan2(sy.toDouble(), (sx * 0.6f).toDouble()).toFloat() * (180f / PI.toFloat())
        }
        val anchorRad = Math.toRadians(anchorDeg.toDouble())
        return buildOutwardArc(
            ox = (cos(anchorRad) * 3.0f).toFloat(),
            oy = (sin(anchorRad) * 3.0f).toFloat(),
            baseAngleDeg = anchorDeg,
            burst = burst,
            random = random,
        )
    }

    override fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int> {
        return when (zone) {
            ScorchZone.TOP_PLATE -> {
                val ang = Math.toRadians((-90f + (random.nextFloat() * 2f - 1f) * 14f).toDouble())
                val r = 1.45f + random.nextFloat() * 1.45f
                Triple((cos(ang) * r).toFloat(), (sin(ang) * r).toFloat(), 0)
            }
            ScorchZone.BOTTOM_PLATE -> {
                val ang = Math.toRadians((90f + (random.nextFloat() * 2f - 1f) * 14f).toDouble())
                val r = 1.45f + random.nextFloat() * 1.45f
                Triple((cos(ang) * r).toFloat(), (sin(ang) * r).toFloat(), 0)
            }
            ScorchZone.RIGHT_WING -> {
                val upper = random.nextBoolean()
                val base = if (upper) -45f else 45f
                val ang = Math.toRadians((base + (random.nextFloat() * 2f - 1f) * 28f).toDouble())
                val r = 1.72f + random.nextFloat() * 1.15f
                Triple((cos(ang) * r).toFloat(), (sin(ang) * r).toFloat(), if (upper) 0 else 1)
            }
            ScorchZone.LEFT_WING -> {
                val lower = random.nextBoolean()
                val base = if (lower) 135f else 225f
                val ang = Math.toRadians((base + (random.nextFloat() * 2f - 1f) * 28f).toDouble())
                val r = 1.72f + random.nextFloat() * 1.15f
                Triple((cos(ang) * r).toFloat(), (sin(ang) * r).toFloat(), if (lower) 2 else 3)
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
        val sphereMotion = SphereShellMotion.at(
            phase = shellPhase,
            flare = flare,
            shimmer = shimmer,
            chargingSurgeFlare = chargingSurgeFlare,
            buildup = buildup,
        )
        val openFactor = ((sphereMotion.sideHalfGapDeg - 1.4f) / 9.5f).coerceIn(0.25f, 1.35f)
        val side = if (random.nextBoolean()) 1f else -1f
        val ySpread = (random.nextFloat() * 2f - 1f) * (0.16f + sphereMotion.sideHalfGapDeg * 0.032f)
        val spawnX = side * (2.15f + sphereMotion.quadrantExpand * 0.72f)
        val outSpeed = (if (burst) 2.25f + random.nextFloat() * 1.95f else 1.15f + random.nextFloat() * 1.05f) *
            (0.75f + 0.35f * openFactor)
        val vx = side * outSpeed
        val vy = -0.25f - random.nextFloat() * (if (burst) 0.85f else 0.55f) + ySpread * 0.4f
        val angleDeg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f
        return SolarParticle(
            x = spawnX,
            y = ySpread,
            vx = vx,
            vy = vy,
            size = ((if (burst) 0.78f else 0.56f) + random.nextFloat() * 0.34f) * (0.72f + 0.38f * openFactor),
            angleDeg = angleDeg,
            alpha = if (burst) 0.94f else 0.78f + random.nextFloat() * 0.18f,
            age = 0f,
            duration = if (burst) 0.52f + random.nextFloat() * 0.38f else 0.48f + random.nextFloat() * 0.40f,
            kind = SolarParticleKind.TOP_PLUME,
            seed = random.nextInt(),
        )
    }

    override fun spawnSolarParticle(random: Random, burst: Boolean, isFlame: Boolean): SolarParticle {
        val side = if (random.nextBoolean()) 1f else -1f
        val spawnX: Float
        val spawnY: Float
        val vx: Float
        val vy: Float
        if (isFlame) {
            spawnX = side * (2.25f + random.nextFloat() * 0.55f)
            spawnY = (random.nextFloat() * 2f - 1f) * 0.42f
            val outSpeed = if (burst) 2.2f + random.nextFloat() * 2.2f else 1.25f + random.nextFloat() * 1.25f
            vx = side * outSpeed
            vy = -0.25f - random.nextFloat() * 0.75f + spawnY * 0.45f
        } else {
            val sideAngle = (if (side > 0f) 0f else PI.toFloat()) + (random.nextFloat() * 2f - 1f) * 0.55f
            val startRadius = 2.05f + random.nextFloat() * 1.05f
            spawnX = cos(sideAngle) * startRadius
            spawnY = sin(sideAngle) * startRadius
            val speed = if (burst) 2.2f + random.nextFloat() * 3.1f else 0.95f + random.nextFloat() * 1.65f
            vx = cos(sideAngle) * speed + side * 0.35f
            vy = sin(sideAngle) * speed - 0.65f
        }
        return buildSolarParticle(spawnX, spawnY, vx, vy, burst, isFlame, random)
    }

    override fun spawnSmokePuff(random: Random, burst: Boolean, scorchMarks: List<ScorchMark>): SolarParticle {
        val roll = random.nextFloat()
        if (roll < 0.74f) {
            val side = if (random.nextBoolean()) 1f else -1f
            val spawnX = side * (2.65f + random.nextFloat() * 0.65f)
            val spawnY = (random.nextFloat() * 2f - 1f) * 0.45f
            val vx = side * (0.95f + random.nextFloat() * (if (burst) 1.55f else 0.85f))
            val vy = -(if (burst) 1.35f + random.nextFloat() * 1.25f else 0.65f + random.nextFloat() * 0.85f)
            return buildSmokeParticle(spawnX, spawnY, vx, vy, burst, random)
        }
        return ClassicEmitterProfile.spawnSmokePuff(random, burst, scorchMarks)
    }

    override fun chargingCageNodes(shimmer: Float, flare: Float, chargingSurgeFlare: Float): List<PointF> {
        val nodeReach = 3.08f + flare * 0.36f + chargingSurgeFlare * 0.30f
        val nodeAngles = listOf(-90f, -15f, 15f, 90f, 165f, 195f)
        val spinOffset = 10f * chargingSurgeFlare + sin(shimmer * 22.0 * PI).toFloat() * 2.5f * chargingSurgeFlare
        return nodeAngles.map { deg ->
            val rad = Math.toRadians((deg + spinOffset).toDouble())
            PointF((nodeReach * cos(rad)).toFloat(), (nodeReach * sin(rad)).toFloat())
        }
    }
}
