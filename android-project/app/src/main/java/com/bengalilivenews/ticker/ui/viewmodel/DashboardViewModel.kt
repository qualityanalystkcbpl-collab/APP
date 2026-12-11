package com.bengalilivenews.ticker.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bengalilivenews.ticker.BengaliTickerApp
import com.bengalilivenews.ticker.model.FontSizeOption
import com.bengalilivenews.ticker.model.ServiceRuntimeState
import com.bengalilivenews.ticker.model.TickerHeightOption
import com.bengalilivenews.ticker.model.TickerPosition
import com.bengalilivenews.ticker.model.TickerSettings
import com.bengalilivenews.ticker.model.TickerSpeed
import com.bengalilivenews.ticker.model.TickerTheme
import com.bengalilivenews.ticker.model.WeatherState
import com.bengalilivenews.ticker.service.FloatingNewsService
import com.bengalilivenews.ticker.service.ServiceStateHolder
import com.bengalilivenews.ticker.util.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionUiState(
    val canDrawOverlays: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val hasLocationPermission: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = false
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BengaliTickerApp
    private val settingsRepo = app.settingsRepository
    private val newsRepo = app.newsRepository
    private val weatherRepo = app.weatherRepository

    val settings: StateFlow<TickerSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TickerSettings())

    val weatherState: StateFlow<WeatherState> = settingsRepo.weatherFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeatherState())

    val runtimeState: StateFlow<ServiceRuntimeState> = ServiceStateHolder.state

    private val _permissions = MutableStateFlow(PermissionUiState())
    val permissions: StateFlow<PermissionUiState> = _permissions.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        refreshPermissionStatus()
        loadInitialData()
    }

    fun refreshPermissionStatus() {
        val canOverlay = PermissionHelper.canDrawOverlays(app)
        _permissions.value = PermissionUiState(
            canDrawOverlays = canOverlay,
            hasNotificationPermission = PermissionHelper.hasNotificationPermission(app),
            hasLocationPermission = PermissionHelper.hasLocationPermission(app),
            isBatteryOptimizationIgnored = PermissionHelper.isIgnoringBatteryOptimizations(app)
        )
        viewModelScope.launch {
            ensureTickerServiceActiveIfEligible()
        }
    }

    private suspend fun ensureTickerServiceActiveIfEligible() {
        val currentSettings = settingsRepo.getSettings()
        if (!runtimeState.value.isServiceRunning &&
            !currentSettings.userStoppedTicker &&
            currentSettings.floatOverOtherApps &&
            PermissionHelper.canDrawOverlays(app)
        ) {
            settingsRepo.setTickerWasRunning(true)
            FloatingNewsService.start(app)
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            settingsRepo.evaluateScheduledThemeChange()
            val (cached, ts) = newsRepo.loadCachedArticles()
            val cachedWeather = settingsRepo.getCachedWeather()
            ServiceStateHolder.update {
                it.copy(
                    articles = cached,
                    lastRefreshMillis = ts,
                    weather = cachedWeather
                )
            }

            ensureTickerServiceActiveIfEligible()

            val currentSettings = settingsRepo.getSettings()
            val intervalMs = currentSettings.refreshIntervalMinutes * 60_000L
            val isCacheStale = cached.isEmpty() || (System.currentTimeMillis() - ts) >= intervalMs
            if (isCacheStale) {
                manualRefresh()
            } else {
                val updatedWeather = weatherRepo.refreshWeatherIfNeeded(currentSettings.manualCityName)
                ServiceStateHolder.update { it.copy(weather = updatedWeather) }
            }
        }
    }

    fun startTickerService() {
        viewModelScope.launch {
            settingsRepo.setUserStoppedTicker(false)
            settingsRepo.setTickerWasRunning(true)
            FloatingNewsService.start(app)
        }
    }

    fun stopTickerService() {
        viewModelScope.launch {
            settingsRepo.setUserStoppedTicker(true)
            settingsRepo.setTickerWasRunning(false)
            FloatingNewsService.stop(app)
        }
    }

    fun setFloatOverOtherApps(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFloatOverOtherApps(enabled)
            if (enabled && PermissionHelper.canDrawOverlays(app)) {
                settingsRepo.setUserStoppedTicker(false)
                settingsRepo.setTickerWasRunning(true)
                if (!runtimeState.value.isServiceRunning) {
                    FloatingNewsService.start(app)
                }
            }
        }
    }

    fun togglePause() {
        viewModelScope.launch {
            settingsRepo.setPaused(!settings.value.isPaused)
        }
    }

    fun setBreakingNewsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setBreakingNewsEnabled(enabled)
        }
    }

    fun setAutoStartAfterReboot(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoStartAfterReboot(enabled)
        }
    }

    fun selectTheme(theme: TickerTheme) {
        viewModelScope.launch {
            settingsRepo.updateTheme(theme)
        }
    }

    fun setAutoThemeRotateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoThemeRotateEnabled(enabled)
        }
    }

    fun selectSpeed(speed: TickerSpeed) {
        viewModelScope.launch {
            settingsRepo.updateSpeed(speed)
        }
    }

    fun selectFontSize(size: FontSizeOption) {
        viewModelScope.launch {
            settingsRepo.updateFontSize(size)
        }
    }

    fun selectTickerHeight(height: TickerHeightOption) {
        viewModelScope.launch {
            settingsRepo.updateTickerHeight(height)
        }
    }

    fun selectPosition(position: TickerPosition) {
        viewModelScope.launch {
            settingsRepo.updatePosition(position, -1)
        }
    }

    fun toggleSource(sourceId: String, enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.toggleSource(sourceId, enabled)
        }
    }

    fun updateCustomColors(bgHex: String, textHex: String) {
        viewModelScope.launch {
            settingsRepo.updateCustomColors(bgHex, textHex)
        }
    }

    fun setBackgroundOpacityPercent(percent: Int) {
        viewModelScope.launch {
            settingsRepo.setBackgroundOpacityPercent(percent)
        }
    }

    fun updateBreakingDuration(seconds: Int) {
        viewModelScope.launch {
            settingsRepo.setBreakingDurationSeconds(seconds)
        }
    }

    fun updateRefreshIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.setRefreshIntervalMinutes(minutes)
            app.scheduleBackgroundSync(minutes)
        }
    }

    fun setSoundNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setSoundNotificationEnabled(enabled)
        }
    }

    fun selectManualCity(cityName: String) {
        viewModelScope.launch {
            settingsRepo.setManualCityName(cityName)
            val updated = weatherRepo.refreshWeatherIfNeeded(cityName, forceRefresh = true)
            ServiceStateHolder.update { it.copy(weather = updated) }
        }
    }

    fun refreshWeatherNow() {
        viewModelScope.launch {
            val updated = weatherRepo.refreshWeatherIfNeeded(
                manualCityName = settings.value.manualCityName,
                forceRefresh = true
            )
            ServiceStateHolder.update { it.copy(weather = updated) }
        }
    }

    fun triggerTestBreakingAnimation() {
        if (runtimeState.value.isServiceRunning) {
            FloatingNewsService.sendAction(app, FloatingNewsService.ACTION_TEST_BREAKING)
        } else {
            viewModelScope.launch {
                val sample = runtimeState.value.articles.firstOrNull()
                    ?: com.bengalilivenews.ticker.model.NewsArticle(
                        id = "test_breaking_${System.currentTimeMillis()}",
                        title = "ব্রেকিং নিউজ টেস্ট: আপনার বাংলা নিউজ টিকার সঠিকভাবে কাজ করছে",
                        url = "https://feeds.bbci.co.uk/bengali",
                        sourceId = com.bengalilivenews.ticker.model.NewsSourceId.GOOGLE_NEWS_BREAKING.id,
                        sourceName = "Breaking Alert Test",
                        publishedAtMillis = System.currentTimeMillis(),
                        publishedDisplay = "Just now",
                        breakingClassification = com.bengalilivenews.ticker.model.BreakingClassification.VERIFIED
                    )
                val durationSec = settings.value.breakingDurationSeconds.coerceIn(5, 20)
                val event = com.bengalilivenews.ticker.model.BreakingNewsEvent(
                    article = sample.copy(breakingClassification = com.bengalilivenews.ticker.model.BreakingClassification.VERIFIED),
                    isTestAlert = true,
                    durationSeconds = durationSec
                )
                ServiceStateHolder.update { it.copy(activeBreakingEvent = event) }
                kotlinx.coroutines.delay(durationSec * 1000L)
                ServiceStateHolder.update { state ->
                    if (state.activeBreakingEvent?.triggeredAtMillis == event.triggeredAtMillis) {
                        state.copy(activeBreakingEvent = null)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun manualRefresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                if (runtimeState.value.isServiceRunning) {
                    FloatingNewsService.sendAction(app, FloatingNewsService.ACTION_MANUAL_REFRESH)
                } else {
                    val result = newsRepo.refreshNews(settings.value.enabledSourceIds)
                    val weather = weatherRepo.refreshWeatherIfNeeded(
                        manualCityName = settings.value.manualCityName,
                        forceRefresh = true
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
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }
}
