package com.bengalilivenews.ticker.config

/**
 * Central animation and slim layout configuration for the Bengali news ticker.
 * All motion is tuned for smooth readability without aggressive flashing.
 */
object TickerAnimationConfig {
    const val THEME_TRANSITION_DURATION_MS = 950L
    const val FADE_TRANSITION_DURATION_MS = 320L
    const val HEADLINE_FADE_IN_DURATION_MS = 420L
    const val BORDER_GLOW_CYCLE_DURATION_MS = 6500L
    const val GRADIENT_DRIFT_CYCLE_DURATION_MS = 9000L
    const val SHINE_SWEEP_CYCLE_DURATION_MS = 5600L
    const val NEW_HEADLINE_HIGHLIGHT_DURATION_MS = 2200L

    // Rounded broadcast card geometry (full screen width edge-to-edge, 16dp rounded corners)
    const val TICKER_CORNER_RADIUS_DP = 16f
    const val TICKER_HORIZONTAL_MARGIN_DP = 0
    const val TICKER_SHADOW_TOP_PAD_DP = 2
    const val TICKER_SHADOW_BOTTOM_PAD_DP = 6
    const val TICKER_BORDER_WIDTH_DP = 1.25f

    // Bengali text readability metrics
    const val BENGALI_LETTER_SPACING = 0.015f
    const val SEPARATOR_TEXT = "   •   "
}
