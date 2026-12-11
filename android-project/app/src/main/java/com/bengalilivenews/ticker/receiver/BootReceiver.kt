package com.bengalilivenews.ticker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bengalilivenews.ticker.BengaliTickerApp
import com.bengalilivenews.ticker.service.FloatingNewsService
import com.bengalilivenews.ticker.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restarts FloatingNewsService after device reboot or app update if the user enabled
 * auto-start after reboot and had the ticker active.
 * Restores saved position, theme, speed, and FLOAT OVER OTHER APPS state.
 * Note: Android force-stop, strict battery optimization, or OEM background kills
 * may prevent BOOT_COMPLETED delivery on certain devices.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? BengaliTickerApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.settingsRepository.getSettings()
                val canShowOverlay = !settings.floatOverOtherApps || PermissionHelper.canDrawOverlays(context)
                val shouldRestart = settings.autoStartAfterReboot &&
                    settings.tickerWasRunning &&
                    !settings.userStoppedTicker &&
                    canShowOverlay

                if (shouldRestart) {
                    try {
                        FloatingNewsService.start(context)
                    } catch (_: Exception) {
                        // Android 12-15+ ForegroundServiceStartNotAllowedException on restricted OEM devices
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
