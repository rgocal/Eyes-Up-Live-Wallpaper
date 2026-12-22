package com.gocalsd.eyesUpLive.listeners

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler

/**
 * Normalized state of the device's hardware camera torch/flashlight.
 *
 * [effectiveLevel] maps any active torch onto `0.58f..1f` scaled by [strengthFraction] (so even a
 * minimum flashlight brightness produces a clearly visible Ghost beam) and `0f` when off.
 */
data class FlashlightState(
    val isOn: Boolean = false,
    val strengthFraction: Float = 1f,
) {
    val effectiveLevel: Float
        get() = if (isOn) {
            (0.58f + 0.42f * strengthFraction.coerceIn(0f, 1f)).coerceIn(0f, 1f)
        } else {
            0f
        }

    companion object {
        fun fromActiveTorches(
            torchStates: Map<String, Boolean>,
            torchStrengths: Map<String, Float> = emptyMap(),
        ): FlashlightState {
            var anyOn = false
            var maxStrength = 0f
            for ((cameraId, enabled) in torchStates) {
                if (enabled) {
                    anyOn = true
                    val strength = (torchStrengths[cameraId] ?: 1f).coerceIn(0f, 1f)
                    if (strength > maxStrength) {
                        maxStrength = strength
                    }
                }
            }
            return if (anyOn) {
                FlashlightState(isOn = true, strengthFraction = if (maxStrength > 0f) maxStrength else 1f)
            } else {
                FlashlightState(isOn = false, strengthFraction = 1f)
            }
        }
    }
}

/**
 * Listens for system hardware flashlight (torch) toggles and brightness changes without opening
 * any camera capture session or requiring `CAMERA` runtime permission.
 *
 * ### Internal Mechanics
 * - Registers a `CameraManager.TorchCallback` on optional [handler], tracking per-camera enabled
 *   flags ([torchEnabledByCamera]) and API 33+ torch strength fractions ([torchStrengthByCamera])
 *   under [lock].
 * - Aggregates multi-camera devices via [FlashlightState.fromActiveTorches] and suppresses
 *   duplicate emissions in [dispatchIfChanged].
 *
 * ### Inter-Class Communication
 * - Started/stopped alongside visibility/resume lifecycle in
 *   [com.gocalsd.eyesUpLive.MainActivity] (`GhostEyePreview`) and
 *   [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 * - Feeds [com.gocalsd.eyesUpLive.retina.EyeMotion.onFlashlightChanged]; the wallpaper engine
 *   also triggers an immediate frame redraw so beam activation feels instantaneous.
 */
internal class FlashlightListener(
    context: Context,
    private val handler: Handler? = null,
    private val onFlashlightChanged: (FlashlightState) -> Unit,
) {
    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val lock = Any()
    private val torchEnabledByCamera = mutableMapOf<String, Boolean>()
    private val torchStrengthByCamera = mutableMapOf<String, Float>()
    private var registered = false
    private var lastDispatchedState: FlashlightState? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeUnavailable(cameraId: String) {
            val nextState = synchronized(lock) {
                torchEnabledByCamera[cameraId] = false
                FlashlightState.fromActiveTorches(torchEnabledByCamera, torchStrengthByCamera)
            }
            dispatchIfChanged(nextState)
        }

        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            val strength = if (enabled) queryStrengthFraction(cameraId) else null
            val nextState = synchronized(lock) {
                torchEnabledByCamera[cameraId] = enabled
                if (strength != null) {
                    torchStrengthByCamera[cameraId] = strength
                }
                FlashlightState.fromActiveTorches(torchEnabledByCamera, torchStrengthByCamera)
            }
            dispatchIfChanged(nextState)
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            val fraction = normalizeStrengthLevel(cameraId, newStrengthLevel)
            val nextState = synchronized(lock) {
                torchStrengthByCamera[cameraId] = fraction
                FlashlightState.fromActiveTorches(torchEnabledByCamera, torchStrengthByCamera)
            }
            dispatchIfChanged(nextState)
        }
    }

    fun start() {
        val manager = cameraManager ?: return
        synchronized(lock) {
            if (registered) return
            registered = true
        }
        try {
            manager.registerTorchCallback(torchCallback, handler)
        } catch (_: SecurityException) {
            synchronized(lock) { registered = false }
        } catch (_: IllegalArgumentException) {
            synchronized(lock) { registered = false }
        }
    }

    fun stop() {
        val manager = cameraManager ?: return
        synchronized(lock) {
            if (!registered) return
            registered = false
            torchEnabledByCamera.clear()
            torchStrengthByCamera.clear()
            lastDispatchedState = null
        }
        try {
            manager.unregisterTorchCallback(torchCallback)
        } catch (_: IllegalArgumentException) {
            // Callback was not registered or already unregistered.
        }
    }

    private fun queryStrengthFraction(cameraId: String): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1f
        val manager = cameraManager ?: return 1f
        return try {
            val level = manager.getTorchStrengthLevel(cameraId)
            normalizeStrengthLevel(cameraId, level)
        } catch (_: CameraAccessException) {
            1f
        } catch (_: IllegalArgumentException) {
            1f
        } catch (_: SecurityException) {
            1f
        }
    }

    private fun normalizeStrengthLevel(cameraId: String, strengthLevel: Int): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1f
        val manager = cameraManager ?: return 1f
        return try {
            val maxLevel = manager.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
            if (maxLevel <= 1) {
                1f
            } else {
                (strengthLevel.toFloat() / maxLevel.toFloat()).coerceIn(0.15f, 1f)
            }
        } catch (_: CameraAccessException) {
            1f
        } catch (_: IllegalArgumentException) {
            1f
        } catch (_: SecurityException) {
            1f
        }
    }

    private fun dispatchIfChanged(state: FlashlightState) {
        val shouldDispatch = synchronized(lock) {
            if (lastDispatchedState == state) {
                false
            } else {
                lastDispatchedState = state
                true
            }
        }
        if (shouldDispatch) {
            onFlashlightChanged(state)
        }
    }
}
