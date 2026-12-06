package com.lecrit.frenchreader.model

enum class DifficultyLevel(val label: String) {
    A2("A2"),
    B1("B1"),
    B2("B2"),
    C1("C1")
}

enum class InterestFeedback(val label: String) {
    INTERESTED("\uD83D\uDC4D 感兴趣"),
    NOT_INTERESTED("\uD83D\uDC4E 无感")
}

enum class DifficultyFeedback(val label: String) {
    TOO_EASY("太简单"),
    JUST_RIGHT("刚好"),
    TOO_HARD("太难")
}

data class ArticleFeedback(
    val articleId: String,
    val interest: InterestFeedback? = null,
    val difficulty: DifficultyFeedback? = null
)

data class RssFeedSource(
    val id: String,
    val name: String,
    val url: String,
    val category: String = "ACTUALITÉ",
    val enabled: Boolean = true,
    val isDefault: Boolean = false
)

data class Article(
    val id: String,
    val title: String,
    val category: String,
    val difficulty: DifficultyLevel,
    val readingMinutes: Int,
    val paragraphs: List<String>,
    val sourceName: String = "L'Écrit 精选",
    val sourceUrl: String? = null,
    val publishedAt: String? = null,
    val isFromRss: Boolean = false,
    val isFullTextLoaded: Boolean = true
) {
    val preview: String
        get() = paragraphs.firstOrNull().orEmpty()
}
