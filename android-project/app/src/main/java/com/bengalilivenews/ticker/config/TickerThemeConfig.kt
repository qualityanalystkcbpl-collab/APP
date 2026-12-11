package com.bengalilivenews.ticker.config

import android.graphics.Color
import com.bengalilivenews.ticker.model.TickerTheme

/**
 * Central colour theme configuration and 2-hour automatic rotation schedule.
 * Accessible high-contrast pairings only:
 * 1. Red + Yellow
 * 2. Blue + White
 * 3. Orange + Black
 * 4. Purple + White
 */
object TickerThemeConfig {
    const val THEME_ROTATION_INTERVAL_MS: Long = 2L * 60L * 60L * 1000L

    val cyclicThemes: List<TickerTheme> = listOf(
        TickerTheme.BREAKING_RED_YELLOW,
        TickerTheme.LATEST_BLUE_WHITE,
        TickerTheme.IMPORTANT_ORANGE_BLACK,
        TickerTheme.GENERAL_PURPLE_WHITE
    )

    fun nextCyclicTheme(current: TickerTheme): TickerTheme {
        val idx = cyclicThemes.indexOf(current)
        return if (idx == -1) {
            cyclicThemes.first()
        } else {
            cyclicThemes[(idx + 1) % cyclicThemes.size]
        }
    }

    data class ThemePalette(
        val gradientStart: Int,
        val gradientMid: Int,
        val gradientEnd: Int,
        val textColor: Int,
        val badgeBg: Int,
        val badgeText: Int,
        val glowBorderColor: Int
    )

    fun resolvePalette(
        theme: TickerTheme,
        customBgHex: String,
        customTextHex: String
    ): ThemePalette {
        if (theme == TickerTheme.CUSTOM) {
            val bg = runCatching { Color.parseColor(customBgHex) }
                .getOrDefault(Color.parseColor("#111827"))
            val fg = runCatching { Color.parseColor(customTextHex) }
                .getOrDefault(Color.WHITE)
            return ThemePalette(
                gradientStart = bg,
                gradientMid = bg,
                gradientEnd = bg,
                textColor = fg,
                badgeBg = Color.parseColor("#1E293B"),
                badgeText = fg,
                glowBorderColor = Color.parseColor("#64748B")
            )
        }

        return ThemePalette(
            gradientStart = theme.gradientStartColor,
            gradientMid = theme.gradientMidColor,
            gradientEnd = theme.gradientEndColor,
            textColor = theme.textColor,
            badgeBg = theme.badgeBgColor,
            badgeText = theme.badgeTextColor,
            glowBorderColor = theme.glowBorderColor
        )
    }
}
