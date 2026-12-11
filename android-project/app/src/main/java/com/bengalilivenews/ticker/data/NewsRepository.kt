package com.bengalilivenews.ticker.data

import com.bengalilivenews.ticker.config.RssFeedConfig
import com.bengalilivenews.ticker.model.BreakingClassification
import com.bengalilivenews.ticker.model.FeedFetchSummary
import com.bengalilivenews.ticker.model.NewsArticle
import com.bengalilivenews.ticker.model.NewsSourceId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class NewsRefreshResult(
    val articles: List<NewsArticle>,
    val summaries: List<FeedFetchSummary>,
    val newlyDiscoveredBreaking: NewsArticle?,
    val fetchedAtMillis: Long,
    val fromCacheOnly: Boolean
)

class NewsRepository(
    private val settingsRepository: SettingsRepository,
    private val rssParser: RSSParser = RSSParser()
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(RssFeedConfig.REQUEST_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(RssFeedConfig.REQUEST_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun refreshNews(enabledSourceIds: Set<String>): NewsRefreshResult = withContext(Dispatchers.IO) {
        val sourcesToFetch = NewsSourceId.entries.filter { enabledSourceIds.contains(it.id) }
            .ifEmpty { NewsSourceId.entries }

        val fetchResults = coroutineScope {
            sourcesToFetch.map { source ->
                async { fetchFeedWithRetry(source) }
            }.awaitAll()
        }

        val summaries = fetchResults.map { it.first }
        val rawArticles = fetchResults.flatMap { it.second }

        if (rawArticles.isEmpty()) {
            val cached = loadCachedArticles()
            return@withContext NewsRefreshResult(
                articles = cached.first,
                summaries = summaries,
                newlyDiscoveredBreaking = null,
                fetchedAtMillis = if (cached.second > 0L) cached.second else System.currentTimeMillis(),
                fromCacheOnly = true
            )
        }

        val merged = deduplicateAndSort(rawArticles)
        val now = System.currentTimeMillis()
        settingsRepository.saveCachedNews(serializeArticles(merged), now)

        val seenIds = settingsRepository.getSeenBreakingIds()
        val isInitialHistorySeed = seenIds.isEmpty()

        val breakingCandidate = if (isInitialHistorySeed) {
            // Seed existing headlines on first run so older news doesn't trigger false breaking popups
            settingsRepository.markBreakingIdsSeen(merged.map { it.id })
            null
        } else {
            val candidate = merged.firstOrNull { article ->
                !seenIds.contains(article.id) &&
                    (article.breakingClassification != BreakingClassification.NONE)
            }
            // Mark all newly seen headlines so they never trigger repeatedly
            settingsRepository.markBreakingIdsSeen(merged.map { it.id })
            candidate
        }

        NewsRefreshResult(
            articles = merged,
            summaries = summaries,
            newlyDiscoveredBreaking = breakingCandidate,
            fetchedAtMillis = now,
            fromCacheOnly = false
        )
    }

    suspend fun loadCachedArticles(): Pair<List<NewsArticle>, Long> = withContext(Dispatchers.IO) {
        val (json, ts) = settingsRepository.getCachedNewsJson()
        if (json.isNullOrBlank()) return@withContext emptyList<NewsArticle>() to 0L
        return@withContext deserializeArticles(json) to ts
    }

    private suspend fun fetchFeedWithRetry(
        source: NewsSourceId,
        maxAttempts: Int = 2
    ): Pair<FeedFetchSummary, List<NewsArticle>> {
        var lastError: String? = null
        repeat(maxAttempts) { attempt ->
            try {
                val request = Request.Builder()
                    .url(source.feedUrl)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                    .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                    .header("Cache-Control", "no-cache, no-store")
                    .header("Pragma", "no-cache")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code}"
                    } else {
                        val body = response.body?.string().orEmpty()
                        val parsed = rssParser.parse(body, source)
                        return FeedFetchSummary(
                            sourceId = source.id,
                            sourceName = source.displayName,
                            itemCount = parsed.size,
                            success = true
                        ) to parsed
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: "Network error"
            }

            if (attempt < maxAttempts - 1) {
                delay(900L * (attempt + 1))
            }
        }

        return FeedFetchSummary(
            sourceId = source.id,
            sourceName = source.displayName,
            itemCount = 0,
            success = false,
            errorMessage = lastError
        ) to emptyList()
    }

    private fun deduplicateAndSort(items: List<NewsArticle>): List<NewsArticle> {
        val seenKeys = HashSet<String>()
        val result = ArrayList<NewsArticle>(items.size)

        val sorted = items.sortedByDescending { it.publishedAtMillis }
        for (item in sorted) {
            val normalizedTitle = item.title
                .replace(Regex("[\\p{Punct}\\s]+"), "")
                .lowercase()
                .take(48)
            if (normalizedTitle.isNotBlank() && seenKeys.add(normalizedTitle)) {
                result.add(item)
            }
        }
        return result.take(120)
    }

    private fun serializeArticles(articles: List<NewsArticle>): String {
        val arr = JSONArray()
        for (a in articles) {
            val obj = JSONObject().apply {
                put("id", a.id)
                put("title", a.title)
                put("url", a.url)
                put("sourceId", a.sourceId)
                put("sourceName", a.sourceName)
                put("publishedAtMillis", a.publishedAtMillis)
                put("publishedDisplay", a.publishedDisplay)
                put("breakingClassification", a.breakingClassification.name)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun deserializeArticles(json: String): List<NewsArticle> {
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        NewsArticle(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            url = obj.optString("url"),
                            sourceId = obj.optString("sourceId"),
                            sourceName = obj.optString("sourceName"),
                            publishedAtMillis = obj.optLong("publishedAtMillis"),
                            publishedDisplay = obj.optString("publishedDisplay"),
                            breakingClassification = runCatching {
                                BreakingClassification.valueOf(obj.optString("breakingClassification"))
                            }.getOrDefault(BreakingClassification.NONE)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
