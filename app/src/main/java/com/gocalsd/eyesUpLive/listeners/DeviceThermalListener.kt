package com.gocalsd.eyesUpLive.listeners

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat

/**
 * Snapshot of the device's internal thermal state derived from
 * [BatteryManager.EXTRA_TEMPERATURE] and (on API 29+) [PowerManager.getCurrentThermalStatus].
 *
 * Drives heat-stress warnings in [com.gocalsd.eyesUpLive.retina.EyeMotion], adaptive frost
 * accumulation/melting curves in [com.gocalsd.eyesUpLive.shellEffects.FrostShellEffect], and
 * thermal overdrive scaling for [com.gocalsd.eyesUpLive.shellEffects.SolarShellEffect].
 */
data class DeviceThermalState(
    val temperatureC: Float = DEFAULT_TEMPERATURE_C,
    val thermalStatus: Int = THERMAL_STATUS_NONE,
    val hasSensorReading: Boolean = false,
) {
    /**
     * Normalized internal heat stress in `0f..1f`.
     * `0f` at or below average internal temperature ([AVERAGE_TEMP_C]) with no thermal throttling;
     * ramps smoothly up to `1f` at [CRITICAL_TEMP_C] or severe OS thermal throttling.
     */
    val heatStress: Float
        get() {
            val tempStress = ((temperatureC - AVERAGE_TEMP_C) / (CRITICAL_TEMP_C - AVERAGE_TEMP_C))
                .coerceIn(0f, 1f)
            val statusStress = statusStressFloor(thermalStatus)
            return maxOf(tempStress, statusStress).coerceIn(0f, 1f)
        }

    /**
     * Multiplier for frost buildup speed based on internal temperature.
     * - Cool devices (< [NORMAL_TEMP_C]) freeze faster (up to [MAX_COLD_BUILD_MULTIPLIER]).
     * - Warm devices approaching [AVERAGE_TEMP_C] slow down.
     * - Above-average / hot devices ([heatStress] >= [FROST_BLOCK_STRESS]) return `0f` so frost never builds up.
     */
    val frostBuildMultiplier: Float
        get() {
            val stress = heatStress
            if (stress >= FROST_BLOCK_STRESS) return 0f
            if (stress > 0f) {
                val warmthFade = 1f - (stress / FROST_BLOCK_STRESS)
                return (WARM_EDGE_BUILD_MULTIPLIER * warmthFade).coerceIn(0f, WARM_EDGE_BUILD_MULTIPLIER)
            }
            return when {
                temperatureC <= COOL_TEMP_C -> MAX_COLD_BUILD_MULTIPLIER
                temperatureC <= NORMAL_TEMP_C -> {
                    val t = (temperatureC - COOL_TEMP_C) / (NORMAL_TEMP_C - COOL_TEMP_C)
                    MAX_COLD_BUILD_MULTIPLIER + (1f - MAX_COLD_BUILD_MULTIPLIER) * t
                }
                else -> {
                    val t = ((temperatureC - NORMAL_TEMP_C) / (AVERAGE_TEMP_C - NORMAL_TEMP_C))
                        .coerceIn(0f, 1f)
                    1f + (WARM_EDGE_BUILD_MULTIPLIER - 1f) * t
                }
            }
        }

    /**
     * Maximum frost coat level the device can sustain at its current internal temperature.
     * Drops smoothly from `1f` just above average temperature to `0f` once internal heat is too high.
     */
    val frostMaxLevel: Float
        get() {
            val stress = heatStress
            if (stress <= BREAK_START_STRESS) return 1f
            if (stress >= FROST_BLOCK_STRESS) return 0f
            val t = (stress - BREAK_START_STRESS) / (FROST_BLOCK_STRESS - BREAK_START_STRESS)
            return (1f - t).coerceIn(0f, 1f)
        }

    /**
     * Spontaneous frost break-off rate (frost units per second) when internal temperature
     * exceeds average ([BREAK_START_STRESS]). Returns `0f` at cool or average temperatures.
     */
    val frostSelfBreakRate: Float
        get() {
            val stress = heatStress
            if (stress <= BREAK_START_STRESS) return 0f
            val normalized = ((stress - BREAK_START_STRESS) / (1f - BREAK_START_STRESS)).coerceIn(0f, 1f)
            return MIN_SELF_BREAK_RATE + normalized * (MAX_SELF_BREAK_RATE - MIN_SELF_BREAK_RATE)
        }

    /**
     * Emission-rate multiplier (`1.0f..2.45f`) applied to Solar Flames particles, plumes, smoke,
     * and scorch frequency as internal heat rises above average. Remains `1.0f` at cool or normal
     * temperatures.
     */
    val solarSpawnMultiplier: Float
        get() = solarSpawnMultiplierForStress(heatStress)

    /**
     * Sustained ambient `solarFlare` floor (`0f..0.78f`) driven by above-average internal device
     * temperature so Solar Flames roar taller, brighter, and hotter automatically when the device
     * heats up (while shaking can still spike to `1.0f` above this floor).
     */
    val solarThermalFlareFloor: Float
        get() = solarFlareFloorForStress(heatStress)

    companion object {
        const val THERMAL_STATUS_NONE = 0
        const val THERMAL_STATUS_LIGHT = 1
        const val THERMAL_STATUS_MODERATE = 2
        const val THERMAL_STATUS_SEVERE = 3
        const val THERMAL_STATUS_CRITICAL = 4

        /** Typical cool/cold internal battery reading where frost builds fastest. */
        const val COOL_TEMP_C = 22.0f

        /** Typical room-temperature idle phone internal temperature (~1.0x buildup). */
        const val NORMAL_TEMP_C = 31.0f

        /** Upper bound of average internal temperature before frost begins cracking off. */
        const val AVERAGE_TEMP_C = 35.5f

        /** High internal temperature where thermal stress reaches maximum. */
        const val CRITICAL_TEMP_C = 44.5f

        const val DEFAULT_TEMPERATURE_C = NORMAL_TEMP_C

        private const val MAX_COLD_BUILD_MULTIPLIER = 1.55f
        private const val WARM_EDGE_BUILD_MULTIPLIER = 0.35f
        private const val BREAK_START_STRESS = 0.05f
        private const val FROST_BLOCK_STRESS = 0.25f
        private const val MIN_SELF_BREAK_RATE = 0.055f
        private const val MAX_SELF_BREAK_RATE = 0.48f
        private const val SOLAR_BOOST_START_STRESS = 0.04f
        private const val MAX_SOLAR_SPAWN_MULTIPLIER = 2.45f
        private const val MAX_SOLAR_THERMAL_FLARE_FLOOR = 0.78f

        fun solarSpawnMultiplierForStress(stress: Float): Float {
            val clamped = stress.coerceIn(0f, 1f)
            if (clamped <= SOLAR_BOOST_START_STRESS) return 1f
            val normalized = ((clamped - SOLAR_BOOST_START_STRESS) / (1f - SOLAR_BOOST_START_STRESS))
                .coerceIn(0f, 1f)
            return 1f + normalized * (MAX_SOLAR_SPAWN_MULTIPLIER - 1f)
        }

        fun solarFlareFloorForStress(stress: Float): Float {
            val clamped = stress.coerceIn(0f, 1f)
            if (clamped <= SOLAR_BOOST_START_STRESS) return 0f
            val normalized = ((clamped - SOLAR_BOOST_START_STRESS) / (1f - SOLAR_BOOST_START_STRESS))
                .coerceIn(0f, 1f)
            return normalized * MAX_SOLAR_THERMAL_FLARE_FLOOR
        }

        fun fromRaw(
            batteryTempTenthsC: Int?,
            thermalStatus: Int = THERMAL_STATUS_NONE,
        ): DeviceThermalState {
            val validTemp = batteryTempTenthsC != null && batteryTempTenthsC in -200..1200
            val tempC = if (validTemp) batteryTempTenthsC / 10f else DEFAULT_TEMPERATURE_C
            return DeviceThermalState(
                temperatureC = tempC,
                thermalStatus = thermalStatus.coerceAtLeast(THERMAL_STATUS_NONE),
                hasSensorReading = validTemp || thermalStatus > THERMAL_STATUS_NONE,
            )
        }

        fun temperatureFromIntent(intent: Intent?): Int? {
            if (intent == null || !intent.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) return null
            val raw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            return raw.takeIf { it in -200..1200 }
        }

        private fun statusStressFloor(status: Int): Float = when {
            status <= THERMAL_STATUS_NONE -> 0f
            status == THERMAL_STATUS_LIGHT -> 0.26f
            status == THERMAL_STATUS_MODERATE -> 0.58f
            status == THERMAL_STATUS_SEVERE -> 0.85f
            else -> 1f
        }
    }
}

/**
 * Monitors device internal battery temperature and OS thermal throttling state, emitting
 * deduplicated [DeviceThermalState] snapshots.
 *
 * ### Internal Mechanics
 * - Reads [BatteryManager.EXTRA_TEMPERATURE] from `ACTION_BATTERY_CHANGED` (plus an initial
 *   sticky lookup in [start]) and combines it with `PowerManager.OnThermalStatusChangedListener`
 *   on Android 10 (API 29) and newer.
 * - Filters redundant callbacks by comparing [lastBatteryTempTenths] and [lastThermalStatus]
 *   before invoking [dispatchState].
 *
 * ### Inter-Class Communication
 * - Lifecycle-managed by [com.gocalsd.eyesUpLive.MainActivity] (`GhostEyePreview`) and
 *   [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 * - Emits updates to [com.gocalsd.eyesUpLive.retina.EyeMotion.onThermalChanged], which in turn
 *   modulates eye overheat visuals and frost crystal growth/shatter behavior.
 */
internal class DeviceThermalListener(
    context: Context,
    private val onThermalChanged: (DeviceThermalState) -> Unit,
) {
    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(PowerManager::class.java)
    private var registered = false
    private var lastBatteryTempTenths: Int? = null
    private var lastThermalStatus: Int = DeviceThermalState.THERMAL_STATUS_NONE

    private val batteryTempReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val temp = DeviceThermalState.temperatureFromIntent(intent) ?: return
            if (temp != lastBatteryTempTenths) {
                lastBatteryTempTenths = temp
                dispatchState()
            }
        }
    }

    private val thermalStatusListener: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        PowerManager.OnThermalStatusChangedListener { status ->
            if (status != lastThermalStatus) {
                lastThermalStatus = status
                dispatchState()
            }
        }
    } else {
        null
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val stickyIntent = ContextCompat.registerReceiver(
            appContext,
            batteryTempReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        lastBatteryTempTenths = DeviceThermalState.temperatureFromIntent(stickyIntent)
            ?: DeviceThermalState.temperatureFromIntent(
                appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)),
            )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            lastThermalStatus = try {
                powerManager.currentThermalStatus
            } catch (_: Exception) {
                DeviceThermalState.THERMAL_STATUS_NONE
            }
            val listener = thermalStatusListener as? PowerManager.OnThermalStatusChangedListener
            if (listener != null) {
                try {
                    powerManager.addThermalStatusListener(
                        ContextCompat.getMainExecutor(appContext),
                        listener,
                    )
                } catch (_: Exception) {
                    // Ignore if thermal service is unavailable on this device.
                }
            }
        }
        registered = true
        dispatchState()
    }

    fun stop() {
        if (!registered) return
        try {
            appContext.unregisterReceiver(batteryTempReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was already unregistered by the system.
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            val listener = thermalStatusListener as? PowerManager.OnThermalStatusChangedListener
            if (listener != null) {
                try {
                    powerManager.removeThermalStatusListener(listener)
                } catch (_: Exception) {
                    // Ignore if already removed.
                }
            }
        }
        registered = false
    }

    private fun dispatchState() {
        onThermalChanged(
            DeviceThermalState.fromRaw(
                batteryTempTenthsC = lastBatteryTempTenths,
                thermalStatus = lastThermalStatus,
            ),
        )
    }
}
