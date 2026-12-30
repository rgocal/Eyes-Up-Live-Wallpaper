package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.shell.motion.PrismMonolithMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Emitter anchors and particle strategies for [com.gocalsd.eyesUpLive.shell.PrismMonolithGhostShell]. */
internal object PrismMonolithEmitterProfile : ShellEmitterProfile {
    override fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val (ax, ay, bx, by) = when (random.nextInt(3)) {
            0 -> arrayOf(0f, sy * 3.88f, sx * 1.04f, sy * 2.18f)
            1 -> arrayOf(sx * 2.28f, sy * 1.56f, sx * 3.78f, sy * 0.62f)
            else -> arrayOf(sx * 1.48f, sy * 0.36f, sx * 2.98f, sy * 0.16f)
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
            0 -> Triple(0f, sy * 3.88f, if (sy < 0f) -90f + sx * 16f else 90f - sx * 16f)
            1 -> Triple(sx * 3.78f, sy * 0.62f, atan2((sy * 0.3f).toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat()))
            else -> Triple(sx * 2.28f, sy * 1.56f, atan2(sy.toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat()))
        }
        return buildOutwardArc(anchor.first, anchor.second, anchor.third, burst, random)
    }

    override fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int> {
        return when (zone) {
            ScorchZone.TOP_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 0.68f, -(1.52f + random.nextFloat() * 1.95f * (1f - abs(u) * 0.42f)), 0)
            }
            ScorchZone.BOTTOM_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 0.68f, 1.52f + random.nextFloat() * 1.95f * (1f - abs(u) * 0.42f), 0)
            }
            ScorchZone.LEFT_WING, ScorchZone.RIGHT_WING -> {
                val isUpper = random.nextBoolean()
                val x = 1.85f + random.nextFloat() * 1.35f
                val y = (if (isUpper) -1f else 1f) * (0.38f + random.nextFloat() * 0.85f)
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
        val motion = PrismMonolithMotion.at(shellPhase, flare, shimmer, chargingSurgeFlare, buildup)
        val diagDeg = listOf(-58f, 0f, 58f, 122f, 180f, 238f)[random.nextInt(6)]
        val rad = Math.toRadians(diagDeg.toDouble())
        val r = 2.35f + motion.radialExpansion * 0.5f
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
        val r = if (isFlame) 2.15f + random.nextFloat() * 0.65f else 1.45f + random.nextFloat() * 1.75f
        val spd = if (isFlame) {
            if (burst) 2.0f + random.nextFloat() * 1.8f else 1.1f + random.nextFloat() * 1.1f
        } else {
            if (burst) 2.1f + random.nextFloat() * 2.9f else 0.9f + random.nextFloat() * 1.5f
        }
        return buildSolarParticle(
            spawnX = cos(ang) * r,
            spawnY = sin(ang) * r,
            vx = cos(ang) * spd,
            vy = sin(ang) * spd - 0.65f,
            burst = burst,
            isFlame = isFlame,
            random = random,
        )
    }

    override fun spawnSmokePuff(random: Random, burst: Boolean, scorchMarks: List<ScorchMark>): SolarParticle {
        return if (random.nextFloat() < 0.68f) {
            val diagDeg = listOf(-58f, 0f, 58f, 122f, 180f, 238f)[random.nextInt(6)]
            val rad = Math.toRadians(diagDeg.toDouble())
            buildSmokeParticle(
                spawnX = (cos(rad) * 2.55f).toFloat(),
                spawnY = (sin(rad) * 2.55f).toFloat(),
                vx = (cos(rad) * 0.9f).toFloat() + (random.nextFloat() * 2f - 1f) * 0.35f,
                vy = (sin(rad) * 0.45f).toFloat() - (if (burst) 1.35f + random.nextFloat() * 1.1f else 0.75f + random.nextFloat() * 0.75f),
                burst = burst,
                random = random,
            )
        } else {
            ClassicEmitterProfile.spawnSmokePuff(random, burst, scorchMarks)
        }
    }

    override fun chargingCageNodes(shimmer: Float, flare: Float, chargingSurgeFlare: Float): List<PointF> {
        // Containment polarity: shards tighten inward on chargingSurgeFlare while expanding on unlock flare
        val reach = (3.42f + flare * 0.38f - chargingSurgeFlare * 0.34f).coerceIn(2.85f, 3.95f)
        val spinOffset = -10f * chargingSurgeFlare + sin(shimmer * 22.0 * PI).toFloat() * 2.5f * chargingSurgeFlare
        val angles = listOf(-90f, -26f, 26f, 90f, 154f, 206f)
        return angles.map { deg ->
            val rad = Math.toRadians((deg + spinOffset).toDouble())
            PointF((reach * cos(rad)).toFloat(), (reach * sin(rad)).toFloat())
        }
    }
}
