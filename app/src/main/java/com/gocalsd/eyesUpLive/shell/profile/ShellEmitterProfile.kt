package com.gocalsd.eyesUpLive.shell.profile

import android.graphics.PointF
import com.gocalsd.eyesUpLive.retina.ScorchMark
import com.gocalsd.eyesUpLive.retina.ScorchZone
import com.gocalsd.eyesUpLive.retina.SolarParticle
import com.gocalsd.eyesUpLive.retina.SolarParticleKind
import com.gocalsd.eyesUpLive.retina.SurgeArc
import com.gocalsd.eyesUpLive.settings.GhostShellStyle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Coordinates, anchor points, and particle/arc emission strategies for a specific [GhostShellStyle].
 *
 * Decouples [com.gocalsd.eyesUpLive.retina.EyeMotion] and [com.gocalsd.eyesUpLive.shellEffects.SurgeShellEffect]
 * from hard-coded shell geometry checks so each shell maintains its own profile file under
 * `com.gocalsd.eyesUpLive.shell.profile`.
 */
internal interface ShellEmitterProfile {
    fun createShellEdgeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc

    fun createOutwardSpikeArc(sx: Float, sy: Float, burst: Float, random: Random): SurgeArc

    fun sampleScorchPosition(zone: ScorchZone, random: Random): Triple<Float, Float, Int>

    fun spawnSolarPlume(
        random: Random,
        burst: Boolean,
        shellPhase: Float,
        flare: Float,
        shimmer: Float,
        chargingSurgeFlare: Float,
        buildup: Float,
    ): SolarParticle

    fun spawnSolarParticle(random: Random, burst: Boolean, isFlame: Boolean): SolarParticle

    fun spawnSmokePuff(random: Random, burst: Boolean, scorchMarks: List<ScorchMark>): SolarParticle

    fun chargingCageNodes(
        shimmer: Float,
        flare: Float,
        chargingSurgeFlare: Float,
    ): List<PointF>
}

internal fun emitterProfileFor(style: GhostShellStyle): ShellEmitterProfile = when (style) {
    GhostShellStyle.CLASSIC -> ClassicEmitterProfile
    GhostShellStyle.SPHERE -> SphereEmitterProfile
    GhostShellStyle.HEX_BASTION -> HexBastionEmitterProfile
    GhostShellStyle.ASTROLABE -> AstrolabeEmitterProfile
    GhostShellStyle.VALKYRIE -> ValkyrieEmitterProfile
    GhostShellStyle.PRISM_MONOLITH -> PrismMonolithEmitterProfile
    GhostShellStyle.LUCENT_COWL -> LucentCowlEmitterProfile
}

internal fun buildOutwardArc(
    ox: Float,
    oy: Float,
    baseAngleDeg: Float,
    burst: Float,
    random: Random,
): SurgeArc {
    val angleRad = Math.toRadians((baseAngleDeg + (random.nextFloat() * 2f - 1f) * 34f).toDouble())
    val len = if (burst > 0.14f) {
        0.75f + burst * (1.45f + random.nextFloat() * 1.45f)
    } else {
        0.30f + random.nextFloat() * 0.55f
    }
    val duration = if (burst > 0.14f) 0.14f + random.nextFloat() * 0.18f else 0.10f + random.nextFloat() * 0.14f
    return SurgeArc(
        x1 = ox,
        y1 = oy,
        x2 = ox + (cos(angleRad) * len).toFloat(),
        y2 = oy + (sin(angleRad) * len).toFloat(),
        jitter = if (burst > 0.14f) 0.22f + 0.28f * burst else 0.11f + random.nextFloat() * 0.08f,
        segments = if (burst > 0.14f) 4 + random.nextInt(2) else 2 + random.nextInt(2),
        alpha = 0f,
        intensity = 0.75f + 0.25f * burst,
        seed = random.nextInt(),
        foreground = true,
        hasFork = burst > 0.14f || random.nextFloat() < 0.45f,
        age = 0f,
        duration = duration,
    )
}

internal fun buildSolarParticle(
    spawnX: Float,
    spawnY: Float,
    vx: Float,
    vy: Float,
    burst: Boolean,
    isFlame: Boolean,
    random: Random,
): SolarParticle {
    val flameAngleDeg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f
    return SolarParticle(
        x = spawnX,
        y = spawnY,
        vx = vx,
        vy = vy,
        size = if (isFlame) {
            (if (burst) 0.34f else 0.24f) + random.nextFloat() * 0.18f
        } else {
            0.016f + random.nextFloat() * 0.028f
        },
        angleDeg = flameAngleDeg,
        alpha = if (burst) 0.92f else 0.70f + random.nextFloat() * 0.26f,
        age = 0f,
        duration = if (isFlame) 0.45f + random.nextFloat() * 0.35f else 0.80f + random.nextFloat() * 0.65f,
        kind = if (isFlame) SolarParticleKind.FLAME else SolarParticleKind.EMBER,
        seed = random.nextInt(),
    )
}

internal fun buildSmokeParticle(
    spawnX: Float,
    spawnY: Float,
    vx: Float,
    vy: Float,
    burst: Boolean,
    random: Random,
): SolarParticle = SolarParticle(
    x = spawnX,
    y = spawnY,
    vx = vx,
    vy = vy,
    size = (if (burst) 0.72f else 0.58f) + random.nextFloat() * (if (burst) 0.55f else 0.44f),
    angleDeg = random.nextFloat() * 360f,
    alpha = if (burst) 0.92f else 0.74f + random.nextFloat() * 0.20f,
    age = 0f,
    duration = if (burst) 1.00f + random.nextFloat() * 0.45f else 0.95f + random.nextFloat() * 0.48f,
    kind = SolarParticleKind.SMOKE,
    seed = random.nextInt(),
)
