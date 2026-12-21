package com.gocalsd.eyesUpLive

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.PointF
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val settingsStore by lazy { GhostSettingsStore.get(this) }
    private var backgroundStatusMessage by mutableStateOf<String?>(null)
    private var isApplyingWallpaper by mutableStateOf(false)
    private var otaState by mutableStateOf(OtaUiState())
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        otaState = OtaUiState(
            currentVersionName = OtaUpdater.getCurrentVersionName(this),
            autoCheckEnabled = OtaUpdater.isAutoCheckEnabled(this),
            includePrereleases = OtaUpdater.isIncludePrereleases(this),
        )
        if (OtaUpdater.shouldRunAutoCheck(this)) {
            checkForUpdates()
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            val settings by settingsStore.settings.collectAsState()
            GhostTheme {
                GhostWallpaperSetup(
                    settings = settings,
                    onUpdateSettings = settingsStore::update,
                    onResetSettings = {
                        settingsStore.reset()
                        backgroundStatusMessage = null
                    },
                    onSetWallpaper = ::applyAndOpenWallpaperPicker,
                    onBackgroundPicked = ::importCustomBackground,
                    onRemoveBackground = ::removeCustomBackground,
                    onSyncMaterialWallpaper = ::applyCustomBackgroundAsNormalWallpaper,
                    isApplyingWallpaper = isApplyingWallpaper,
                    backgroundStatusMessage = backgroundStatusMessage,
                    otaState = otaState,
                    onCheckForUpdates = { checkForUpdates() },
                    onToggleAutoCheck = ::setAutoUpdateCheckEnabled,
                    onToggleIncludePrereleases = ::setIncludePrereleases,
                    onDownloadAndInstallUpdate = ::downloadAndInstallRelease,
                    onCancelDownload = ::cancelUpdateDownload,
                    onOpenReleasePage = ::openReleaseUrl,
                    onGrantInstallPermission = ::openUnknownSourcesSettings,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val pendingApk = otaState.pendingInstallApk
        if (otaState.needsInstallPermission &&
            pendingApk != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.canRequestPackageInstalls()
        ) {
            launchInstallerForFile(pendingApk)
        }
    }

    private fun checkForUpdates() {
        updateCheckJob?.cancel()
        otaState = otaState.copy(isChecking = true, downloadError = null)
        updateCheckJob = lifecycleScope.launch {
            val outcome = OtaUpdater.checkForUpdates(
                context = this@MainActivity,
                includePrereleases = otaState.includePrereleases,
            )
            otaState = otaState.copy(
                currentVersionName = outcome.currentVersionName,
                isChecking = false,
                outcome = outcome,
            )
        }
    }

    private fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        OtaUpdater.setAutoCheckEnabled(this, enabled)
        otaState = otaState.copy(autoCheckEnabled = enabled)
    }

    private fun setIncludePrereleases(include: Boolean) {
        OtaUpdater.setIncludePrereleases(this, include)
        otaState = otaState.copy(includePrereleases = include)
        checkForUpdates()
    }

    private fun downloadAndInstallRelease(release: GitHubRelease) {
        val asset = release.apkAsset
        if (asset == null) {
            openReleaseUrl(release.htmlUrl)
            return
        }
        val existingApk = otaState.pendingInstallApk
        if (existingApk != null && existingApk.exists() && existingApk.name.contains(asset.name.replace(Regex("[^A-Za-z0-9._-]"), "_"))) {
            launchInstallerForFile(existingApk)
            return
        }
        if (otaState.isDownloading) return
        updateDownloadJob = lifecycleScope.launch {
            otaState = otaState.copy(
                isDownloading = true,
                downloadedBytes = 0L,
                totalBytes = asset.sizeBytes,
                downloadError = null,
                needsInstallPermission = false,
            )
            try {
                val apkFile = OtaUpdater.downloadApk(
                    context = this@MainActivity,
                    asset = asset,
                    onProgress = { downloaded, total ->
                        otaState = otaState.copy(
                            downloadedBytes = downloaded,
                            totalBytes = total,
                        )
                    },
                )
                otaState = otaState.copy(
                    isDownloading = false,
                    pendingInstallApk = apkFile,
                )
                launchInstallerForFile(apkFile)
            } catch (_: CancellationException) {
                otaState = otaState.copy(
                    isDownloading = false,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                )
            } catch (e: Exception) {
                otaState = otaState.copy(
                    isDownloading = false,
                    downloadError = e.message ?: "Failed to download update APK.",
                )
            }
        }
    }

    private fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
    }

    private fun launchInstallerForFile(apkFile: java.io.File) {
        when (val result = OtaUpdater.launchApkInstaller(this, apkFile)) {
            ApkInstallLaunchResult.LaunchedInstaller -> {
                otaState = otaState.copy(
                    needsInstallPermission = false,
                    downloadError = null,
                )
            }
            ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                otaState = otaState.copy(
                    pendingInstallApk = apkFile,
                    needsInstallPermission = true,
                    downloadError = null,
                )
            }
            is ApkInstallLaunchResult.Failed -> {
                otaState = otaState.copy(
                    needsInstallPermission = false,
                    downloadError = result.message,
                )
            }
        }
    }

    private fun openUnknownSourcesSettings() {
        startActivity(OtaUpdater.createUnknownSourcesSettingsIntent(this))
    }

    private fun openReleaseUrl(url: String) {
        val target = url.ifBlank { OtaUpdater.RELEASES_PAGE_URL }
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
        }
    }

    private fun importCustomBackground(uri: Uri) {
        lifecycleScope.launch {
            isApplyingWallpaper = true
            backgroundStatusMessage = "Importing background…"
            val importedPath = withContext(Dispatchers.IO) {
                CustomBackgroundManager.importFromUri(this@MainActivity, uri)
            }
            if (importedPath == null) {
                isApplyingWallpaper = false
                backgroundStatusMessage = "Could not load selected photo."
                return@launch
            }
            val version = System.currentTimeMillis()
            settingsStore.update {
                it.copy(
                    customBackgroundPath = importedPath,
                    backgroundVersion = version,
                )
            }
            val current = settingsStore.settings.value
            val applied = withContext(Dispatchers.IO) {
                val bmp = CustomBackgroundManager.loadPreparedBitmap(
                    path = current.customBackgroundPath,
                    blurEnabled = current.backgroundBlurEnabled,
                    blurIntensity = current.backgroundBlurIntensity,
                ) ?: return@withContext false
                try {
                    // Preserve active live wallpaper on home screen while syncing system/Material colors
                    val includeHome = !CustomBackgroundManager.isEyesUpLiveActive(this@MainActivity)
                    CustomBackgroundManager.applyAsSystemWallpaper(
                        context = this@MainActivity,
                        bitmap = bmp,
                        includeHomeScreen = includeHome,
                    )
                } finally {
                    bmp.recycle()
                }
            }
            isApplyingWallpaper = false
            backgroundStatusMessage = if (applied) {
                "Background saved & synced for Material You colors."
            } else {
                "Background saved for live wallpaper."
            }
        }
    }

    private fun removeCustomBackground() {
        val currentPath = settingsStore.settings.value.customBackgroundPath
        CustomBackgroundManager.deleteCustomBackground(this, currentPath)
        settingsStore.update {
            it.copy(
                customBackgroundPath = null,
                backgroundVersion = System.currentTimeMillis(),
            )
        }
        backgroundStatusMessage = "Custom background removed."
    }

    private fun applyCustomBackgroundAsNormalWallpaper() {
        val settings = settingsStore.settings.value
        if (!settings.hasCustomBackground) return
        lifecycleScope.launch {
            isApplyingWallpaper = true
            backgroundStatusMessage = "Applying normal wallpaper for Material colors…"
            val applied = withContext(Dispatchers.IO) {
                val bmp = CustomBackgroundManager.loadPreparedBitmap(
                    path = settings.customBackgroundPath,
                    blurEnabled = settings.backgroundBlurEnabled,
                    blurIntensity = settings.backgroundBlurIntensity,
                ) ?: return@withContext false
                try {
                    CustomBackgroundManager.applyAsSystemWallpaper(
                        context = this@MainActivity,
                        bitmap = bmp,
                        includeHomeScreen = true,
                    )
                } finally {
                    bmp.recycle()
                }
            }
            isApplyingWallpaper = false
            backgroundStatusMessage = if (applied) {
                "Applied as system wallpaper. Tap \"Set live wallpaper\" to place Ghost on top."
            } else {
                "Unable to update system wallpaper."
            }
        }
    }

    private fun applyAndOpenWallpaperPicker() {
        val settings = settingsStore.settings.value
        if (!settings.hasCustomBackground) {
            openWallpaperPicker()
            return
        }
        lifecycleScope.launch {
            isApplyingWallpaper = true
            withContext(Dispatchers.IO) {
                val bmp = CustomBackgroundManager.loadPreparedBitmap(
                    path = settings.customBackgroundPath,
                    blurEnabled = settings.backgroundBlurEnabled,
                    blurIntensity = settings.backgroundBlurIntensity,
                )
                if (bmp != null) {
                    try {
                        CustomBackgroundManager.applyAsSystemWallpaper(
                            context = this@MainActivity,
                            bitmap = bmp,
                            includeHomeScreen = true,
                        )
                    } finally {
                        bmp.recycle()
                    }
                }
            }
            isApplyingWallpaper = false
            openWallpaperPicker()
        }
    }

    private fun openWallpaperPicker() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@MainActivity, GhostWallpaperService::class.java),
            )
        }
        startActivity(intent)
    }
}

@Composable
fun GhostEyePreview(
    modifier: Modifier = Modifier,
    settings: GhostSettings = GhostSettings(),
) {
    val motion = remember { EyeMotion() }
    val shell = remember { ClassicGhostShell() }
    val eye = remember { GhostEye() }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    var frameTime by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var backgroundBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val animatedRadiusFraction by animateFloatAsState(
        targetValue = settings.ghostSize.radiusFraction,
        animationSpec = tween(durationMillis = 240),
        label = "ghost_size",
    )

    val blurBucket = (settings.backgroundBlurIntensity * 50f).roundToInt()
    val inspectionMode = LocalInspectionMode.current

    if (!inspectionMode) {
        LaunchedEffect(
            settings.customBackgroundPath,
            settings.backgroundVersion,
            settings.backgroundBlurEnabled,
            blurBucket,
        ) {
            val loaded = if (settings.hasCustomBackground) {
                withContext(Dispatchers.Default) {
                    CustomBackgroundManager.loadPreparedBitmap(
                        path = settings.customBackgroundPath,
                        blurEnabled = settings.backgroundBlurEnabled,
                        blurIntensity = settings.backgroundBlurIntensity,
                        maxDimension = 1280,
                    )
                }
            } else {
                null
            }
            backgroundBitmap = loaded
        }
        DisposableEffect(Unit) {
            onDispose {
                backgroundBitmap = null
            }
        }

        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val gyroListener = remember(context, motion) {
            GyroSensorListener(
                context = context,
                onMovement = { speed, now -> motion.onGyroscope(speed, now) },
                onShake = { intensity, now -> motion.onShake(intensity, now) },
            )
        }
        val batteryListener = remember(context, motion) {
            BatteryStatusListener(
                context = context,
                onBatteryChanged = { state -> motion.onBatteryChanged(state) },
            )
        }
        val thermalListener = remember(context, motion) {
            DeviceThermalListener(
                context = context,
                onThermalChanged = { state -> motion.onThermalChanged(state) },
            )
        }
        DisposableEffect(lifecycleOwner, gyroListener, batteryListener, thermalListener) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        gyroListener.start()
                        batteryListener.start()
                        thermalListener.start()
                    }
                    Lifecycle.Event.ON_PAUSE -> {
                        gyroListener.stop()
                        batteryListener.stop()
                        thermalListener.stop()
                        motion.pause(SystemClock.uptimeMillis())
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                gyroListener.start()
                batteryListener.start()
                thermalListener.start()
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                gyroListener.stop()
                batteryListener.stop()
                thermalListener.stop()
            }
        }
    }

    LaunchedEffect(motion) {
        try {
            while (true) {
                withFrameNanos { frameTime = SystemClock.uptimeMillis() }
            }
        } finally {
            motion.pause(SystemClock.uptimeMillis())
        }
    }

    Canvas(
        modifier = modifier.pointerInput(motion) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                motion.lookAt(
                    down.position.x,
                    down.position.y,
                    size.width.toFloat(),
                    size.height.toFloat(),
                    SystemClock.uptimeMillis(),
                    isTouching = true,
                )
                try {
                    do {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        if (change != null) {
                            motion.lookAt(
                                change.position.x,
                                change.position.y,
                                size.width.toFloat(),
                                size.height.toFloat(),
                                SystemClock.uptimeMillis(),
                                isTouching = true,
                            )
                        }
                    } while (change != null && change.pressed)
                } finally {
                    motion.release(SystemClock.uptimeMillis())
                }
            }
        },
    ) {
        motion.advance(
            frameTime,
            eyeFocusEnabled = settings.eyeFocusFlareEnabled,
            eyeStretchEnabled = settings.eyeStretchEnabled,
            shellEffect = settings.shellEffect,
        )
        val center = PointF(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * animatedRadiusFraction
        val activeEyeColor = if (motion.batteryCharging) BatteryState.CHARGING_EYE_COLOR else settings.eyeColor
        val customBg = backgroundBitmap?.takeUnless { it.isRecycled }
        if (customBg == null) {
            drawRect(Brush.radialGradient(listOf(Color(0xff183c63), Color(0xff040a12)), radius = size.maxDimension))
        }
        drawIntoCanvas { composeCanvas ->
            val native = composeCanvas.nativeCanvas
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = AndroidColor.WHITE
            paint.strokeCap = Paint.Cap.BUTT
            paint.strokeJoin = Paint.Join.MITER
            if (customBg != null) {
                CustomBackgroundManager.drawCenterCropped(native, customBg, size.width, size.height, paint)
                paint.style = Paint.Style.FILL
                paint.color = AndroidColor.WHITE
                paint.shader = android.graphics.RadialGradient(
                    size.width / 2f, size.height / 2f, size.minDimension * 0.55f,
                    intArrayOf(0x30040a12, 0x14040a12, 0x26040a12),
                    floatArrayOf(0f, 0.55f, 1f),
                    android.graphics.Shader.TileMode.CLAMP,
                )
                native.drawRect(0f, 0f, size.width, size.height, paint)
                paint.shader = null
            }
            shell.draw(
                native, center, radius, paint,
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
            )
            eye.draw(
                native, center, radius, paint,
                PointF(motion.gazeX, motion.gazeY),
                motion.phase, motion.blink,
                eyeColor = settings.eyeColor,
                eyeEffect = settings.eyeEffect,
                eyeEffectColor = settings.eyeEffectColor,
                focusScale = motion.eyeFocusScale,
                eyeFlare = maxOf(
                    motion.eyeFlare,
                    motion.reviveGlow * 0.85f,
                    motion.surgeFlare * 0.92f,
                    motion.chargingSurgeFlare * 0.96f,
                    motion.cosmicFlare * 0.78f,
                    motion.floraFlare * 0.45f,
                    motion.solarFlare * 0.85f,
                ),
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
            )
            shell.drawForeground(
                native, center, radius, paint,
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
        }
    }
}
