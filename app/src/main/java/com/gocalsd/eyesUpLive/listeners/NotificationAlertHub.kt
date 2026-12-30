package com.gocalsd.eyesUpLive.listeners

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Operational state of the system notification transmission listener surfaced to the settings UI.
 */
enum class NotificationAlertStatus {
    /** Incoming transmission alerts toggle is off. */
    OFF,

    /** User has not yet granted Android Notification Access to [GhostNotificationListenerService]. */
    NEEDS_NOTIFICATION_ACCESS,

    /** Notification Access is granted; waiting for Android to bind [GhostNotificationListenerService]. */
    CONNECTING,

    /** System listener is bound and watching for incoming transmissions. */
    CONNECTED,
}

/**
 * Privacy-safe snapshot of unread notification presence and arrival triggers.
 * Contains zero notification text, titles, or package names.
 */
data class NotificationAlertState(
    val unreadCount: Int = 0,
    val lastArrivalUptimeMs: Long = Long.MIN_VALUE,
    val arrivalSequence: Long = 0L,
)

/**
 * Pure filtering logic determining whether a posted status-bar notification represents a genuine
 * user-facing alert rather than a foreground service, silent background item, or group container.
 */
internal object NotificationAlertFilter {
    fun isAlertable(
        packageName: String,
        selfPackageName: String,
        isOngoing: Boolean,
        isClearable: Boolean,
        flags: Int,
        category: String?,
        importance: Int = NotificationManager.IMPORTANCE_DEFAULT,
    ): Boolean {
        if (packageName == selfPackageName) return false
        if (isOngoing || !isClearable) return false
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return false
        if (importance <= NotificationManager.IMPORTANCE_MIN) return false
        return (category != Notification.CATEGORY_TRANSPORT) &&
            (category != Notification.CATEGORY_SERVICE)
    }
}

/**
 * Process-wide hub bridging [GhostNotificationListenerService] with
 * [com.gocalsd.eyesUpLive.MainActivity] (`GhostEyePreview`) and
 * [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService].
 */
object NotificationAlertHub {
    private const val TAG = "NotificationAlertHub"
    private const val ARRIVAL_THROTTLE_MS = 1_500L

    private val lock = Any()
    private var listenerConnected = false
    private var refreshSnapshotCallback: (() -> Unit)? = null
    private var lastArrivalReportedMs = Long.MIN_VALUE

    private val _status = MutableStateFlow(NotificationAlertStatus.OFF)
    val status: StateFlow<NotificationAlertStatus> = _status.asStateFlow()

    private val _alertState = MutableStateFlow(NotificationAlertState())
    val alertState: StateFlow<NotificationAlertState> = _alertState.asStateFlow()

    fun listenerComponent(context: Context): ComponentName =
        ComponentName(context.applicationContext, GhostNotificationListenerService::class.java)

    fun hasNotificationListenerAccess(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationListenerAccessGranted(listenerComponent(context))
    }

    /**
     * Checks Android 13+ (`POST_NOTIFICATIONS`) runtime permission; always `true` below API 33.
     */
    fun hasPostNotificationsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Builds an [Intent] to open Android's Notification Access screen, deep-linking directly to
     * EyesUpLive's listener toggle on Android 11+ (API 30+).
     */
    fun createNotificationAccessIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    listenerComponent(context).flattenToString(),
                )
            }
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
    }

    fun createNotificationAccessListIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    /**
     * Synchronizes [status] with `notificationAlertsEnabled` and requests Android to bind
     * [GhostNotificationListenerService] when Notification Access is granted.
     */
    fun syncListenerState(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        if (!enabled) {
            synchronized(lock) {
                lastArrivalReportedMs = Long.MIN_VALUE
            }
            _status.value = NotificationAlertStatus.OFF
            _alertState.value = NotificationAlertState()
            return
        }

        if (!hasNotificationListenerAccess(appContext)) {
            _status.value = NotificationAlertStatus.NEEDS_NOTIFICATION_ACCESS
            _alertState.value = NotificationAlertState()
            return
        }

        var connected = false
        var refresh: (() -> Unit)? = null
        synchronized(lock) {
            connected = listenerConnected
            refresh = refreshSnapshotCallback
        }
        if (connected) {
            _status.value = NotificationAlertStatus.CONNECTED
            refresh?.invoke()
        } else {
            _status.value = NotificationAlertStatus.CONNECTING
            try {
                NotificationListenerService.requestRebind(listenerComponent(appContext))
            } catch (e: Exception) {
                Log.w(TAG, "requestRebind failed for GhostNotificationListenerService", e)
            }
        }
    }

    internal fun setListenerConnected(
        connected: Boolean,
        enabled: Boolean,
        onRefreshSnapshot: (() -> Unit)? = null,
    ) {
        synchronized(lock) {
            listenerConnected = connected
            refreshSnapshotCallback = if (connected) onRefreshSnapshot else null
        }
        if (!enabled) {
            _status.value = NotificationAlertStatus.OFF
            _alertState.value = NotificationAlertState()
            return
        }
        _status.value = if (connected) {
            NotificationAlertStatus.CONNECTED
        } else {
            NotificationAlertStatus.CONNECTING
        }
        if (!connected) {
            _alertState.value = NotificationAlertState()
        }
    }

    internal fun updateUnreadCount(count: Int) {
        val clamped = count.coerceAtLeast(0)
        val current = _alertState.value
        if (current.unreadCount != clamped) {
            _alertState.value = current.copy(unreadCount = clamped)
        }
    }

    internal fun onNotificationArrived(
        unreadCount: Int,
        nowUptimeMs: Long = SystemClock.uptimeMillis(),
    ) {
        val clamped = unreadCount.coerceAtLeast(1)
        val shouldTrigger = synchronized(lock) {
            val elapsed = if (lastArrivalReportedMs == Long.MIN_VALUE) {
                Long.MAX_VALUE
            } else {
                nowUptimeMs - lastArrivalReportedMs
            }
            if (elapsed >= ARRIVAL_THROTTLE_MS) {
                lastArrivalReportedMs = nowUptimeMs
                true
            } else {
                false
            }
        }
        val current = _alertState.value
        _alertState.value = if (shouldTrigger) {
            current.copy(
                unreadCount = clamped,
                lastArrivalUptimeMs = nowUptimeMs,
                arrivalSequence = current.arrivalSequence + 1L,
            )
        } else {
            current.copy(unreadCount = clamped)
        }
    }

    /**
     * Triggers a local preview transmission pulse so the user can test the Ghost's reaction
     * directly inside settings without waiting for an external notification.
     */
    fun triggerTestTransmission(nowUptimeMs: Long = SystemClock.uptimeMillis()) {
        val current = _alertState.value
        _alertState.value = current.copy(
            unreadCount = maxOf(current.unreadCount, 1),
            lastArrivalUptimeMs = nowUptimeMs,
            arrivalSequence = current.arrivalSequence + 1L,
        )
    }
}
