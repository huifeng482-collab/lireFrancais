package com.lecrit.frenchreader.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lecrit.frenchreader.data.ArticleRepository
import com.lecrit.frenchreader.data.DeepSeekSentenceService
import com.lecrit.frenchreader.data.FrenchDictionaryRepository
import com.lecrit.frenchreader.data.ReadingArchiveStore
import com.lecrit.frenchreader.data.ReadingPreferenceStore
import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.ArticleFeedback
import com.lecrit.frenchreader.model.DifficultyFeedback
import com.lecrit.frenchreader.model.InterestFeedback
import com.lecrit.frenchreader.model.LookupUiState
import com.lecrit.frenchreader.model.SavedReadingPosition
import com.lecrit.frenchreader.model.SelectedWordState
import com.lecrit.frenchreader.model.SentenceAnalysisUiState
import com.lecrit.frenchreader.model.WordExtractionResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

class ReaderViewModel(
    private val articleId: String,
    private val articleRepository: ArticleRepository,
    private val dictionaryRepository: FrenchDictionaryRepository,
    private val preferenceStore: ReadingPreferenceStore,
    private val archiveStore: ReadingArchiveStore,
    private val deepSeekSentenceService: DeepSeekSentenceService,
    private val onPreferencesUpdated: () -> Unit = {}
) : ViewModel() {

    private val _article = MutableStateFlow(articleRepository.getArticleById(articleId))
    val article: StateFlow<Article?> = _article.asStateFlow()

    private val _isLoadingFullText = MutableStateFlow(false)
    val isLoadingFullText: StateFlow<Boolean> = _isLoadingFullText.asStateFlow()

    private val _selectedWord = MutableStateFlow<SelectedWordState?>(null)
    val selectedWord: StateFlow<SelectedWordState?> = _selectedWord.asStateFlow()

    private val _lookupState = MutableStateFlow<LookupUiState?>(null)
    val lookupState: StateFlow<LookupUiState?> = _lookupState.asStateFlow()

    private val _sentenceAnalysisState = MutableStateFlow<SentenceAnalysisUiState>(SentenceAnalysisUiState.Idle)
    val sentenceAnalysisState: StateFlow<SentenceAnalysisUiState> = _sentenceAnalysisState.asStateFlow()

    private val _feedback = MutableStateFlow(preferenceStore.getFeedback(articleId))
    val feedback: StateFlow<ArticleFeedback> = _feedback.asStateFlow()

    private val _isFavorite = MutableStateFlow(archiveStore.isFavorite(articleId))
    val isFavorite: StateFlow<Boolean> = _isFavorite.asStateFlow()

    val initialScrollPosition: SavedReadingPosition = archiveStore.getSavedPosition(articleId)

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    private var lookupJob: Job? = null
    private var sentenceJob: Job? = null

    init {
        val current = _article.value
        if (current != null) {
            preferenceStore.markArticleRead(articleId)
            archiveStore.recordArticleOpened(current)
            onPreferencesUpdated()
            if (!current.isFullTextLoaded) {
                _isLoadingFullText.value = true
                viewModelScope.launch {
                    val loaded = articleRepository.ensureFullTextLoaded(articleId)
                    if (loaded != null) {
                        _article.value = loaded
                    }
                    _isLoadingFullText.value = false
                }
            }
        }
    }

    fun onWordLongPressed(paragraphIndex: Int, extraction: WordExtractionResult) {
        sentenceJob?.cancel()
        sentenceJob = null
        _sentenceAnalysisState.value = SentenceAnalysisUiState.Idle
        _selectedWord.value = SelectedWordState(
            paragraphIndex = paragraphIndex,
            extraction = extraction
        )
        startLookup(extraction.word)
    }

    fun retryLookup() {
        val word = _selectedWord.value?.extraction?.word ?: return
        startLookup(word)
    }

    private fun startLookup(word: String) {
        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            _lookupState.value = LookupUiState.Loading
            _lookupState.value = try {
                dictionaryRepository.lookup(word)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                LookupUiState.Error("查询「$word」时出现异常，请稍后重试")
            }
        }
    }

    fun analyzeCurrentSentence() {
        val selected = _selectedWord.value ?: return
        val word = selected.extraction.word
        val sentence = selected.extraction.sentence.ifBlank { word }

        sentenceJob?.cancel()
        sentenceJob = viewModelScope.launch {
            _sentenceAnalysisState.value = SentenceAnalysisUiState.Loading
            _sentenceAnalysisState.value = try {
                deepSeekSentenceService.analyzeSentence(word = word, sentence = sentence)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                SentenceAnalysisUiState.Error("原句译析时发生异常，请稍后重试")
            }
        }
    }

    fun dismissLookup() {
        lookupJob?.cancel()
        lookupJob = null
        sentenceJob?.cancel()
        sentenceJob = null
        _selectedWord.value = null
        _lookupState.value = null
        _sentenceAnalysisState.value = SentenceAnalysisUiState.Idle
    }

    fun saveReadingPosition(
        scrollOffsetPx: Int,
        scrollProgress: Float,
        flushImmediately: Boolean = false
    ) {
        val currentArticle = _article.value ?: return
        archiveStore.saveReadingProgress(
            article = currentArticle,
            scrollOffsetPx = scrollOffsetPx,
            scrollProgress = scrollProgress,
            flushImmediately = flushImmediately
        )
    }

    fun toggleFavorite() {
        val currentArticle = _article.value ?: return
        val nowFavorite = archiveStore.toggleFavorite(currentArticle)
        _isFavorite.value = nowFavorite
        _toastEvent.tryEmit(if (nowFavorite) "已加入收藏" else "已取消收藏")
    }

    fun onDifficultySelected(difficulty: DifficultyFeedback) {
        val updated = _feedback.updateAndGet { current ->
            val next = if (current.difficulty == difficulty) null else difficulty
            current.copy(difficulty = next)
        }
        _article.value?.let { currentArticle ->
            preferenceStore.saveFeedback(currentArticle, updated)
            onPreferencesUpdated()
        }
        _toastEvent.tryEmit("已保存反馈，首页推荐权重已更新")
    }

    fun onInterestToggled(interest: InterestFeedback) {
        val updated = _feedback.updateAndGet { current ->
            val next = if (current.interest == interest) null else interest
            current.copy(interest = next)
        }
        _article.value?.let { currentArticle ->
            preferenceStore.saveFeedback(currentArticle, updated)
            onPreferencesUpdated()
        }
        _toastEvent.tryEmit("已保存反馈，首页推荐权重已更新")
    }

    override fun onCleared() {
        lookupJob?.cancel()
        sentenceJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val articleId: String,
        private val articleRepository: ArticleRepository,
        private val dictionaryRepository: FrenchDictionaryRepository,
        private val preferenceStore: ReadingPreferenceStore,
        private val archiveStore: ReadingArchiveStore,
        private val deepSeekSentenceService: DeepSeekSentenceService,
        private val onPreferencesUpdated: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(
                articleId = articleId,
                articleRepository = articleRepository,
                dictionaryRepository = dictionaryRepository,
                preferenceStore = preferenceStore,
                archiveStore = archiveStore,
                deepSeekSentenceService = deepSeekSentenceService,
                onPreferencesUpdated = onPreferencesUpdated
            ) as T
        }
    }
}
