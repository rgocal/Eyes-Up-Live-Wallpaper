package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Emitter anchors and particle strategies for [com.gocalsd.eyesUpLive.shell.ClassicGhostShell]. */
internal object ClassicEmitterProfile : ShellEmitterProfile {
    override fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc {
        val onWing = random.nextBoolean()
        val (ax, ay, bx, by) = if (onWing) {
            if (random.nextBoolean()) {
                arrayOf(sx * 1.84f, sy * 1.98f, sx * 3.80f, sy * 0.39f)
            } else {
                arrayOf(sx * 1.02f, sy * 1.04f, sx * 1.84f, sy * 1.98f)
            }
        } else {
            arrayOf(sx * 0.43f, sy * 3.65f, sx * 1.84f, sy * 1.98f)
        }
        val t1 = random.nextFloat() * 0.65f
        val t2 = (t1 + 0.22f + random.nextFloat() * 0.35f).coerceAtMost(1f)
        val x1 = ax + (bx - ax) * t1
        val y1 = ay + (by - ay) * t1
        val x2 = ax + (bx - ax) * t2 + sx * (random.nextFloat() - 0.3f) * 0.22f
        val y2 = ay + (by - ay) * t2 + sy * (random.nextFloat() - 0.3f) * 0.22f
        return SurgeArc(
            x1 = x1,
            y1 = y1,
            x2 = x2,
            y2 = y2,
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
        val anchor = when (random.nextInt(4)) {
            0 -> Triple(sx * 0.38f, sy * 3.62f, if (sy < 0f) -90f + sx * 22f else 90f - sx * 22f)
            1 -> Triple(sx * 1.82f, sy * 1.96f, atan2(sy.toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat()))
            2 -> Triple(sx * 3.78f, sy * 0.30f, if (sx > 0f) sy * 14f else 180f - sy * 14f)
            else -> Triple(sx * 2.75f, sy * 1.22f, atan2((sy * 0.7f).toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat()))
        }
        return buildOutwardArc(anchor.first, anchor.second, anchor.third, burst, random)
    }

    override fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int> {
        return when (zone) {
            ScorchZone.TOP_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 1.15f, -(1.42f + random.nextFloat() * 1.75f * (1f - abs(u) * 0.45f)), 0)
            }
            ScorchZone.BOTTOM_PLATE -> {
                val u = random.nextFloat() * 2f - 1f
                Triple(u * 1.15f, 1.42f + random.nextFloat() * 1.75f * (1f - abs(u) * 0.45f), 0)
            }
            ScorchZone.LEFT_WING, ScorchZone.RIGHT_WING -> {
                val isUpper = random.nextBoolean()
                val x = 1.45f + random.nextFloat() * 1.85f
                val y = (if (isUpper) -1f else 1f) * (0.36f + random.nextFloat() * 0.95f * (1f - (x - 1.45f) / 2.6f))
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
        val signedU = random.nextFloat() * 2f - 1f
        val xSpread = signedU * abs(signedU) * 1.10f
        val topContourY = -3.15f + abs(xSpread) * 0.72f + (random.nextFloat() - 0.5f) * 0.22f
        val vx = 0.22f + xSpread * 0.14f + (random.nextFloat() * 2f - 1f) * 0.32f
        val vy = -(if (burst) 1.95f + random.nextFloat() * 1.85f else 1.05f + random.nextFloat() * 1.05f)
        val tiltDeg = 8f + xSpread * 6f + (random.nextFloat() * 2f - 1f) * 9f
        return SolarParticle(
            x = xSpread,
            y = topContourY,
            vx = vx,
            vy = vy,
            size = (if (burst) 0.85f else 0.65f) + random.nextFloat() * (if (burst) 0.45f else 0.35f),
            angleDeg = tiltDeg,
            alpha = if (burst) 0.94f else 0.78f + random.nextFloat() * 0.18f,
            age = 0f,
            duration = if (burst) 0.55f + random.nextFloat() * 0.42f else 0.52f + random.nextFloat() * 0.45f,
            kind = SolarParticleKind.TOP_PLUME,
            seed = random.nextInt(),
        )
    }

    override fun spawnSolarParticle(random: Random, burst: Boolean, isFlame: Boolean): SolarParticle {
        val spawnX: Float
        val spawnY: Float
        val vx: Float
        val vy: Float
        if (isFlame) {
            spawnX = (random.nextFloat() * 2f - 1f) * 1.25f
            spawnY = -3.10f + abs(spawnX) * 0.75f + random.nextFloat() * 0.95f
            vx = 0.25f + spawnX * 0.18f + (random.nextFloat() * 2f - 1f) * 0.45f
            vy = -(if (burst) 1.75f + random.nextFloat() * 1.85f else 1.05f + random.nextFloat() * 1.15f)
        } else {
            val angle = random.nextFloat() * (2f * PI.toFloat())
            val startRadius = 1.25f + random.nextFloat() * 2.45f
            spawnX = cos(angle) * startRadius
            spawnY = sin(angle) * startRadius - 0.25f
            val speed = if (burst) 2.0f + random.nextFloat() * 3.1f else 0.75f + random.nextFloat() * 1.45f
            val outAngle = angle + (random.nextFloat() * 2f - 1f) * 0.45f
            vx = cos(outAngle) * speed + 0.15f
            vy = sin(outAngle) * speed - 1.10f
        }
        return buildSolarParticle(spawnX, spawnY, vx, vy, burst, isFlame, random)
    }

    override fun spawnSmokePuff(random: Random, burst: Boolean, scorchMarks: List<ScorchMark>): SolarParticle {
        val roll = random.nextFloat()
        val spawnX: Float
        val spawnY: Float
        val vx: Float
        val vy: Float
        when {
            roll < 0.68f -> {
                val u = random.nextFloat() * 2f - 1f
                spawnX = u * 1.45f
                spawnY = -3.25f + abs(u) * 0.72f - random.nextFloat() * 0.55f
                vx = 0.32f + u * 0.22f + (random.nextFloat() * 2f - 1f) * (if (burst) 0.75f else 0.35f)
                vy = -(if (burst) 1.65f + random.nextFloat() * 1.55f else 0.95f + random.nextFloat() * 0.95f)
            }
            roll < 0.86f && scorchMarks.isNotEmpty() -> {
                val mark = scorchMarks[random.nextInt(scorchMarks.size)]
                val signX = if (mark.zone == ScorchZone.LEFT_WING) -1f else 1f
                spawnX = mark.x * signX + (random.nextFloat() * 2f - 1f) * 0.25f
                spawnY = mark.y + (random.nextFloat() * 2f - 1f) * 0.20f
                vx = 0.24f + signX * 0.18f + (random.nextFloat() * 2f - 1f) * 0.28f
                vy = -(if (burst) 1.35f + random.nextFloat() * 1.15f else 0.75f + random.nextFloat() * 0.75f)
            }
            else -> {
                spawnX = (random.nextFloat() * 2f - 1f) * 0.85f
                spawnY = 3.15f + random.nextFloat() * 0.55f
                vx = 0.22f + (random.nextFloat() * 2f - 1f) * 0.42f
                vy = if (burst) 0.85f + random.nextFloat() * 0.95f else 0.35f + random.nextFloat() * 0.65f
            }
        }
        return buildSmokeParticle(spawnX, spawnY, vx, vy, burst, random)
    }

    override fun chargingCageNodes(shimmer: Float, flare: Float, chargingSurgeFlare: Float): List<PointF> {
        val tipReach = 3.55f + flare * 0.45f + chargingSurgeFlare * 0.38f
        val spinRad = Math.toRadians((10.0 * chargingSurgeFlare) + sin(shimmer * 22.0 * PI) * 2.5 * chargingSurgeFlare)
        return List(4) { i ->
            val angle = -PI / 2.0 + i * (PI / 2.0) + spinRad
            PointF((tipReach * cos(angle)).toFloat(), (tipReach * sin(angle)).toFloat())
        }
    }
}
