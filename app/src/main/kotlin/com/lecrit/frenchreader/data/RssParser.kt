package com.lecrit.frenchreader.data

import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.RssFeedSource
import com.lecrit.frenchreader.util.FrenchDifficultyAnalyzer
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.util.Locale
import kotlin.math.max

/**
 * 兼容 RSS 2.0 与 Atom 格式的法语订阅解析器。
 */
object RssParser {

    private const val MAX_ITEMS_PER_FEED = 8

    fun parse(xml: String, feed: RssFeedSource): List<Article> {
        if (xml.isBlank()) return emptyList()
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())

        val rssItems = doc.select("channel > item")
        if (rssItems.isNotEmpty()) {
            return rssItems.take(MAX_ITEMS_PER_FEED).mapNotNull { parseRssItem(it, feed) }
        }

        val atomEntries = doc.select("feed > entry")
        if (atomEntries.isNotEmpty()) {
            return atomEntries.take(MAX_ITEMS_PER_FEED).mapNotNull { parseAtomEntry(it, feed) }
        }

        return emptyList()
    }

    private fun parseRssItem(item: Element, feed: RssFeedSource): Article? {
        val rawTitle = item.selectFirst("title")?.text().orEmpty()
        val title = cleanPlainText(rawTitle)
        if (title.isBlank()) return null

        val link = item.selectFirst("link")?.text()?.trim()
            ?.takeIf { it.startsWith("http") }
            ?: item.selectFirst("guid")?.text()?.trim()?.takeIf { it.startsWith("http") }

        val encodedContent = item.getElementsByTag("content:encoded").firstOrNull()?.text().orEmpty()
        val description = item.selectFirst("description")?.text().orEmpty()
        val rawBody = if (encodedContent.length > description.length) encodedContent else description

        val paragraphs = splitHtmlToParagraphs(rawBody)
        val finalParagraphs = if (paragraphs.isNotEmpty()) paragraphs else listOf(title)

        val category = item.selectFirst("category")?.text()
            ?.let(::cleanPlainText)
            ?.takeIf { it.isNotBlank() && it.length <= 20 }
            ?.uppercase(Locale.FRENCH)
            ?: feed.category

        val pubDate = item.selectFirst("pubDate")?.text()?.let(::formatShortDate)
        val totalChars = finalParagraphs.sumOf { it.length }
        val wordCount = finalParagraphs.sumOf { it.split(Regex("\\s+")).size }

        return Article(
            id = buildArticleId(feed.id, link ?: title),
            title = title,
            category = category,
            difficulty = FrenchDifficultyAnalyzer.classify(finalParagraphs),
            readingMinutes = max(1, wordCount / 110),
            paragraphs = finalParagraphs,
            sourceName = feed.name,
            sourceUrl = link,
            publishedAt = pubDate,
            isFromRss = true,
            isFullTextLoaded = totalChars >= 650 || link == null
        )
    }

    private fun parseAtomEntry(entry: Element, feed: RssFeedSource): Article? {
        val title = cleanPlainText(entry.selectFirst("title")?.text().orEmpty())
        if (title.isBlank()) return null

        val link = entry.select("link")
            .firstOrNull { el ->
                val rel = el.attr("rel")
                rel.isBlank() || rel == "alternate"
            }
            ?.attr("href")
            ?.trim()
            ?.takeIf { it.startsWith("http") }

        val content = entry.selectFirst("content")?.text().orEmpty()
        val summary = entry.selectFirst("summary")?.text().orEmpty()
        val rawBody = if (content.length > summary.length) content else summary

        val paragraphs = splitHtmlToParagraphs(rawBody)
        val finalParagraphs = if (paragraphs.isNotEmpty()) paragraphs else listOf(title)

        val category = entry.selectFirst("category")?.attr("term")
            ?.takeIf { it.isNotBlank() && it.length <= 20 }
            ?.uppercase(Locale.FRENCH)
            ?: feed.category

        val published = (entry.selectFirst("published") ?: entry.selectFirst("updated"))
            ?.text()
            ?.let(::formatShortDate)

        val totalChars = finalParagraphs.sumOf { it.length }
        val wordCount = finalParagraphs.sumOf { it.split(Regex("\\s+")).size }

        return Article(
            id = buildArticleId(feed.id, link ?: title),
            title = title,
            category = category,
            difficulty = FrenchDifficultyAnalyzer.classify(finalParagraphs),
            readingMinutes = max(1, wordCount / 110),
            paragraphs = finalParagraphs,
            sourceName = feed.name,
            sourceUrl = link,
            publishedAt = published,
            isFromRss = true,
            isFullTextLoaded = totalChars >= 650 || link == null
        )
    }

    internal fun splitHtmlToParagraphs(rawHtml: String): List<String> {
        if (rawHtml.isBlank()) return emptyList()
        val fragment = Jsoup.parseBodyFragment(rawHtml)
        fragment.select("script, style, img, figure").remove()

        val pElements = fragment.select("p")
        val extracted = if (pElements.isNotEmpty()) {
            pElements.map { cleanPlainText(it.text()) }.filter { it.isNotBlank() }
        } else {
            cleanPlainText(fragment.text())
                .split(Regex("\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        return extracted.distinct()
    }

    private fun cleanPlainText(raw: String): String {
        if (raw.isBlank()) return ""
        return Jsoup.parse(raw).text()
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun formatShortDate(rawDate: String): String? {
        val trimmed = rawDate.trim()
        if (trimmed.isEmpty()) return null
        // 抽取常见 RFC-822 日期 "05 Dec" 或 ISO 日期 "2026-12-05"
        val rfcMatch = Regex("""\b(\d{1,2}\s+[A-Za-z]{3})\b""").find(trimmed)
        if (rfcMatch != null) return rfcMatch.groupValues[1]
        val isoMatch = Regex("""(\d{4}-\d{2}-\d{2})""").find(trimmed)
        if (isoMatch != null) return isoMatch.groupValues[1].substring(5)
        return trimmed.take(12)
    }

    private fun buildArticleId(feedId: String, key: String): String {
        val hash = key.hashCode().toUInt().toString(16)
        return "rss_${feedId}_$hash"
    }
}
