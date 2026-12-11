package com.bengalilivenews.ticker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.bengalilivenews.ticker.data.NewsRepository
import com.bengalilivenews.ticker.data.SettingsRepository
import com.bengalilivenews.ticker.data.WeatherRepository
import com.bengalilivenews.ticker.worker.NewsSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class BengaliTickerApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var newsRepository: NewsRepository
        private set
    lateinit var weatherRepository: WeatherRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        newsRepository = NewsRepository(settingsRepository)
        weatherRepository = WeatherRepository(this, settingsRepository)
        createNotificationChannels()
        appScope.launch {
            val savedInterval = runCatching {
                settingsRepository.getSettings().refreshIntervalMinutes
            }.getOrDefault(10)
            scheduleBackgroundSync(savedInterval)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val serviceChannel = NotificationChannel(
                CHANNEL_SERVICE_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            val breakingChannel = NotificationChannel(
                CHANNEL_BREAKING_ID,
                getString(R.string.notification_breaking_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when a new Bengali breaking news headline arrives"
            }

            nm.createNotificationChannel(serviceChannel)
            nm.createNotificationChannel(breakingChannel)
        }
    }

    fun scheduleBackgroundSync(intervalMinutes: Int = 10) {
        // WorkManager enforces a 15-minute minimum periodic interval; shorter intervals (5-10m) are driven by FloatingNewsService AlarmManager wakeups.
        val safeMinutes = intervalMinutes.coerceIn(15, 720).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // Automatic background cache refresh synced with user refresh interval
        val workRequest = PeriodicWorkRequestBuilder<NewsSyncWorker>(
            safeMinutes, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "bengali_news_periodic_cache",
            ExistingPeriodicWorkPolicy.UPDATE,
            workRequest
        )
    }

    companion object {
        const val CHANNEL_SERVICE_ID = "ticker_service_channel"
        const val CHANNEL_BREAKING_ID = "breaking_alert_channel"
    }
}
