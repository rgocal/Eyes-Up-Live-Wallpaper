package com.gocalsd.eyesUpLive

import android.app.Notification
import android.app.NotificationManager
import com.gocalsd.eyesUpLive.listeners.NotificationAlertFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAlertFilterTest {
    private val selfPkg = "com.gocalsd.eyesUpLive"

    @Test
    fun acceptsStandardUserFacingAlert() {
        assertTrue(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.messaging",
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = true,
                flags = 0,
                category = Notification.CATEGORY_MESSAGE,
                importance = NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    }

    @Test
    fun rejectsSelfPackageNotifications() {
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = selfPkg,
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = true,
                flags = 0,
                category = null,
            ),
        )
    }

    @Test
    fun rejectsOngoingAndNonClearableNotifications() {
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.timer",
                selfPackageName = selfPkg,
                isOngoing = true,
                isClearable = true,
                flags = 0,
                category = null,
            ),
        )
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.system",
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = false,
                flags = 0,
                category = null,
            ),
        )
    }

    @Test
    fun rejectsGroupSummaryAndForegroundServiceFlags() {
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.mail",
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = true,
                flags = Notification.FLAG_GROUP_SUMMARY,
                category = Notification.CATEGORY_EMAIL,
            ),
        )
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.sync",
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = true,
                flags = Notification.FLAG_FOREGROUND_SERVICE,
                category = null,
            ),
        )
    }

    @Test
    fun rejectsSilentMinImportanceAndMediaOrServiceCategories() {
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.weather",
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = true,
                flags = 0,
                category = null,
                importance = NotificationManager.IMPORTANCE_MIN,
            ),
        )
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.music",
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = true,
                flags = 0,
                category = Notification.CATEGORY_TRANSPORT,
            ),
        )
        assertFalse(
            NotificationAlertFilter.isAlertable(
                packageName = "com.example.vpn",
                selfPackageName = selfPkg,
                isOngoing = false,
                isClearable = true,
                flags = 0,
                category = Notification.CATEGORY_SERVICE,
            ),
        )
    }
}
