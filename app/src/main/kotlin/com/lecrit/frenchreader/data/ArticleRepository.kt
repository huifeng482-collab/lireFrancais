package com.lecrit.frenchreader.data

import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.RssFeedSource
import com.lecrit.frenchreader.util.ArticleRecommendationEngine
import com.lecrit.frenchreader.util.FrenchDifficultyAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

class ArticleRepository(
    private val feedStore: RssFeedStore,
    private val preferenceStore: ReadingPreferenceStore? = null,
    private val archiveStore: ReadingArchiveStore? = null,
    private val client: OkHttpClient = defaultOkHttpClient()
) {
    private val _feeds = MutableStateFlow(feedStore.loadFeeds())
    val feeds: StateFlow<List<RssFeedSource>> = _feeds.asStateFlow()

    @Volatile
    private var rawArticles: List<Article> = MockArticles.articles

    private val _articles = MutableStateFlow(applyRanking(rawArticles))
    val articles: StateFlow<List<Article>> = _articles.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val refreshMutex = Mutex()
    private val fullTextCache = mutableMapOf<String, List<String>>()

    suspend fun refreshRssFeeds() {
        refreshMutex.withLock {
            val enabledFeeds = _feeds.value.filter { it.enabled }
            if (enabledFeeds.isEmpty()) {
                rawArticles = MockArticles.articles
                _articles.value = applyRanking(rawArticles)
                _statusMessage.value = null
                return
            }

            _isRefreshing.value = true
            _statusMessage.value = null

            try {
                val results = withContext(Dispatchers.IO) {
                    coroutineScope {
                        enabledFeeds.map { feed ->
                            async { fetchSingleFeed(feed) }
                        }.awaitAll()
                    }
                }

                val successes = results.mapNotNull { it.getOrNull() }
                val failureCount = results.count { it.isFailure }

                // 交错合并各 RSS 源的头条，确保首页能同时看到多个媒体来源
                val interleavedRss = interleaveLists(successes).map { article ->
                    val cachedParagraphs = fullTextCache[article.id]
                    if (cachedParagraphs != null) {
                        val wordCount = cachedParagraphs.sumOf { it.split(Regex("\\s+")).size }
                        article.copy(
                            paragraphs = cachedParagraphs,
                            difficulty = FrenchDifficultyAnalyzer.classify(cachedParagraphs),
                            readingMinutes = max(1, wordCount / 110),
                            isFullTextLoaded = true
                        )
                    } else {
                        article
                    }
                }

                rawArticles = interleavedRss + MockArticles.articles
                _articles.value = applyRanking(rawArticles)

                _statusMessage.value = when {
                    successes.isEmpty() && failureCount > 0 ->
                        "RSS 订阅暂时无法连接，当前展示本地精选 B1 短文"
                    failureCount > 0 ->
                        "部分订阅源刷新失败，已更新 ${interleavedRss.size} 篇法语资讯"
                    else -> null
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    suspend fun addFeed(name: String, url: String, category: String): Result<Unit> {
        val cleanName = name.trim()
        val cleanUrl = url.trim()
        val cleanCategory = category.trim().ifBlank { "RSS" }.uppercase(Locale.FRENCH)

        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("请输入订阅源名称"))
        }
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("订阅链接需以 http:// 或 https:// 开头"))
        }
        if (_feeds.value.any { it.url.equals(cleanUrl, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("该 RSS 订阅源已存在"))
        }

        val newFeed = RssFeedSource(
            id = "custom_${cleanUrl.hashCode().toUInt().toString(16)}",
            name = cleanName,
            url = cleanUrl,
            category = cleanCategory,
            enabled = true,
            isDefault = false
        )

        val updated = _feeds.value + newFeed
        _feeds.value = updated
        feedStore.saveFeeds(updated)
        refreshRssFeeds()
        return Result.success(Unit)
    }

    suspend fun toggleFeed(feedId: String) {
        val updated = _feeds.value.map { feed ->
            if (feed.id == feedId) feed.copy(enabled = !feed.enabled) else feed
        }
        _feeds.value = updated
        feedStore.saveFeeds(updated)
        refreshRssFeeds()
    }

    suspend fun removeFeed(feedId: String) {
        val updated = _feeds.value.filterNot { it.id == feedId }
        _feeds.value = updated
        feedStore.saveFeeds(updated)
        refreshRssFeeds()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun getArticleById(articleId: String): Article? =
        _articles.value.firstOrNull { it.id == articleId }
            ?: archiveStore?.findArchivedArticle(articleId)

    suspend fun ensureFullTextLoaded(articleId: String): Article? {
        val current = getArticleById(articleId) ?: return null
        if (current.isFullTextLoaded || current.sourceUrl.isNullOrBlank()) {
            return current
        }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(current.sourceUrl)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val html = response.body?.string().orEmpty()
                    ArticleContentExtractor.extractParagraphs(html, current.sourceUrl)
                }
            }.getOrDefault(emptyList())
        }

        val currentChars = current.paragraphs.sumOf { it.length }
        val extractedChars = extracted.sumOf { it.length }
        val finalParagraphs = if (extracted.isNotEmpty() && extractedChars > currentChars) {
            fullTextCache[articleId] = extracted
            extracted
        } else {
            current.paragraphs
        }

        val wordCount = finalParagraphs.sumOf { it.split(Regex("\\s+")).size }
        val updatedArticle = current.copy(
            paragraphs = finalParagraphs,
            difficulty = FrenchDifficultyAnalyzer.classify(finalParagraphs),
            readingMinutes = max(1, wordCount / 110),
            isFullTextLoaded = true
        )

        rawArticles = rawArticles.map { item -> if (item.id == articleId) updatedArticle else item }
        _articles.update { list ->
            list.map { item -> if (item.id == articleId) updatedArticle else item }
        }
        archiveStore?.updateArticleSnapshot(updatedArticle)
        return updatedArticle
    }

    fun rerankArticles() {
        _articles.value = applyRanking(rawArticles)
    }

    private fun applyRanking(source: List<Article>): List<Article> {
        val store = preferenceStore ?: return source
        return ArticleRecommendationEngine.rankArticles(
            articles = source,
            feedbacks = store.feedbacks.value,
            readArticleIds = store.readArticleIds.value
        )
    }

    private fun fetchSingleFeed(feed: RssFeedSource): Result<List<Article>> = runCatching {
        val request = Request.Builder()
            .url(feed.url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val xml = response.body?.string().orEmpty()
            RssParser.parse(xml, feed)
        }
    }

    private fun <T> interleaveLists(lists: List<List<T>>): List<T> {
        if (lists.isEmpty()) return emptyList()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        val result = ArrayList<T>()
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) result += list[i]
            }
        }
        return result
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 LEcritReader/1.0"

        private fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
