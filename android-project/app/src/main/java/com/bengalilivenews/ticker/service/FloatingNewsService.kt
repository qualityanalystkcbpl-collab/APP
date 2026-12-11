package com.bengalilivenews.ticker.service

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.bengalilivenews.ticker.BengaliTickerApp
import com.bengalilivenews.ticker.MainActivity
import com.bengalilivenews.ticker.R
import com.bengalilivenews.ticker.data.NewsRepository
import com.bengalilivenews.ticker.data.SettingsRepository
import com.bengalilivenews.ticker.data.WeatherRepository
import com.bengalilivenews.ticker.receiver.RestartServiceReceiver
import com.bengalilivenews.ticker.model.BreakingClassification
import com.bengalilivenews.ticker.model.BreakingNewsEvent
import com.bengalilivenews.ticker.model.NewsArticle
import com.bengalilivenews.ticker.model.NewsSourceId
import com.bengalilivenews.ticker.model.ServiceRuntimeState
import com.bengalilivenews.ticker.model.TickerSettings
import com.bengalilivenews.ticker.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object ServiceStateHolder {
    private val _state = MutableStateFlow(ServiceRuntimeState())
    val state: StateFlow<ServiceRuntimeState> = _state.asStateFlow()

    private val _isAppInForeground = MutableStateFlow(false)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    fun update(transform: (ServiceRuntimeState) -> ServiceRuntimeState) {
        _state.update(transform)
    }

    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
    }
}

class FloatingNewsService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var newsRepository: NewsRepository
    private lateinit var weatherRepository: WeatherRepository
    private lateinit var overlayManager: OverlayManager

    private var refreshLoopJob: Job? = null
    private var themeRotationLoopJob: Job? = null
    private var breakingClearJob: Job? = null
    private var latestSettings: TickerSettings = TickerSettings()
    private val isRefreshingNow = AtomicBoolean(false)
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var screenWakeReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as BengaliTickerApp
        settingsRepository = app.settingsRepository
        newsRepository = app.newsRepository
        weatherRepository = app.weatherRepository

        overlayManager = OverlayManager(
            context = this,
            onPositionDragged = { pos, yPx ->
                serviceScope.launch {
                    settingsRepository.updatePosition(pos, yPx)
                }
            }
        )

        startForegroundSafely()
        observeSettingsAndCache()
        startPeriodicRefreshLoop()
        startThemeRotationLoop()
        registerNetworkAndScreenTriggers()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    settingsRepository.setTickerWasRunning(false)
                    settingsRepository.setUserStoppedTicker(true)
                    cancelScheduledRestart(this@FloatingNewsService)
                    cancelScheduledRefreshAlarm(this@FloatingNewsService)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                serviceScope.launch {
                    settingsRepository.setPaused(!latestSettings.isPaused)
                }
            }
            ACTION_TOGGLE_FLOAT_OVER_APPS -> {
                serviceScope.launch {
                    settingsRepository.setFloatOverOtherApps(!latestSettings.floatOverOtherApps)
                }
            }
            ACTION_MANUAL_REFRESH -> {
                serviceScope.launch {
                    performNewsAndWeatherRefresh(forceWeather = true)
                }
            }
            ACTION_BACKGROUND_REFRESH -> {
                serviceScope.launch {
                    refreshIfStaleOrOffline(minAgeMs = 30_000L)
                }
            }
            ACTION_SYNC_FROM_CACHE -> {
                serviceScope.launch {
                    syncOverlayFromCache()
                }
            }
            ACTION_TEST_BREAKING -> {
                triggerTestBreakingNews()
            }
            else -> {
                serviceScope.launch {
                    settingsRepository.setTickerWasRunning(true)
                    settingsRepository.setUserStoppedTicker(false)
                    cancelScheduledRestart(this@FloatingNewsService)
                    val intervalMs = settingsRepository.getSettings().refreshIntervalMinutes.coerceIn(5, 720) * 60_000L
                    refreshIfStaleOrOffline(minAgeMs = intervalMs)
                }
            }
        }

        return START_STICKY
    }

    private suspend fun syncOverlayFromCache() {
        val settings = settingsRepository.getSettings()
        latestSettings = settings
        val (cached, ts) = newsRepository.loadCachedArticles()
        val cachedWeather = settingsRepository.getCachedWeather()
        ServiceStateHolder.update {
            it.copy(
                articles = if (cached.isNotEmpty()) cached else it.articles,
                lastRefreshMillis = if (ts > 0L) ts else it.lastRefreshMillis,
                weather = cachedWeather
            )
        }
        if (shouldDisplayFloatingOverlay(settings)) {
            overlayManager.showOrUpdate(
                settings = settings,
                articles = ServiceStateHolder.state.value.articles,
                weather = ServiceStateHolder.state.value.weather
            )
        } else {
            overlayManager.hide()
        }
        updateNotification(settings.isPaused)
    }

    private fun startForegroundSafely() {
        val notification = buildNotification(isPaused = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        ServiceStateHolder.update { it.copy(isServiceRunning = true) }
    }

    private fun observeSettingsAndCache() {
        serviceScope.launch {
            val (cached, cachedTs) = newsRepository.loadCachedArticles()
            val cachedWeather = settingsRepository.getCachedWeather()
            ServiceStateHolder.update {
                it.copy(
                    articles = if (cached.isNotEmpty()) cached else it.articles,
                    lastRefreshMillis = if (cachedTs > 0L) cachedTs else it.lastRefreshMillis,
                    weather = cachedWeather
                )
            }

            combine(
                settingsRepository.settingsFlow,
                ServiceStateHolder.isAppInForeground
            ) { settings, appInForeground ->
                settings to appInForeground
            }.collect { (settings, appInForeground) ->
                val intervalChanged = settings.refreshIntervalMinutes != latestSettings.refreshIntervalMinutes
                val sourcesChanged = settings.enabledSourceIds != latestSettings.enabledSourceIds
                val cityChanged = settings.manualCityName != latestSettings.manualCityName
                latestSettings = settings

                ServiceStateHolder.update {
                    it.copy(
                        isServiceRunning = true,
                        isPaused = settings.isPaused,
                        isFloatOverAppsEnabled = settings.floatOverOtherApps
                    )
                }

                if (shouldDisplayFloatingOverlay(settings, appInForeground)) {
                    overlayManager.showOrUpdate(
                        settings = settings,
                        articles = ServiceStateHolder.state.value.articles,
                        weather = ServiceStateHolder.state.value.weather
                    )
                } else {
                    overlayManager.hide()
                }

                updateNotification(settings.isPaused)

                if (intervalChanged) {
                    startPeriodicRefreshLoop()
                }
                if (sourcesChanged || cityChanged) {
                    performNewsAndWeatherRefresh(forceWeather = cityChanged)
                }
            }
        }
    }

    private fun shouldDisplayFloatingOverlay(
        settings: TickerSettings,
        appInForeground: Boolean = ServiceStateHolder.isAppInForeground.value
    ): Boolean {
        return !appInForeground &&
            settings.floatOverOtherApps &&
            PermissionHelper.canDrawOverlays(this@FloatingNewsService)
    }

    /**
     * Independent 2-hour theme rotation loop.
     * Persists nextThemeChangeAtMillis in DataStore so themes never change on news refresh
     * and remain intact across app reopens and phone reboots until the scheduled time.
     */
    private fun startThemeRotationLoop() {
        themeRotationLoopJob?.cancel()
        themeRotationLoopJob = serviceScope.launch {
            while (isActive) {
                val nextChangeAt = settingsRepository.evaluateScheduledThemeChange()
                val delayMs = (nextChangeAt - System.currentTimeMillis()).coerceIn(60_000L, 2L * 60L * 60L * 1000L)
                delay(delayMs)
            }
        }
    }

    private fun registerNetworkAndScreenTriggers() {
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            connectivityManager = cm
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    serviceScope.launch {
                        val lastErr = ServiceStateHolder.state.value.lastError
                        val intervalMs = latestSettings.refreshIntervalMinutes.coerceIn(5, 720) * 60_000L
                        val minAge = if (lastErr != null) 15_000L else intervalMs
                        refreshIfStaleOrOffline(minAgeMs = minAge)
                    }
                }
            }
            networkCallback = callback
            cm?.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {}

        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    serviceScope.launch {
                        val intervalMs = latestSettings.refreshIntervalMinutes.coerceIn(5, 720) * 60_000L
                        refreshIfStaleOrOffline(minAgeMs = intervalMs)
                    }
                }
            }
            screenWakeReceiver = receiver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(receiver, filter)
            }
        } catch (_: Exception) {}
    }

    private suspend fun refreshIfStaleOrOffline(minAgeMs: Long) {
        val settings = settingsRepository.getSettings()
        latestSettings = settings
        val (cached, lastSavedTs) = newsRepository.loadCachedArticles()
        val lastTs = maxOf(lastSavedTs, ServiceStateHolder.state.value.lastRefreshMillis)
        val ageMs = System.currentTimeMillis() - lastTs
        val hasError = ServiceStateHolder.state.value.lastError != null
        val intervalMs = settings.refreshIntervalMinutes.coerceIn(5, 720) * 60_000L

        if (cached.isEmpty() || lastTs == 0L || ageMs >= minAgeMs || hasError) {
            val ok = performNewsAndWeatherRefresh(forceWeather = false)
            scheduleBackgroundRefreshAlarm(
                this@FloatingNewsService,
                if (ok) intervalMs else RETRY_OFFLINE_DELAY_MS
            )
        } else {
            scheduleBackgroundRefreshAlarm(
                this@FloatingNewsService,
                (intervalMs - ageMs).coerceAtLeast(60_000L)
            )
        }
    }

    private fun startPeriodicRefreshLoop() {
        refreshLoopJob?.cancel()
        refreshLoopJob = serviceScope.launch {
            val initialSettings = settingsRepository.getSettings()
            latestSettings = initialSettings
            val (_, lastSavedTs) = newsRepository.loadCachedArticles()
            val initialIntervalMs = initialSettings.refreshIntervalMinutes.coerceIn(5, 720) * 60_000L
            val ageMs = System.currentTimeMillis() - lastSavedTs

            if (lastSavedTs == 0L || ageMs >= initialIntervalMs) {
                val ok = performNewsAndWeatherRefresh(forceWeather = false)
                val firstWait = if (ok) initialIntervalMs else RETRY_OFFLINE_DELAY_MS
                scheduleBackgroundRefreshAlarm(this@FloatingNewsService, firstWait)
                delay(firstWait)
            } else {
                val weather = runCatching {
                    weatherRepository.refreshWeatherIfNeeded(initialSettings.manualCityName)
                }.getOrNull()
                if (weather != null) {
                    ServiceStateHolder.update { it.copy(weather = weather) }
                }
                val remainingMs = (initialIntervalMs - ageMs).coerceAtLeast(60_000L)
                scheduleBackgroundRefreshAlarm(this@FloatingNewsService, remainingMs)
                delay(remainingMs)
            }

            while (isActive) {
                val ok = performNewsAndWeatherRefresh(forceWeather = false)
                val nextIntervalMs = latestSettings.refreshIntervalMinutes.coerceIn(5, 720) * 60_000L
                val waitMs = if (ok) nextIntervalMs else RETRY_OFFLINE_DELAY_MS
                scheduleBackgroundRefreshAlarm(this@FloatingNewsService, waitMs)
                delay(waitMs)
            }
        }
    }

    private suspend fun performNewsAndWeatherRefresh(forceWeather: Boolean): Boolean {
        if (!isRefreshingNow.compareAndSet(false, true)) {
            return true
        }
        try {
            val settings = settingsRepository.getSettings()
            latestSettings = settings
            val result = newsRepository.refreshNews(settings.enabledSourceIds)
            val weather = weatherRepository.refreshWeatherIfNeeded(
                manualCityName = settings.manualCityName,
                forceRefresh = forceWeather
            )

            ServiceStateHolder.update {
                it.copy(
                    articles = result.articles,
                    feedSummaries = result.summaries,
                    lastRefreshMillis = result.fetchedAtMillis,
                    weather = weather,
                    lastError = if (result.fromCacheOnly) "Offline — showing cached Bengali headlines" else null
                )
            }

            if (shouldDisplayFloatingOverlay(settings)) {
                overlayManager.showOrUpdate(settings, result.articles, weather)
            } else {
                overlayManager.hide()
            }
            updateNotification(settings.isPaused)

            val breaking = result.newlyDiscoveredBreaking
            if (breaking != null && settings.breakingNewsEnabled) {
                val event = BreakingNewsEvent(
                    article = breaking,
                    isTestAlert = false,
                    durationSeconds = settings.breakingDurationSeconds
                )
                publishBreakingEvent(event, settings)
            }
            return !result.fromCacheOnly
        } catch (_: Exception) {
            return false
        } finally {
            isRefreshingNow.set(false)
        }
    }

    private fun triggerTestBreakingNews() {
        val currentArticles = ServiceStateHolder.state.value.articles
        val sample = currentArticles.firstOrNull() ?: NewsArticle(
            id = "test_breaking_${System.currentTimeMillis()}",
            title = "ব্রেকিং নিউজ টেস্ট: আপনার বাংলা নিউজ টিকার সঠিকভাবে কাজ করছে",
            url = "https://feeds.bbci.co.uk/bengali",
            sourceId = NewsSourceId.GOOGLE_NEWS_BREAKING.id,
            sourceName = "Breaking Alert Test",
            publishedAtMillis = System.currentTimeMillis(),
            publishedDisplay = "Just now",
            breakingClassification = BreakingClassification.VERIFIED
        )

        val event = BreakingNewsEvent(
            article = sample.copy(breakingClassification = BreakingClassification.VERIFIED),
            isTestAlert = true,
            durationSeconds = latestSettings.breakingDurationSeconds
        )
        publishBreakingEvent(event, latestSettings)
    }

    private fun publishBreakingEvent(event: BreakingNewsEvent, settings: TickerSettings) {
        ServiceStateHolder.update { it.copy(activeBreakingEvent = event) }
        if (shouldDisplayFloatingOverlay(settings)) {
            overlayManager.triggerBreakingNews(event)
        }
        breakingClearJob?.cancel()
        breakingClearJob = serviceScope.launch {
            delay(event.durationSeconds.coerceIn(5, 20) * 1000L)
            ServiceStateHolder.update { state ->
                if (state.activeBreakingEvent?.triggeredAtMillis == event.triggeredAtMillis) {
                    state.copy(activeBreakingEvent = null)
                } else {
                    state
                }
            }
        }
    }

    private fun updateNotification(isPaused: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(isPaused))
    }

    private fun buildNotification(isPaused: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingNewsService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleOverlayIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, FloatingNewsService::class.java).setAction(ACTION_TOGGLE_FLOAT_OVER_APPS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, FloatingNewsService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (isPaused) {
            getString(R.string.notification_paused)
        } else {
            getString(R.string.notification_title)
        }

        val count = ServiceStateHolder.state.value.articles.size
        val modeNote = if (latestSettings.floatOverOtherApps) "Overlay ON" else "In-App Only"
        val mins = latestSettings.refreshIntervalMinutes.coerceIn(5, 720)
        val freqLabel = if (mins < 60) "${mins}m" else "${mins / 60}h"
        val contentText = if (count > 0) {
            "$count headlines • $modeNote • Refreshes every $freqLabel"
        } else {
            "Fetching live Bengali headlines..."
        }

        return NotificationCompat.Builder(this, BengaliTickerApp.CHANNEL_SERVICE_ID)
            .setSmallIcon(R.drawable.ic_ticker_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, if (isPaused) "Resume" else "Pause", pauseIntent)
            .addAction(0, if (latestSettings.floatOverOtherApps) "Overlay Off" else "Overlay On", toggleOverlayIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        ServiceStateHolder.setAppInForeground(false)
        if (latestSettings.tickerWasRunning &&
            !latestSettings.userStoppedTicker &&
            latestSettings.floatOverOtherApps &&
            PermissionHelper.canDrawOverlays(this)
        ) {
            scheduleServiceRestart(applicationContext)
            val intervalMs = latestSettings.refreshIntervalMinutes.coerceIn(5, 720) * 60_000L
            scheduleBackgroundRefreshAlarm(applicationContext, intervalMs)
            overlayManager.showOrUpdate(
                settings = latestSettings,
                articles = ServiceStateHolder.state.value.articles,
                weather = ServiceStateHolder.state.value.weather
            )
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        refreshLoopJob?.cancel()
        themeRotationLoopJob?.cancel()
        breakingClearJob?.cancel()
        try {
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
        } catch (_: Exception) {}
        networkCallback = null
        try {
            screenWakeReceiver?.let { unregisterReceiver(it) }
        } catch (_: Exception) {}
        screenWakeReceiver = null
        overlayManager.hide()
        ServiceStateHolder.update { it.copy(isServiceRunning = false) }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val NOTIFICATION_ID = 1001
        private const val RESTART_REQUEST_CODE = 2002
        private const val REFRESH_ALARM_REQUEST_CODE = 2003
        private const val RETRY_OFFLINE_DELAY_MS = 90_000L

        const val ACTION_START = "com.bengalilivenews.ticker.ACTION_START"
        const val ACTION_STOP = "com.bengalilivenews.ticker.ACTION_STOP"
        const val ACTION_TOGGLE_PAUSE = "com.bengalilivenews.ticker.ACTION_TOGGLE_PAUSE"
        const val ACTION_TOGGLE_FLOAT_OVER_APPS = "com.bengalilivenews.ticker.ACTION_TOGGLE_FLOAT_OVER_APPS"
        const val ACTION_MANUAL_REFRESH = "com.bengalilivenews.ticker.ACTION_MANUAL_REFRESH"
        const val ACTION_BACKGROUND_REFRESH = "com.bengalilivenews.ticker.ACTION_BACKGROUND_REFRESH"
        const val ACTION_SYNC_FROM_CACHE = "com.bengalilivenews.ticker.ACTION_SYNC_FROM_CACHE"
        const val ACTION_TEST_BREAKING = "com.bengalilivenews.ticker.ACTION_TEST_BREAKING"

        fun scheduleBackgroundRefreshAlarm(context: Context, delayMs: Long) {
            try {
                val alarmIntent = Intent(context, RestartServiceReceiver::class.java).apply {
                    action = RestartServiceReceiver.ACTION_ALARM_REFRESH
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    REFRESH_ALARM_REQUEST_CODE,
                    alarmIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + delayMs.coerceAtLeast(60_000L),
                    pendingIntent
                )
            } catch (_: Exception) {}
        }

        fun cancelScheduledRefreshAlarm(context: Context) {
            try {
                val alarmIntent = Intent(context, RestartServiceReceiver::class.java).apply {
                    action = RestartServiceReceiver.ACTION_ALARM_REFRESH
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    REFRESH_ALARM_REQUEST_CODE,
                    alarmIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
                )
                if (pendingIntent != null) {
                    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    alarmManager.cancel(pendingIntent)
                    pendingIntent.cancel()
                }
            } catch (_: Exception) {}
        }

        fun scheduleServiceRestart(context: Context) {
            try {
                val restartIntent = Intent(context, RestartServiceReceiver::class.java)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    RESTART_REQUEST_CODE,
                    restartIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + 800L,
                    pendingIntent
                )
            } catch (_: Exception) {}
        }

        fun cancelScheduledRestart(context: Context) {
            try {
                val restartIntent = Intent(context, RestartServiceReceiver::class.java)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    RESTART_REQUEST_CODE,
                    restartIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
                )
                if (pendingIntent != null) {
                    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    alarmManager.cancel(pendingIntent)
                    pendingIntent.cancel()
                }
            } catch (_: Exception) {}
        }

        fun start(context: Context) {
            val intent = Intent(context, FloatingNewsService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(Intent(context, FloatingNewsService::class.java).setAction(ACTION_STOP))
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, FloatingNewsService::class.java).setAction(action)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
