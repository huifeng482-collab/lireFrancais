package com.lecrit.frenchreader.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lecrit.frenchreader.data.ArticleRepository
import com.lecrit.frenchreader.data.DeepSeekConfig
import com.lecrit.frenchreader.data.DeepSeekConfigStore
import com.lecrit.frenchreader.data.DeepSeekSentenceService
import com.lecrit.frenchreader.data.ReadingArchiveStore
import com.lecrit.frenchreader.data.ReadingPreferenceStore
import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.FavoriteArticleItem
import com.lecrit.frenchreader.model.ReadingHistoryItem
import com.lecrit.frenchreader.model.ReadingProfileSummary
import com.lecrit.frenchreader.model.RssFeedSource
import com.lecrit.frenchreader.model.StoredArticleFeedback
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val articleRepository: ArticleRepository,
    private val preferenceStore: ReadingPreferenceStore,
    private val archiveStore: ReadingArchiveStore,
    private val deepSeekConfigStore: DeepSeekConfigStore,
    private val deepSeekSentenceService: DeepSeekSentenceService
) : ViewModel() {

    val articles: StateFlow<List<Article>> = articleRepository.articles
    val feeds: StateFlow<List<RssFeedSource>> = articleRepository.feeds
    val isRefreshing: StateFlow<Boolean> = articleRepository.isRefreshing
    val statusMessage: StateFlow<String?> = articleRepository.statusMessage

    val readArticleIds: StateFlow<Set<String>> = preferenceStore.readArticleIds
    val feedbacks: StateFlow<Map<String, StoredArticleFeedback>> = preferenceStore.feedbacks
    val readingProfile: StateFlow<ReadingProfileSummary> = preferenceStore.profile
    val deepSeekConfig: StateFlow<DeepSeekConfig> = deepSeekConfigStore.config

    val history: StateFlow<List<ReadingHistoryItem>> = archiveStore.history
    val favorites: StateFlow<List<FavoriteArticleItem>> = archiveStore.favorites
    val favoriteIds: StateFlow<Set<String>> = archiveStore.favoriteIds

    init {
        refreshFeeds()
    }

    fun refreshFeeds() {
        viewModelScope.launch {
            articleRepository.refreshRssFeeds()
        }
    }

    fun addFeed(name: String, url: String, category: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = articleRepository.addFeed(name, url, category)
            onResult(result)
        }
    }

    fun toggleFeed(feedId: String) {
        viewModelScope.launch {
            articleRepository.toggleFeed(feedId)
        }
    }

    fun removeFeed(feedId: String) {
        viewModelScope.launch {
            articleRepository.removeFeed(feedId)
        }
    }

    fun clearStatusMessage() {
        articleRepository.clearStatusMessage()
    }

    fun toggleFavorite(article: Article) {
        archiveStore.toggleFavorite(article)
    }

    fun removeHistoryItem(articleId: String) {
        archiveStore.removeHistoryItem(articleId)
    }

    fun clearHistory() {
        archiveStore.clearHistory()
    }

    fun saveDeepSeekConfig(apiKey: String, baseUrl: String, model: String) {
        deepSeekConfigStore.save(apiKey, baseUrl, model)
    }

    fun testDeepSeekConnection(
        apiKey: String,
        baseUrl: String,
        model: String,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val tempConfig = DeepSeekConfig(
                apiKey = apiKey.trim(),
                baseUrl = baseUrl.trim().ifBlank { DeepSeekConfigStore.DEFAULT_BASE_URL },
                model = model.trim().ifBlank { DeepSeekConfigStore.DEFAULT_MODEL }
            )
            onResult(deepSeekSentenceService.testConnection(tempConfig))
        }
    }

    fun resetReadingPreferences() {
        preferenceStore.clearAll()
        articleRepository.rerankArticles()
    }

    class Factory(
        private val articleRepository: ArticleRepository,
        private val preferenceStore: ReadingPreferenceStore,
        private val archiveStore: ReadingArchiveStore,
        private val deepSeekConfigStore: DeepSeekConfigStore,
        private val deepSeekSentenceService: DeepSeekSentenceService
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                articleRepository = articleRepository,
                preferenceStore = preferenceStore,
                archiveStore = archiveStore,
                deepSeekConfigStore = deepSeekConfigStore,
                deepSeekSentenceService = deepSeekSentenceService
            ) as T
        }
    }
}
