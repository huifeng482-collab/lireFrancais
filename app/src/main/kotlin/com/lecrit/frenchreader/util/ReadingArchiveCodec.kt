package com.lecrit.frenchreader.util

import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.DifficultyLevel
import com.lecrit.frenchreader.model.FavoriteArticleItem
import com.lecrit.frenchreader.model.ReadingHistoryItem
import com.lecrit.frenchreader.model.SavedReadingPosition
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class ReadingArchiveSnapshot(
    val history: List<ReadingHistoryItem> = emptyList(),
    val favorites: List<FavoriteArticleItem> = emptyList()
)

/**
 * 纯 Kotlin 的历史记录、收藏夹与阅读进度编解码和状态变更器，可直接在 JVM 下单元测试。
 */
object ReadingArchiveCodec {

    private const val DEFAULT_MAX_HISTORY_ITEMS = 80

    fun encodeSnapshot(snapshot: ReadingArchiveSnapshot): String {
        val historyArray = JSONArray()
        snapshot.history.forEach { item ->
            historyArray.put(
                JSONObject().apply {
                    put("article", encodeArticle(item.article))
                    put("lastOpenedAt", item.lastOpenedAt)
                    put("scrollOffsetPx", item.scrollOffsetPx)
                    put("scrollProgress", item.scrollProgress.toDouble())
                }
            )
        }

        val favoritesArray = JSONArray()
        snapshot.favorites.forEach { item ->
            favoritesArray.put(
                JSONObject().apply {
                    put("article", encodeArticle(item.article))
                    put("savedAt", item.savedAt)
                }
            )
        }

        return JSONObject().apply {
            put("version", 1)
            put("history", historyArray)
            put("favorites", favoritesArray)
        }.toString()
    }

    fun decodeSnapshot(rawJson: String): ReadingArchiveSnapshot {
        if (rawJson.isBlank()) return ReadingArchiveSnapshot()
        return runCatching {
            val root = JSONObject(rawJson)
            val historyArray = root.optJSONArray("history") ?: JSONArray()
            val history = buildList {
                for (i in 0 until historyArray.length()) {
                    val obj = historyArray.optJSONObject(i) ?: continue
                    val article = obj.optJSONObject("article")?.let(::decodeArticle) ?: continue
                    add(
                        ReadingHistoryItem(
                            article = article,
                            lastOpenedAt = obj.optLong("lastOpenedAt", 0L),
                            scrollOffsetPx = obj.optInt("scrollOffsetPx", 0).coerceAtLeast(0),
                            scrollProgress = obj.optDouble("scrollProgress", 0.0)
                                .toFloat()
                                .coerceIn(0f, 1f)
                        )
                    )
                }
            }

            val favoritesArray = root.optJSONArray("favorites") ?: JSONArray()
            val favorites = buildList {
                for (i in 0 until favoritesArray.length()) {
                    val obj = favoritesArray.optJSONObject(i) ?: continue
                    val article = obj.optJSONObject("article")?.let(::decodeArticle) ?: continue
                    add(
                        FavoriteArticleItem(
                            article = article,
                            savedAt = obj.optLong("savedAt", 0L)
                        )
                    )
                }
            }

            ReadingArchiveSnapshot(history = history, favorites = favorites)
        }.getOrDefault(ReadingArchiveSnapshot())
    }

    fun upsertHistory(
        history: List<ReadingHistoryItem>,
        article: Article,
        nowMs: Long,
        maxItems: Int = DEFAULT_MAX_HISTORY_ITEMS
    ): List<ReadingHistoryItem> {
        val existing = history.firstOrNull { it.article.id == article.id }
        val mergedArticle = chooseRicherArticle(article, existing?.article)
        val entry = ReadingHistoryItem(
            article = mergedArticle,
            lastOpenedAt = nowMs,
            scrollOffsetPx = existing?.scrollOffsetPx ?: 0,
            scrollProgress = existing?.scrollProgress ?: 0f
        )
        return (listOf(entry) + history.filterNot { it.article.id == article.id })
            .take(maxItems.coerceAtLeast(1))
    }

    fun updateHistoryProgress(
        history: List<ReadingHistoryItem>,
        article: Article,
        scrollOffsetPx: Int,
        scrollProgress: Float,
        nowMs: Long,
        maxItems: Int = DEFAULT_MAX_HISTORY_ITEMS
    ): List<ReadingHistoryItem> {
        val existing = history.firstOrNull { it.article.id == article.id }
        val mergedArticle = chooseRicherArticle(article, existing?.article)
        val entry = ReadingHistoryItem(
            article = mergedArticle,
            lastOpenedAt = nowMs,
            scrollOffsetPx = scrollOffsetPx.coerceAtLeast(0),
            scrollProgress = scrollProgress.coerceIn(0f, 1f)
        )
        return (listOf(entry) + history.filterNot { it.article.id == article.id })
            .take(maxItems.coerceAtLeast(1))
    }

    fun updateArticleInArchive(
        snapshot: ReadingArchiveSnapshot,
        updatedArticle: Article
    ): ReadingArchiveSnapshot {
        val nextHistory = snapshot.history.map { item ->
            if (item.article.id == updatedArticle.id) {
                item.copy(article = chooseRicherArticle(updatedArticle, item.article))
            } else {
                item
            }
        }
        val nextFavorites = snapshot.favorites.map { item ->
            if (item.article.id == updatedArticle.id) {
                item.copy(article = chooseRicherArticle(updatedArticle, item.article))
            } else {
                item
            }
        }
        return ReadingArchiveSnapshot(history = nextHistory, favorites = nextFavorites)
    }

    fun toggleFavorite(
        favorites: List<FavoriteArticleItem>,
        article: Article,
        nowMs: Long
    ): Pair<List<FavoriteArticleItem>, Boolean> {
        val alreadyExists = favorites.any { it.article.id == article.id }
        return if (alreadyExists) {
            favorites.filterNot { it.article.id == article.id } to false
        } else {
            val item = FavoriteArticleItem(article = article, savedAt = nowMs)
            (listOf(item) + favorites) to true
        }
    }

    fun resolveRestoreScrollOffset(saved: SavedReadingPosition, maxScrollPx: Int): Int {
        if (maxScrollPx <= 0) return 0
        if (saved.scrollOffsetPx in 1..maxScrollPx) {
            return saved.scrollOffsetPx
        }
        if (saved.scrollProgress > 0f) {
            return (saved.scrollProgress.coerceIn(0f, 1f) * maxScrollPx)
                .roundToInt()
                .coerceIn(0, maxScrollPx)
        }
        return 0
    }

    private fun chooseRicherArticle(primary: Article, fallback: Article?): Article {
        if (fallback == null) return primary
        val primaryLen = primary.paragraphs.sumOf { it.length }
        val fallbackLen = fallback.paragraphs.sumOf { it.length }
        return if (fallback.isFullTextLoaded && !primary.isFullTextLoaded && fallbackLen >= primaryLen) {
            fallback
        } else {
            primary
        }
    }

    private fun encodeArticle(article: Article): JSONObject = JSONObject().apply {
        put("id", article.id)
        put("title", article.title)
        put("category", article.category)
        put("difficulty", article.difficulty.name)
        put("readingMinutes", article.readingMinutes)
        put("paragraphs", JSONArray().apply {
            article.paragraphs.forEach { put(it) }
        })
        put("sourceName", article.sourceName)
        put("sourceUrl", article.sourceUrl ?: "")
        put("publishedAt", article.publishedAt ?: "")
        put("isFromRss", article.isFromRss)
        put("isFullTextLoaded", article.isFullTextLoaded)
    }

    private fun decodeArticle(obj: JSONObject): Article? {
        val id = obj.optString("id", "")
        val title = obj.optString("title", "")
        if (id.isBlank() || title.isBlank()) return null

        val paragraphsArray = obj.optJSONArray("paragraphs") ?: JSONArray()
        val paragraphs = buildList {
            for (i in 0 until paragraphsArray.length()) {
                val p = paragraphsArray.optString(i, "")
                if (p.isNotBlank()) add(p)
            }
        }.ifEmpty { listOf(title) }

        val difficulty = runCatching {
            DifficultyLevel.valueOf(obj.optString("difficulty", "B1"))
        }.getOrDefault(DifficultyLevel.B1)

        return Article(
            id = id,
            title = title,
            category = obj.optString("category", "ACTUALITÉ"),
            difficulty = difficulty,
            readingMinutes = obj.optInt("readingMinutes", 1).coerceAtLeast(1),
            paragraphs = paragraphs,
            sourceName = obj.optString("sourceName", "L'Écrit 精选"),
            sourceUrl = obj.optString("sourceUrl", "").takeIf { it.isNotBlank() },
            publishedAt = obj.optString("publishedAt", "").takeIf { it.isNotBlank() },
            isFromRss = obj.optBoolean("isFromRss", false),
            isFullTextLoaded = obj.optBoolean("isFullTextLoaded", true)
        )
    }
}
