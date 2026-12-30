package com.gocalsd.eyesUpLive.wallpaper

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import androidx.annotation.RequiresApi
import com.gocalsd.eyesUpLive.settings.GhostSettings
import com.gocalsd.eyesUpLive.settings.GhostSettingsStore
import com.gocalsd.eyesUpLive.settings.GhostShellStyle
import com.gocalsd.eyesUpLive.listeners.BatteryState
import com.gocalsd.eyesUpLive.listeners.BatteryStatusListener
import com.gocalsd.eyesUpLive.listeners.DeviceThermalListener
import com.gocalsd.eyesUpLive.listeners.FlashlightListener
import com.gocalsd.eyesUpLive.listeners.GyroSensorListener
import com.gocalsd.eyesUpLive.listeners.NotificationAlertHub
import com.gocalsd.eyesUpLive.listeners.ScreenUnlockListener
import com.gocalsd.eyesUpLive.listeners.SensorGazeListener
import com.gocalsd.eyesUpLive.retina.EyeMotion
import com.gocalsd.eyesUpLive.retina.GhostEye
import com.gocalsd.eyesUpLive.shell.GhostShell
import com.gocalsd.eyesUpLive.shell.createGhostShell
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Android [WallpaperService] hosting the interactive EyesUpLive Ghost live wallpaper.
 *
 * Acts as the system-managed counterpart to [com.gocalsd.eyesUpLive.GhostEyePreview], creating an
 * independent [GhostEngine] instance per active wallpaper or system picker preview surface.
 *
 * ### Communication Overview
 * - Reads user preferences from the shared [GhostSettingsStore] singleton.
 * - Subscribes to hardware/OS state via [GyroSensorListener], [BatteryStatusListener],
 *   [DeviceThermalListener], [FlashlightListener], and [ScreenUnlockListener].
 * - Advances simulation physics in [EyeMotion] and renders the three-pass layered pipeline
 *   ([GhostShell.draw] -> [GhostEye.draw] -> [GhostShell.drawForeground]) onto a Choreographer-paced
 *   hardware-accelerated [SurfaceHolder] canvas.
 */
class GhostWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = GhostEngine()

    internal companion object {
        // 10 ms gate yields even integer-divisor VSYNC cadences across display refresh rates:
        // 60Hz -> 60 FPS, 90Hz -> 90 FPS, 120Hz -> 60 FPS (every 2nd VSYNC), 144Hz -> 72 FPS.
        const val MIN_FRAME_INTERVAL_NANOS: Long = 10_000_000L

        internal fun shouldRenderFrame(frameTimeNanos: Long, lastRenderNanos: Long): Boolean {
            if (lastRenderNanos <= 0L) return true
            val delta = frameTimeNanos - lastRenderNanos
            return delta !in 0L..<MIN_FRAME_INTERVAL_NANOS
        }
    }

    /**
     * Per-surface wallpaper engine managing Choreographer frame scheduling, hardware listeners,
     * async custom background loading, and layered Canvas rendering.
     *
     * ### Lifecycle & Pacing
     * - Starts/stops sensor and system listeners in [onVisibilityChanged] and [onSurfaceDestroyed],
     *   calling [EyeMotion.pause] when hidden so battery and sensors are conserved.
     * - Schedules frames via [Choreographer] and gates actual draws with [shouldRenderFrame] using
     *   [MIN_FRAME_INTERVAL_NANOS] (10 ms) to achieve clean integer VSYNC divisors across 60–144 Hz
     *   displays.
     * - Loads and blurs custom background bitmaps asynchronously on [backgroundExecutor] guarded by
     *   [loadGeneration] to prevent stale results from overwriting newer selections.
     * - Reports Material You wallpaper colors via [onComputeColors] from either the active custom
     *   background or the configured eye/shell palette.
     */
    private inner class GhostEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val choreographer = Choreographer.getInstance()
        private val backgroundExecutor = Executors.newSingleThreadExecutor()
        private val loadGeneration = AtomicInteger(0)
        private val settingsStore = GhostSettingsStore.get(this@GhostWallpaperService)
        private var activeShellStyle: GhostShellStyle = settingsStore.settings.value.shellStyle
        private var shell: GhostShell = createGhostShell(activeShellStyle)
        private val ghostEye = GhostEye()
        private val motion = EyeMotion()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val centerPoint = PointF()
        private val gazePoint = PointF()
        private val bgSrcRect = Rect()
        private val bgDstRect = RectF()
        private val gyroListener = GyroSensorListener(
            context = this@GhostWallpaperService,
            handler = handler,
            onMovement = { speed, now -> motion.onGyroscope(speed, now) },
            onShake = { intensity, now -> motion.onShake(intensity, now) },
        )
        private val sensorGazeListener = SensorGazeListener(
            context = this@GhostWallpaperService,
            handler = handler,
            onGazeSample = { sample -> motion.onSensorGaze(sample) },
        )
        private val batteryListener = BatteryStatusListener(
            context = this@GhostWallpaperService,
            onBatteryChanged = { state -> motion.onBatteryChanged(state) },
        )
        private val thermalListener = DeviceThermalListener(
            context = this@GhostWallpaperService,
            onThermalChanged = { state -> motion.onThermalChanged(state) },
        )
        private val flashlightListener = FlashlightListener(
            context = this@GhostWallpaperService,
            handler = handler,
            onFlashlightChanged = { state ->
                motion.onFlashlightChanged(state)
                if (visible) {
                    lastRenderedFrameNanos = 0L
                    scheduleNextFrame()
                }
            },
        )
        private val unlockListener = ScreenUnlockListener(
            context = this@GhostWallpaperService,
            onScreenUnlocked = { now ->
                if (!isPreview && settingsStore.settings.value.unlockFlareEnabled) {
                    motion.onUnlock(now)
                    if (visible) {
                        lastRenderedFrameNanos = 0L
                        scheduleNextFrame()
                    }
                }
            },
        )

        private var width = 0f
        private var height = 0f
        private var visible = false
        private var frameCallbackPosted = false
        private var lastRenderedFrameNanos = 0L
        private var sensorGazeRunning = false
        private var lastSyncedNotificationAlertsEnabled = false
        private var lastConsumedNotificationSeq = NotificationAlertHub.alertState.value.arrivalSequence

        private var atmosphereShader: RadialGradient? = null
        private var scrimShader: RadialGradient? = null

        private var backgroundBitmap: Bitmap? = null
        private var hasLoadedBackgroundKey = false
        private var cachedBgPath: String? = null
        private var cachedBgVersion: Long = 0L
        private var cachedBlurEnabled: Boolean = false
        private var cachedBlurBucket: Int = -1
        private var lastColorEyeTint: Int = settingsStore.settings.value.eyeColor

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                frameCallbackPosted = false
                if (!visible) return
                if (shouldRenderFrame(frameTimeNanos, lastRenderedFrameNanos)) {
                    lastRenderedFrameNanos = frameTimeNanos
                    drawFrame()
                }
                scheduleNextFrame()
            }
        }

        init {
            setTouchEventsEnabled(true)
            syncBackgroundIfNeeded(settingsStore.settings.value)
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            if (!isPreview) {
                unlockListener.start()
            }
        }

        private fun scheduleNextFrame() {
            if (visible && !frameCallbackPosted) {
                frameCallbackPosted = true
                choreographer.postFrameCallback(frameCallback)
            }
        }

        private fun cancelScheduledFrame() {
            if (frameCallbackPosted) {
                choreographer.removeFrameCallback(frameCallback)
                frameCallbackPosted = false
            }
        }

        @RequiresApi(Build.VERSION_CODES.O_MR1)
        override fun onComputeColors(): WallpaperColors {
            val settings = settingsStore.settings.value
            val loaded = backgroundBitmap?.takeUnless { it.isRecycled }
            if (loaded != null) {
                return WallpaperColors.fromBitmap(loaded)
            }
            if (settings.hasCustomBackground) {
                val quickSample = CustomBackgroundManager.loadPreparedBitmap(
                    path = settings.customBackgroundPath,
                    blurEnabled = false,
                    blurIntensity = 0f,
                    maxDimension = 160,
                )
                if (quickSample != null) {
                    return try {
                        WallpaperColors.fromBitmap(quickSample)
                    } finally {
                        quickSample.recycle()
                    }
                }
            }
            return WallpaperColors(
                Color.valueOf(settings.eyeColor),
                Color.valueOf(settings.shellSecondaryColor),
                Color.valueOf(0xff0a1829.toInt()),
            )
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            cancelScheduledFrame()
            if (visible) {
                lastRenderedFrameNanos = 0L
                gyroListener.start()
                batteryListener.start()
                thermalListener.start()
                flashlightListener.start()
                val settings = settingsStore.settings.value
                syncBackgroundIfNeeded(settings)
                syncSensorGaze(settings)
                syncNotificationAlerts(settings)
                scheduleNextFrame()
            } else {
                gyroListener.stop()
                batteryListener.stop()
                thermalListener.stop()
                flashlightListener.stop()
                stopSensorGaze()
                motion.pause(SystemClock.uptimeMillis())
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            this.width = width.toFloat()
            this.height = height.toFloat()
            rebuildBackdropShaders()
            lastRenderedFrameNanos = 0L
            drawFrame()
            if (visible) scheduleNextFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            cancelScheduledFrame()
            gyroListener.stop()
            batteryListener.stop()
            thermalListener.stop()
            flashlightListener.stop()
            stopSensorGaze()
            motion.pause(SystemClock.uptimeMillis())
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            cancelScheduledFrame()
            gyroListener.stop()
            batteryListener.stop()
            thermalListener.stop()
            flashlightListener.stop()
            unlockListener.stop()
            stopSensorGaze()
            loadGeneration.incrementAndGet()
            backgroundExecutor.shutdownNow()
            backgroundBitmap = null
            atmosphereShader = null
            scrimShader = null
            super.onDestroy()
        }

        private fun syncSensorGaze(settings: GhostSettings) {
            val shouldRun = visible && settings.eyeTrackingEnabled
            if (shouldRun == sensorGazeRunning) return
            sensorGazeRunning = shouldRun
            if (shouldRun) {
                sensorGazeListener.start()
            } else {
                sensorGazeListener.stop()
                motion.clearEyeTracking()
            }
        }

        private fun stopSensorGaze() {
            if (sensorGazeRunning) {
                sensorGazeRunning = false
                sensorGazeListener.stop()
            }
            motion.clearEyeTracking()
        }

        private fun syncNotificationAlerts(settings: GhostSettings) {
            if (!settings.notificationAlertsEnabled) {
                if (lastSyncedNotificationAlertsEnabled) {
                    lastSyncedNotificationAlertsEnabled = false
                    NotificationAlertHub.syncListenerState(this@GhostWallpaperService, enabled = false)
                }
                motion.clearNotifications()
                return
            }
            if (!lastSyncedNotificationAlertsEnabled) {
                lastSyncedNotificationAlertsEnabled = true
                NotificationAlertHub.syncListenerState(this@GhostWallpaperService, enabled = true)
            }
            val alertState = NotificationAlertHub.alertState.value
            motion.onNotificationState(alertState.unreadCount)
            if (alertState.arrivalSequence > lastConsumedNotificationSeq) {
                lastConsumedNotificationSeq = alertState.arrivalSequence
                motion.onNotificationArrived(alertState.lastArrivalUptimeMs)
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            val now = SystemClock.uptimeMillis()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                    motion.lookAt(event.x, event.y, width, height, now, isTouching = true)
                MotionEvent.ACTION_UP -> {
                    motion.lookAt(event.x, event.y, width, height, now, isTouching = true)
                    motion.release(now)
                }
                MotionEvent.ACTION_CANCEL -> motion.release(now)
            }
            super.onTouchEvent(event)
        }

        override fun onCommand(
            action: String?, x: Int, y: Int, z: Int, extras: Bundle?, resultRequested: Boolean,
        ): Bundle? {
            if ((action == WallpaperManager.COMMAND_TAP) || (action == WallpaperManager.COMMAND_SECONDARY_TAP)) {
                motion.lookAt(x.toFloat(), y.toFloat(), width, height, SystemClock.uptimeMillis(), isTouching = false)
            }
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        private fun rebuildBackdropShaders() {
            if (width <= 0f || height <= 0f) {
                atmosphereShader = null
                scrimShader = null
                return
            }
            val cx = width / 2f
            val cy = height / 2f
            val minDim = min(width, height)
            atmosphereShader = RadialGradient(
                cx, cy, minDim * 0.8f,
                intArrayOf(0x443bc9e8, 0x142665a5, 0x0010192a),
                null,
                Shader.TileMode.CLAMP,
            )
            scrimShader = RadialGradient(
                cx, cy, minDim * 0.55f,
                intArrayOf(0x30040a12, 0x14040a12, 0x26040a12),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }

        private fun syncBackgroundIfNeeded(settings: GhostSettings) {
            val blurBucket = (settings.backgroundBlurIntensity * 50f).roundToInt()
            if (!settings.hasCustomBackground && settings.eyeColor != lastColorEyeTint) {
                lastColorEyeTint = settings.eyeColor
                notifyWallpaperColorsChanged()
            }
            if (
                hasLoadedBackgroundKey &&
                cachedBgPath == settings.customBackgroundPath &&
                cachedBgVersion == settings.backgroundVersion &&
                cachedBlurEnabled == settings.backgroundBlurEnabled &&
                cachedBlurBucket == blurBucket
            ) {
                return
            }
            hasLoadedBackgroundKey = true
            cachedBgPath = settings.customBackgroundPath
            cachedBgVersion = settings.backgroundVersion
            cachedBlurEnabled = settings.backgroundBlurEnabled
            cachedBlurBucket = blurBucket
            val generation = loadGeneration.incrementAndGet()

            if (!settings.hasCustomBackground) {
                backgroundBitmap = null
                notifyWallpaperColorsChanged()
                return
            }

            if (backgroundExecutor.isShutdown) return
            val path = settings.customBackgroundPath
            val blurEnabled = settings.backgroundBlurEnabled
            val blurIntensity = settings.backgroundBlurIntensity
            val surfaceMaxDim = max(width, height).roundToInt()
            val targetMaxDim = if (surfaceMaxDim > 0) surfaceMaxDim.coerceIn(720, 2048) else 2048
            backgroundExecutor.execute {
                val prepared = CustomBackgroundManager.loadPreparedBitmap(
                    path = path,
                    blurEnabled = blurEnabled,
                    blurIntensity = blurIntensity,
                    maxDimension = targetMaxDim,
                )
                handler.post {
                    if (loadGeneration.get() != generation || backgroundExecutor.isShutdown) {
                        prepared?.recycle()
                        return@post
                    }
                    backgroundBitmap = prepared
                    notifyWallpaperColorsChanged()
                    if (visible) {
                        lastRenderedFrameNanos = 0L
                        scheduleNextFrame()
                    }
                }
            }
        }

        private fun notifyWallpaperColorsChanged() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                try {
                    notifyColorsChanged()
                } catch (_: Exception) {
                    // Engine may not yet be attached to the window token.
                }
            }
        }

        private fun lockBestCanvas(holder: SurfaceHolder): Canvas? {
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
            } catch (_: IllegalStateException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            if (!holder.surface.isValid || width <= 0f || height <= 0f) return
            val settings = settingsStore.settings.value
            if (settings.shellStyle != activeShellStyle) {
                activeShellStyle = settings.shellStyle
                shell = createGhostShell(activeShellStyle)
            }
            syncBackgroundIfNeeded(settings)
            syncSensorGaze(settings)
            syncNotificationAlerts(settings)
            motion.advance(
                SystemClock.uptimeMillis(),
                eyeFocusEnabled = settings.eyeFocusFlareEnabled,
                eyeStretchEnabled = settings.eyeStretchEnabled,
                shellEffect = settings.shellEffect,
                shellStyle = settings.shellStyle,
                ghostGender = settings.ghostGender,
            )

            val canvas = lockBestCanvas(holder) ?: return
            try {
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.strokeCap = Paint.Cap.BUTT
                paint.strokeJoin = Paint.Join.MITER
                val customBg = backgroundBitmap?.takeUnless { it.isRecycled }
                if (customBg != null) {
                    CustomBackgroundManager.drawCenterCropped(
                        canvas = canvas,
                        bitmap = customBg,
                        width = width,
                        height = height,
                        paint = paint,
                        srcRect = bgSrcRect,
                        dstRect = bgDstRect,
                    )
                    drawSubtleContrastScrim(canvas)
                } else {
                    canvas.drawColor(Color.rgb(4, 10, 18))
                    drawAtmosphere(canvas)
                }
                val radius = min(width, height) * settings.ghostSize.radiusFraction
                centerPoint.set(width / 2f, height / 2f)
                gazePoint.set(motion.gazeX, motion.gazeY)
                val activeEyeColor = if (motion.batteryCharging) BatteryState.CHARGING_EYE_COLOR else settings.eyeColor
                val activeEyeFlare = motion.activeEyeFlare
                val tiltDeg = motion.expressionTiltDeg
                val hasTilt = kotlin.math.abs(tiltDeg) > 0.01f
                if (hasTilt) {
                    canvas.save()
                    canvas.rotate(tiltDeg, centerPoint.x, centerPoint.y)
                }
                try {
                    shell.draw(
                    canvas, centerPoint, radius, paint,
                    motion.phase, motion.shellPhase,
                    motion.flare, motion.backgroundSpin,
                    activeEyeColor,
                    primaryColor = settings.shellPrimaryColor,
                    secondaryColor = settings.shellSecondaryColor,
                    rustLevel = motion.rustLevel,
                    frostLevel = motion.frostLevel,
                    surgeLevel = motion.surgeLevel,
                    surgeFlare = motion.surgeFlare,
                    chargingSurgeFlare = motion.chargingSurgeFlare,
                    surgeArcs = motion.surgeArcs,
                    cosmicLevel = motion.cosmicLevel,
                    cosmicFlare = motion.cosmicFlare,
                    floraLevel = motion.floraLevel,
                    floraFlare = motion.floraFlare,
                    solarLevel = motion.solarLevel,
                    solarFlare = motion.solarFlare,
                    scorchMarks = motion.scorchMarks,
                    solarParticles = motion.solarParticles,
                    eyeEffect = settings.eyeEffect,
                    eyeEffectColor = settings.eyeEffectColor,
                    eyeFlare = activeEyeFlare,
                    eyeFlicker = motion.eyeFlicker,
                    flashlightLevel = motion.flashlightLevel,
                )
                ghostEye.draw(
                    canvas, centerPoint, radius, paint,
                    gazePoint,
                    motion.phase, motion.blink,
                    eyeColor = settings.eyeColor,
                    eyeEffect = settings.eyeEffect,
                    eyeEffectColor = settings.eyeEffectColor,
                    focusScale = motion.eyeFocusScale,
                    eyeFlare = activeEyeFlare,
                    retinaStretch = motion.retinaStretch,
                    vitality = 1f - maxOf(motion.rustLevel, motion.frostLevel) * 0.42f,
                    batteryCharging = motion.batteryCharging,
                    batteryLevel = motion.batteryLevel,
                    lowBatterySeverity = motion.lowBatterySeverity,
                    eyeFlicker = motion.eyeFlicker,
                    glitchIntensity = motion.glitchIntensity,
                    glitchOffsetX = motion.glitchOffsetX,
                    glitchOffsetY = motion.glitchOffsetY,
                    glitchSeed = motion.glitchSeed,
                    thermalStress = motion.thermalStress,
                    thermalJitterX = motion.thermalJitterX,
                    thermalJitterY = motion.thermalJitterY,
                    flashlightLevel = motion.flashlightLevel,
                    notificationBeaconLevel = motion.notificationBeaconLevel,
                    notificationAlertFlare = motion.notificationAlertFlare,
                    notificationPingProgress = motion.notificationPingProgress,
                    ghostGender = settings.ghostGender,
                    irisRotationDeg = motion.irisFiligreeRotationDeg - tiltDeg,
                )
                shell.drawForeground(
                    canvas, centerPoint, radius, paint,
                    motion.phase, motion.shellPhase,
                    motion.flare,
                    flareColor = activeEyeColor,
                    primaryColor = settings.shellPrimaryColor,
                    secondaryColor = settings.shellSecondaryColor,
                    rustLevel = motion.rustLevel,
                    rustFlakes = motion.rustParticles,
                    frostLevel = motion.frostLevel,
                    frostParticles = motion.frostParticles,
                    surgeLevel = motion.surgeLevel,
                    surgeFlare = motion.surgeFlare,
                    chargingSurgeFlare = motion.chargingSurgeFlare,
                    surgeSparks = motion.surgeSparks,
                    surgeArcs = motion.surgeArcs,
                    cosmicLevel = motion.cosmicLevel,
                    cosmicFlare = motion.cosmicFlare,
                    cosmicMotes = motion.cosmicMotes,
                    floraLevel = motion.floraLevel,
                    floraFlare = motion.floraFlare,
                    floraParticles = motion.floraParticles,
                    solarLevel = motion.solarLevel,
                    solarFlare = motion.solarFlare,
                    scorchMarks = motion.scorchMarks,
                    solarParticles = motion.solarParticles,
                )
                } finally {
                    if (hasTilt) {
                        canvas.restore()
                    }
                }
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun drawAtmosphere(canvas: Canvas) {
            val shader = atmosphereShader ?: return
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = shader
            canvas.drawRect(0f, 0f, width, height, paint)
            paint.shader = null
        }

        private fun drawSubtleContrastScrim(canvas: Canvas) {
            val shader = scrimShader ?: return
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.shader = shader
            canvas.drawRect(0f, 0f, width, height, paint)
            paint.shader = null
        }
    }
}
