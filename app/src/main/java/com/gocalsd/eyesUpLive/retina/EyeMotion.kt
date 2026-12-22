package com.gocalsd.eyesUpLive.retina

import com.gocalsd.eyesUpLive.listeners.BatteryState
import com.gocalsd.eyesUpLive.listeners.DeviceThermalState
import com.gocalsd.eyesUpLive.listeners.FlashlightState
import com.gocalsd.eyesUpLive.settings.GhostShellStyle
import com.gocalsd.eyesUpLive.settings.ShellEffect
import com.gocalsd.eyesUpLive.shell.SphereShellMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Core particle and surface-effect models simulated in normalized Ghost-radius coordinates by
 * [EyeMotion] and rendered by the matching `com.gocalsd.eyesUpLive.shellEffects.*` classes
 * during foreground/background shell passes.
 */
data class RustFlake(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rotation: Float,
    val vRot: Float,
    val alpha: Float,
    val variant: Int,
)

enum class FrostParticleKind {
    MIST,
    ICE_SHARD,
}

data class FrostParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rotation: Float,
    val vRot: Float,
    val alpha: Float,
    val kind: FrostParticleKind,
    val variant: Int,
)

data class SurgeSpark(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rotation: Float,
    val vRot: Float,
    val alpha: Float,
    val isTriangle: Boolean,
)

data class SurgeArc(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val jitter: Float,
    val segments: Int,
    val alpha: Float,
    val intensity: Float,
    val seed: Int,
    val foreground: Boolean,
    val hasFork: Boolean,
    val age: Float,
    val duration: Float,
)

data class CosmicMote(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val alpha: Float,
    val twinkleOffset: Float,
    val isFourPoint: Boolean,
)

enum class FloraParticleKind {
    PETAL,
    POLLEN,
}

data class FloraParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rotation: Float,
    val vRot: Float,
    val flutterPhase: Float,
    val alpha: Float,
    val kind: FloraParticleKind,
    val variant: Int,
)

enum class ScorchZone {
    TOP_PLATE,
    BOTTOM_PLATE,
    LEFT_WING,
    RIGHT_WING,
    CORE,
}

data class ScorchMark(
    val zone: ScorchZone,
    val x: Float,
    val y: Float,
    val radius: Float,
    val rotation: Float,
    val seed: Int,
    val age: Float,
    val duration: Float,
    val emberAlpha: Float,
    val charAlpha: Float,
)

enum class SolarParticleKind {
    TOP_PLUME,
    FLAME,
    EMBER,
    SMOKE,
}

data class SolarParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val angleDeg: Float,
    val alpha: Float,
    val age: Float,
    val duration: Float,
    val kind: SolarParticleKind,
    val seed: Int,
)

/**
 * Central frame-rate-independent simulation hub driving Ghost gaze, blinks, shell flare,
 * environmental effects, and hardware-reactive animations.
 *
 * ### Internal Mechanics
 * - **Time-Clamped Stepping**: [advance] computes frame deltas capped at 100 ms so background/resume
 *   jumps never explode physics or particle pools.
 * - **Gaze, Blink & Focus**: [lookAt] converts screen coordinates into lens-radius offsets; idle
 *   wandering scans autonomously, periodic double/single blinks close the shutter (suppressed while
 *   the flashlight is active), and sustained touch/gyro attention tightens [eyeFocusScale] and
 *   [retinaStretch].
 * - **Shell Flare & Spin**: Combines touch, unlock flare ([onUnlock]), gyroscope velocity
 *   ([onGyroscope]), flashlight boost ([onFlashlightChanged]), and low-battery shutdown clamps into
 *   [flare], [shellPhase], and [backgroundSpin].
 * - **Environmental & Particle Simulation**: Advances buildup levels and bounded particle/scorch
 *   pools for `RUST`, `FROST`, `ELECTRICAL_SURGE`, `COSMIC`, `FLORA`, and `SOLAR`, responding to
 *   shake impulses ([onShake]) and device temperature ([onThermalChanged]).
 * - **Power & Thermal Interpolation**: Smoothly interpolates [BatteryState] and [DeviceThermalState]
 *   into [eyeFlicker], [glitchIntensity]/[glitchOffsetX]/[glitchOffsetY], [thermalStress], and
 *   [chargingSurgeFlare].
 *
 * ### Inter-Class Communication
 * - Receives inputs from [com.gocalsd.eyesUpLive.MainActivity] (`GhostEyePreview`) and
 *   [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService] (`GhostEngine`), plus all five
 *   `com.gocalsd.eyesUpLive.listeners.*` observers.
 * - Exposes read-only snapshot fields consumed by [GhostEye],
 *   [com.gocalsd.eyesUpLive.shell.GhostShell] implementations, and `shellEffects.*`.
 */
internal class EyeMotion(private val random: Random = Random.Default) {
    var gazeX: Float = 0f
        private set
    var gazeY: Float = 0f
        private set
    var phase: Float = 0f
        private set
    var shellPhase: Float = 0f
        private set
    var blink: Float = 0f
        private set
    var flare: Float = 0f
        private set
    var backgroundSpin: Float = 0f
        private set
    var eyeFocusScale: Float = 1f
        private set
    var eyeFlare: Float = 0f
        private set
    var retinaStretch: Float = 0f
        private set
    var rustLevel: Float = 0f
        private set
    var frostLevel: Float = 0f
        private set
    var surgeLevel: Float = 0f
        private set
    var surgeFlare: Float = 0f
        private set
    var chargingSurgeFlare: Float = 0f
        private set
    var cosmicLevel: Float = 0f
        private set
    var cosmicFlare: Float = 0f
        private set
    var floraLevel: Float = 0f
        private set
    var floraFlare: Float = 0f
        private set
    var solarLevel: Float = 0f
        private set
    var solarFlare: Float = 0f
        private set
    var reviveGlow: Float = 0f
        private set
    var batteryCharging: Boolean = false
        private set
    var batteryLevel: Float = 1f
        private set
    var lowBatterySeverity: Float = 0f
        private set
    var eyeFlicker: Float = 1f
        private set
    var glitchIntensity: Float = 0f
        private set
    var glitchOffsetX: Float = 0f
        private set
    var glitchOffsetY: Float = 0f
        private set
    var glitchSeed: Int = 0
        private set
    var thermalStress: Float = 0f
        private set
    var thermalJitterX: Float = 0f
        private set
    var thermalJitterY: Float = 0f
        private set
    var deviceTemperatureC: Float = DeviceThermalState.DEFAULT_TEMPERATURE_C
        private set
    var flashlightLevel: Float = 0f
        private set

    private val flakes = mutableListOf<RustFlake>()
    val rustParticles: List<RustFlake>
        get() = flakes

    private val frostList = mutableListOf<FrostParticle>()
    val frostParticles: List<FrostParticle>
        get() = frostList

    private val sparkList = mutableListOf<SurgeSpark>()
    val surgeSparks: List<SurgeSpark>
        get() = sparkList

    private val arcList = mutableListOf<SurgeArc>()
    val surgeArcs: List<SurgeArc>
        get() = arcList

    private val moteList = mutableListOf<CosmicMote>()
    val cosmicMotes: List<CosmicMote>
        get() = moteList

    private val floraList = mutableListOf<FloraParticle>()
    val floraParticles: List<FloraParticle>
        get() = floraList

    private val scorchList = mutableListOf<ScorchMark>()
    val scorchMarks: List<ScorchMark>
        get() = scorchList

    private val solarList = mutableListOf<SolarParticle>()
    val solarParticles: List<SolarParticle>
        get() = solarList

    private var targetX = 0f
    private var targetY = 0f
    private var lastInteraction = 0L
    private var lastFrame: Long? = null
    private var touching = false
    private var blinkTime = -random.nextLong(4_000L, 9_001L)
    private var focusTime = -random.nextLong(1_500L, 4_501L)
    private var stretchTime = -random.nextLong(2_000L, 5_501L)
    private var latestGyroLevel = 0f
    private var lastGyroTime = Long.MIN_VALUE
    private var latestShake = 0f
    private var lastShakeTime = Long.MIN_VALUE
    private var pendingUnlockTime = Long.MIN_VALUE
    private var unlockFlare = 0f
    private var unlockFlareTime = Long.MIN_VALUE
    private var peakRustBeforeShake = 0f
    private var peakFrostBeforeShake = 0f
    private var flakeSpawnCarry = 0f
    private var shardSpawnCarry = 0f
    private var mistSpawnCarry = 0f
    private var sparkSpawnCarry = 0f
    private var moteSpawnCarry = 0f
    private var floraSpawnCarry = 0f
    private var solarSpawnCarry = 0f
    private var topPlumeSpawnCarry = 0f
    private var smokeSpawnCarry = 0f
    private var nextArcDelay = 0.08f
    private var nextScorchDelay = 0.08f
    private var spinVelocity = 0f
    private var currentBatteryState = BatteryState()
    private var pendingChargingSurgeKick = false
    private var flickerTimer = 0f
    private var flickerHoldValue = 1f
    private var glitchBurstTimer = 0f
    private var nextGlitchDelay = 0.35f
    private var glitchTickTimer = 0f
    private var glitchShutterSpasm = 0f
    private var glitchGazeOffsetX = 0f
    private var glitchGazeOffsetY = 0f
    private var glitchPhaseFreeze = false
    private var glitchPhaseNudge = 0f
    private var currentThermalState = DeviceThermalState()
    private var thermalTremorTimer = 0f
    private var thermalTargetJitterX = 0f
    private var thermalTargetJitterY = 0f
    private var currentFlashlightState = FlashlightState()
    private var activeShellStyle = GhostShellStyle.CLASSIC

    fun lookAt(x: Float, y: Float, width: Float, height: Float, now: Long, isTouching: Boolean) {
        if (width <= 0f || height <= 0f) return
        val dx = (x - width / 2f) / (width / 2f)
        val dy = (y - height / 2f) / (height / 2f)
        val scale = MAX_GAZE / maxOf(1f, hypot(dx, dy))
        targetX = dx * scale
        targetY = dy * scale
        lastInteraction = now
        touching = isTouching
    }

    fun onGyroscope(angularSpeedRadPerSec: Float, now: Long) {
        val effective = (angularSpeedRadPerSec - GYRO_DEADZONE).coerceAtLeast(0f)
        val level = (effective / GYRO_FULL_SCALE).coerceIn(0f, 1f)
        if (level > 0f) {
            latestGyroLevel = maxOf(latestGyroLevel, level)
            lastGyroTime = now
        }
    }

    fun onShake(shakeIntensity: Float, now: Long) {
        val level = shakeIntensity.coerceIn(0f, 1f)
        if (level > 0.05f) {
            latestShake = maxOf(latestShake, level)
            lastShakeTime = now
        }
    }

    fun onUnlock(now: Long) {
        pendingUnlockTime = now
    }

    fun onBatteryChanged(state: BatteryState) {
        val wasLow = currentBatteryState.lowBatterySeverity > 0.1f
        val wasCharging = currentBatteryState.isCharging
        currentBatteryState = state
        batteryCharging = state.isCharging
        if (state.isCharging && (!wasCharging || wasLow)) {
            reviveGlow = maxOf(reviveGlow, if (wasLow) 0.75f else 0.35f)
        }
        if (state.isCharging && !wasCharging) {
            pendingChargingSurgeKick = true
        } else if (!state.isCharging) {
            pendingChargingSurgeKick = false
        }
        if (lastFrame == null) {
            batteryLevel = state.level.coerceIn(0f, 1f)
            lowBatterySeverity = state.lowBatterySeverity
        }
    }

    fun onThermalChanged(state: DeviceThermalState) {
        currentThermalState = state
        deviceTemperatureC = state.temperatureC
        if (lastFrame == null) {
            thermalStress = state.heatStress
        }
    }

    fun onFlashlightChanged(state: FlashlightState) {
        currentFlashlightState = state
        if (lastFrame == null) {
            flashlightLevel = state.effectiveLevel
        }
    }

    fun release(now: Long) {
        if (touching) lastInteraction = now
        touching = false
    }

    fun pause(now: Long) {
        release(now)
        latestGyroLevel = 0f
        latestShake = 0f
        lastFrame = null
    }

    fun advance(
        now: Long,
        eyeFocusEnabled: Boolean = false,
        eyeStretchEnabled: Boolean = false,
        shellEffect: ShellEffect = ShellEffect.NONE,
        shellStyle: GhostShellStyle = GhostShellStyle.CLASSIC,
    ) {
        if (activeShellStyle != shellStyle) {
            activeShellStyle = shellStyle
            if (scorchList.isNotEmpty()) scorchList.clear()
        }
        val previous = lastFrame
        lastFrame = now
        if (previous == null || now <= previous) return
        val elapsedMillis = (now - previous).coerceAtMost(100L)
        val elapsed = elapsedMillis / 1000f

        updateFlakes(elapsed)
        updateFrostParticles(elapsed)
        updateSurgeSparks(elapsed)
        updateSurgeArcs(elapsed)
        updateCosmicMotes(elapsed)
        updateFloraParticles(elapsed)
        updateScorchMarks(elapsed)
        updateSolarParticles(elapsed)

        if (pendingUnlockTime != Long.MIN_VALUE) {
            val unlockAge = now - pendingUnlockTime
            pendingUnlockTime = Long.MIN_VALUE
            if (unlockAge in 0L..UNLOCK_EXPIRE_MILLIS) {
                unlockFlare = 1f
                unlockFlareTime = now
                reviveGlow = maxOf(reviveGlow, 0.78f)
                when (shellEffect) {
                    ShellEffect.ELECTRICAL_SURGE -> surgeFlare = maxOf(surgeFlare, 0.55f)
                    ShellEffect.COSMIC -> cosmicFlare = maxOf(cosmicFlare, 0.60f)
                    ShellEffect.FLORA -> floraFlare = maxOf(floraFlare, 0.55f)
                    ShellEffect.SOLAR -> solarFlare = maxOf(solarFlare, 0.55f)
                    ShellEffect.NONE, ShellEffect.RUST, ShellEffect.FROST -> Unit
                }
            }
        }

        if (unlockFlare > 0f) {
            val unlockDecay = if (now - unlockFlareTime > UNLOCK_HOLD_MILLIS) UNLOCK_DECAY_RATE else 0.5f
            unlockFlare *= exp(-unlockDecay * elapsed)
            if (unlockFlare < 0.001f) unlockFlare = 0f
        }

        if (latestShake > 0f) {
            val shakeDecay = if (now - lastShakeTime > SHAKE_HOLD_MILLIS) SHAKE_DECAY_RATE else 0.8f
            latestShake *= exp(-shakeDecay * elapsed)
            if (latestShake < 0.001f) latestShake = 0f
        }

        if (reviveGlow > 0f) {
            reviveGlow *= exp(-REVIVE_DECAY_RATE * elapsed)
            if (reviveGlow < 0.001f) reviveGlow = 0f
        }

        updateBatteryState(elapsed)
        updateThermalState(elapsed)

        val targetFlashlight = currentFlashlightState.effectiveLevel
        val flashlightRate = if (targetFlashlight > flashlightLevel) {
            FLASHLIGHT_ATTACK_RATE
        } else {
            FLASHLIGHT_DECAY_RATE
        }
        flashlightLevel += (targetFlashlight - flashlightLevel) * (1f - exp(-flashlightRate * elapsed))
        if (flashlightLevel < 0.001f && targetFlashlight == 0f) {
            flashlightLevel = 0f
        }

        if (shellEffect == ShellEffect.RUST) {
            if (latestShake > 0.08f && rustLevel > 0f) {
                val shed = (latestShake * RUST_SHED_RATE * elapsed).coerceAtMost(rustLevel)
                rustLevel = (rustLevel - shed).coerceAtLeast(0f)
                flakeSpawnCarry += shed * FLAKES_PER_UNIT_RUST
                val spawnCount = flakeSpawnCarry.toInt()
                if (spawnCount > 0) {
                    flakeSpawnCarry -= spawnCount
                    repeat(spawnCount) { spawnRustFlake() }
                }
                if (rustLevel <= 0.04f) {
                    if (peakRustBeforeShake >= 0.25f) {
                        reviveGlow = 1f
                        peakRustBeforeShake = 0f
                    }
                    rustLevel = 0f
                }
            } else if (latestShake <= 0.08f) {
                rustLevel = (rustLevel + RUST_BUILDUP_RATE * elapsed).coerceAtMost(1f)
                peakRustBeforeShake = maxOf(peakRustBeforeShake, rustLevel)
            }
        } else {
            rustLevel = 0f
            peakRustBeforeShake = 0f
            flakeSpawnCarry = 0f
        }

        if (shellEffect == ShellEffect.FROST) {
            val maxFrost = currentThermalState.frostMaxLevel
            val selfBreakRate = currentThermalState.frostSelfBreakRate
            val buildMultiplier = currentThermalState.frostBuildMultiplier

            if (latestShake > 0.08f && frostLevel > 0f) {
                val shed = ((latestShake * FROST_SHED_RATE + selfBreakRate) * elapsed)
                    .coerceAtMost(frostLevel)
                frostLevel = (frostLevel - shed).coerceAtLeast(0f)
                shardSpawnCarry += shed * SHARDS_PER_UNIT_FROST
                val spawnCount = shardSpawnCarry.toInt()
                if (spawnCount > 0) {
                    shardSpawnCarry -= spawnCount
                    repeat(spawnCount) { spawnIceShard() }
                }
                if (frostLevel <= 0.04f) {
                    if (peakFrostBeforeShake >= 0.25f) {
                        reviveGlow = 1f
                        peakFrostBeforeShake = 0f
                    }
                    frostLevel = 0f
                }
            } else if (frostLevel > maxFrost && selfBreakRate > 0f) {
                // Device internal temperature is above average: frost fractures and breaks off on its own
                val excess = frostLevel - maxFrost
                val shed = (selfBreakRate * elapsed).coerceAtMost(excess)
                frostLevel = (frostLevel - shed).coerceAtLeast(maxFrost)
                shardSpawnCarry += shed * THERMAL_SHARDS_PER_UNIT_FROST
                val spawnCount = shardSpawnCarry.toInt()
                if (spawnCount > 0) {
                    shardSpawnCarry -= spawnCount
                    repeat(spawnCount) { spawnThermalIceShard() }
                }
                mistSpawnCarry += (2.4f + thermalStress * 4.5f) * elapsed
                if (frostLevel <= 0.02f && maxFrost <= 0.01f) {
                    frostLevel = 0f
                    peakFrostBeforeShake = 0f
                }
            } else if (latestShake <= 0.08f && buildMultiplier > 0f && frostLevel < maxFrost) {
                frostLevel = (frostLevel + FROST_BUILDUP_RATE * buildMultiplier * elapsed)
                    .coerceAtMost(maxFrost)
                peakFrostBeforeShake = maxOf(peakFrostBeforeShake, frostLevel)
            }

            if (frostLevel > 0.06f) {
                mistSpawnCarry += (1.2f + frostLevel * 5.2f) * elapsed
            }
            val mistCount = mistSpawnCarry.toInt()
            if (mistCount > 0) {
                mistSpawnCarry -= mistCount
                repeat(mistCount) { spawnFrostMist() }
            }
        } else {
            frostLevel = 0f
            peakFrostBeforeShake = 0f
            shardSpawnCarry = 0f
            mistSpawnCarry = 0f
        }

        if (shellEffect == ShellEffect.ELECTRICAL_SURGE) {
            surgeLevel += (1f - surgeLevel) * (1f - exp(-SURGE_ACTIVATE_RATE * elapsed))
            if (surgeLevel > 0.995f) surgeLevel = 1f
            if (batteryCharging && pendingChargingSurgeKick) {
                pendingChargingSurgeKick = false
                surgeFlare = maxOf(surgeFlare, 0.92f)
                chargingSurgeFlare = maxOf(chargingSurgeFlare, 0.92f)
            }
            if (latestShake > 0.08f) {
                val targetSurgeFlare = latestShake.coerceIn(0f, 1f)
                surgeFlare = maxOf(surgeFlare, targetSurgeFlare)
                sparkSpawnCarry += (16f + targetSurgeFlare * 34f) * elapsed
            } else if (surgeFlare > 0f) {
                surgeFlare *= exp(-SURGE_FLARE_DECAY_RATE * elapsed)
                if (surgeFlare < 0.002f) surgeFlare = 0f
                sparkSpawnCarry += (2.5f + surgeFlare * 16f) * elapsed
            } else {
                sparkSpawnCarry += 1.6f * elapsed
            }

            if (batteryCharging) {
                val targetChargingFlare = maxOf(
                    latestGyroLevel,
                    latestShake,
                    unlockFlare,
                    surgeFlare,
                    reviveGlow * 0.90f,
                ).coerceIn(0f, 1f)
                val chargeRate = if (targetChargingFlare > chargingSurgeFlare) {
                    CHARGING_SURGE_ATTACK_RATE
                } else {
                    CHARGING_SURGE_DECAY_RATE
                }
                chargingSurgeFlare += (targetChargingFlare - chargingSurgeFlare) * (1f - exp(-chargeRate * elapsed))
                if (chargingSurgeFlare < 0.002f && targetChargingFlare == 0f) {
                    chargingSurgeFlare = 0f
                }
                if (chargingSurgeFlare > 0.12f) {
                    sparkSpawnCarry += (6f + chargingSurgeFlare * 22f) * elapsed
                }
            } else if (chargingSurgeFlare > 0f) {
                chargingSurgeFlare *= exp(-6f * elapsed)
                if (chargingSurgeFlare < 0.002f) chargingSurgeFlare = 0f
            }

            val sparkCount = sparkSpawnCarry.toInt()
            if (sparkCount > 0) {
                sparkSpawnCarry -= sparkCount
                val burst = surgeFlare > 0.2f || latestShake > 0.08f || chargingSurgeFlare > 0.18f
                repeat(sparkCount) {
                    if (batteryCharging && chargingSurgeFlare > 0.15f) {
                        spawnChargingSurgeSpark(chargingSurgeFlare)
                    } else {
                        spawnSurgeSpark(burst)
                    }
                }
            }

            // Spawn random intermittent static arcs around the shell
            nextArcDelay -= elapsed
            var safety = 0
            while (nextArcDelay <= 0f && safety < 5) {
                safety++
                val burstIntensity = maxOf(surgeFlare, latestShake, chargingSurgeFlare).coerceIn(0f, 1f)
                spawnRandomStaticCluster(burstIntensity)
                val baseInterval = if (burstIntensity > 0.15f) {
                    0.022f + random.nextFloat() * 0.050f * (1f - burstIntensity * 0.58f)
                } else {
                    0.10f + random.nextFloat() * 0.24f
                }
                nextArcDelay += baseInterval
            }
        } else {
            surgeLevel = 0f
            surgeFlare = 0f
            chargingSurgeFlare = 0f
            pendingChargingSurgeKick = false
            sparkSpawnCarry = 0f
            nextArcDelay = 0.08f
        }

        if (shellEffect == ShellEffect.COSMIC) {
            cosmicLevel += (1f - cosmicLevel) * (1f - exp(-SURGE_ACTIVATE_RATE * elapsed))
            if (cosmicLevel > 0.995f) cosmicLevel = 1f
            if (latestShake > 0.08f) {
                val targetCosmicFlare = latestShake.coerceIn(0f, 1f)
                cosmicFlare = maxOf(cosmicFlare, targetCosmicFlare)
                moteSpawnCarry += (12f + targetCosmicFlare * 26f) * elapsed
            } else if (cosmicFlare > 0f) {
                cosmicFlare *= exp(-COSMIC_FLARE_DECAY_RATE * elapsed)
                if (cosmicFlare < 0.002f) cosmicFlare = 0f
                moteSpawnCarry += (3.8f + cosmicFlare * 14f) * elapsed
            } else {
                moteSpawnCarry += 3.5f * elapsed
            }
            val moteCount = moteSpawnCarry.toInt()
            if (moteCount > 0) {
                moteSpawnCarry -= moteCount
                val burst = cosmicFlare > 0.2f || latestShake > 0.08f
                repeat(moteCount) { spawnCosmicMote(burst) }
            }
        } else {
            cosmicLevel = 0f
            cosmicFlare = 0f
            moteSpawnCarry = 0f
        }

        if (shellEffect == ShellEffect.FLORA) {
            val growthRate = if (floraLevel < 0.14f) 0.45f else FLORA_GROWTH_RATE
            floraLevel = (floraLevel + growthRate * elapsed).coerceAtMost(1f)
            if (latestShake > 0.08f) {
                val targetFloraFlare = latestShake.coerceIn(0f, 1f)
                floraFlare = maxOf(floraFlare, targetFloraFlare)
                floraSpawnCarry += (14f + targetFloraFlare * 30f) * elapsed
            } else if (floraFlare > 0f) {
                floraFlare *= exp(-FLORA_FLARE_DECAY_RATE * elapsed)
                if (floraFlare < 0.002f) floraFlare = 0f
                floraSpawnCarry += (3.2f + floraFlare * 14f) * elapsed
            } else if (floraLevel > 0.22f) {
                floraSpawnCarry += (0.9f + floraLevel * 2.2f) * elapsed
            }
            val floraCount = floraSpawnCarry.toInt()
            if (floraCount > 0) {
                floraSpawnCarry -= floraCount
                val burst = floraFlare > 0.2f || latestShake > 0.08f
                repeat(floraCount) { spawnFloraParticle(burst) }
            }
        } else {
            floraLevel = 0f
            floraFlare = 0f
            floraSpawnCarry = 0f
        }

        if (shellEffect == ShellEffect.SOLAR) {
            solarLevel += (1f - solarLevel) * (1f - exp(-SURGE_ACTIVATE_RATE * elapsed))
            if (solarLevel > 0.995f) solarLevel = 1f
            if (latestShake > 0.08f) {
                val targetSolarFlare = latestShake.coerceIn(0f, 1f)
                solarFlare = maxOf(solarFlare, targetSolarFlare)
                solarSpawnCarry += (18f + targetSolarFlare * 28f) * elapsed
                topPlumeSpawnCarry += (5.0f + targetSolarFlare * 7.5f) * elapsed
                smokeSpawnCarry += (10.5f + targetSolarFlare * 14f) * elapsed
                nextScorchDelay = minOf(nextScorchDelay, 0.08f)
            } else if (solarFlare > 0f) {
                solarFlare *= exp(-SOLAR_FLARE_DECAY_RATE * elapsed)
                if (solarFlare < 0.002f) solarFlare = 0f
                solarSpawnCarry += (8.0f + solarFlare * 14f) * elapsed
                topPlumeSpawnCarry += (2.4f + solarFlare * 4.5f) * elapsed
                smokeSpawnCarry += (5.5f + solarFlare * 8f) * elapsed
            } else {
                solarSpawnCarry += 7.0f * elapsed
                topPlumeSpawnCarry += 2.1f * elapsed
                smokeSpawnCarry += 4.8f * elapsed
            }
            val plumeCount = topPlumeSpawnCarry.toInt()
            if (plumeCount > 0) {
                topPlumeSpawnCarry -= plumeCount
                val burst = solarFlare > 0.2f || latestShake > 0.08f
                repeat(plumeCount) { spawnTopFlamePlume(burst) }
            }
            val smokeCount = smokeSpawnCarry.toInt()
            if (smokeCount > 0) {
                smokeSpawnCarry -= smokeCount
                val burst = solarFlare > 0.2f || latestShake > 0.08f
                repeat(smokeCount) { spawnSmokePuff(burst) }
            }
            val solarCount = solarSpawnCarry.toInt()
            if (solarCount > 0) {
                solarSpawnCarry -= solarCount
                val burst = solarFlare > 0.2f || latestShake > 0.08f
                repeat(solarCount) { spawnSolarParticle(burst) }
            }

            nextScorchDelay -= elapsed
            var safety = 0
            while (nextScorchDelay <= 0f && safety < 4) {
                safety++
                val burstIntensity = maxOf(solarFlare, latestShake).coerceIn(0f, 1f)
                spawnRandomScorchMark(burstIntensity)
                val baseInterval = if (burstIntensity > 0.16f) {
                    0.07f + random.nextFloat() * 0.11f
                } else {
                    0.26f + random.nextFloat() * 0.36f
                }
                nextScorchDelay += baseInterval
            }
        } else {
            solarLevel = 0f
            solarFlare = 0f
            solarSpawnCarry = 0f
            topPlumeSpawnCarry = 0f
            smokeSpawnCarry = 0f
            nextScorchDelay = 0.08f
            if (scorchList.isNotEmpty()) scorchList.clear()
        }

        val buildupLevel = maxOf(rustLevel, frostLevel)
        val powerScale = 1f - lowBatterySeverity * 0.45f
        val animationSpeedScale = (1f - buildupLevel * 0.78f) * powerScale
        val sluggishMillis = if (buildupLevel > 0f || lowBatterySeverity > 0f) {
            (elapsedMillis * animationSpeedScale).toLong().coerceAtLeast(1L)
        } else {
            elapsedMillis
        }
        val blinkMillis = if (buildupLevel > 0f) {
            (elapsedMillis * (1f - buildupLevel * 0.72f)).toLong().coerceAtLeast(1L)
        } else {
            elapsedMillis
        }

        if (blinkTime < 0L && flashlightLevel > 0.25f) {
            blinkTime = (blinkTime + blinkMillis).coerceAtMost(-1L)
        } else {
            blinkTime += blinkMillis
        }
        blink = when {
            blinkTime < 0L -> 0f
            blinkTime < 100L -> blinkTime / 100f
            blinkTime < 150L -> 1f
            blinkTime < 300L -> (300L - blinkTime) / 150f
            else -> {
                blinkTime = -random.nextLong(4_000L, 9_001L)
                0f
            }
        }
        if (glitchShutterSpasm > 0.01f) {
            blink = maxOf(blink, glitchShutterSpasm).coerceIn(0f, 1f)
        }
        if (eyeFocusEnabled) {
            focusTime += sluggishMillis
            when {
                focusTime < 0L -> {
                    eyeFocusScale = 1f
                    eyeFlare = 0f
                }
                focusTime < FOCUS_DURATION_MILLIS -> {
                    val t = focusTime / FOCUS_DURATION_MILLIS.toFloat()
                    eyeFocusScale = when {
                        t < 0.28f -> smoothLerp(1f, 0.80f, t / 0.28f)
                        t < 0.58f -> smoothLerp(0.80f, 1.15f, (t - 0.28f) / 0.30f)
                        t < 0.80f -> smoothLerp(1.15f, 0.94f, (t - 0.58f) / 0.22f)
                        else -> smoothLerp(0.94f, 1f, (t - 0.80f) / 0.20f)
                    }
                    eyeFlare = when {
                        t < 0.50f -> smoothLerp(0f, 0.35f, t / 0.50f)
                        t < 0.68f -> smoothLerp(0.35f, 1f, (t - 0.50f) / 0.18f)
                        else -> smoothLerp(1f, 0f, (t - 0.68f) / 0.32f)
                    }
                }
                else -> {
                    focusTime = -random.nextLong(2_500L, 6_501L)
                    eyeFocusScale = 1f
                    eyeFlare = 0f
                }
            }
        } else {
            focusTime = -random.nextLong(1_500L, 4_501L)
            val relax = exp(-8f * elapsed)
            eyeFocusScale = 1f + (eyeFocusScale - 1f) * relax
            eyeFlare *= relax
            if (eyeFlare < 0.001f) eyeFlare = 0f
            if (abs(eyeFocusScale - 1f) < 0.001f) eyeFocusScale = 1f
        }
        if (glitchIntensity > 0.18f) {
            val focusJitter = sin(glitchSeed.toDouble()).toFloat() * 0.14f * glitchIntensity
            eyeFocusScale = (eyeFocusScale + focusJitter).coerceIn(0.72f, 1.24f)
        }
        if (thermalStress > 0.10f) {
            val strainPulse = sin((phase * (10.0 + thermalStress * 12.0)) * PI).toFloat()
            val strainTighten = -0.055f * thermalStress + strainPulse * 0.028f * thermalStress
            eyeFocusScale = (eyeFocusScale + strainTighten).coerceIn(0.72f, 1.24f)
        }
        if (eyeStretchEnabled) {
            stretchTime += sluggishMillis
            when {
                stretchTime < 0L -> retinaStretch = 0f
                stretchTime < STRETCH_DURATION_MILLIS -> {
                    val t = stretchTime / STRETCH_DURATION_MILLIS.toFloat()
                    retinaStretch = when {
                        t < 0.34f -> smoothLerp(0f, 1f, t / 0.34f)
                        t < 0.54f -> smoothLerp(1f, 0.92f, (t - 0.34f) / 0.20f)
                        t < 0.68f -> smoothLerp(0.92f, 1f, (t - 0.54f) / 0.14f)
                        else -> smoothLerp(1f, 0f, (t - 0.68f) / 0.32f)
                    }
                }
                else -> {
                    stretchTime = -random.nextLong(3_500L, 8_001L)
                    retinaStretch = 0f
                }
            }
        } else {
            stretchTime = -random.nextLong(2_000L, 5_501L)
            retinaStretch *= exp(-8f * elapsed)
            if (retinaStretch < 0.001f) retinaStretch = 0f
        }

        val effectiveElapsed = if (glitchPhaseFreeze) 0f else elapsed * animationSpeedScale
        val rawPhase = phase + effectiveElapsed / 4f + glitchPhaseNudge
        val rawShellPhase = shellPhase + effectiveElapsed / 20f + glitchPhaseNudge * 0.45f
        phase = ((rawPhase % 1f) + 1f) % 1f
        shellPhase = ((rawShellPhase % 1f) + 1f) % 1f
        glitchPhaseNudge = 0f

        if (latestGyroLevel > 0f) {
            val levelDecay = if (now - lastGyroTime > GYRO_HOLD_MILLIS) GYRO_DECAY_RATE else 0.8f
            latestGyroLevel *= exp(-levelDecay * elapsed)
            if (latestGyroLevel < 0.001f) latestGyroLevel = 0f
        }

        val nonFlashlightFlare = maxOf(
            latestGyroLevel * (1f - buildupLevel * 0.65f),
            unlockFlare,
            reviveGlow * 0.85f,
            surgeFlare * 0.62f,
            chargingSurgeFlare * 0.85f,
            floraFlare * 0.35f,
            solarFlare * 0.65f,
        )
        val targetFlare = maxOf(
            nonFlashlightFlare,
            flashlightLevel * 0.92f,
        )
        val flareRate = (if (targetFlare > flare) FLARE_ATTACK_RATE else FLARE_DECAY_RATE) *
            if (reviveGlow > 0.1f || unlockFlare > 0.1f || chargingSurgeFlare > 0.1f || flashlightLevel > 0.1f) 1f else animationSpeedScale
        flare += (targetFlare - flare) * (1f - exp(-flareRate * elapsed))
        if (flare < 0.001f && targetFlare == 0f) flare = 0f

        val activity = maxOf(nonFlashlightFlare, unlockFlare, chargingSurgeFlare, latestGyroLevel * (1f - buildupLevel * 0.65f))
        val targetSpinVelocity = if (activity > SPIN_ACTIVATION_THRESHOLD) {
            val spinIntensity = ((activity - SPIN_ACTIVATION_THRESHOLD) / (1f - SPIN_ACTIVATION_THRESHOLD))
                .coerceIn(0f, 1f)
            val baseSpin = BASE_GYRO_SPIN_DEG_PER_SEC +
                (spinIntensity * spinIntensity) * MAX_EXTRA_GYRO_SPIN_DEG_PER_SEC
            baseSpin * (1f - buildupLevel * 0.78f)
        } else {
            0f
        }
        if (targetSpinVelocity > 0f) {
            val accelRate = if (targetSpinVelocity > spinVelocity) SPIN_ACCEL_RATE else SPIN_COAST_RATE
            spinVelocity += (targetSpinVelocity - spinVelocity) * (1f - exp(-accelRate * elapsed))
            backgroundSpin = (backgroundSpin + spinVelocity * elapsed) % 360f
        } else if (spinVelocity > SETTLE_SPEED_THRESHOLD) {
            spinVelocity *= exp(-SPIN_COAST_RATE * elapsed)
            backgroundSpin = (backgroundSpin + spinVelocity * elapsed) % 360f
        } else if (spinVelocity > 0f || backgroundSpin != 0f) {
            val remaining = (360f - (backgroundSpin % 360f)) % 360f
            if (remaining <= 0.5f || remaining >= 359.5f) {
                backgroundSpin = 0f
                spinVelocity = 0f
            } else {
                val settleSpeed = (remaining * 3f).coerceIn(20f, SETTLE_SPEED_THRESHOLD)
                spinVelocity += (settleSpeed - spinVelocity) * (1f - exp(-4f * elapsed))
                val step = spinVelocity * elapsed
                if (step >= remaining) {
                    backgroundSpin = 0f
                    spinVelocity = 0f
                } else {
                    backgroundSpin = (backgroundSpin + step) % 360f
                }
            }
        }

        val tracking = touching || now - lastInteraction < HOLD_MILLIS
        val destinationX = (if (tracking) targetX else 0f) + glitchGazeOffsetX
        val destinationY = (if (tracking) targetY else 0f) + glitchGazeOffsetY
        val trackingScale = (1f - buildupLevel * 0.80f) * (1f - lowBatterySeverity * 0.45f)
        val rate = if (glitchIntensity > 0.25f) {
            22f
        } else {
            (if (tracking) 9f else 3.5f) * trackingScale
        }
        val blend = 1f - exp(-rate * elapsed)
        gazeX += (destinationX - gazeX) * blend
        gazeY += (destinationY - gazeY) * blend
    }

    private fun updateThermalState(elapsed: Float) {
        deviceTemperatureC = currentThermalState.temperatureC
        val targetStress = currentThermalState.heatStress
        val stressRate = if (targetStress > thermalStress) 2.8f else 2.2f
        thermalStress += (targetStress - thermalStress) * (1f - exp(-stressRate * elapsed))
        if (abs(targetStress - thermalStress) < 0.002f) {
            thermalStress = targetStress
        }

        if (thermalStress <= 0.06f) {
            thermalJitterX *= exp(-14f * elapsed)
            thermalJitterY *= exp(-14f * elapsed)
            if (abs(thermalJitterX) < 0.0005f) thermalJitterX = 0f
            if (abs(thermalJitterY) < 0.0005f) thermalJitterY = 0f
            thermalTremorTimer = 0f
            return
        }

        val activeStress = ((thermalStress - 0.06f) / 0.94f).coerceIn(0f, 1f)
        thermalTremorTimer -= elapsed
        if (thermalTremorTimer <= 0f) {
            val amp = 0.006f + 0.026f * activeStress * activeStress
            thermalTargetJitterX = (random.nextFloat() * 2f - 1f) * amp
            thermalTargetJitterY = (random.nextFloat() * 2f - 1f) * amp
            thermalTremorTimer = 0.030f + random.nextFloat() * (0.055f - 0.025f * activeStress)
        }
        val blend = 1f - exp(-28f * elapsed)
        thermalJitterX += (thermalTargetJitterX - thermalJitterX) * blend
        thermalJitterY += (thermalTargetJitterY - thermalJitterY) * blend
    }

    private fun updateBatteryState(elapsed: Float) {
        batteryCharging = currentBatteryState.isCharging
        val targetLevel = currentBatteryState.level.coerceIn(0f, 1f)
        batteryLevel += (targetLevel - batteryLevel) * (1f - exp(-6f * elapsed))
        if (abs(targetLevel - batteryLevel) < 0.002f) {
            batteryLevel = targetLevel
        }

        val targetSeverity = currentBatteryState.lowBatterySeverity
        val severityRate = if (batteryCharging) 10f else 4.5f
        lowBatterySeverity += (targetSeverity - lowBatterySeverity) * (1f - exp(-severityRate * elapsed))
        if (abs(targetSeverity - lowBatterySeverity) < 0.002f) {
            lowBatterySeverity = targetSeverity
        }

        if (lowBatterySeverity <= 0.005f) {
            eyeFlicker += (1f - eyeFlicker) * (1f - exp(-12f * elapsed))
            if (1f - eyeFlicker < 0.002f) eyeFlicker = 1f
            glitchIntensity *= exp(-14f * elapsed)
            if (glitchIntensity < 0.002f) glitchIntensity = 0f
            glitchOffsetX *= exp(-16f * elapsed)
            glitchOffsetY *= exp(-16f * elapsed)
            glitchGazeOffsetX *= exp(-12f * elapsed)
            glitchGazeOffsetY *= exp(-12f * elapsed)
            glitchShutterSpasm *= exp(-16f * elapsed)
            if (glitchShutterSpasm < 0.002f) glitchShutterSpasm = 0f
            glitchBurstTimer = 0f
            glitchPhaseFreeze = false
            glitchPhaseNudge = 0f
            return
        }

        val severity = lowBatterySeverity.coerceIn(0f, 1f)

        // 1. Eye power flicker & momentary blackouts worsening as battery drains
        flickerTimer -= elapsed
        if (flickerTimer <= 0f) {
            val dipChance = 0.16f + 0.44f * severity
            if (random.nextFloat() < dipChance) {
                val blackoutChance = (severity - 0.25f).coerceAtLeast(0f) * 0.72f
                flickerHoldValue = if (random.nextFloat() < blackoutChance) {
                    0.02f + random.nextFloat() * 0.08f
                } else {
                    (0.16f + random.nextFloat() * 0.34f) * (1f - severity * 0.52f)
                }
                flickerTimer = 0.032f + random.nextFloat() * (0.065f + 0.125f * severity)
            } else {
                flickerHoldValue = (0.76f + random.nextFloat() * 0.24f) * (1f - severity * 0.24f)
                flickerTimer = (0.12f + random.nextFloat() * 0.46f) * (1.25f - 0.85f * severity)
            }
        }
        eyeFlicker += (flickerHoldValue - eyeFlicker) * (1f - exp(-36f * elapsed))
        eyeFlicker = eyeFlicker.coerceIn(0.02f, 1f)

        // 2. Animation glitch bursts: phase stutters/rewinds, gaze twitches, shutter spasms & tear offsets
        if (glitchBurstTimer > 0f) {
            glitchBurstTimer -= elapsed
            glitchTickTimer -= elapsed
            if (glitchTickTimer <= 0f) {
                glitchTickTimer = 0.028f + random.nextFloat() * 0.052f
                glitchSeed = random.nextInt()
                glitchIntensity = (0.30f + 0.70f * severity) * (0.65f + 0.35f * random.nextFloat())
                glitchOffsetX = (random.nextFloat() * 2f - 1f) * (0.04f + 0.11f * severity)
                glitchOffsetY = (random.nextFloat() * 2f - 1f) * (0.02f + 0.05f * severity)
                glitchGazeOffsetX = (random.nextFloat() * 2f - 1f) * (0.05f + 0.15f * severity)
                glitchGazeOffsetY = (random.nextFloat() * 2f - 1f) * (0.04f + 0.10f * severity)
                glitchShutterSpasm = if (random.nextFloat() < 0.32f + 0.38f * severity) {
                    (0.18f + random.nextFloat() * (0.42f + 0.34f * severity)).coerceAtMost(0.88f)
                } else {
                    0f
                }
                glitchPhaseFreeze = random.nextFloat() < (0.35f + 0.35f * severity)
                glitchPhaseNudge = if (!glitchPhaseFreeze && random.nextFloat() < 0.65f) {
                    (random.nextFloat() * 2f - 1f) * (0.022f + 0.048f * severity)
                } else {
                    0f
                }
                if (random.nextFloat() < 0.25f + 0.35f * severity) {
                    flickerHoldValue = 0.02f + random.nextFloat() * 0.12f
                }
            }
        } else {
            glitchPhaseFreeze = false
            glitchPhaseNudge = 0f
            glitchIntensity *= exp(-16f * elapsed)
            if (glitchIntensity < 0.002f) glitchIntensity = 0f
            glitchOffsetX *= exp(-18f * elapsed)
            glitchOffsetY *= exp(-18f * elapsed)
            glitchGazeOffsetX *= exp(-12f * elapsed)
            glitchGazeOffsetY *= exp(-12f * elapsed)
            glitchShutterSpasm *= exp(-18f * elapsed)
            if (glitchShutterSpasm < 0.002f) glitchShutterSpasm = 0f

            nextGlitchDelay -= elapsed
            if (nextGlitchDelay <= 0f) {
                glitchBurstTimer = 0.08f + random.nextFloat() * (0.16f + 0.34f * severity)
                glitchTickTimer = 0f
                val minCooldown = 1.25f * (1f - severity) + 0.10f
                val maxCooldown = 2.60f * (1f - severity) + 0.38f
                nextGlitchDelay = minCooldown + random.nextFloat() * (maxCooldown - minCooldown)
            }
        }
    }

    private fun spawnRustFlake() {
        if (flakes.size >= MAX_FLAKES) {
            flakes.removeAt(0)
        }
        val spawnX = (random.nextFloat() * 2f - 1f) * 2.5f
        val spawnY = (random.nextFloat() * 2f - 1f) * 2.9f
        val vx = (spawnX * 0.6f) + (random.nextFloat() * 2f - 1f) * 2.4f
        val vy = -1.8f + random.nextFloat() * 2.2f
        flakes.add(
            RustFlake(
                x = spawnX,
                y = spawnY,
                vx = vx,
                vy = vy,
                size = 0.055f + random.nextFloat() * 0.085f,
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * 320f,
                alpha = 0.85f + random.nextFloat() * 0.15f,
                variant = random.nextInt(3),
            )
        )
    }

    private fun spawnIceShard() {
        if (frostList.size >= MAX_FROST_PARTICLES) {
            frostList.removeAt(0)
        }
        val spawnX = (random.nextFloat() * 2f - 1f) * 2.7f
        val spawnY = (random.nextFloat() * 2f - 1f) * 3.1f
        val vx = (spawnX * 0.85f) + (random.nextFloat() * 2f - 1f) * 2.8f
        val vy = -2.2f + random.nextFloat() * 2.3f
        frostList.add(
            FrostParticle(
                x = spawnX,
                y = spawnY,
                vx = vx,
                vy = vy,
                size = 0.10f + random.nextFloat() * 0.14f,
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * 380f,
                alpha = 0.90f + random.nextFloat() * 0.10f,
                kind = FrostParticleKind.ICE_SHARD,
                variant = random.nextInt(3),
            )
        )
    }

    private fun spawnThermalIceShard() {
        if (frostList.size >= MAX_FROST_PARTICLES) {
            frostList.removeAt(0)
        }
        val spawnX = (random.nextFloat() * 2f - 1f) * 2.5f
        val spawnY = (random.nextFloat() * 2f - 1f) * 2.9f
        val vx = (spawnX * 0.28f) + (random.nextFloat() * 2f - 1f) * 0.9f
        val vy = -0.35f + random.nextFloat() * 1.15f
        frostList.add(
            FrostParticle(
                x = spawnX,
                y = spawnY,
                vx = vx,
                vy = vy,
                size = 0.09f + random.nextFloat() * 0.13f,
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * 210f,
                alpha = 0.85f + random.nextFloat() * 0.15f,
                kind = FrostParticleKind.ICE_SHARD,
                variant = random.nextInt(3),
            )
        )
    }

    private fun spawnFrostMist() {
        if (frostList.size >= MAX_FROST_PARTICLES) {
            val mistIdx = frostList.indexOfFirst { it.kind == FrostParticleKind.MIST }
            if (mistIdx >= 0) frostList.removeAt(mistIdx) else return
        }
        val spawnX = (random.nextFloat() * 2f - 1f) * 3.1f
        val spawnY = (random.nextFloat() * 2f - 1f) * 3.1f
        val vx = (random.nextFloat() * 2f - 1f) * 0.45f
        val vy = 0.45f + random.nextFloat() * 0.75f
        frostList.add(
            FrostParticle(
                x = spawnX,
                y = spawnY,
                vx = vx,
                vy = vy,
                size = 0.12f + random.nextFloat() * 0.18f,
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * 45f,
                alpha = 0.35f + random.nextFloat() * 0.25f,
                kind = FrostParticleKind.MIST,
                variant = random.nextInt(3),
            )
        )
    }

    private fun updateFlakes(elapsed: Float) {
        if (flakes.isEmpty()) return
        val iterator = flakes.listIterator()
        while (iterator.hasNext()) {
            val flake = iterator.next()
            val nextAlpha = flake.alpha - FLAKE_FADE_RATE * elapsed
            val nextVy = flake.vy + FLAKE_GRAVITY * elapsed
            val nextX = flake.x + flake.vx * elapsed
            val nextY = flake.y + nextVy * elapsed
            if (nextAlpha <= 0.02f || nextY > 5.8f) {
                iterator.remove()
            } else {
                iterator.set(
                    flake.copy(
                        x = nextX,
                        y = nextY,
                        vy = nextVy,
                        rotation = (flake.rotation + flake.vRot * elapsed) % 360f,
                        alpha = nextAlpha,
                    )
                )
            }
        }
    }

    private fun updateFrostParticles(elapsed: Float) {
        if (frostList.isEmpty()) return
        val iterator = frostList.listIterator()
        while (iterator.hasNext()) {
            val particle = iterator.next()
            val isShard = particle.kind == FrostParticleKind.ICE_SHARD
            val fadeRate = if (isShard) SHARD_FADE_RATE else MIST_FADE_RATE
            val gravity = if (isShard) FLAKE_GRAVITY else MIST_SINK_ACCEL
            val nextAlpha = particle.alpha - fadeRate * elapsed
            val nextVy = particle.vy + gravity * elapsed
            val nextX = particle.x + particle.vx * elapsed
            val nextY = particle.y + nextVy * elapsed
            if (nextAlpha <= 0.02f || nextY > 6.2f) {
                iterator.remove()
            } else {
                iterator.set(
                    particle.copy(
                        x = nextX,
                        y = nextY,
                        vy = nextVy,
                        rotation = (particle.rotation + particle.vRot * elapsed) % 360f,
                        alpha = nextAlpha,
                    )
                )
            }
        }
    }

    private fun spawnSurgeSpark(burst: Boolean) {
        if (sparkList.size >= MAX_SURGE_SPARKS) {
            sparkList.removeAt(0)
        }
        val angle = random.nextFloat() * (2f * PI.toFloat())
        val startRadius = 1.45f + random.nextFloat() * 1.95f
        val spawnX = cos(angle) * startRadius
        val spawnY = sin(angle) * startRadius
        val speed = if (burst) {
            3.8f + random.nextFloat() * 5.4f
        } else {
            0.8f + random.nextFloat() * 1.6f
        }
        val jitterAngle = angle + (random.nextFloat() * 2f - 1f) * 0.45f
        sparkList.add(
            SurgeSpark(
                x = spawnX,
                y = spawnY,
                vx = cos(jitterAngle) * speed,
                vy = sin(jitterAngle) * speed,
                size = if (burst) 0.065f + random.nextFloat() * 0.095f else 0.045f + random.nextFloat() * 0.055f,
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * 420f,
                alpha = if (burst) 0.90f + random.nextFloat() * 0.10f else 0.55f + random.nextFloat() * 0.30f,
                isTriangle = random.nextBoolean(),
            )
        )
    }

    private fun spawnChargingSurgeSpark(intensity: Float) {
        if (sparkList.size >= MAX_SURGE_SPARKS) {
            sparkList.removeAt(0)
        }
        val angle = random.nextFloat() * (2f * PI.toFloat())
        val startRadius = 1.25f + random.nextFloat() * 1.85f
        val spawnX = cos(angle) * startRadius
        val spawnY = sin(angle) * startRadius
        // Orbital tangential swirl combined with outward burst for a dynamo/Tesla coil discharge feel
        val tangentialAngle = angle + (PI.toFloat() * 0.36f) + (random.nextFloat() * 2f - 1f) * 0.28f
        val speed = 2.8f + intensity * 4.8f + random.nextFloat() * 2.4f
        sparkList.add(
            SurgeSpark(
                x = spawnX,
                y = spawnY,
                vx = cos(tangentialAngle) * speed,
                vy = sin(tangentialAngle) * speed,
                size = 0.06f + random.nextFloat() * 0.085f,
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * 640f,
                alpha = 0.92f + random.nextFloat() * 0.08f,
                isTriangle = true,
            )
        )
    }

    private fun updateSurgeSparks(elapsed: Float) {
        if (sparkList.isEmpty()) return
        val iterator = sparkList.listIterator()
        val drag = exp(-1.8f * elapsed)
        while (iterator.hasNext()) {
            val spark = iterator.next()
            val nextAlpha = spark.alpha - SURGE_SPARK_FADE_RATE * elapsed
            val nextVx = spark.vx * drag
            val nextVy = spark.vy * drag
            val nextX = spark.x + nextVx * elapsed
            val nextY = spark.y + nextVy * elapsed
            if (nextAlpha <= 0.02f || hypot(nextX, nextY) > 7.2f) {
                iterator.remove()
            } else {
                iterator.set(
                    spark.copy(
                        x = nextX,
                        y = nextY,
                        vx = nextVx,
                        vy = nextVy,
                        rotation = (spark.rotation + spark.vRot * elapsed) % 360f,
                        alpha = nextAlpha,
                    )
                )
            }
        }
    }

    private fun spawnRandomStaticCluster(burstIntensity: Float) {
        val isSpiking = burstIntensity > 0.14f
        val clusterSize = when {
            isSpiking -> 1 + random.nextInt(3)
            random.nextFloat() < 0.35f -> 2
            else -> 1
        }
        val quadrantX = if (random.nextBoolean()) 1f else -1f
        val quadrantY = if (random.nextBoolean()) 1f else -1f

        repeat(clusterSize) { idx ->
            if (arcList.size >= MAX_SURGE_ARCS) {
                arcList.removeAt(0)
            }
            val roll = random.nextFloat()
            val arc = when {
                // High shake bursts skew heavily toward dramatic outward electrical spikes
                isSpiking && roll < 0.58f -> createOutwardSpikeArc(quadrantX, quadrantY, burstIntensity)
                // Type A: Geometric static filament bridging a hollow bay gap (core <-> plate/wing)
                roll < 0.44f -> createBayBridgeArc(quadrantX, quadrantY, burstIntensity)
                // Type B: Static crawling & jumping along a plate or wing edge
                roll < 0.78f -> createShellEdgeArc(quadrantX, quadrantY, burstIntensity)
                // Type C: Ambient outward static whisker snapping off a tip or corner
                else -> createOutwardSpikeArc(quadrantX, quadrantY, burstIntensity)
            }
            arcList.add(arc)
            // Occasionally pop a tiny localized fleck near the arc discharge
            if (idx == 0 && random.nextFloat() < (0.35f + 0.5f * burstIntensity)) {
                spawnStaticFleckNear((arc.x1 + arc.x2) * 0.5f, (arc.y1 + arc.y2) * 0.5f, isSpiking)
            }
        }
    }

    private fun createBayBridgeArc(sx: Float, sy: Float, burst: Float): SurgeArc {
        val x1 = sx * (0.95f + random.nextFloat() * 0.75f)
        val y1 = sy * (0.70f + random.nextFloat() * 0.90f)
        val x2 = sx * (1.25f + random.nextFloat() * 1.65f)
        val y2 = sy * (1.05f + random.nextFloat() * 1.75f)
        val duration = 0.14f + random.nextFloat() * 0.18f
        return SurgeArc(
            x1 = x1,
            y1 = y1,
            x2 = x2,
            y2 = y2,
            jitter = 0.18f + 0.22f * burst + random.nextFloat() * 0.12f,
            segments = 3 + random.nextInt(2),
            alpha = 0f,
            intensity = 0.65f + 0.35f * maxOf(burst, random.nextFloat() * 0.5f),
            seed = random.nextInt(),
            foreground = random.nextFloat() < 0.45f,
            hasFork = random.nextFloat() < (0.45f + 0.35f * burst),
            age = 0f,
            duration = duration,
        )
    }

    private fun createShellEdgeArc(sx: Float, sy: Float, burst: Float): SurgeArc {
        val (x1, y1, x2, y2) = if (activeShellStyle == GhostShellStyle.SPHERE) {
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
            arrayOf(
                (cos(a1) * r1).toFloat(),
                (sin(a1) * r1).toFloat(),
                (cos(a2) * r2).toFloat(),
                (sin(a2) * r2).toFloat(),
            )
        } else {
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
            arrayOf(
                ax + (bx - ax) * t1,
                ay + (by - ay) * t1,
                ax + (bx - ax) * t2 + sx * (random.nextFloat() - 0.3f) * 0.22f,
                ay + (by - ay) * t2 + sy * (random.nextFloat() - 0.3f) * 0.22f,
            )
        }
        val duration = 0.12f + random.nextFloat() * 0.16f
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
            duration = duration,
        )
    }

    private fun createOutwardSpikeArc(sx: Float, sy: Float, burst: Float): SurgeArc {
        val (ox, oy, baseAngleDeg) = if (activeShellStyle == GhostShellStyle.SPHERE) {
            val anchorDeg = when (random.nextInt(4)) {
                0 -> if (sy < 0f) -90f + sx * 14f else 90f - sx * 14f
                1 -> atan2(sy.toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat())
                2 -> atan2((sy * 0.6f).toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat())
                else -> atan2(sy.toDouble(), (sx * 0.6f).toDouble()).toFloat() * (180f / PI.toFloat())
            }
            val anchorRad = Math.toRadians(anchorDeg.toDouble())
            Triple((cos(anchorRad) * 3.0f).toFloat(), (sin(anchorRad) * 3.0f).toFloat(), anchorDeg)
        } else {
            val anchorRoll = random.nextInt(4)
            when (anchorRoll) {
                0 -> Triple(sx * 0.38f, sy * 3.62f, if (sy < 0f) -90f + sx * 22f else 90f - sx * 22f)
                1 -> Triple(sx * 1.82f, sy * 1.96f, atan2(sy.toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat()))
                2 -> Triple(sx * 3.78f, sy * 0.30f, if (sx > 0f) sy * 14f else 180f - sy * 14f)
                else -> Triple(sx * 2.75f, sy * 1.22f, atan2((sy * 0.7f).toDouble(), sx.toDouble()).toFloat() * (180f / PI.toFloat()))
            }
        }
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

    private fun spawnStaticFleckNear(cx: Float, cy: Float, burst: Boolean) {
        if (sparkList.size >= MAX_SURGE_SPARKS) {
            sparkList.removeAt(0)
        }
        val angle = atan2(cy.toDouble(), cx.toDouble()).toFloat() + (random.nextFloat() * 2f - 1f) * 0.9f
        val speed = if (burst) 2.6f + random.nextFloat() * 3.8f else 0.6f + random.nextFloat() * 1.2f
        sparkList.add(
            SurgeSpark(
                x = cx + (random.nextFloat() * 2f - 1f) * 0.25f,
                y = cy + (random.nextFloat() * 2f - 1f) * 0.25f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                size = if (burst) 0.055f + random.nextFloat() * 0.075f else 0.032f + random.nextFloat() * 0.038f,
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * 420f,
                alpha = if (burst) 0.90f else 0.65f + random.nextFloat() * 0.25f,
                isTriangle = random.nextBoolean(),
            )
        )
    }

    private fun updateSurgeArcs(elapsed: Float) {
        if (arcList.isEmpty()) return
        val iterator = arcList.listIterator()
        while (iterator.hasNext()) {
            val arc = iterator.next()
            val nextAge = arc.age + elapsed
            if (nextAge >= arc.duration) {
                iterator.remove()
            } else {
                val p = nextAge / arc.duration
                // Crisp electrical discharge envelope: instant snap, brief mid-discharge crackle dip, fast fade
                val envelope = when {
                    p < 0.14f -> p / 0.14f
                    p < 0.38f -> 1f
                    p < 0.52f -> 0.55f + 0.45f * abs(sin((p - 0.38f) * 22f))
                    else -> ((1f - p) / 0.48f).coerceIn(0f, 1f)
                }
                iterator.set(
                    arc.copy(
                        age = nextAge,
                        alpha = envelope,
                    )
                )
            }
        }
    }

    private fun spawnCosmicMote(burst: Boolean) {
        if (moteList.size >= MAX_COSMIC_MOTES) {
            moteList.removeAt(0)
        }
        val angle = random.nextFloat() * (2f * PI.toFloat())
        val startRadius = 1.25f + random.nextFloat() * 2.25f
        val spawnX = cos(angle) * startRadius
        val spawnY = sin(angle) * startRadius
        val speed = if (burst) 1.4f + random.nextFloat() * 2.5f else 0.28f + random.nextFloat() * 0.55f
        val driftAngle = angle + (random.nextFloat() * 2f - 1f) * 0.65f
        moteList.add(
            CosmicMote(
                x = spawnX,
                y = spawnY,
                vx = cos(driftAngle) * speed,
                vy = sin(driftAngle) * speed - (if (burst) 0.15f else 0.25f),
                size = if (burst) 0.045f + random.nextFloat() * 0.075f else 0.028f + random.nextFloat() * 0.045f,
                alpha = if (burst) 0.85f + random.nextFloat() * 0.15f else 0.55f + random.nextFloat() * 0.35f,
                twinkleOffset = random.nextFloat() * 6.283f,
                isFourPoint = burst || random.nextFloat() < 0.35f,
            )
        )
    }

    private fun updateCosmicMotes(elapsed: Float) {
        if (moteList.isEmpty()) return
        val iterator = moteList.listIterator()
        val drag = exp(-1.1f * elapsed)
        while (iterator.hasNext()) {
            val mote = iterator.next()
            val nextAlpha = mote.alpha - COSMIC_MOTE_FADE_RATE * elapsed
            val nextVx = mote.vx * drag
            val nextVy = mote.vy * drag
            val nextX = mote.x + nextVx * elapsed
            val nextY = mote.y + nextVy * elapsed
            if (nextAlpha <= 0.02f || hypot(nextX, nextY) > 7.5f) {
                iterator.remove()
            } else {
                iterator.set(
                    mote.copy(
                        x = nextX,
                        y = nextY,
                        vx = nextVx,
                        vy = nextVy,
                        alpha = nextAlpha,
                        twinkleOffset = mote.twinkleOffset + elapsed * 5.2f,
                    )
                )
            }
        }
    }

    private fun spawnFloraParticle(burst: Boolean) {
        if (floraList.size >= MAX_FLORA_PARTICLES) {
            floraList.removeAt(0)
        }
        val angle = random.nextFloat() * (2f * PI.toFloat())
        val startRadius = 1.15f + random.nextFloat() * 2.35f
        val spawnX = cos(angle) * startRadius
        val spawnY = sin(angle) * startRadius
        val isPetal = if (burst) {
            random.nextFloat() < 0.72f
        } else {
            floraLevel > 0.45f && random.nextFloat() < 0.42f
        }
        val speed = if (burst) 1.5f + random.nextFloat() * 2.6f else 0.22f + random.nextFloat() * 0.48f
        val driftAngle = angle + (random.nextFloat() * 2f - 1f) * 0.75f
        floraList.add(
            FloraParticle(
                x = spawnX,
                y = spawnY,
                vx = cos(driftAngle) * speed,
                vy = sin(driftAngle) * speed + (if (isPetal) 0.28f else -0.18f),
                size = if (isPetal) {
                    (if (burst) 0.085f else 0.065f) + random.nextFloat() * 0.065f
                } else {
                    0.025f + random.nextFloat() * 0.032f
                },
                rotation = random.nextFloat() * 360f,
                vRot = (random.nextFloat() * 2f - 1f) * (if (isPetal) 190f else 60f),
                flutterPhase = random.nextFloat() * 6.283f,
                alpha = if (burst) 0.88f + random.nextFloat() * 0.12f else 0.62f + random.nextFloat() * 0.28f,
                kind = if (isPetal) FloraParticleKind.PETAL else FloraParticleKind.POLLEN,
                variant = random.nextInt(3),
            )
        )
    }

    private fun updateFloraParticles(elapsed: Float) {
        if (floraList.isEmpty()) return
        val iterator = floraList.listIterator()
        val drag = exp(-1.55f * elapsed)
        while (iterator.hasNext()) {
            val particle = iterator.next()
            val isPetal = particle.kind == FloraParticleKind.PETAL
            val fadeRate = if (isPetal) FLORA_PETAL_FADE_RATE else FLORA_POLLEN_FADE_RATE
            val nextAlpha = particle.alpha - fadeRate * elapsed
            val nextFlutter = particle.flutterPhase + elapsed * (if (isPetal) 5.4f else 3.2f)
            val breeze = sin(nextFlutter) * (if (isPetal) 0.75f else 0.25f)
            val nextVx = particle.vx * drag
            val nextVy = particle.vy * drag + (if (isPetal) FLORA_PETAL_DRIFT_GRAVITY else -0.08f) * elapsed
            val nextX = particle.x + (nextVx + breeze) * elapsed
            val nextY = particle.y + nextVy * elapsed
            if (nextAlpha <= 0.02f || nextY > 6.8f || hypot(nextX, nextY) > 7.8f) {
                iterator.remove()
            } else {
                iterator.set(
                    particle.copy(
                        x = nextX,
                        y = nextY,
                        vx = nextVx,
                        vy = nextVy,
                        rotation = (particle.rotation + particle.vRot * elapsed) % 360f,
                        flutterPhase = nextFlutter,
                        alpha = nextAlpha,
                    )
                )
            }
        }
    }

    private fun spawnRandomScorchMark(burstIntensity: Float) {
        if (scorchList.size >= MAX_SCORCH_MARKS) {
            scorchList.removeAt(0)
        }
        val zone = when (random.nextInt(9)) {
            0, 1 -> ScorchZone.TOP_PLATE
            2, 3 -> ScorchZone.BOTTOM_PLATE
            4, 5 -> ScorchZone.LEFT_WING
            6, 7 -> ScorchZone.RIGHT_WING
            else -> ScorchZone.CORE
        }
        val x: Float
        val y: Float
        if (activeShellStyle == GhostShellStyle.SPHERE) {
            when (zone) {
                ScorchZone.TOP_PLATE -> {
                    val ang = Math.toRadians((-90f + (random.nextFloat() * 2f - 1f) * 14f).toDouble())
                    val r = 1.45f + random.nextFloat() * 1.45f
                    x = (cos(ang) * r).toFloat()
                    y = (sin(ang) * r).toFloat()
                }
                ScorchZone.BOTTOM_PLATE -> {
                    val ang = Math.toRadians((90f + (random.nextFloat() * 2f - 1f) * 14f).toDouble())
                    val r = 1.45f + random.nextFloat() * 1.45f
                    x = (cos(ang) * r).toFloat()
                    y = (sin(ang) * r).toFloat()
                }
                ScorchZone.RIGHT_WING -> {
                    val base = if (random.nextBoolean()) -45f else 45f
                    val ang = Math.toRadians((base + (random.nextFloat() * 2f - 1f) * 28f).toDouble())
                    val r = 1.72f + random.nextFloat() * 1.15f
                    x = (cos(ang) * r).toFloat()
                    y = (sin(ang) * r).toFloat()
                }
                ScorchZone.LEFT_WING -> {
                    val base = if (random.nextBoolean()) 135f else 225f
                    val ang = Math.toRadians((base + (random.nextFloat() * 2f - 1f) * 28f).toDouble())
                    val r = 1.72f + random.nextFloat() * 1.15f
                    x = (cos(ang) * r).toFloat()
                    y = (sin(ang) * r).toFloat()
                }
                ScorchZone.CORE -> {
                    val ang = random.nextFloat() * 6.283f
                    val r = 1.24f + random.nextFloat() * 0.25f
                    x = cos(ang) * r
                    y = sin(ang) * r
                }
            }
        } else {
            when (zone) {
                ScorchZone.TOP_PLATE -> {
                    val u = random.nextFloat() * 2f - 1f
                    x = u * 1.15f
                    y = -(1.42f + random.nextFloat() * 1.75f * (1f - abs(u) * 0.45f))
                }
                ScorchZone.BOTTOM_PLATE -> {
                    val u = random.nextFloat() * 2f - 1f
                    x = u * 1.15f
                    y = 1.42f + random.nextFloat() * 1.75f * (1f - abs(u) * 0.45f)
                }
                ScorchZone.LEFT_WING, ScorchZone.RIGHT_WING -> {
                    val isUpper = random.nextBoolean()
                    x = 1.45f + random.nextFloat() * 1.85f
                    y = (if (isUpper) -1f else 1f) * (0.36f + random.nextFloat() * 0.95f * (1f - (x - 1.45f) / 2.6f))
                }
                ScorchZone.CORE -> {
                    val ang = random.nextFloat() * 6.283f
                    val r = 1.24f + random.nextFloat() * 0.25f
                    x = cos(ang) * r
                    y = sin(ang) * r
                }
            }
        }
        scorchList.add(
            ScorchMark(
                zone = zone,
                x = x,
                y = y,
                radius = (0.28f + random.nextFloat() * 0.34f) * (1f + 0.25f * burstIntensity),
                rotation = random.nextFloat() * 360f,
                seed = random.nextInt(),
                age = 0f,
                duration = 3.2f + random.nextFloat() * 2.8f,
                emberAlpha = 0f,
                charAlpha = 0f,
            )
        )
    }

    private fun updateScorchMarks(elapsed: Float) {
        if (scorchList.isEmpty()) return
        val iterator = scorchList.listIterator()
        while (iterator.hasNext()) {
            val mark = iterator.next()
            val nextAge = mark.age + elapsed
            if (nextAge >= mark.duration) {
                iterator.remove()
            } else {
                val p = nextAge / mark.duration
                val ember = when {
                    p < 0.14f -> p / 0.14f
                    p < 0.52f -> 1f - ((p - 0.14f) / 0.38f) * 0.65f
                    p < 0.78f -> 0.35f * (1f - (p - 0.52f) / 0.26f)
                    else -> 0f
                }
                val char = when {
                    p < 0.16f -> (p / 0.16f) * 0.90f
                    p < 0.65f -> 0.90f
                    else -> (0.90f * (1f - (p - 0.65f) / 0.35f)).coerceIn(0f, 1f)
                }
                iterator.set(
                    mark.copy(
                        age = nextAge,
                        emberAlpha = ember.coerceIn(0f, 1f),
                        charAlpha = char.coerceIn(0f, 1f),
                    )
                )
            }
        }
    }

    private fun spawnTopFlamePlume(burst: Boolean) {
        if (solarList.size >= MAX_SOLAR_PARTICLES) {
            solarList.removeAt(0)
        }
        if (activeShellStyle == GhostShellStyle.SPHERE) {
            val sphereMotion = SphereShellMotion.at(
                phase = shellPhase,
                flare = flare,
                shimmer = phase,
                chargingSurgeFlare = chargingSurgeFlare,
                buildup = maxOf(rustLevel, frostLevel),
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
            solarList.add(
                SolarParticle(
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
            )
            return
        }
        // Focus plumes off the top crown/apex like Hearthfire, with slight random lateral wander
        val signedU = random.nextFloat() * 2f - 1f
        val xSpread = signedU * abs(signedU) * 1.10f
        val topContourY = -3.15f + abs(xSpread) * 0.72f + (random.nextFloat() - 0.5f) * 0.22f
        val vx = 0.22f + xSpread * 0.14f + (random.nextFloat() * 2f - 1f) * 0.32f
        val vy = -(if (burst) 1.95f + random.nextFloat() * 1.85f else 1.05f + random.nextFloat() * 1.05f)
        val tiltDeg = 8f + xSpread * 6f + (random.nextFloat() * 2f - 1f) * 9f
        solarList.add(
            SolarParticle(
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
        )
    }

    private fun spawnSolarParticle(burst: Boolean) {
        if (solarList.size >= MAX_SOLAR_PARTICLES) {
            solarList.removeAt(0)
        }
        val isFlame = random.nextFloat() < (if (burst) 0.24f else 0.14f)
        val spawnX: Float
        val spawnY: Float
        val vx: Float
        val vy: Float
        if (activeShellStyle == GhostShellStyle.SPHERE) {
            val side = if (random.nextBoolean()) 1f else -1f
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
        } else if (isFlame) {
            // Subtle rising wispy heat streaks near upper/lower crown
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
        val flameAngleDeg = atan2(vy.toDouble(), vx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f
        solarList.add(
            SolarParticle(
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
        )
    }

    private fun spawnSmokePuff(burst: Boolean) {
        if (solarList.size >= MAX_SOLAR_PARTICLES) {
            solarList.removeAt(0)
        }
        val roll = random.nextFloat()
        val spawnX: Float
        val spawnY: Float
        val vx: Float
        val vy: Float
        when {
            activeShellStyle == GhostShellStyle.SPHERE && roll < 0.74f -> {
                val side = if (random.nextBoolean()) 1f else -1f
                spawnX = side * (2.65f + random.nextFloat() * 0.65f)
                spawnY = (random.nextFloat() * 2f - 1f) * 0.45f
                vx = side * (0.95f + random.nextFloat() * (if (burst) 1.55f else 0.85f))
                vy = -(if (burst) 1.35f + random.nextFloat() * 1.25f else 0.65f + random.nextFloat() * 0.85f)
            }
            // Mostly billowing upward from the top crown fire & shoulders
            roll < 0.68f -> {
                val u = random.nextFloat() * 2f - 1f
                spawnX = u * 1.45f
                spawnY = -3.25f + abs(u) * 0.72f - random.nextFloat() * 0.55f
                vx = 0.32f + u * 0.22f + (random.nextFloat() * 2f - 1f) * (if (burst) 0.75f else 0.35f)
                vy = -(if (burst) 1.65f + random.nextFloat() * 1.55f else 0.95f + random.nextFloat() * 0.95f)
            }
            // Curling smoke rising off active scorch marks
            roll < 0.86f && scorchList.isNotEmpty() -> {
                val mark = scorchList[random.nextInt(scorchList.size)]
                val signX = if (mark.zone == ScorchZone.LEFT_WING) -1f else 1f
                spawnX = mark.x * signX + (random.nextFloat() * 2f - 1f) * 0.25f
                spawnY = mark.y + (random.nextFloat() * 2f - 1f) * 0.20f
                vx = 0.24f + signX * 0.18f + (random.nextFloat() * 2f - 1f) * 0.28f
                vy = -(if (burst) 1.35f + random.nextFloat() * 1.15f else 0.75f + random.nextFloat() * 0.75f)
            }
            // Soft trailing smoke off the bottom tail / lower edge
            else -> {
                spawnX = (random.nextFloat() * 2f - 1f) * 0.85f
                spawnY = 3.15f + random.nextFloat() * 0.55f
                vx = 0.22f + (random.nextFloat() * 2f - 1f) * 0.42f
                vy = if (burst) 0.85f + random.nextFloat() * 0.95f else 0.35f + random.nextFloat() * 0.65f
            }
        }
        solarList.add(
            SolarParticle(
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
        )
    }

    private fun updateSolarParticles(elapsed: Float) {
        if (solarList.isEmpty()) return
        val iterator = solarList.listIterator()
        val drag = exp(-1.25f * elapsed)
        val smokeDrag = exp(-0.85f * elapsed)
        while (iterator.hasNext()) {
            val particle = iterator.next()
            val nextAge = particle.age + elapsed
            if (nextAge >= particle.duration) {
                iterator.remove()
            } else {
                val p = nextAge / particle.duration
                val isEmber = particle.kind == SolarParticleKind.EMBER
                val isPlume = particle.kind == SolarParticleKind.TOP_PLUME
                val isSmoke = particle.kind == SolarParticleKind.SMOKE
                val nextVx = if (isSmoke) {
                    particle.vx * smokeDrag + sin(nextAge * 4.2f + particle.seed) * 0.42f * elapsed
                } else {
                    particle.vx * drag + (if (isEmber) sin(nextAge * 9f + particle.seed) * 0.35f * elapsed else 0f)
                }
                val nextVy = if (isSmoke) {
                    particle.vy * smokeDrag - 0.52f * elapsed
                } else {
                    particle.vy * drag - (if (isPlume) 1.55f else if (isEmber) 1.65f else 1.35f) * elapsed
                }
                val nextX = particle.x + nextVx * elapsed
                val nextY = particle.y + nextVy * elapsed
                val baseAlpha = when {
                    isSmoke && p < 0.20f -> p / 0.20f
                    isSmoke -> 1f - (p - 0.20f) / 0.80f
                    p < 0.18f -> p / 0.18f
                    else -> 1f - (p - 0.18f) / 0.82f
                }.coerceIn(0f, 1f)
                val flicker = if (isPlume) {
                    0.72f + 0.28f * sin(nextAge * 26f + particle.seed)
                } else {
                    1f
                }
                val nextAngle = when {
                    isSmoke -> (particle.angleDeg + (if (particle.seed % 2 == 0) 24f else -24f) * elapsed) % 360f
                    isPlume -> particle.angleDeg + sin(nextAge * 14f + particle.seed) * 18f * elapsed
                    else -> atan2(nextVy.toDouble(), nextVx.toDouble()).toFloat() * (180f / PI.toFloat()) + 90f
                }
                iterator.set(
                    particle.copy(
                        x = nextX,
                        y = nextY,
                        vx = nextVx,
                        vy = nextVy,
                        angleDeg = nextAngle,
                        alpha = (baseAlpha * flicker).coerceIn(0f, 1f),
                        age = nextAge,
                    )
                )
            }
        }
    }

    private fun smoothLerp(start: Float, end: Float, fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        val ease = 0.5f - 0.5f * cos(t * PI).toFloat()
        return start + (end - start) * ease
    }

    private companion object {
        const val MAX_GAZE = 0.24f
        const val HOLD_MILLIS = 4_000L
        const val FOCUS_DURATION_MILLIS = 850L
        const val STRETCH_DURATION_MILLIS = 1_100L
        const val GYRO_DEADZONE = 0.18f
        const val GYRO_FULL_SCALE = 4.2f
        const val GYRO_HOLD_MILLIS = 120L
        const val GYRO_DECAY_RATE = 4.5f
        const val SHAKE_HOLD_MILLIS = 160L
        const val SHAKE_DECAY_RATE = 5.5f
        const val UNLOCK_HOLD_MILLIS = 320L
        const val UNLOCK_DECAY_RATE = 2.6f
        const val UNLOCK_EXPIRE_MILLIS = 1_500L
        const val RUST_BUILDUP_RATE = 1f / 25f
        const val RUST_SHED_RATE = 1.6f
        const val FROST_BUILDUP_RATE = 1f / 25f
        const val FROST_SHED_RATE = 1.65f
        const val SURGE_ACTIVATE_RATE = 6.5f
        const val SURGE_FLARE_DECAY_RATE = 1.75f
        const val CHARGING_SURGE_ATTACK_RATE = 14.0f
        const val CHARGING_SURGE_DECAY_RATE = 1.55f
        const val COSMIC_FLARE_DECAY_RATE = 1.45f
        const val FLORA_GROWTH_RATE = 1f / 15f
        const val FLORA_FLARE_DECAY_RATE = 1.35f
        const val SOLAR_FLARE_DECAY_RATE = 1.45f
        const val REVIVE_DECAY_RATE = 2.6f
        const val FLAKES_PER_UNIT_RUST = 38f
        const val SHARDS_PER_UNIT_FROST = 32f
        const val THERMAL_SHARDS_PER_UNIT_FROST = 24f
        const val MAX_FLAKES = 56
        const val MAX_FROST_PARTICLES = 64
        const val MAX_SURGE_SPARKS = 56
        const val MAX_SURGE_ARCS = 34
        const val MAX_COSMIC_MOTES = 60
        const val MAX_FLORA_PARTICLES = 64
        const val MAX_SCORCH_MARKS = 18
        const val MAX_SOLAR_PARTICLES = 84
        const val FLAKE_GRAVITY = 11.5f
        const val FLAKE_FADE_RATE = 0.95f
        const val SHARD_FADE_RATE = 0.85f
        const val SURGE_SPARK_FADE_RATE = 2.1f
        const val COSMIC_MOTE_FADE_RATE = 0.72f
        const val FLORA_PETAL_FADE_RATE = 0.56f
        const val FLORA_POLLEN_FADE_RATE = 0.68f
        const val FLORA_PETAL_DRIFT_GRAVITY = 0.95f
        const val MIST_SINK_ACCEL = 0.35f
        const val MIST_FADE_RATE = 0.42f
        const val FLARE_ATTACK_RATE = 8.5f
        const val FLARE_DECAY_RATE = 2.4f
        const val FLASHLIGHT_ATTACK_RATE = 7.5f
        const val FLASHLIGHT_DECAY_RATE = 3.2f
        const val SPIN_ACTIVATION_THRESHOLD = 0.12f
        const val BASE_GYRO_SPIN_DEG_PER_SEC = 60f
        const val MAX_EXTRA_GYRO_SPIN_DEG_PER_SEC = 1_020f
        const val SPIN_ACCEL_RATE = 3.2f
        const val SPIN_COAST_RATE = 2.4f
        const val SETTLE_SPEED_THRESHOLD = 90f
    }
}
