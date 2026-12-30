package com.gocalsd.eyesUpLive.listeners

import android.app.Notification
import android.app.NotificationManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.gocalsd.eyesUpLive.settings.GhostSettingsStore

/**
 * System-bound [NotificationListenerService] that detects incoming user-facing notifications and
 * unread presence for Ghost's "Incoming Transmission" alerts.
 *
 * ### Privacy & Efficiency
 * - Reads **only** structural metadata (`packageName`, clearable/ongoing flags, category, and
 *   ranking importance) via [NotificationAlertFilter] — never accesses notification titles, text,
 *   or extras.
 * - Immediately exits if [com.gocalsd.eyesUpLive.settings.GhostSettings.notificationAlertsEnabled]
 *   is disabled so zero work happens when the toggle is off.
 */
class GhostNotificationListenerService : NotificationListenerService() {

    private val seenAlertKeys = linkedSetOf<String>()
    private val rankingScratch = Ranking()

    override fun onListenerConnected() {
        super.onListenerConnected()
        val enabled = isAlertsEnabled()
        NotificationAlertHub.setListenerConnected(
            connected = true,
            enabled = enabled,
            onRefreshSnapshot = ::refreshActiveSnapshots,
        )
        if (!enabled) return
        refreshActiveSnapshots()
    }

    override fun onListenerDisconnected() {
        seenAlertKeys.clear()
        NotificationAlertHub.setListenerConnected(connected = false, enabled = isAlertsEnabled())
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        if ((sbn == null) || !isAlertsEnabled()) return
        val alertable = isSbnAlertable(sbn, rankingMap)
        val isNewKey = alertable && seenAlertKeys.add(sbn.key)
        val isReAlertUpdate = alertable && !isNewKey &&
            (sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE) == 0

        val unreadCount = countAlertableActive(rankingMap)
        if (isNewKey || isReAlertUpdate) {
            NotificationAlertHub.onNotificationArrived(
                unreadCount = unreadCount,
                nowUptimeMs = SystemClock.uptimeMillis(),
            )
        } else {
            NotificationAlertHub.updateUnreadCount(unreadCount)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        sbn?.let { seenAlertKeys.remove(it.key) }
        if (!isAlertsEnabled()) return
        val unreadCount = countAlertableActive(rankingMap)
        NotificationAlertHub.updateUnreadCount(unreadCount)
    }

    private fun isAlertsEnabled(): Boolean =
        GhostSettingsStore.get(applicationContext).settings.value.notificationAlertsEnabled

    private fun refreshActiveSnapshots() {
        if (!isAlertsEnabled()) return
        val active = safeGetActiveNotifications() ?: return
        val rankingMap = safeGetCurrentRanking()
        seenAlertKeys.clear()
        var count = 0
        for (sbn in active) {
            if (isSbnAlertable(sbn, rankingMap)) {
                seenAlertKeys.add(sbn.key)
                count++
            }
        }
        NotificationAlertHub.updateUnreadCount(count)
    }

    private fun countAlertableActive(rankingMap: RankingMap?): Int {
        val active = safeGetActiveNotifications() ?: return seenAlertKeys.size
        val effectiveRanking = rankingMap ?: safeGetCurrentRanking()
        val liveKeys = HashSet<String>(active.size)
        var count = 0
        for (sbn in active) {
            if (isSbnAlertable(sbn, effectiveRanking)) {
                liveKeys.add(sbn.key)
                count++
            }
        }
        seenAlertKeys.retainAll(liveKeys)
        return count
    }

    private fun isSbnAlertable(sbn: StatusBarNotification, rankingMap: RankingMap?): Boolean {
        val notification = sbn.notification ?: return false
        val importance = if (rankingMap != null && rankingMap.getRanking(sbn.key, rankingScratch)) {
            rankingScratch.importance
        } else {
            NotificationManager.IMPORTANCE_DEFAULT
        }
        return NotificationAlertFilter.isAlertable(
            packageName = sbn.packageName.orEmpty(),
            selfPackageName = packageName,
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            flags = notification.flags,
            category = notification.category,
            importance = importance,
        )
    }

    private fun safeGetActiveNotifications(): Array<StatusBarNotification>? = try {
        activeNotifications
    } catch (e: SecurityException) {
        Log.w(TAG, "Unable to query activeNotifications", e)
        null
    } catch (e: Exception) {
        Log.w(TAG, "Unexpected error reading activeNotifications", e)
        null
    }

    private fun safeGetCurrentRanking(): RankingMap? = try {
        currentRanking
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val TAG = "GhostNotifListener"
    }
}
