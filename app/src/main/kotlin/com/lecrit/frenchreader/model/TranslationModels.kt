package com.lecrit.frenchreader.model

data class WordExtractionResult(
    val word: String,
    val highlightStart: Int,
    val highlightEnd: Int,
    val sentence: String
)

data class SelectedWordState(
    val paragraphIndex: Int,
    val extraction: WordExtractionResult
)

data class TranslationResult(
    val lemma: String,
    val pos: String,
    val meaning: String,
    val note: String = "",
    val pron: String = "",
    val source: String = ""
)

sealed interface LookupUiState {
    data object Loading : LookupUiState
    data class Found(val result: TranslationResult) : LookupUiState
    data class NotFound(val word: String) : LookupUiState
    data class Error(val message: String) : LookupUiState
}

data class SentenceAnalysisResult(
    val translation: String,
    val contextMeaning: String = "",
    val grammarNote: String = ""
)

sealed interface SentenceAnalysisUiState {
    data object Idle : SentenceAnalysisUiState
    data object Loading : SentenceAnalysisUiState
    data class Success(val result: SentenceAnalysisResult) : SentenceAnalysisUiState
    data object NeedApiKey : SentenceAnalysisUiState
    data class Error(val message: String) : SentenceAnalysisUiState
}
