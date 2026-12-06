package com.lecrit.frenchreader.model

data class StoredArticleFeedback(
    val articleId: String,
    val sourceName: String,
    val category: String,
    val articleDifficulty: DifficultyLevel,
    val interest: InterestFeedback? = null,
    val difficulty: DifficultyFeedback? = null,
    val updatedAt: Long = 0L
)

data class ReadingProfileSummary(
    val readCount: Int = 0,
    val likedCount: Int = 0,
    val dislikedCount: Int = 0,
    val comfortLevel: DifficultyLevel = DifficultyLevel.B1,
    val targetDifficultyScore: Double = 1.0,
    val topSources: List<String> = emptyList(),
    val topCategories: List<String> = emptyList()
)
