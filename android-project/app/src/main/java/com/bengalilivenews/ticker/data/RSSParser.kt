package com.bengalilivenews.ticker.data

import android.util.Xml
import com.bengalilivenews.ticker.model.BreakingClassification
import com.bengalilivenews.ticker.model.NewsArticle
import com.bengalilivenews.ticker.model.NewsSourceId
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class RSSParser {

    fun parse(xmlContent: String, source: NewsSourceId): List<NewsArticle> {
        if (xmlContent.isBlank()) return emptyList()

        val articles = mutableListOf<NewsArticle>()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(xmlContent.trim()))
        }

        var eventType = parser.eventType
        var insideItem = false
        var insideAtomEntry = false
        var insideSource = false

        var title = ""
        var link = ""
        var pubDate = ""
        var itemSourceName = ""
        var currentTag = ""

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name?.lowercase(Locale.US).orEmpty()
                    when (currentTag) {
                        "item" -> {
                            insideItem = true
                            title = ""
                            link = ""
                            pubDate = ""
                            itemSourceName = ""
                        }
                        "entry" -> {
                            insideAtomEntry = true
                            title = ""
                            link = ""
                            pubDate = ""
                            itemSourceName = ""
                        }
                        "link" -> {
                            if (insideAtomEntry) {
                                val rel = parser.getAttributeValue(null, "rel")
                                val href = parser.getAttributeValue(null, "href")
                                if (!href.isNullOrBlank() && (rel == null || rel == "alternate")) {
                                    link = href.trim()
                                }
                            }
                        }
                        "source" -> {
                            if (insideItem || insideAtomEntry) {
                                insideSource = true
                            }
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text.orEmpty()
                    if (insideItem || insideAtomEntry) {
                        when (currentTag) {
                            "title" -> title += text
                            "link" -> if (!insideAtomEntry || link.isBlank()) link += text
                            "pubdate", "published", "updated", "dc:date" -> pubDate += text
                            "source" -> if (insideSource) itemSourceName += text
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val endTag = parser.name?.lowercase(Locale.US).orEmpty()
                    when (endTag) {
                        "source" -> insideSource = false
                        "item", "entry" -> {
                            val cleanTitle = cleanHeadline(title)
                            val cleanUrl = link.trim()
                            if (cleanTitle.isNotBlank() && cleanUrl.startsWith("http")) {
                                val resolvedSource = if (itemSourceName.isNotBlank()) {
                                    itemSourceName.trim()
                                } else {
                                    source.displayName
                                }
                                val millis = parseDateMillis(pubDate.trim())
                                val classification = classifyBreaking(cleanTitle, source)

                                articles.add(
                                    NewsArticle(
                                        id = hashId("$cleanTitle|$cleanUrl"),
                                        title = stripTrailingSourceName(cleanTitle, resolvedSource),
                                        url = cleanUrl,
                                        sourceId = source.id,
                                        sourceName = resolvedSource,
                                        publishedAtMillis = millis,
                                        publishedDisplay = formatDisplayTime(millis),
                                        breakingClassification = classification
                                    )
                                )
                            }
                            insideItem = false
                            insideAtomEntry = false
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }

        return articles
    }

    private fun classifyBreaking(title: String, source: NewsSourceId): BreakingClassification {
        val lower = title.lowercase(Locale.US)
        val hasVerifiedMarker = title.contains("ব্রেকিং") ||
            lower.contains("breaking news") ||
            lower.contains("flash:") ||
            lower.contains("just in")

        return when {
            source.isBreakingCandidateFeed && hasVerifiedMarker -> BreakingClassification.VERIFIED
            source.isBreakingCandidateFeed -> BreakingClassification.CANDIDATE
            hasVerifiedMarker -> BreakingClassification.CANDIDATE
            else -> BreakingClassification.NONE
        }
    }

    private fun stripTrailingSourceName(title: String, sourceName: String): String {
        val suffix = " - $sourceName"
        return if (title.endsWith(suffix, ignoreCase = true) && title.length > suffix.length + 10) {
            title.removeSuffix(suffix).trim()
        } else {
            title
        }
    }

    private fun cleanHeadline(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun parseDateMillis(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(raw)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // Try next date format
            }
        }
        return System.currentTimeMillis()
    }

    private fun formatDisplayTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    private fun hashId(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(12).joinToString("") { "%02x".format(it) }
    }
}
