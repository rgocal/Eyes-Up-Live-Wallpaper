package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.shell.motion.AstrolabeMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Emitter anchors and particle strategies for [com.gocalsd.eyesUpLive.shell.AstrolabeGhostShell]. */
internal object AstrolabeEmitterProfile : ShellEmitterProfile {
    override fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val baseAngle = when {
            sx > 0f && sy < 0f -> -45f
            sx > 0f && sy > 0f -> 45f
            sx < 0f && sy > 0f -> 135f
            else -> 225f
        }
        val r1 = if (random.nextBoolean()) 2.86f else 1.98f
        val r2 = if (random.nextBoolean()) 2.86f else 2.40f
        val a1 = Math.toRadians((baseAngle - 24f + random.nextFloat() * 20f).toDouble())
        val a2 = Math.toRadians((baseAngle + 8f + random.nextFloat() * 20f).toDouble())
        return SurgeArc(
            x1 = (cos(a1) * r1).toFloat(),
            y1 = (sin(a1) * r1).toFloat(),
            x2 = (cos(a2) * r2).toFloat(),
            y2 = (sin(a2) * r2).toFloat(),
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
        val anchor = when (random.nextInt(3)) {
            0 -> Triple(0f, sy * 3.90f, if (sy < 0f) -90f + sx * 16f else 90f - sx * 16f)
            1 -> Triple(sx * 3.84f, 0f, if (sx > 0f) sy * 12f else 180f - sy * 12f)
            else -> {
                val deg = atan2(sy.toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat())
                val rad = Math.toRadians(deg.toDouble())
                Triple((cos(rad) * 2.86f).toFloat(), (sin(rad) * 2.86f).toFloat(), deg)
            }
        }
        return buildOutwardArc(anchor.first, anchor.second, anchor.third, burst, random)
    }

    override fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int> {
        return when (zone) {
            ScorchZone.TOP_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 0.56f, -(1.42f + random.nextFloat() * 2.05f * (1f - abs(u) * 0.45f)), 0)
            }
            ScorchZone.BOTTOM_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 0.56f, 1.42f + random.nextFloat() * 2.05f * (1f - abs(u) * 0.45f), 0)
            }
            ScorchZone.RIGHT_WING -> {
                val upper = random.nextBoolean()
                val deg = if (upper) -45f else 45f
                val rad = Math.toRadians((deg + (random.nextFloat() * 2f - 1f) * 18f).toDouble())
                val r = 2.02f + random.nextFloat() * 0.78f
                Triple((cos(rad) * r).toFloat(), (sin(rad) * r).toFloat(), if (upper) 0 else 1)
            }
            ScorchZone.LEFT_WING -> {
                val lower = random.nextBoolean()
                val deg = if (lower) 135f else 225f
                val rad = Math.toRadians((deg + (random.nextFloat() * 2f - 1f) * 18f).toDouble())
                val r = 2.02f + random.nextFloat() * 0.78f
                Triple((cos(rad) * r).toFloat(), (sin(rad) * r).toFloat(), if (lower) 2 else 3)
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
        val motion = AstrolabeMotion.at(shellPhase, flare, shimmer, chargingSurgeFlare, buildup)
        val diagDeg = listOf(-45f, 45f, 135f, 225f)[random.nextInt(4)]
        val rad = Math.toRadians((diagDeg + (random.nextFloat() * 2f - 1f) * 12f).toDouble())
        val r = 2.66f * motion.ringScale
        val spd = if (burst) 2.1f + random.nextFloat() * 1.8f else 1.1f + random.nextFloat() * 1.0f
        val vx = (cos(rad) * spd).toFloat()
        val vy = (sin(rad) * spd).toFloat() - 0.35f
        return SolarParticle(
            x = (cos(rad) * r).toFloat(),
            y = (sin(rad) * r).toFloat(),
            vx = vx,
            vy = vy,
            size = (if (burst) 0.78f else 0.56f) + random.nextFloat() * 0.32f,
            angleDeg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f,
            alpha = if (burst) 0.94f else 0.78f + random.nextFloat() * 0.18f,
            age = 0f,
            duration = if (burst) 0.52f + random.nextFloat() * 0.38f else 0.48f + random.nextFloat() * 0.40f,
            kind = SolarParticleKind.TOP_PLUME,
            seed = random.nextInt(),
        )
    }

    override fun spawnSolarParticle(random: Random, burst: Boolean, isFlame: Boolean): SolarParticle {
        val ang = random.nextFloat() * (2f * PI.toFloat())
        val r = if (isFlame) 2.45f + random.nextFloat() * 0.55f else 1.65f + random.nextFloat() * 1.45f
        val spd = if (isFlame) {
            if (burst) 2.0f + random.nextFloat() * 1.9f else 1.1f + random.nextFloat() * 1.1f
        } else {
            if (burst) 2.1f + random.nextFloat() * 2.9f else 0.9f + random.nextFloat() * 1.5f
        }
        return buildSolarParticle(
            spawnX = cos(ang) * r,
            spawnY = sin(ang) * r,
            vx = cos(ang) * spd,
            vy = sin(ang) * spd - 0.55f,
            burst = burst,
            isFlame = isFlame,
            random = random,
        )
    }

    override fun spawnSmokePuff(random: Random, burst: Boolean, scorchMarks: List<ScorchMark>): SolarParticle {
        return if (random.nextFloat() < 0.68f) {
            val diagDeg = listOf(-45f, 45f, 135f, 225f)[random.nextInt(4)]
            val rad = Math.toRadians(diagDeg.toDouble())
            buildSmokeParticle(
                spawnX = (cos(rad) * 2.75f).toFloat(),
                spawnY = (sin(rad) * 2.75f).toFloat(),
                vx = (cos(rad) * 0.95f).toFloat() + (random.nextFloat() * 2f - 1f) * 0.35f,
                vy = (sin(rad) * 0.45f).toFloat() - (if (burst) 1.35f + random.nextFloat() * 1.1f else 0.75f + random.nextFloat() * 0.75f),
                burst = burst,
                random = random,
            )
        } else {
            ClassicEmitterProfile.spawnSmokePuff(random, burst, scorchMarks)
        }
    }

    override fun chargingCageNodes(shimmer: Float, flare: Float, chargingSurgeFlare: Float): List<PointF> {
        val reach = 3.44f + flare * 0.42f + chargingSurgeFlare * 0.36f
        val spinOffset = 12f * chargingSurgeFlare + sin(shimmer * 22.0 * PI).toFloat() * 2.5f * chargingSurgeFlare
        return List(8) { idx ->
            val rad = Math.toRadians((idx * 45f + spinOffset).toDouble())
            PointF((reach * cos(rad)).toFloat(), (reach * sin(rad)).toFloat())
        }
    }
}
