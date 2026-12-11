package com.bengalilivenews.ticker.model

import android.graphics.Color
import com.bengalilivenews.ticker.config.RssFeedConfig

enum class NewsSourceId(
    val id: String,
    val displayName: String,
    val bengaliName: String,
    val feedUrl: String,
    val isBreakingCandidateFeed: Boolean = false
) {
    ABP_ANANDA(
        id = RssFeedConfig.feeds[0].id,
        displayName = RssFeedConfig.feeds[0].displayName,
        bengaliName = RssFeedConfig.feeds[0].bengaliName,
        feedUrl = RssFeedConfig.feeds[0].feedUrl
    ),
    BBC_BENGALI(
        id = RssFeedConfig.feeds[1].id,
        displayName = RssFeedConfig.feeds[1].displayName,
        bengaliName = RssFeedConfig.feeds[1].bengaliName,
        feedUrl = RssFeedConfig.feeds[1].feedUrl
    ),
    ONEINDIA_BENGALI(
        id = RssFeedConfig.feeds[2].id,
        displayName = RssFeedConfig.feeds[2].displayName,
        bengaliName = RssFeedConfig.feeds[2].bengaliName,
        feedUrl = RssFeedConfig.feeds[2].feedUrl
    ),
    GOOGLE_NEWS_BREAKING(
        id = RssFeedConfig.feeds[3].id,
        displayName = RssFeedConfig.feeds[3].displayName,
        bengaliName = RssFeedConfig.feeds[3].bengaliName,
        feedUrl = RssFeedConfig.feeds[3].feedUrl,
        isBreakingCandidateFeed = RssFeedConfig.feeds[3].isBreakingCandidateFeed
    ),
    GOOGLE_NEWS_WEST_BENGAL(
        id = RssFeedConfig.feeds[4].id,
        displayName = RssFeedConfig.feeds[4].displayName,
        bengaliName = RssFeedConfig.feeds[4].bengaliName,
        feedUrl = RssFeedConfig.feeds[4].feedUrl
    );

    companion object {
        fun fromId(id: String): NewsSourceId? = entries.find { it.id == id }
        fun defaultEnabledIds(): Set<String> = entries.map { it.id }.toSet()
    }
}

enum class BreakingClassification {
    NONE,
    CANDIDATE,
    VERIFIED
}

data class NewsArticle(
    val id: String,
    val title: String,
    val url: String,
    val sourceId: String,
    val sourceName: String,
    val publishedAtMillis: Long,
    val publishedDisplay: String,
    val breakingClassification: BreakingClassification = BreakingClassification.NONE
)

enum class TickerTheme(
    val label: String,
    val subtitle: String,
    val gradientStartColor: Int,
    val gradientMidColor: Int,
    val gradientEndColor: Int,
    val textColor: Int,
    val badgeBgColor: Int,
    val badgeTextColor: Int,
    val glowBorderColor: Int
) {
    BREAKING_RED_YELLOW(
        label = "Red + Yellow",
        subtitle = "High Contrast Crimson",
        gradientStartColor = Color.parseColor("#991B1B"),
        gradientMidColor = Color.parseColor("#C81E1E"),
        gradientEndColor = Color.parseColor("#7F1D1D"),
        textColor = Color.parseColor("#FEF08A"),
        badgeBgColor = Color.parseColor("#FACC15"),
        badgeTextColor = Color.parseColor("#7F1D1D"),
        glowBorderColor = Color.parseColor("#FDE047")
    ),
    LATEST_BLUE_WHITE(
        label = "Blue + White",
        subtitle = "Broadcast Sapphire",
        gradientStartColor = Color.parseColor("#0F295C"),
        gradientMidColor = Color.parseColor("#1D4ED8"),
        gradientEndColor = Color.parseColor("#1E3A8A"),
        textColor = Color.parseColor("#FFFFFF"),
        badgeBgColor = Color.parseColor("#0B1F47"),
        badgeTextColor = Color.parseColor("#FFFFFF"),
        glowBorderColor = Color.parseColor("#93C5FD")
    ),
    IMPORTANT_ORANGE_BLACK(
        label = "Orange + Black",
        subtitle = "Amber Alert Contrast",
        gradientStartColor = Color.parseColor("#EA580C"),
        gradientMidColor = Color.parseColor("#FB923C"),
        gradientEndColor = Color.parseColor("#F97316"),
        textColor = Color.parseColor("#09090B"),
        badgeBgColor = Color.parseColor("#09090B"),
        badgeTextColor = Color.parseColor("#FDBA74"),
        glowBorderColor = Color.parseColor("#FED7AA")
    ),
    GENERAL_PURPLE_WHITE(
        label = "Purple + White",
        subtitle = "Royal Evening",
        gradientStartColor = Color.parseColor("#4C1D95"),
        gradientMidColor = Color.parseColor("#7E22CE"),
        gradientEndColor = Color.parseColor("#3B0764"),
        textColor = Color.parseColor("#FFFFFF"),
        badgeBgColor = Color.parseColor("#2E1065"),
        badgeTextColor = Color.parseColor("#FFFFFF"),
        glowBorderColor = Color.parseColor("#D8B4FE")
    ),
    CUSTOM(
        label = "Custom Colours",
        subtitle = "User Defined",
        gradientStartColor = Color.parseColor("#111827"),
        gradientMidColor = Color.parseColor("#1F2937"),
        gradientEndColor = Color.parseColor("#111827"),
        textColor = Color.parseColor("#FFFFFF"),
        badgeBgColor = Color.parseColor("#1E293B"),
        badgeTextColor = Color.parseColor("#FFFFFF"),
        glowBorderColor = Color.parseColor("#64748B")
    )
}

enum class TickerSpeed(val label: String, val pxPerSecond: Float) {
    VERY_SLOW("Very Slow", 42f),
    SLOW("Slow", 70f),
    NORMAL("Normal", 115f),
    FAST("Fast", 170f),
    VERY_FAST("Very Fast", 240f)
}

enum class FontSizeOption(val label: String, val sp: Float) {
    SMALL("Small", 12.5f),
    MEDIUM("Medium", 14f),
    LARGE("Large", 15.5f)
}

enum class TickerHeightOption(val label: String, val dp: Int) {
    COMPACT("Compact", 34),
    NORMAL("Normal", 38),
    LARGE("Large", 40)
}

enum class TickerPosition(val label: String) {
    TOP("Top"),
    MIDDLE("Middle"),
    BOTTOM("Bottom"),
    CUSTOM("Dragged")
}

data class WeatherState(
    val cityName: String = "",
    val temperatureCelsius: Int? = null,
    val updatedAtMillis: Long = 0L,
    val isManualCity: Boolean = false
) {
    val hasValidTemperature: Boolean
        get() = temperatureCelsius != null

    /**
     * Compact temperature-only display (no city name, no icons, no fabricated fallback).
     */
    val badgeDisplay: String
        get() = temperatureCelsius?.let { "${it}°C" } ?: ""
}

data class CityOption(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

object PresetCities {
    val list = listOf(
        CityOption("Kolkata", 22.5726, 88.3639),
        CityOption("Howrah", 22.5958, 88.2636),
        CityOption("Siliguri", 26.7271, 88.3953),
        CityOption("Durgapur", 23.5204, 87.3119),
        CityOption("Asansol", 23.6739, 86.9524),
        CityOption("Kharagpur", 22.3460, 87.2320),
        CityOption("Dhaka", 23.8103, 90.4125),
        CityOption("New Delhi", 28.6139, 77.2090),
        CityOption("Mumbai", 19.0760, 72.8777),
        CityOption("Bengaluru", 12.9716, 77.5946)
    )
}

data class TickerSettings(
    val theme: TickerTheme = TickerTheme.BREAKING_RED_YELLOW,
    val autoThemeRotateEnabled: Boolean = true,
    val nextThemeChangeAtMillis: Long = 0L,
    val speed: TickerSpeed = TickerSpeed.VERY_SLOW,
    val fontSize: FontSizeOption = FontSizeOption.MEDIUM,
    val tickerHeight: TickerHeightOption = TickerHeightOption.NORMAL,
    val position: TickerPosition = TickerPosition.TOP,
    val customYOffsetPx: Int = -1,
    val customBgColorHex: String = "#111827",
    val customTextColorHex: String = "#FFFFFF",
    val backgroundOpacityPercent: Int = 94,
    val breakingNewsEnabled: Boolean = true,
    val breakingDurationSeconds: Int = 9,
    val refreshIntervalMinutes: Int = RssFeedConfig.DEFAULT_REFRESH_INTERVAL_MINUTES,
    val enabledSourceIds: Set<String> = NewsSourceId.defaultEnabledIds(),
    val soundNotificationEnabled: Boolean = false,
    val autoStartAfterReboot: Boolean = true,
    val floatOverOtherApps: Boolean = true,
    val tickerWasRunning: Boolean = false,
    val userStoppedTicker: Boolean = false,
    val isPaused: Boolean = false,
    val manualCityName: String = ""
)

data class BreakingNewsEvent(
    val article: NewsArticle,
    val isTestAlert: Boolean = false,
    val durationSeconds: Int = 9,
    val triggeredAtMillis: Long = System.currentTimeMillis()
)

data class FeedFetchSummary(
    val sourceId: String,
    val sourceName: String,
    val itemCount: Int,
    val success: Boolean,
    val errorMessage: String? = null
)

data class ServiceRuntimeState(
    val isServiceRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isFloatOverAppsEnabled: Boolean = true,
    val lastRefreshMillis: Long = 0L,
    val articles: List<NewsArticle> = emptyList(),
    val feedSummaries: List<FeedFetchSummary> = emptyList(),
    val weather: WeatherState = WeatherState(),
    val activeBreakingEvent: BreakingNewsEvent? = null,
    val lastError: String? = null
)
