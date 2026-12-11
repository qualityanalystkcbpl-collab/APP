package com.bengalilivenews.ticker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bengalilivenews.ticker.config.PreferencesMigration
import com.bengalilivenews.ticker.config.RssFeedConfig
import com.bengalilivenews.ticker.config.TickerThemeConfig
import com.bengalilivenews.ticker.model.FontSizeOption
import com.bengalilivenews.ticker.model.NewsSourceId
import com.bengalilivenews.ticker.model.TickerHeightOption
import com.bengalilivenews.ticker.model.TickerPosition
import com.bengalilivenews.ticker.model.TickerSettings
import com.bengalilivenews.ticker.model.TickerSpeed
import com.bengalilivenews.ticker.model.TickerTheme
import com.bengalilivenews.ticker.model.WeatherState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bengali_ticker_prefs",
    produceMigrations = { listOf(PreferencesMigration.createMigration()) }
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val AUTO_THEME_ROTATE = booleanPreferencesKey("auto_theme_rotate_2h")
        val NEXT_THEME_CHANGE_AT = longPreferencesKey("next_theme_change_at_ms")
        val SPEED = stringPreferencesKey("speed")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val TICKER_HEIGHT = stringPreferencesKey("ticker_height")
        val POSITION = stringPreferencesKey("position")
        val CUSTOM_Y_OFFSET = intPreferencesKey("custom_y_offset")
        val CUSTOM_BG_HEX = stringPreferencesKey("custom_bg_hex")
        val CUSTOM_TEXT_HEX = stringPreferencesKey("custom_text_hex")
        val BACKGROUND_OPACITY_PERCENT = intPreferencesKey("background_opacity_percent")
        val BREAKING_ENABLED = booleanPreferencesKey("breaking_enabled")
        val BREAKING_DURATION = intPreferencesKey("breaking_duration_sec")
        val REFRESH_INTERVAL_MINUTES = intPreferencesKey("refresh_interval_minutes")
        val ENABLED_SOURCES = stringSetPreferencesKey("enabled_sources")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val AUTO_START_REBOOT = booleanPreferencesKey("auto_start_reboot")
        val FLOAT_OVER_OTHER_APPS = booleanPreferencesKey("float_over_other_apps")
        val TICKER_WAS_RUNNING = booleanPreferencesKey("ticker_was_running")
        val USER_STOPPED_TICKER = booleanPreferencesKey("user_stopped_ticker")
        val IS_PAUSED = booleanPreferencesKey("is_paused")
        val MANUAL_CITY_NAME = stringPreferencesKey("manual_city_name")

        val SEEN_BREAKING_IDS = stringSetPreferencesKey("seen_breaking_ids")
        val CACHED_NEWS_JSON = stringPreferencesKey("cached_news_json")
        val LAST_REFRESH_MILLIS = longPreferencesKey("last_refresh_millis")

        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_TEMP_C = intPreferencesKey("weather_temp_c")
        val WEATHER_HAS_TEMP = booleanPreferencesKey("weather_has_temp")
        val WEATHER_UPDATED_AT = longPreferencesKey("weather_updated_at")
        val WEATHER_IS_MANUAL = booleanPreferencesKey("weather_is_manual")
    }

    val settingsFlow: Flow<TickerSettings> = context.dataStore.data.map { prefs ->
        TickerSettings(
            theme = prefs[Keys.THEME]?.let { runCatching { TickerTheme.valueOf(it) }.getOrNull() }
                ?: TickerTheme.BREAKING_RED_YELLOW,
            autoThemeRotateEnabled = prefs[Keys.AUTO_THEME_ROTATE] ?: true,
            nextThemeChangeAtMillis = prefs[Keys.NEXT_THEME_CHANGE_AT] ?: 0L,
            speed = prefs[Keys.SPEED]?.let { runCatching { TickerSpeed.valueOf(it) }.getOrNull() }
                ?: TickerSpeed.VERY_SLOW,
            fontSize = prefs[Keys.FONT_SIZE]?.let { runCatching { FontSizeOption.valueOf(it) }.getOrNull() }
                ?: FontSizeOption.MEDIUM,
            tickerHeight = prefs[Keys.TICKER_HEIGHT]?.let { runCatching { TickerHeightOption.valueOf(it) }.getOrNull() }
                ?: TickerHeightOption.NORMAL,
            position = prefs[Keys.POSITION]?.let { runCatching { TickerPosition.valueOf(it) }.getOrNull() }
                ?: TickerPosition.TOP,
            customYOffsetPx = prefs[Keys.CUSTOM_Y_OFFSET] ?: -1,
            customBgColorHex = prefs[Keys.CUSTOM_BG_HEX] ?: "#111827",
            customTextColorHex = prefs[Keys.CUSTOM_TEXT_HEX] ?: "#FFFFFF",
            backgroundOpacityPercent = (prefs[Keys.BACKGROUND_OPACITY_PERCENT] ?: 94).coerceIn(15, 100),
            breakingNewsEnabled = prefs[Keys.BREAKING_ENABLED] ?: true,
            breakingDurationSeconds = (prefs[Keys.BREAKING_DURATION] ?: 9).coerceIn(5, 20),
            refreshIntervalMinutes = (prefs[Keys.REFRESH_INTERVAL_MINUTES]
                ?: RssFeedConfig.DEFAULT_REFRESH_INTERVAL_MINUTES).coerceIn(30, 720),
            enabledSourceIds = prefs[Keys.ENABLED_SOURCES] ?: NewsSourceId.defaultEnabledIds(),
            soundNotificationEnabled = prefs[Keys.SOUND_ENABLED] ?: false,
            autoStartAfterReboot = prefs[Keys.AUTO_START_REBOOT] ?: true,
            floatOverOtherApps = prefs[Keys.FLOAT_OVER_OTHER_APPS] ?: true,
            tickerWasRunning = prefs[Keys.TICKER_WAS_RUNNING] ?: false,
            userStoppedTicker = prefs[Keys.USER_STOPPED_TICKER] ?: false,
            isPaused = prefs[Keys.IS_PAUSED] ?: false,
            manualCityName = prefs[Keys.MANUAL_CITY_NAME] ?: ""
        )
    }

    val weatherFlow: Flow<WeatherState> = context.dataStore.data.map { prefs ->
        val hasTemp = prefs[Keys.WEATHER_HAS_TEMP] ?: false
        WeatherState(
            cityName = prefs[Keys.WEATHER_CITY] ?: "",
            temperatureCelsius = if (hasTemp) prefs[Keys.WEATHER_TEMP_C] else null,
            updatedAtMillis = prefs[Keys.WEATHER_UPDATED_AT] ?: 0L,
            isManualCity = prefs[Keys.WEATHER_IS_MANUAL] ?: false
        )
    }

    suspend fun getSettings(): TickerSettings = settingsFlow.first()

    suspend fun getCachedWeather(): WeatherState = weatherFlow.first()

    suspend fun saveWeather(weather: WeatherState) {
        context.dataStore.edit {
            it[Keys.WEATHER_CITY] = weather.cityName
            if (weather.temperatureCelsius != null) {
                it[Keys.WEATHER_TEMP_C] = weather.temperatureCelsius
                it[Keys.WEATHER_HAS_TEMP] = true
            } else {
                it[Keys.WEATHER_HAS_TEMP] = false
            }
            it[Keys.WEATHER_UPDATED_AT] = weather.updatedAtMillis
            it[Keys.WEATHER_IS_MANUAL] = weather.isManualCity
        }
    }

    suspend fun updateTheme(theme: TickerTheme) {
        val nextChange = System.currentTimeMillis() + TickerThemeConfig.THEME_ROTATION_INTERVAL_MS
        context.dataStore.edit {
            it[Keys.THEME] = theme.name
            it[Keys.NEXT_THEME_CHANGE_AT] = nextChange
        }
    }

    suspend fun setAutoThemeRotateEnabled(enabled: Boolean) {
        val nextChange = System.currentTimeMillis() + TickerThemeConfig.THEME_ROTATION_INTERVAL_MS
        context.dataStore.edit {
            it[Keys.AUTO_THEME_ROTATE] = enabled
            if (enabled && (it[Keys.NEXT_THEME_CHANGE_AT] ?: 0L) <= 0L) {
                it[Keys.NEXT_THEME_CHANGE_AT] = nextChange
            }
        }
    }

    /**
     * Checks if the 2-hour theme rotation window has elapsed.
     * Preserves the exact theme across app reopens and reboots until scheduled change time.
     */
    suspend fun evaluateScheduledThemeChange(nowMillis: Long = System.currentTimeMillis()): Long {
        var nextScheduled = nowMillis + TickerThemeConfig.THEME_ROTATION_INTERVAL_MS
        context.dataStore.edit { prefs ->
            val autoEnabled = prefs[Keys.AUTO_THEME_ROTATE] ?: true
            val currentTheme = prefs[Keys.THEME]?.let { runCatching { TickerTheme.valueOf(it) }.getOrNull() }
                ?: TickerTheme.BREAKING_RED_YELLOW
            val scheduledAt = prefs[Keys.NEXT_THEME_CHANGE_AT] ?: 0L

            if (scheduledAt <= 0L) {
                prefs[Keys.NEXT_THEME_CHANGE_AT] = nextScheduled
                return@edit
            }

            if (!autoEnabled || currentTheme == TickerTheme.CUSTOM) {
                nextScheduled = scheduledAt
                return@edit
            }

            if (nowMillis >= scheduledAt) {
                val nextTheme = TickerThemeConfig.nextCyclicTheme(currentTheme)
                nextScheduled = nowMillis + TickerThemeConfig.THEME_ROTATION_INTERVAL_MS
                prefs[Keys.THEME] = nextTheme.name
                prefs[Keys.NEXT_THEME_CHANGE_AT] = nextScheduled
            } else {
                nextScheduled = scheduledAt
            }
        }
        return nextScheduled
    }

    suspend fun updateSpeed(speed: TickerSpeed) {
        context.dataStore.edit { it[Keys.SPEED] = speed.name }
    }

    suspend fun updateFontSize(size: FontSizeOption) {
        context.dataStore.edit { it[Keys.FONT_SIZE] = size.name }
    }

    suspend fun updateTickerHeight(height: TickerHeightOption) {
        context.dataStore.edit { it[Keys.TICKER_HEIGHT] = height.name }
    }

    suspend fun updatePosition(position: TickerPosition, yOffsetPx: Int = -1) {
        context.dataStore.edit {
            it[Keys.POSITION] = position.name
            it[Keys.CUSTOM_Y_OFFSET] = yOffsetPx
        }
    }

    suspend fun updateCustomColors(bgHex: String, textHex: String) {
        context.dataStore.edit {
            it[Keys.CUSTOM_BG_HEX] = bgHex
            it[Keys.CUSTOM_TEXT_HEX] = textHex
            it[Keys.THEME] = TickerTheme.CUSTOM.name
        }
    }

    suspend fun setBackgroundOpacityPercent(percent: Int) {
        context.dataStore.edit {
            it[Keys.BACKGROUND_OPACITY_PERCENT] = percent.coerceIn(15, 100)
        }
    }

    suspend fun setBreakingNewsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BREAKING_ENABLED] = enabled }
    }

    suspend fun setBreakingDurationSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.BREAKING_DURATION] = seconds.coerceIn(5, 20) }
    }

    suspend fun setRefreshIntervalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.REFRESH_INTERVAL_MINUTES] = minutes.coerceIn(30, 720) }
    }

    suspend fun toggleSource(sourceId: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.ENABLED_SOURCES] ?: NewsSourceId.defaultEnabledIds()).toMutableSet()
            if (enabled) current.add(sourceId) else if (current.size > 1) current.remove(sourceId)
            prefs[Keys.ENABLED_SOURCES] = current
        }
    }

    suspend fun setSoundNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setAutoStartAfterReboot(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_START_REBOOT] = enabled }
    }

    suspend fun setFloatOverOtherApps(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOAT_OVER_OTHER_APPS] = enabled }
    }

    suspend fun setTickerWasRunning(running: Boolean) {
        context.dataStore.edit { it[Keys.TICKER_WAS_RUNNING] = running }
    }

    suspend fun setUserStoppedTicker(stopped: Boolean) {
        context.dataStore.edit { it[Keys.USER_STOPPED_TICKER] = stopped }
    }

    suspend fun setPaused(paused: Boolean) {
        context.dataStore.edit { it[Keys.IS_PAUSED] = paused }
    }

    suspend fun setManualCityName(cityName: String) {
        context.dataStore.edit { it[Keys.MANUAL_CITY_NAME] = cityName.trim() }
    }

    suspend fun getSeenBreakingIds(): Set<String> {
        return context.dataStore.data.first()[Keys.SEEN_BREAKING_IDS] ?: emptySet()
    }

    suspend fun markBreakingIdsSeen(newIds: Collection<String>) {
        if (newIds.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.SEEN_BREAKING_IDS] ?: emptySet()).toMutableList()
            for (id in newIds) {
                if (!current.contains(id)) current.add(id)
            }
            val limit = RssFeedConfig.MAX_SEEN_HEADLINE_HISTORY
            val trimmed = if (current.size > limit) current.takeLast(limit) else current
            prefs[Keys.SEEN_BREAKING_IDS] = trimmed.toSet()
        }
    }

    suspend fun saveCachedNews(json: String, timestampMillis: Long) {
        context.dataStore.edit {
            it[Keys.CACHED_NEWS_JSON] = json
            it[Keys.LAST_REFRESH_MILLIS] = timestampMillis
        }
    }

    suspend fun getCachedNewsJson(): Pair<String?, Long> {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.CACHED_NEWS_JSON] to (prefs[Keys.LAST_REFRESH_MILLIS] ?: 0L)
    }
}
