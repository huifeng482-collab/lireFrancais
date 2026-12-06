package com.lecrit.frenchreader.util

import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.DifficultyFeedback
import com.lecrit.frenchreader.model.DifficultyLevel
import com.lecrit.frenchreader.model.InterestFeedback
import com.lecrit.frenchreader.model.StoredArticleFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleRecommendationEngineTest {

    private fun article(
        id: String,
        sourceName: String = "Le Monde",
        category: String = "PRESSE",
        difficulty: DifficultyLevel = DifficultyLevel.B1
    ) = Article(
        id = id,
        title = "Titre $id",
        category = category,
        difficulty = difficulty,
        readingMinutes = 3,
        paragraphs = listOf("Un texte en français pour tester la recommandation."),
        sourceName = sourceName
    )

    @Test
    fun `empty feedback and read set preserve original order`() {
        val list = listOf(
            article("a1", sourceName = "Franceinfo"),
            article("a2", sourceName = "RFI"),
            article("a3", sourceName = "Le Monde")
        )
        val ranked = ArticleRecommendationEngine.rankArticles(
            articles = list,
            feedbacks = emptyMap(),
            readArticleIds = emptySet()
        )
        assertEquals(listOf("a1", "a2", "a3"), ranked.map { it.id })
    }

    @Test
    fun `interested and not interested feedback reorder matching sources and categories`() {
        val list = listOf(
            article("disliked_self", sourceName = "Slate.fr", category = "SOCIÉTÉ"),
            article("disliked_peer", sourceName = "Slate.fr", category = "SOCIÉTÉ"),
            article("neutral_other", sourceName = "20 Minutes", category = "ACTUALITÉ"),
            article("liked_peer", sourceName = "Numerama", category = "TECH")
        )
        val feedbacks = mapOf(
            "liked_old" to StoredArticleFeedback(
                articleId = "liked_old",
                sourceName = "Numerama",
                category = "TECH",
                articleDifficulty = DifficultyLevel.B1,
                interest = InterestFeedback.INTERESTED
            ),
            "disliked_self" to StoredArticleFeedback(
                articleId = "disliked_self",
                sourceName = "Slate.fr",
                category = "SOCIÉTÉ",
                articleDifficulty = DifficultyLevel.B1,
                interest = InterestFeedback.NOT_INTERESTED
            )
        )

        val ranked = ArticleRecommendationEngine.rankArticles(
            articles = list,
            feedbacks = feedbacks,
            readArticleIds = emptySet()
        )
        assertEquals("liked_peer", ranked.first().id)
        assertEquals("disliked_self", ranked.last().id)
        assertTrue(ranked.indexOfFirst { it.id == "liked_peer" } < ranked.indexOfFirst { it.id == "disliked_peer" })
    }

    @Test
    fun `difficulty feedback shifts comfort level and article priority`() {
        val hardFeedbacks = listOf(
            StoredArticleFeedback(
                articleId = "h1",
                sourceName = "Le Monde",
                category = "PRESSE",
                articleDifficulty = DifficultyLevel.B1,
                difficulty = DifficultyFeedback.TOO_HARD
            ),
            StoredArticleFeedback(
                articleId = "h2",
                sourceName = "RFI",
                category = "MONDE",
                articleDifficulty = DifficultyLevel.B1,
                difficulty = DifficultyFeedback.TOO_HARD
            )
        )
        val easierProfile = ArticleRecommendationEngine.computeProfile(hardFeedbacks, setOf("h1", "h2"))
        assertEquals(DifficultyLevel.A2, easierProfile.comfortLevel)
        assertEquals(2, easierProfile.readCount)

        val easyFeedbacks = listOf(
            StoredArticleFeedback(
                articleId = "e1",
                sourceName = "Le Monde",
                category = "PRESSE",
                articleDifficulty = DifficultyLevel.B2,
                difficulty = DifficultyFeedback.TOO_EASY
            ),
            StoredArticleFeedback(
                articleId = "e2",
                sourceName = "RFI",
                category = "MONDE",
                articleDifficulty = DifficultyLevel.B2,
                difficulty = DifficultyFeedback.TOO_EASY
            )
        )
        val harderProfile = ArticleRecommendationEngine.computeProfile(easyFeedbacks, emptySet())
        assertEquals(DifficultyLevel.B2, harderProfile.comfortLevel)
        assertTrue(harderProfile.targetDifficultyScore > 2.0)

        val c1Feedbacks = listOf(
            StoredArticleFeedback(
                articleId = "c1_1",
                sourceName = "Le Monde",
                category = "PRESSE",
                articleDifficulty = DifficultyLevel.C1,
                difficulty = DifficultyFeedback.TOO_EASY
            ),
            StoredArticleFeedback(
                articleId = "c1_2",
                sourceName = "RFI",
                category = "MONDE",
                articleDifficulty = DifficultyLevel.C1,
                difficulty = DifficultyFeedback.TOO_EASY
            ),
            StoredArticleFeedback(
                articleId = "c1_3",
                sourceName = "Slate.fr",
                category = "SOCIÉTÉ",
                articleDifficulty = DifficultyLevel.C1,
                difficulty = DifficultyFeedback.TOO_EASY
            )
        )
        val c1Profile = ArticleRecommendationEngine.computeProfile(c1Feedbacks, emptySet())
        assertEquals(DifficultyLevel.C1, c1Profile.comfortLevel)

        val candidates = listOf(
            article("b1_item", sourceName = "France 24", difficulty = DifficultyLevel.B1),
            article("c1_item", sourceName = "France 24", difficulty = DifficultyLevel.C1)
        )
        val rankedForHarder = ArticleRecommendationEngine.rankArticles(
            articles = candidates,
            feedbacks = c1Feedbacks.associateBy { it.articleId },
            readArticleIds = emptySet()
        )
        assertEquals("c1_item", rankedForHarder.first().id)
    }

    @Test
    fun `unread articles outrank already read articles of equal match`() {
        val list = listOf(
            article("already_read", sourceName = "Franceinfo", category = "ACTUALITÉ"),
            article("fresh_unread", sourceName = "Franceinfo", category = "ACTUALITÉ")
        )
        val ranked = ArticleRecommendationEngine.rankArticles(
            articles = list,
            feedbacks = emptyMap(),
            readArticleIds = setOf("already_read")
        )
        assertEquals(listOf("fresh_unread", "already_read"), ranked.map { it.id })
    }
}
