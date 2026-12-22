package com.gocalsd.eyesUpLive.listeners

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * Listens for [Intent.ACTION_USER_PRESENT] broadcasts fired when the user unlocks the device.
 *
 * ### Internal Mechanics
 * - Registers an unexported `BroadcastReceiver` for `ACTION_USER_PRESENT` via [start] and safely
 *   unregisters it in [stop].
 *
 * ### Inter-Class Communication
 * - Used exclusively by non-preview instances of
 *   [com.gocalsd.eyesUpLive.wallpaper.GhostWallpaperService] to trigger
 *   [com.gocalsd.eyesUpLive.retina.EyeMotion.onUnlock] when
 *   [com.gocalsd.eyesUpLive.settings.GhostSettings.unlockFlareEnabled] is active.
 */
internal class ScreenUnlockListener(
    context: Context,
    private val onScreenUnlocked: (nowMillis: Long) -> Unit,
) {
    private val appContext = context.applicationContext
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                onScreenUnlocked(SystemClock.uptimeMillis())
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        registered = true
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
