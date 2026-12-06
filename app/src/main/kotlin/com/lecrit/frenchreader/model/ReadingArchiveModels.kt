package com.lecrit.frenchreader.model

data class SavedReadingPosition(
    val scrollOffsetPx: Int = 0,
    val scrollProgress: Float = 0f
)

data class ReadingHistoryItem(
    val article: Article,
    val lastOpenedAt: Long,
    val scrollOffsetPx: Int = 0,
    val scrollProgress: Float = 0f
)

data class FavoriteArticleItem(
    val article: Article,
    val savedAt: Long
)

data class LastReadingSession(
    val articleId: String,
    val scrollOffsetPx: Int = 0,
    val scrollProgress: Float = 0f,
    val updatedAt: Long = 0L
)
