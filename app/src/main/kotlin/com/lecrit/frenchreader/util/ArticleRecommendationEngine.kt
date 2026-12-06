package com.lecrit.frenchreader.util

import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.DifficultyFeedback
import com.lecrit.frenchreader.model.DifficultyLevel
import com.lecrit.frenchreader.model.InterestFeedback
import com.lecrit.frenchreader.model.ReadingProfileSummary
import com.lecrit.frenchreader.model.StoredArticleFeedback
import kotlin.math.abs

/**
 * 基于用户真实阅读行为与回执的推荐排序引擎：
 * - 根据“太简单 / 刚好 / 太难”动态估算当前舒适难度；
 * - 根据“感兴趣 / 无感”统计 RSS 源与题材分类权重；
 * - 综合时效基准、难度贴合度、兴趣偏好、已读降权与同源打散重排首页文章列表。
 */
object ArticleRecommendationEngine {

    fun DifficultyLevel.numericScore(): Double = when (this) {
        DifficultyLevel.A2 -> 0.0
        DifficultyLevel.B1 -> 1.0
        DifficultyLevel.B2 -> 2.0
        DifficultyLevel.C1 -> 3.0
    }

    fun scoreToDifficultyLevel(score: Double): DifficultyLevel = when {
        score < 0.5 -> DifficultyLevel.A2
        score < 1.5 -> DifficultyLevel.B1
        score < 2.5 -> DifficultyLevel.B2
        else -> DifficultyLevel.C1
    }

    fun computeProfile(
        feedbacks: Collection<StoredArticleFeedback>,
        readArticleIds: Set<String>
    ): ReadingProfileSummary {
        var difficultySum = 1.0
        var difficultyWeight = 1.0
        var likedCount = 0
        var dislikedCount = 0
        val sourceWeights = mutableMapOf<String, Double>()
        val categoryWeights = mutableMapOf<String, Double>()

        for (item in feedbacks) {
            val d = item.articleDifficulty.numericScore()
            when (item.difficulty) {
                DifficultyFeedback.TOO_EASY -> {
                    difficultySum += (d + 0.85).coerceAtMost(3.0)
                    difficultyWeight += 1.0
                }
                DifficultyFeedback.JUST_RIGHT -> {
                    difficultySum += d * 1.2
                    difficultyWeight += 1.2
                }
                DifficultyFeedback.TOO_HARD -> {
                    difficultySum += (d - 0.85).coerceAtLeast(0.0)
                    difficultyWeight += 1.0
                }
                null -> Unit
            }

            when (item.interest) {
                InterestFeedback.INTERESTED -> {
                    likedCount++
                    sourceWeights[item.sourceName] = (sourceWeights[item.sourceName] ?: 0.0) + 1.0
                    categoryWeights[item.category] = (categoryWeights[item.category] ?: 0.0) + 0.8
                }
                InterestFeedback.NOT_INTERESTED -> {
                    dislikedCount++
                    sourceWeights[item.sourceName] = (sourceWeights[item.sourceName] ?: 0.0) - 1.2
                    categoryWeights[item.category] = (categoryWeights[item.category] ?: 0.0) - 0.7
                }
                null -> Unit
            }
        }

        val targetScore = (difficultySum / difficultyWeight).coerceIn(0.0, 3.0)
        val topSources = sourceWeights.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }
        val topCategories = categoryWeights.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }

        return ReadingProfileSummary(
            readCount = readArticleIds.size,
            likedCount = likedCount,
            dislikedCount = dislikedCount,
            comfortLevel = scoreToDifficultyLevel(targetScore),
            targetDifficultyScore = targetScore,
            topSources = topSources,
            topCategories = topCategories
        )
    }

    fun rankArticles(
        articles: List<Article>,
        feedbacks: Map<String, StoredArticleFeedback>,
        readArticleIds: Set<String>
    ): List<Article> {
        if (articles.size <= 1 || (feedbacks.isEmpty() && readArticleIds.isEmpty())) {
            return articles
        }

        val profile = computeProfile(feedbacks.values, readArticleIds)
        val sourceWeights = mutableMapOf<String, Double>()
        val categoryWeights = mutableMapOf<String, Double>()

        for (item in feedbacks.values) {
            when (item.interest) {
                InterestFeedback.INTERESTED -> {
                    sourceWeights[item.sourceName] = (sourceWeights[item.sourceName] ?: 0.0) + 1.0
                    categoryWeights[item.category] = (categoryWeights[item.category] ?: 0.0) + 0.8
                }
                InterestFeedback.NOT_INTERESTED -> {
                    sourceWeights[item.sourceName] = (sourceWeights[item.sourceName] ?: 0.0) - 1.2
                    categoryWeights[item.category] = (categoryWeights[item.category] ?: 0.0) - 0.7
                }
                null -> Unit
            }
        }

        val total = articles.size.coerceAtLeast(1)
        val scored = articles.mapIndexed { index, article ->
            val recencyBase = 1.5 * (1.0 - index.toDouble() / total)
            val sourceAffinity = (sourceWeights[article.sourceName] ?: 0.0).coerceIn(-4.0, 4.0) * 1.6
            val categoryAffinity = (categoryWeights[article.category] ?: 0.0).coerceIn(-4.0, 4.0) * 1.1
            val difficultyFit = (1.5 - abs(article.difficulty.numericScore() - profile.targetDifficultyScore)) * 1.4

            val directFeedback = feedbacks[article.id]
            val directPenalty = when (directFeedback?.interest) {
                InterestFeedback.NOT_INTERESTED -> -8.0
                InterestFeedback.INTERESTED -> if (article.id in readArticleIds) -0.8 else 0.0
                null -> 0.0
            }
            val readPenalty = if (article.id in readArticleIds) -2.8 else 0.0

            val score = recencyBase + sourceAffinity + categoryAffinity + difficultyFit + directPenalty + readPenalty
            IndexedScoredArticle(article = article, originalIndex = index, score = score)
        }.sortedWith(
            compareByDescending<IndexedScoredArticle> { it.score }
                .thenBy { it.originalIndex }
        ).map { it.article }

        return diversifySources(scored)
    }

    private fun diversifySources(sorted: List<Article>): List<Article> {
        if (sorted.size <= 2) return sorted
        val pool = sorted.toMutableList()
        val result = ArrayList<Article>(pool.size)

        while (pool.isNotEmpty()) {
            val needAlternate = result.size >= 2 &&
                result[result.lastIndex].sourceName == result[result.lastIndex - 1].sourceName
            if (!needAlternate) {
                result += pool.removeAt(0)
                continue
            }

            val blockedSource = result[result.lastIndex].sourceName
            val lookaheadLimit = minOf(3, pool.size - 1)
            val altIndex = (1..lookaheadLimit).firstOrNull { idx -> pool[idx].sourceName != blockedSource }
            if (altIndex != null) {
                result += pool.removeAt(altIndex)
            } else {
                result += pool.removeAt(0)
            }
        }
        return result
    }

    private data class IndexedScoredArticle(
        val article: Article,
        val originalIndex: Int,
        val score: Double
    )
}
