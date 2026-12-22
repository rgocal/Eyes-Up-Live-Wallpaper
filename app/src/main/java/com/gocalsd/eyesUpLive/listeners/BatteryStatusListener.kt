package com.gocalsd.eyesUpLive.listeners

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat

/**
 * Immutable snapshot of normalized battery charge and power state consumed by
 * [com.gocalsd.eyesUpLive.retina.EyeMotion] and the rendering pipeline.
 *
 * Produced by [BatteryStatusListener] from Android sticky battery broadcasts and translated into
 * low-battery glitch/flicker severity and charging tint overrides.
 */
data class BatteryState(
    val level: Float = 1f,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
) {
    /**
     * 0f when charging or battery is at/above [LOW_BATTERY_THRESHOLD].
     * Smoothly ramps from 0f (at 20%) to 1f (at <= 5%) as battery drains.
     */
    val lowBatterySeverity: Float
        get() = if (isCharging) {
            0f
        } else {
            ((LOW_BATTERY_THRESHOLD - level) / (LOW_BATTERY_THRESHOLD - CRITICAL_BATTERY_THRESHOLD))
                .coerceIn(0f, 1f)
        }

    companion object {
        const val LOW_BATTERY_THRESHOLD = 0.20f
        const val CRITICAL_BATTERY_THRESHOLD = 0.05f
        const val CHARGING_EYE_COLOR: Int = 0xff3df57a.toInt()

        fun fromExtras(level: Int, scale: Int, status: Int, plugged: Int = 0): BatteryState {
            val normalizedLevel = if (level >= 0 && scale > 0) {
                (level.toFloat() / scale.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
            val isFull = status == BatteryManager.BATTERY_STATUS_FULL
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                isFull ||
                (plugged != 0 && status != BatteryManager.BATTERY_STATUS_DISCHARGING)
            return BatteryState(
                level = normalizedLevel,
                isCharging = isCharging,
                isFull = isFull,
            )
        }

        fun fromIntent(intent: Intent?): BatteryState? {
            if (intent == null) return null
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            if (level < 0 && status < 0) return null
            return fromExtras(level = level, scale = scale, status = status, plugged = plugged)
        }
    }
}

/**
 * Observes Android battery level and AC/USB power connection broadcasts and emits normalized
 * [BatteryState] snapshots.
 *
 * ### Internal Mechanics
 * - Subscribes with `ContextCompat.RECEIVER_NOT_EXPORTED` to `ACTION_BATTERY_CHANGED`,
 *   `ACTION_POWER_CONNECTED`, and `ACTION_POWER_DISCONNECTED`.
 * - Reads the sticky `ACTION_BATTERY_CHANGED` broadcast immediately inside [start] (and on
 *   power plug/unplug events) so callers get an instant initial charge reading before waiting
 *   for the next system battery tick.
 *
 * ### Inter-Class Communication
 * - Managed by lifecycle visibility in both
 *   [com.gocalsd.eyesUpLive.MainActivity] (`GhostEyePreview`) and
 *   [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 * - Invokes [onBatteryChanged], which feeds
 *   [com.gocalsd.eyesUpLive.retina.EyeMotion.onBatteryChanged].
 */
internal class BatteryStatusListener(
    context: Context,
    private val onBatteryChanged: (BatteryState) -> Unit,
) {
    private val appContext = context.applicationContext
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    BatteryState.fromIntent(intent)?.let(onBatteryChanged)
                }
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED,
                -> {
                    val sticky = appContext.registerReceiver(
                        null,
                        IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                    )
                    BatteryState.fromIntent(sticky)?.let(onBatteryChanged)
                }
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        val stickyIntent = ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        registered = true
        val initial = BatteryState.fromIntent(stickyIntent)
            ?: BatteryState.fromIntent(
                appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            )
        initial?.let(onBatteryChanged)
    }

    fun stop() {
        if (!registered) return
        try {
            appContext.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was already unregistered by the system.
        } finally {
            registered = false
        }
    }
}
