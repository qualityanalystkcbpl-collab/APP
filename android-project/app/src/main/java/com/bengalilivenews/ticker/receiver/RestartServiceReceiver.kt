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
 * Revives FloatingNewsService if the user swipes the app from Recents or the OS kills the task
 * while FLOAT OVER OTHER APPS is active and the ticker was not manually stopped.
 */
class RestartServiceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? BengaliTickerApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        val isRefreshAlarm = intent?.action == ACTION_ALARM_REFRESH

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.settingsRepository.getSettings()
                val shouldRevive = settings.tickerWasRunning &&
                    !settings.userStoppedTicker &&
                    settings.floatOverOtherApps &&
                    PermissionHelper.canDrawOverlays(context)

                if (shouldRevive) {
                    try {
                        if (isRefreshAlarm) {
                            FloatingNewsService.sendAction(
                                context,
                                FloatingNewsService.ACTION_BACKGROUND_REFRESH
                            )
                        } else {
                            FloatingNewsService.start(context)
                        }
                    } catch (_: Exception) {
                        // Safely ignored if OS restricts foreground start without overlay grant
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_ALARM_REFRESH = "com.bengalilivenews.ticker.ACTION_ALARM_REFRESH"
    }
}
