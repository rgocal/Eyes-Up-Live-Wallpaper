package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.shell.motion.ValkyrieMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Emitter anchors and particle strategies for [com.gocalsd.eyesUpLive.shell.ValkyrieGhostShell]. */
internal object ValkyrieEmitterProfile : ShellEmitterProfile {
    override fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val (ax, ay, bx, by) = when (random.nextInt(3)) {
            0 -> arrayOf(sx * 0.76f, -3.62f, sx * 1.64f, -2.18f)
            1 -> arrayOf(sx * 2.26f, -2.06f, sx * 3.94f, -0.84f)
            else -> arrayOf(sx * 1.36f, 1.98f, 0f, 3.84f)
        }
        val t1 = random.nextFloat() * 0.65f
        val t2 = (t1 + 0.22f + random.nextFloat() * 0.34f).coerceAtMost(1f)
        return SurgeArc(
            x1 = ax + (bx - ax) * t1,
            y1 = ay + (by - ay) * t1,
            x2 = ax + (bx - ax) * t2 + sx * (random.nextFloat() - 0.3f) * 0.18f,
            y2 = ay + (by - ay) * t2 + sy * (random.nextFloat() - 0.3f) * 0.18f,
            jitter = 0.14f + 0.18f * burst + random.nextFloat() * 0.08f,
            segments = 2 + random.nextInt(3),
            alpha = 0f,
            intensity = 0.75f + 0.25f * burst,
            seed = random.nextInt(),
            foreground = true,
            hasFork = random.nextFloat() < (0.35f + 0.45f * burst),
            age = 0f,
            duration = 0.12f + random.nextFloat() * 0.16f,
        )
    }

    override fun createOutwardSpikeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val anchor = when (random.nextInt(4)) {
            0 -> Triple(sx * 0.76f, -3.62f, -90f + sx * 22f)
            1 -> Triple(sx * 3.92f, -0.84f, if (sx > 0f) -18f else 198f)
            2 -> Triple(sx * 3.56f, 0.94f, if (sx > 0f) 24f else 156f)
            else -> Triple(0f, 3.84f, 90f - sx * 16f)
        }
        return buildOutwardArc(anchor.first, anchor.second, anchor.third, burst, random)
    }

    override fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int> {
        return when (zone) {
            ScorchZone.TOP_PLATE -> {
                val side = if (random.nextBoolean()) 1f else -1f
                val x = side * (0.32f + random.nextFloat() * 0.92f)
                val y = -(1.42f + random.nextFloat() * 1.75f)
                Triple(x, y, 0)
            }
            ScorchZone.BOTTOM_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 0.95f, 1.44f + random.nextFloat() * 1.95f * (1f - abs(u) * 0.48f), 0)
            }
            ScorchZone.LEFT_WING, ScorchZone.RIGHT_WING -> {
                val isUpper = random.nextBoolean()
                val x = 1.45f + random.nextFloat() * 1.95f
                val y = if (isUpper) {
                    -(0.32f + random.nextFloat() * 1.15f)
                } else {
                    0.34f + random.nextFloat() * 1.05f
                }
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
        val motion = ValkyrieMotion.at(shellPhase, flare, shimmer, chargingSurgeFlare, buildup)
        val side = if (random.nextBoolean()) 1f else -1f
        val isUpperVent = random.nextFloat() < 0.65f
        val x = side * ((if (isUpperVent) 2.48f else 2.18f) + motion.wingSpread * (if (isUpperVent) 1f else 0.8f))
        val y = if (isUpperVent) -0.32f else 0.72f
        val vx = side * (if (burst) 2.3f + random.nextFloat() * 1.8f else 1.25f + random.nextFloat() * 1.0f)
        val vy = (if (isUpperVent) -0.55f else 0.25f) - random.nextFloat() * 0.65f
        return SolarParticle(
            x = x,
            y = y,
            vx = vx,
            vy = vy,
            size = (if (burst) 0.78f else 0.56f) + random.nextFloat() * 0.34f,
            angleDeg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f,
            alpha = if (burst) 0.94f else 0.78f + random.nextFloat() * 0.18f,
            age = 0f,
            duration = if (burst) 0.52f + random.nextFloat() * 0.38f else 0.48f + random.nextFloat() * 0.40f,
            kind = SolarParticleKind.TOP_PLUME,
            seed = random.nextInt(),
        )
    }

    override fun spawnSolarParticle(random: Random, burst: Boolean, isFlame: Boolean): SolarParticle {
        val side = if (random.nextBoolean()) 1f else -1f
        return if (isFlame) {
            val x = side * (2.25f + random.nextFloat() * 0.65f)
            val y = -0.35f + random.nextFloat() * 1.05f
            val vx = side * (if (burst) 2.2f + random.nextFloat() * 1.9f else 1.2f + random.nextFloat() * 1.1f)
            val vy = -0.35f - random.nextFloat() * 0.75f
            buildSolarParticle(x, y, vx, vy, burst, isFlame = true, random = random)
        } else {
            val ang = random.nextFloat() * (2f * PI.toFloat())
            val r = 1.45f + random.nextFloat() * 2.0f
            val spd = if (burst) 2.1f + random.nextFloat() * 3.0f else 0.9f + random.nextFloat() * 1.5f
            buildSolarParticle(
                cos(ang) * r,
                sin(ang) * r,
                cos(ang) * spd,
                sin(ang) * spd - 0.75f,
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
                spawnX = side * (2.45f + random.nextFloat() * 0.55f),
                spawnY = -0.25f + random.nextFloat() * 0.85f,
                vx = side * (0.95f + random.nextFloat() * (if (burst) 1.5f else 0.85f)),
                vy = -(if (burst) 1.35f + random.nextFloat() * 1.15f else 0.70f + random.nextFloat() * 0.80f),
                burst = burst,
                random = random,
            )
        } else {
            ClassicEmitterProfile.spawnSmokePuff(random, burst, scorchMarks)
        }
    }

    override fun chargingCageNodes(shimmer: Float, flare: Float, chargingSurgeFlare: Float): List<PointF> {
        val spread = flare * 0.36f + chargingSurgeFlare * 0.32f
        val spin = Math.toRadians(6.0 * chargingSurgeFlare + sin(shimmer * 22.0 * PI) * 2.0 * chargingSurgeFlare)
        val raw = listOf(
            0.76f + spread * 0.4f to -(3.62f + spread),
            (3.94f + spread) to -(0.84f + spread * 0.25f),
            (3.58f + spread) to (0.94f + spread * 0.25f),
            0f to (3.84f + spread),
            -(3.58f + spread) to (0.94f + spread * 0.25f),
            -(3.94f + spread) to -(0.84f + spread * 0.25f),
            -(0.76f + spread * 0.4f) to -(3.62f + spread),
        )
        val c = cos(spin).toFloat()
        val s = sin(spin).toFloat()
        return raw.map { (rx, ry) ->
            PointF(rx * c - ry * s, rx * s + ry * c)
        }
    }
}
