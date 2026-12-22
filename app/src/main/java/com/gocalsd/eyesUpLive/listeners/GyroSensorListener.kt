package com.gocalsd.eyesUpLive.listeners

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Hardware motion listener combining gyroscope angular velocity and accelerometer impulse
 * detection to wake, look around, and trigger Ghost shell shake/frost-shatter reactions.
 *
 * ### Internal Mechanics
 * - Registers `Sensor.TYPE_GYROSCOPE` and (when [onShake] is supplied) `Sensor.TYPE_ACCELEROMETER`
 *   at `SensorManager.SENSOR_DELAY_GAME`.
 * - Computes total angular speed from gyroscope axes for [onMovement], and detects sharp shakes
 *   either from high angular rotation (> [GYRO_SHAKE_THRESHOLD]) or high-pass-filtered linear
 *   acceleration spikes (> [ACCEL_SHAKE_THRESHOLD]) relative to [gravityFiltered].
 *
 * ### Inter-Class Communication
 * - Managed by [com.gocalsd.eyesUpLive.MainActivity] (`GhostEyePreview`) and
 *   [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 * - Connects to [com.gocalsd.eyesUpLive.retina.EyeMotion.onGyroscope] and
 *   [com.gocalsd.eyesUpLive.retina.EyeMotion.onShake] to drive eye flare and frost break-off.
 */
internal class GyroSensorListener(
    context: Context,
    private val handler: Handler? = null,
    private val onMovement: (angularSpeedRadPerSec: Float, timestampMs: Long) -> Unit,
    private val onShake: ((shakeIntensity: Float, timestampMs: Long) -> Unit)? = null,
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyroscope = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelerometer = if (onShake != null) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    } else {
        null
    }
    private var registeredGyro = false
    private var registeredAccel = false
    private var gravityFiltered = SensorManager.GRAVITY_EARTH

    fun start() {
        if (!registeredGyro && gyroscope != null) {
            registeredGyro = sensorManager?.registerListener(
                this,
                gyroscope,
                SensorManager.SENSOR_DELAY_GAME,
                handler
            ) == true
        }
        if (!registeredAccel && accelerometer != null) {
            gravityFiltered = SensorManager.GRAVITY_EARTH
            registeredAccel = sensorManager?.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_GAME,
                handler
            ) == true
        }
    }

    fun stop() {
        if (!registeredGyro && !registeredAccel) return
        sensorManager?.unregisterListener(this)
        registeredGyro = false
        registeredAccel = false
        gravityFiltered = SensorManager.GRAVITY_EARTH
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.values.size < 3) return
        val now = SystemClock.uptimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val wx = event.values[0]
                val wy = event.values[1]
                val wz = event.values[2]
                val speed = sqrt(wx * wx + wy * wy + wz * wz)
                onMovement(speed, now)
                val gyroShake = ((speed - GYRO_SHAKE_THRESHOLD) / GYRO_SHAKE_SPAN).coerceIn(0f, 1f)
                if (gyroShake > 0f) {
                    onShake?.invoke(gyroShake, now)
                }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val magnitude = sqrt(ax * ax + ay * ay + az * az)
                gravityFiltered = gravityFiltered * 0.85f + magnitude * 0.15f
                val linearDelta = abs(magnitude - gravityFiltered)
                val accelShake = ((linearDelta - ACCEL_SHAKE_THRESHOLD) / ACCEL_SHAKE_SPAN).coerceIn(0f, 1f)
                if (accelShake > 0f) {
                    onShake?.invoke(accelShake, now)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val GYRO_SHAKE_THRESHOLD = 2.6f
        const val GYRO_SHAKE_SPAN = 3.8f
        const val ACCEL_SHAKE_THRESHOLD = 4.2f
        const val ACCEL_SHAKE_SPAN = 9.5f
    }
}
