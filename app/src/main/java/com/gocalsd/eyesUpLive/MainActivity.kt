package com.gocalsd.eyesUpLive

import android.Manifest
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
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import com.gocalsd.eyesUpLive.listeners.BatteryState
import com.gocalsd.eyesUpLive.listeners.BatteryStatusListener
import com.gocalsd.eyesUpLive.listeners.DeviceThermalListener
import com.gocalsd.eyesUpLive.listeners.FlashlightListener
import com.gocalsd.eyesUpLive.listeners.GyroSensorListener
import com.gocalsd.eyesUpLive.listeners.NotificationAlertHub
import com.gocalsd.eyesUpLive.listeners.SensorGazeListener
import com.gocalsd.eyesUpLive.retina.EyeMotion
import com.gocalsd.eyesUpLive.retina.GhostEye
import com.gocalsd.eyesUpLive.settings.ApkInstallLaunchResult
import com.gocalsd.eyesUpLive.settings.CurrentReleaseInfo
import com.gocalsd.eyesUpLive.settings.GhostSettings
import com.gocalsd.eyesUpLive.settings.GhostSettingsStore
import com.gocalsd.eyesUpLive.settings.GhostTheme
import com.gocalsd.eyesUpLive.settings.GhostWallpaperSetup
import com.gocalsd.eyesUpLive.settings.GitHubRelease
import com.gocalsd.eyesUpLive.settings.OtaUiState
import com.gocalsd.eyesUpLive.settings.OtaUpdater
import com.gocalsd.eyesUpLive.settings.UpdateCheckOutcome
import com.gocalsd.eyesUpLive.shell.createGhostShell
import com.gocalsd.eyesUpLive.wallpaper.CustomBackgroundManager
import com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Primary configuration and preview host activity for EyesUpLive.
 *
 * ### Internal Responsibilities
 * - **Settings & Persistence Coordination**: Collects [GhostSettingsStore.settings] as reactive
 *   Compose state and dispatches user modifications back through [GhostSettingsStore.update] and
 *   [GhostSettingsStore.reset], keeping both the in-app preview and any running
 *   [GhostWallpaperService] synchronized.
 * - **Custom Background & Material You Sync**: Handles photo picker selection via
 *   [importCustomBackground], writes scaled JPEG assets through [CustomBackgroundManager], removes
 *   assets via [removeCustomBackground], and optionally syncs lock/home static wallpaper colors
 *   through [applyCustomBackgroundAsNormalWallpaper] before opening [openWallpaperPicker].
 * - **In-App OTA Updater Lifecycle**: Owns [otaState] and background coroutine jobs
 *   ([updateCheckJob], [updateDownloadJob], [currentReleaseCheckJob]) delegating GitHub release
 *   polling, current-version download telemetry, APK downloading, and package-installer handoff
 *   to [OtaUpdater].
 *
 * ### Inter-Class Communication
 * - Upstream UI events flow from [GhostWallpaperSetup] (in `GhostSettingsScreen.kt`) into
 *   [MainActivity] callbacks.
 * - Settings updates persist via [GhostSettingsStore] (`DataStore`), which the live wallpaper
 *   engine also reads.
 * - Live interactive preview is rendered by [GhostEyePreview], mirroring the same hardware
 *   listeners, [EyeMotion] simulation, [com.gocalsd.eyesUpLive.shell.GhostShell], and [GhostEye]
 *   pipeline as [GhostWallpaperService].
 */
class MainActivity : ComponentActivity() {
    private val settingsStore by lazy { GhostSettingsStore.get(this) }
    private var backgroundStatusMessage by mutableStateOf<String?>(null)
    private var isApplyingWallpaper by mutableStateOf(false)
    private var otaState by mutableStateOf(OtaUiState())
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var currentReleaseCheckJob: Job? = null

    private var pendingNotificationAccessGrant = false
    private var pendingNotificationAccessAfterPostPerm = false

    private val postNotificationsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        val openAccess = pendingNotificationAccessAfterPostPerm
        pendingNotificationAccessAfterPostPerm = false
        completeNotificationAlertsEnable(openAccessIfMissing = openAccess)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        otaState = OtaUiState(
            currentVersionName = OtaUpdater.getCurrentVersionName(this),
        )
        lifecycleScope.launch {
            val prefs = OtaUpdater.readPreferences(this@MainActivity)
            otaState = otaState.copy(
                autoCheckEnabled = prefs.autoCheckEnabled,
                includePrereleases = prefs.includePrereleases,
            )
            if (prefs.autoCheckEnabled &&
                System.currentTimeMillis() - prefs.lastCheckEpochMs >= OtaUpdater.AUTO_CHECK_INTERVAL_MS
            ) {
                checkForUpdates()
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            val settings by settingsStore.settings.collectAsState()
            val notificationAlertStatus by NotificationAlertHub.status.collectAsState()
            val notificationAlertState by NotificationAlertHub.alertState.collectAsState()
            GhostTheme {
                GhostWallpaperSetup(
                    settings = settings,
                    onUpdateSettings = settingsStore::update,
                    onResetSettings = {
                        settingsStore.reset()
                        NotificationAlertHub.syncListenerState(this, enabled = false)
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
                    onEnsureCurrentReleaseInfo = ::ensureCurrentReleaseInfo,
                    onOpenAppSettings = ::openAppSettings,
                    notificationAlertStatus = notificationAlertStatus,
                    unreadNotificationCount = notificationAlertState.unreadCount,
                    onToggleNotificationAlerts = ::toggleNotificationAlerts,
                    onOpenNotificationAccess = ::openNotificationAccessSettings,
                    onTestNotificationAlert = { NotificationAlertHub.triggerTestTransmission() },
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
        lifecycleScope.launch {
            settingsStore.awaitLoaded()
            val current = settingsStore.settings.value

            if (pendingNotificationAccessGrant) {
                pendingNotificationAccessGrant = false
                if (NotificationAlertHub.hasNotificationListenerAccess(this@MainActivity)) {
                    settingsStore.update { it.copy(notificationAlertsEnabled = true) }
                    NotificationAlertHub.syncListenerState(this@MainActivity, enabled = true)
                    NotificationAlertHub.triggerTestTransmission()
                } else {
                    NotificationAlertHub.syncListenerState(
                        this@MainActivity,
                        enabled = current.notificationAlertsEnabled,
                    )
                }
            } else if (current.notificationAlertsEnabled) {
                NotificationAlertHub.syncListenerState(this@MainActivity, enabled = true)
            }
        }
    }

    private fun toggleNotificationAlerts(enabled: Boolean) {
        if (!enabled) {
            pendingNotificationAccessGrant = false
            pendingNotificationAccessAfterPostPerm = false
            settingsStore.update { it.copy(notificationAlertsEnabled = false) }
            NotificationAlertHub.syncListenerState(this, enabled = false)
            return
        }
        // On Android 13+ (API 33), also request POST_NOTIFICATIONS runtime permission cleanly.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationAlertHub.hasPostNotificationsPermission(this)
        ) {
            pendingNotificationAccessAfterPostPerm = true
            postNotificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        completeNotificationAlertsEnable(openAccessIfMissing = true)
    }

    private fun completeNotificationAlertsEnable(openAccessIfMissing: Boolean) {
        if (NotificationAlertHub.hasNotificationListenerAccess(this)) {
            pendingNotificationAccessGrant = false
            settingsStore.update { it.copy(notificationAlertsEnabled = true) }
            NotificationAlertHub.syncListenerState(this, enabled = true)
            NotificationAlertHub.triggerTestTransmission()
        } else {
            pendingNotificationAccessGrant = true
            NotificationAlertHub.syncListenerState(this, enabled = true)
            if (openAccessIfMissing) {
                openNotificationAccessSettings()
            }
        }
    }

    private fun openNotificationAccessSettings() {
        pendingNotificationAccessGrant = true
        val primary = NotificationAlertHub.createNotificationAccessIntent(this)
        val launched = runCatching { startActivity(primary) }.isSuccess
        if (!launched) {
            runCatching { startActivity(NotificationAlertHub.createNotificationAccessListIntent()) }
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        runCatching { startActivity(intent) }
    }

    private fun checkForUpdates() {
        updateCheckJob?.cancel()
        otaState = otaState.copy(isChecking = true, downloadError = null)
        updateCheckJob = lifecycleScope.launch {
            val outcome = OtaUpdater.checkForUpdates(
                context = this@MainActivity,
                includePrereleases = otaState.includePrereleases,
            )
            val resolvedCurrentRelease = when {
                outcome.currentRelease != null -> CurrentReleaseInfo.Loaded(outcome.currentRelease!!)
                outcome is UpdateCheckOutcome.Error -> {
                    if (otaState.currentReleaseInfo is CurrentReleaseInfo.Loaded) {
                        otaState.currentReleaseInfo
                    } else {
                        CurrentReleaseInfo.Unavailable
                    }
                }
                else -> CurrentReleaseInfo.NotFound
            }
            otaState = otaState.copy(
                currentVersionName = outcome.currentVersionName,
                isChecking = false,
                outcome = outcome,
                currentReleaseInfo = resolvedCurrentRelease,
            )
        }
    }

    private fun ensureCurrentReleaseInfo() {
        if (otaState.isChecking) return
        val existing = otaState.currentReleaseInfo
        if (existing is CurrentReleaseInfo.Loaded || existing is CurrentReleaseInfo.Loading) return
        currentReleaseCheckJob?.cancel()
        otaState = otaState.copy(currentReleaseInfo = CurrentReleaseInfo.Loading)
        currentReleaseCheckJob = lifecycleScope.launch {
            val info = OtaUpdater.fetchCurrentReleaseInfo(this@MainActivity)
            otaState = otaState.copy(currentReleaseInfo = info)
        }
    }

    private fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        otaState = otaState.copy(autoCheckEnabled = enabled)
        lifecycleScope.launch {
            OtaUpdater.setAutoCheckEnabled(this@MainActivity, enabled)
        }
    }

    private fun setIncludePrereleases(include: Boolean) {
        otaState = otaState.copy(includePrereleases = include)
        lifecycleScope.launch {
            OtaUpdater.setIncludePrereleases(this@MainActivity, include)
        }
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

/**
 * Interactive Compose preview surface that mirrors the live wallpaper's full rendering and sensor
 * pipeline inside the customization screen.
 *
 * ### Internal Responsibilities
 * - **Background Preparation**: Decodes and optionally blurs [GhostSettings.customBackgroundPath]
 *   off the main thread via [CustomBackgroundManager.loadPreparedBitmap] whenever the path,
 *   version, or quantized blur bucket changes.
 * - **Lifecycle-Bound Telemetry**: Outside Compose design-time inspection mode, binds
 *   [GyroSensorListener], [BatteryStatusListener], [DeviceThermalListener], and
 *   [FlashlightListener] to the host `LifecycleOwner` (`ON_RESUME` / `ON_PAUSE`) so live hardware
 *   signals feed [EyeMotion] while the screen is active.
 * - **Frame & Pointer Loop**: Drives [EyeMotion.advance] every Compose frame via `withFrameNanos`
 *   and translates pointer drag gestures into [EyeMotion.lookAt] / [EyeMotion.release].
 * - **Layered Drawing**: Renders background -> [com.gocalsd.eyesUpLive.shell.GhostShell.draw] ->
 *   [GhostEye.draw] -> [com.gocalsd.eyesUpLive.shell.GhostShell.drawForeground] into the native
 *   Android `Canvas`, matching the exact pass order of [GhostWallpaperService].
 */
@Composable
fun GhostEyePreview(
    modifier: Modifier = Modifier,
    settings: GhostSettings = GhostSettings(),
) {
    val motion = remember { EyeMotion() }
    val shell = remember(settings.shellStyle) { createGhostShell(settings.shellStyle) }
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
        val sensorGazeListener = remember(context, motion) {
            SensorGazeListener(
                context = context,
                onGazeSample = { sample -> motion.onSensorGaze(sample) },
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
        val flashlightListener = remember(context, motion) {
            FlashlightListener(
                context = context,
                onFlashlightChanged = { state -> motion.onFlashlightChanged(state) },
            )
        }
        DisposableEffect(lifecycleOwner, gyroListener, batteryListener, thermalListener, flashlightListener) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        gyroListener.start()
                        batteryListener.start()
                        thermalListener.start()
                        flashlightListener.start()
                    }
                    Lifecycle.Event.ON_PAUSE -> {
                        gyroListener.stop()
                        batteryListener.stop()
                        thermalListener.stop()
                        flashlightListener.stop()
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
                flashlightListener.start()
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                gyroListener.stop()
                batteryListener.stop()
                thermalListener.stop()
                flashlightListener.stop()
            }
        }

        DisposableEffect(lifecycleOwner, settings.eyeTrackingEnabled, sensorGazeListener) {
            fun syncSensorGaze(isResumed: Boolean) {
                if (isResumed && settings.eyeTrackingEnabled) {
                    sensorGazeListener.start()
                } else {
                    sensorGazeListener.stop()
                    motion.clearEyeTracking()
                }
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> syncSensorGaze(true)
                    Lifecycle.Event.ON_PAUSE -> syncSensorGaze(false)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            syncSensorGaze(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                sensorGazeListener.stop()
                motion.clearEyeTracking()
            }
        }

        val lastHandledNotifSeq = remember(motion) { longArrayOf(NotificationAlertHub.alertState.value.arrivalSequence) }
        LaunchedEffect(settings.notificationAlertsEnabled, motion) {
            if (!settings.notificationAlertsEnabled) {
                motion.clearNotifications()
                return@LaunchedEffect
            }
            NotificationAlertHub.alertState.collect { alertState ->
                motion.onNotificationState(alertState.unreadCount)
                if (alertState.arrivalSequence > lastHandledNotifSeq[0]) {
                    lastHandledNotifSeq[0] = alertState.arrivalSequence
                    motion.onNotificationArrived(alertState.lastArrivalUptimeMs)
                }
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
            shellStyle = settings.shellStyle,
            ghostGender = settings.ghostGender,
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
            val activeEyeFlare = motion.activeEyeFlare
            val tiltDeg = motion.expressionTiltDeg
            val hasTilt = kotlin.math.abs(tiltDeg) > 0.01f
            if (hasTilt) {
                native.save()
                native.rotate(tiltDeg, center.x, center.y)
            }
            try {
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
                eyeEffect = settings.eyeEffect,
                eyeEffectColor = settings.eyeEffectColor,
                eyeFlare = activeEyeFlare,
                eyeFlicker = motion.eyeFlicker,
                flashlightLevel = motion.flashlightLevel,
            )
            eye.draw(
                native, center, radius, paint,
                PointF(motion.gazeX, motion.gazeY),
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
            } finally {
                if (hasTilt) {
                    native.restore()
                }
            }
        }
    }
}
