package com.bengalilivenews.ticker.config

/**
 * Central configuration for all Bengali RSS & Atom news feeds.
 * Add or adjust feed URLs here in future app releases without modifying repository or UI code.
 */
object RssFeedConfig {
    const val DEFAULT_REFRESH_INTERVAL_MINUTES = 120
    const val MAX_CACHED_ARTICLES = 120
    const val MAX_SEEN_HEADLINE_HISTORY = 500
    const val REQUEST_CONNECT_TIMEOUT_SECONDS = 12L
    const val REQUEST_READ_TIMEOUT_SECONDS = 15L

    data class FeedDefinition(
        val id: String,
        val displayName: String,
        val bengaliName: String,
        val feedUrl: String,
        val isBreakingCandidateFeed: Boolean = false
    )

    val feeds: List<FeedDefinition> = listOf(
        FeedDefinition(
            id = "abp_ananda",
            displayName = "ABP Ananda",
            bengaliName = "এবিপি আনন্দ",
            feedUrl = "https://bengali.abplive.com/home/feed"
        ),
        FeedDefinition(
            id = "bbc_bengali",
            displayName = "BBC Bengali",
            bengaliName = "বিবিসি বাংলা",
            feedUrl = "https://feeds.bbci.co.uk/bengali/rss.xml"
        ),
        FeedDefinition(
            id = "oneindia_bengali",
            displayName = "Oneindia Bengali",
            bengaliName = "ওয়ানইন্ডিয়া বাংলা",
            feedUrl = "https://bengali.oneindia.com/rss/feeds/oneindia-bengali-fb.xml"
        ),
        FeedDefinition(
            id = "google_news_breaking",
            displayName = "Google News Breaking",
            bengaliName = "গুগল নিউজ ব্রেকিং",
            feedUrl = "https://news.google.com/rss/search?q=%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE+%E0%A6%AC%E0%A7%8D%E0%A6%B0%E0%A7%87%E0%A6%95%E0%A6%BF%E0%A6%82+%E0%A6%A8%E0%A6%BF%E0%A6%89%E0%A6%9C&hl=bn&gl=IN&ceid=IN:bn",
            isBreakingCandidateFeed = true
        ),
        FeedDefinition(
            id = "google_news_wb",
            displayName = "Google News West Bengal",
            bengaliName = "পশ্চিমবঙ্গ সংবাদ",
            feedUrl = "https://news.google.com/rss/search?q=West+Bengal&hl=bn&gl=IN&ceid=IN:bn"
        )
    )
}
