package com.gocalsd.eyesUpLive.listeners

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Snapshot produced by [SensorGazeEstimator] and emitted by [SensorGazeListener] to drive
 * camera-free gaze parallax, pupil dilation, and presence cues in
 * [com.gocalsd.eyesUpLive.retina.EyeMotion].
 */
data class SensorGazeSample(
    val x: Float,
    val y: Float,
    val focusBias: Float = 0f,
    val attentionPulse: Float = 0f,
    val triggerBlink: Boolean = false,
    val timestampMs: Long,
)

/**
 * Describes which non-camera hardware sensors are available on the current device for
 * [SensorGazeListener].
 */
data class SensorGazeCapabilities(
    val hasRotationVector: Boolean,
    val hasGravityFallback: Boolean,
    val hasProximity: Boolean,
    val hasLight: Boolean,
) {
    val hasOrientationTracking: Boolean
        get() = hasRotationVector || hasGravityFallback

    val hasAnySensor: Boolean
        get() = hasOrientationTracking || hasProximity || hasLight

    fun summaryLabel(): String {
        val parts = buildList {
            if (hasOrientationTracking) add("motion parallax")
            if (hasProximity) add("proximity")
            if (hasLight) add("ambient light")
        }
        return when (parts.size) {
            0 -> "No motion, proximity, or light sensors detected on this device."
            1 -> "Active via ${parts[0]} sensor — private, no camera used."
            2 -> "Active via ${parts[0]} & ${parts[1]} sensors — private, no camera used."
            else -> "Active via ${parts[0]}, ${parts[1]} & ${parts[2]} sensors — private, no camera used."
        }
    }

    companion object {
        fun inspect(context: Context): SensorGazeCapabilities {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val hasRot = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null ||
                sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
            val hasGravity = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) != null ||
                sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
            val hasProx = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
            val hasLight = sm?.getDefaultSensor(Sensor.TYPE_LIGHT) != null
            return SensorGazeCapabilities(
                hasRotationVector = hasRot,
                hasGravityFallback = hasGravity,
                hasProximity = hasProx,
                hasLight = hasLight,
            )
        }
    }
}

/**
 * Pure-Kotlin multi-sensor gaze estimator that emulates eye contact and environmental presence
 * without ever accessing the camera.
 *
 * ### How It Works
 * - **3D Rotation-Matrix Eye Contact**: Stores a slowly adapting neutral screen-normal vector
 *   (`faceW`) in world space and projects it into the device's current screen coordinates via
 *   `R^T * faceW`. Tilting or turning the phone shifts the Ghost's iris in the exact opposite
 *   direction so it maintains "eye contact" with the user regardless of posture (upright,
 *   reclined, flat) with zero gimbal lock.
 * - **Gravity Fallback**: On budget hardware without a fused rotation vector, tracks relative
 *   gravity tilt against an auto-recentering baseline.
 * - **Inertial Nudge**: Small, bounded linear-acceleration counter-parallax adds 3D depth when
 *   picking up or sliding the phone.
 * - **Proximity Peek**: Bringing a hand or face near the top bezel triggers a curious upward
 *   glance, focus pulse, and rate-limited blink.
 * - **Ambient Light Pupil Dilation & Shadow Cue**: Dilates the iris in dim rooms, tightens it
 *   in bright light, and emits a gentle attention pulse when a sudden shadow crosses the screen.
 */
internal class SensorGazeEstimator {
    // World-space unit vector pointing along the user's neutral viewing direction (screen +Z at rest)
    private var hasOrientationBaseline = false
    private var faceWx = 0f
    private var faceWy = 0f
    private var faceWz = 1f
    private var lastOrientationMs = Long.MIN_VALUE

    // Gravity-only fallback baseline (screen-aligned unit gravity)
    private var hasGravityBaseline = false
    private var baseGx = 0f
    private var baseGy = 0f
    private var baseGz = 1f
    private var lastGravityMs = Long.MIN_VALUE

    // Current orientation-derived gaze (-1..1)
    private var orientationGazeX = 0f
    private var orientationGazeY = 0f

    // Bounded inertial translation nudge (-1..1)
    private var accelNudgeX = 0f
    private var accelNudgeY = 0f
    private var lastAccelMs = Long.MIN_VALUE

    // Proximity state
    private var isNear = false
    private var proximityGlanceEndMs = Long.MIN_VALUE
    private var lastProximityBlinkMs = Long.MIN_VALUE

    // Ambient light state
    private var hasLightBaseline = false
    private var baselineLux = 180f
    private var lightFocusBias = 0f
    private var lastLightMs = Long.MIN_VALUE
    private var lastShadowPulseMs = Long.MIN_VALUE

    fun reset() {
        hasOrientationBaseline = false
        faceWx = 0f
        faceWy = 0f
        faceWz = 1f
        lastOrientationMs = Long.MIN_VALUE

        hasGravityBaseline = false
        baseGx = 0f
        baseGy = 0f
        baseGz = 1f
        lastGravityMs = Long.MIN_VALUE

        orientationGazeX = 0f
        orientationGazeY = 0f
        accelNudgeX = 0f
        accelNudgeY = 0f
        lastAccelMs = Long.MIN_VALUE

        isNear = false
        proximityGlanceEndMs = Long.MIN_VALUE
        lastProximityBlinkMs = Long.MIN_VALUE

        hasLightBaseline = false
        baselineLux = 180f
        lightFocusBias = 0f
        lastLightMs = Long.MIN_VALUE
        lastShadowPulseMs = Long.MIN_VALUE
    }

    /**
     * Feeds a screen-aligned 3x3 row-major rotation matrix (`device -> world`) produced by
     * `SensorManager.getRotationMatrixFromVector` + `remapCoordinateSystem`.
     */
    fun onRotationMatrix(matrix3x3: FloatArray, nowMs: Long): SensorGazeSample {
        require(matrix3x3.size >= 9) { "Expected 3x3 rotation matrix (size >= 9)" }

        // Screen normal (+Z out of screen toward user) expressed in world coordinates = column 2 of R
        val normWx = matrix3x3[2]
        val normWy = matrix3x3[5]
        val normWz = matrix3x3[8]

        if (!hasOrientationBaseline) {
            faceWx = normWx
            faceWy = normWy
            faceWz = normWz
            hasOrientationBaseline = true
            lastOrientationMs = nowMs
            orientationGazeX = 0f
            orientationGazeY = 0f
            return buildSample(nowMs = nowMs)
        }

        val dtSec = computeDtSec(lastOrientationMs, nowMs)
        lastOrientationMs = nowMs

        // Project world-space virtual head direction into current device screen axes via R^T * faceW
        val fx = matrix3x3[0] * faceWx + matrix3x3[3] * faceWy + matrix3x3[6] * faceWz
        val fy = matrix3x3[1] * faceWx + matrix3x3[4] * faceWy + matrix3x3[7] * faceWz
        val fz = matrix3x3[2] * faceWx + matrix3x3[5] * faceWy + matrix3x3[8] * faceWz

        // +fx is screen right; +fy is screen up -> invert fy for screen-down Y coordinates.
        orientationGazeX = applyDeadzoneAndGain(fx, ORIENTATION_GAIN)
        orientationGazeY = applyDeadzoneAndGain(-fy, ORIENTATION_GAIN)

        // Smoothly adapt neutral head direction to the user's current posture so the Ghost
        // never gets permanently pinned if the user turns around or lies down.
        val recenterRate = if (fz < 0.15f) FAST_RECENTER_RATE else NEUTRAL_RECENTER_RATE
        val alpha = 1f - exp(-recenterRate * dtSec)
        faceWx += (normWx - faceWx) * alpha
        faceWy += (normWy - faceWy) * alpha
        faceWz += (normWz - faceWz) * alpha
        val mag = sqrt(faceWx * faceWx + faceWy * faceWy + faceWz * faceWz)
        if (mag > 1e-4f) {
            faceWx /= mag
            faceWy /= mag
            faceWz /= mag
        }

        decayAccelNudge(dtSec)
        return buildSample(nowMs = nowMs)
    }

    /**
     * Fallback orientation tracker using screen-aligned gravity vector (`+X` right, `+Y` up, `+Z`
     * out of screen) when a device lacks hardware rotation-vector sensors.
     */
    fun onGravity(gx: Float, gy: Float, gz: Float, nowMs: Long): SensorGazeSample {
        val mag = sqrt(gx * gx + gy * gy + gz * gz)
        if (mag < 1e-3f) return buildSample(nowMs = nowMs)
        val nx = gx / mag
        val ny = gy / mag
        val nz = gz / mag

        if (!hasGravityBaseline) {
            baseGx = nx
            baseGy = ny
            baseGz = nz
            hasGravityBaseline = true
            lastGravityMs = nowMs
            orientationGazeX = 0f
            orientationGazeY = 0f
            return buildSample(nowMs = nowMs)
        }

        val dtSec = computeDtSec(lastGravityMs, nowMs)
        lastGravityMs = nowMs

        // Tilting phone right makes gravity point +X -> user's face is toward the left (-X).
        // Tilting top of phone away reduces +Y gravity -> user's face is toward the top (-Y).
        val dx = -(nx - baseGx)
        val dy = ny - baseGy
        orientationGazeX = applyDeadzoneAndGain(dx, GRAVITY_GAIN)
        orientationGazeY = applyDeadzoneAndGain(dy, GRAVITY_GAIN)

        val alpha = 1f - exp(-NEUTRAL_RECENTER_RATE * dtSec)
        baseGx += (nx - baseGx) * alpha
        baseGy += (ny - baseGy) * alpha
        baseGz += (nz - baseGz) * alpha
        val bMag = sqrt(baseGx * baseGx + baseGy * baseGy + baseGz * baseGz)
        if (bMag > 1e-4f) {
            baseGx /= bMag
            baseGy /= bMag
            baseGz /= bMag
        }

        decayAccelNudge(dtSec)
        return buildSample(nowMs = nowMs)
    }

    /**
     * Adds a subtle, bounded inertial counter-gaze nudge when the user slides or lifts the phone.
     */
    fun onLinearAcceleration(ax: Float, ay: Float, nowMs: Long): SensorGazeSample {
        val dtSec = computeDtSec(lastAccelMs, nowMs)
        lastAccelMs = nowMs
        decayAccelNudge(dtSec)

        // Moving phone right (+ax) shifts inertial target slightly left (-X);
        // lifting phone up (+ay) shifts inertial target slightly down (+Y).
        val impulseX = (-ax * ACCEL_NUDGE_GAIN).coerceIn(-MAX_ACCEL_NUDGE, MAX_ACCEL_NUDGE)
        val impulseY = (ay * ACCEL_NUDGE_GAIN).coerceIn(-MAX_ACCEL_NUDGE, MAX_ACCEL_NUDGE)
        val blend = 1f - exp(-8.5f * dtSec)
        accelNudgeX = (accelNudgeX + (impulseX - accelNudgeX) * blend)
            .coerceIn(-MAX_ACCEL_NUDGE, MAX_ACCEL_NUDGE)
        accelNudgeY = (accelNudgeY + (impulseY - accelNudgeY) * blend)
            .coerceIn(-MAX_ACCEL_NUDGE, MAX_ACCEL_NUDGE)

        return buildSample(nowMs = nowMs)
    }

    /**
     * Handles near/far proximity transitions (e.g., waving a hand or leaning close to the top
     * bezel, or pulling the device out of a pocket).
     */
    fun onProximity(near: Boolean, nowMs: Long): SensorGazeSample {
        val transitionedToNear = near && !isNear
        val transitionedToFar = !near && isNear
        isNear = near

        var pulse = 0f
        var triggerBlink = false
        if (transitionedToNear) {
            proximityGlanceEndMs = nowMs + PROXIMITY_GLANCE_DURATION_MS
            pulse = 0.82f
            if (lastProximityBlinkMs == Long.MIN_VALUE ||
                nowMs - lastProximityBlinkMs >= PROXIMITY_BLINK_COOLDOWN_MS
            ) {
                triggerBlink = true
                lastProximityBlinkMs = nowMs
            }
        } else if (transitionedToFar) {
            proximityGlanceEndMs = Long.MIN_VALUE
            pulse = 0.42f
        }

        return buildSample(
            nowMs = nowMs,
            attentionPulse = pulse,
            triggerBlink = triggerBlink,
        )
    }

    /**
     * Updates natural pupil dilation from ambient lux and detects abrupt shadow lean-in cues.
     */
    fun onAmbientLight(lux: Float, nowMs: Long): SensorGazeSample {
        val clampedLux = lux.coerceAtLeast(0f)
        val targetBias = computeLightFocusBias(clampedLux)

        if (!hasLightBaseline) {
            hasLightBaseline = true
            baselineLux = clampedLux
            lightFocusBias = targetBias
            lastLightMs = nowMs
            return buildSample(nowMs = nowMs)
        }

        val dtSec = computeDtSec(lastLightMs, nowMs)
        lastLightMs = nowMs

        val shadowDrop = baselineLux >= SHADOW_MIN_BASELINE_LUX &&
            clampedLux <= baselineLux * SHADOW_DROP_RATIO
        var pulse = 0f
        if (shadowDrop &&
            (lastShadowPulseMs == Long.MIN_VALUE || nowMs - lastShadowPulseMs >= SHADOW_PULSE_COOLDOWN_MS)
        ) {
            pulse = 0.60f
            lastShadowPulseMs = nowMs
        }

        // Smoothly track pupil response and slowly adapt ambient lux baseline
        val pupilBlend = 1f - exp(-2.4f * dtSec)
        lightFocusBias += (targetBias - lightFocusBias) * pupilBlend

        val baseRate = if (clampedLux > baselineLux) 0.55f else 0.22f
        val baseBlend = 1f - exp(-baseRate * dtSec)
        baselineLux += (clampedLux - baselineLux) * baseBlend

        return buildSample(nowMs = nowMs, attentionPulse = pulse)
    }

    private fun buildSample(
        nowMs: Long,
        attentionPulse: Float = 0f,
        triggerBlink: Boolean = false,
    ): SensorGazeSample {
        val proximityGlancing = isNear ||
            (proximityGlanceEndMs != Long.MIN_VALUE && nowMs < proximityGlanceEndMs)

        var x = orientationGazeX + accelNudgeX
        var y = orientationGazeY + accelNudgeY

        if (proximityGlancing) {
            // Curious glance upward toward the top proximity bezel while keeping gentle horizontal awareness
            x *= 0.45f
            y = minOf(y, -0.72f)
        }

        val mag = hypot(x, y)
        if (mag > 1f) {
            x /= mag
            y /= mag
        }

        val proximityFocusBoost = if (isNear) PROXIMITY_FOCUS_BOOST else 0f
        val totalFocusBias = (lightFocusBias + proximityFocusBoost).coerceIn(-0.10f, 0.14f)

        return SensorGazeSample(
            x = x.coerceIn(-1f, 1f),
            y = y.coerceIn(-1f, 1f),
            focusBias = totalFocusBias,
            attentionPulse = attentionPulse.coerceIn(0f, 1f),
            triggerBlink = triggerBlink,
            timestampMs = nowMs,
        )
    }

    private fun decayAccelNudge(dtSec: Float) {
        val decay = exp(-ACCEL_NUDGE_DECAY_RATE * dtSec)
        accelNudgeX *= decay
        accelNudgeY *= decay
        if (abs(accelNudgeX) < 0.002f) accelNudgeX = 0f
        if (abs(accelNudgeY) < 0.002f) accelNudgeY = 0f
    }

    companion object {
        private const val ORIENTATION_DEADZONE = 0.015f
        private const val ORIENTATION_GAIN = 2.25f
        private const val GRAVITY_GAIN = 2.15f
        private const val NEUTRAL_RECENTER_RATE = 0.24f
        private const val FAST_RECENTER_RATE = 2.4f
        private const val ACCEL_NUDGE_GAIN = 0.045f
        private const val MAX_ACCEL_NUDGE = 0.24f
        private const val ACCEL_NUDGE_DECAY_RATE = 5.5f

        private const val PROXIMITY_GLANCE_DURATION_MS = 1_150L
        private const val PROXIMITY_BLINK_COOLDOWN_MS = 1_400L
        private const val PROXIMITY_FOCUS_BOOST = 0.075f

        private const val SHADOW_MIN_BASELINE_LUX = 25f
        private const val SHADOW_DROP_RATIO = 0.55f
        private const val SHADOW_PULSE_COOLDOWN_MS = 2_500L

        internal fun computeLightFocusBias(lux: Float): Float {
            // log10(1) = 0 (pitch dark) -> +0.09 (dilated)
            // log10(200) ≈ 2.3 (indoor) -> ~0.0
            // log10(10000) = 4.0 (bright sunlight) -> -0.08 (constricted)
            val logLux = log10(lux.coerceAtLeast(0f) + 1f)
            val normalized = ((logLux - 2.25f) / 1.85f).coerceIn(-1f, 1f)
            return if (normalized < 0f) {
                -normalized * 0.09f
            } else {
                -normalized * 0.08f
            }
        }

        private fun applyDeadzoneAndGain(raw: Float, gain: Float): Float {
            val magnitude = abs(raw)
            if (magnitude <= ORIENTATION_DEADZONE) return 0f
            val sign = if (raw >= 0f) 1f else -1f
            return (sign * (magnitude - ORIENTATION_DEADZONE) * gain).coerceIn(-1f, 1f)
        }

        private fun computeDtSec(previousMs: Long, nowMs: Long): Float {
            if (previousMs == Long.MIN_VALUE || nowMs <= previousMs) return 0.016f
            return ((nowMs - previousMs).coerceAtMost(250L)) / 1000f
        }
    }
}

/**
 * Privacy-first, camera-free hardware sensor listener that emulates eye-contact tracking and
 * environmental presence using fused device orientation (`TYPE_GAME_ROTATION_VECTOR` with
 * `TYPE_ROTATION_VECTOR` / `TYPE_GRAVITY` fallbacks), `TYPE_LINEAR_ACCELERATION`,
 * `TYPE_PROXIMITY`, and `TYPE_LIGHT`.
 *
 * Requires **zero runtime permissions**, never conflicts with camera apps or OS services, and
 * only registers while a Ghost surface is actively visible.
 */
internal class SensorGazeListener(
    context: Context,
    private val handler: Handler? = null,
    private val onGazeSample: (SensorGazeSample) -> Unit,
) : SensorEventListener {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gravityFallbackSensor: Sensor? = if (rotationSensor == null) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    } else {
        null
    }
    private val linearAccelSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val proximitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val lightSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private val estimator = SensorGazeEstimator()
    private val rawRotationMatrix = FloatArray(9)
    private val remappedRotationMatrix = FloatArray(9)
    private var registered = false

    fun start() {
        if (registered) return
        val sm = sensorManager ?: return
        estimator.reset()

        var anyRegistered = false
        rotationSensor?.let { sensor ->
            if (sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME, handler)) {
                anyRegistered = true
            }
        }
        gravityFallbackSensor?.let { sensor ->
            if (sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME, handler)) {
                anyRegistered = true
            }
        }
        linearAccelSensor?.let { sensor ->
            if (sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME, handler)) {
                anyRegistered = true
            }
        }
        proximitySensor?.let { sensor ->
            if (sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, handler)) {
                anyRegistered = true
            }
        }
        lightSensor?.let { sensor ->
            if (sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, handler)) {
                anyRegistered = true
            }
        }
        registered = anyRegistered
    }

    fun stop() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
        estimator.reset()
    }

    override fun onSensorChanged(event: SensorEvent) {
        val nowMs = SystemClock.uptimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                if (event.values.size < 3) return
                SensorManager.getRotationMatrixFromVector(rawRotationMatrix, event.values)
                val matrix = remapMatrixToDisplayRotation(rawRotationMatrix, remappedRotationMatrix)
                onGazeSample(estimator.onRotationMatrix(matrix, nowMs))
            }
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                if (event.values.size < 3) return
                val sx = remapScreenX(event.values[0], event.values[1])
                val sy = remapScreenY(event.values[0], event.values[1])
                onGazeSample(estimator.onGravity(sx, sy, event.values[2], nowMs))
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                if (event.values.size < 2) return
                val sx = remapScreenX(event.values[0], event.values[1])
                val sy = remapScreenY(event.values[0], event.values[1])
                onGazeSample(estimator.onLinearAcceleration(sx, sy, nowMs))
            }
            Sensor.TYPE_PROXIMITY -> {
                if (event.values.isEmpty()) return
                val maxRange = event.sensor.maximumRange.coerceAtLeast(1f)
                val nearThreshold = minOf(maxRange * 0.6f, 4.5f)
                val near = event.values[0] < nearThreshold
                onGazeSample(estimator.onProximity(near, nowMs))
            }
            Sensor.TYPE_LIGHT -> {
                if (event.values.isEmpty()) return
                onGazeSample(estimator.onAmbientLight(event.values[0], nowMs))
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun currentDisplayRotation(): Int {
        return try {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        } catch (_: Exception) {
            Surface.ROTATION_0
        }
    }

    private fun remapMatrixToDisplayRotation(src: FloatArray, dst: FloatArray): FloatArray {
        val axisX: Int
        val axisY: Int
        when (currentDisplayRotation()) {
            Surface.ROTATION_90 -> {
                axisX = SensorManager.AXIS_MINUS_Y
                axisY = SensorManager.AXIS_X
            }
            Surface.ROTATION_180 -> {
                axisX = SensorManager.AXIS_MINUS_X
                axisY = SensorManager.AXIS_MINUS_Y
            }
            Surface.ROTATION_270 -> {
                axisX = SensorManager.AXIS_Y
                axisY = SensorManager.AXIS_MINUS_X
            }
            else -> return src
        }
        return if (SensorManager.remapCoordinateSystem(src, axisX, axisY, dst)) dst else src
    }

    private fun remapScreenX(x: Float, y: Float): Float = when (currentDisplayRotation()) {
        Surface.ROTATION_90 -> -y
        Surface.ROTATION_180 -> -x
        Surface.ROTATION_270 -> y
        else -> x
    }

    private fun remapScreenY(x: Float, y: Float): Float = when (currentDisplayRotation()) {
        Surface.ROTATION_90 -> x
        Surface.ROTATION_180 -> -y
        Surface.ROTATION_270 -> -x
        else -> y
    }
}
