package com.lecrit.frenchreader.util

import com.lecrit.frenchreader.data.MockArticles
import com.lecrit.frenchreader.model.DifficultyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrenchDifficultyAnalyzerTest {

    @Test
    fun `french syllable counter handles silent endings and vowel groups`() {
        assertEquals(1, FrenchDifficultyAnalyzer.countFrenchSyllables("eau"))
        assertEquals(1, FrenchDifficultyAnalyzer.countFrenchSyllables("table"))
        assertEquals(1, FrenchDifficultyAnalyzer.countFrenchSyllables("parlent"))
        assertEquals(2, FrenchDifficultyAnalyzer.countFrenchSyllables("histoire"))
        assertEquals(4, FrenchDifficultyAnalyzer.countFrenchSyllables("gouvernement"))
        assertEquals(4, FrenchDifficultyAnalyzer.countFrenchSyllables("rapidement"))
    }

    @Test
    fun `assess ranks French texts monotonically from A2 to C1`() {
        val a2Text = listOf(
            "Paul va au café avec son ami Marc. Il fait beau ce matin. Ils prennent du pain et un jus frais. Ensuite, ils parlent du film d'hier et rentrent chez eux."
        )
        val b1Text = MockArticles.articles.first().paragraphs
        val b2Text = listOf(
            "Les responsables municipaux examinent plusieurs projets pour améliorer les transports publics dans les quartiers périphériques. Cependant, certains commerçants redoutent une baisse temporaire de leur activité pendant la durée des travaux."
        )
        val c1Text = listOf(
            "L'articulation contemporaine des politiques environnementales et des transformations macroéconomiques soulève des interrogations épistémologiques considérables concernant l'efficacité des mécanismes institutionnels supranationaux, particulièrement lorsque les contraintes budgétaires immédiates entrent en contradiction manifeste avec les impératifs écologiques intergénérationnels."
        )

        val a2Score = FrenchDifficultyAnalyzer.assess(a2Text)
        val b1Score = FrenchDifficultyAnalyzer.assess(b1Text)
        val b2Score = FrenchDifficultyAnalyzer.assess(b2Text)
        val c1Score = FrenchDifficultyAnalyzer.assess(c1Text)

        assertTrue(
            "难度分应严格递减 (A2=${a2Score.score}, B1=${b1Score.score}, B2=${b2Score.score}, C1=${c1Score.score})",
            a2Score.score > b1Score.score && b1Score.score > b2Score.score && b2Score.score > c1Score.score
        )
        assertEquals(DifficultyLevel.A2, a2Score.level)
        assertEquals(DifficultyLevel.B1, b1Score.level)
        assertEquals(DifficultyLevel.B2, b2Score.level)
        assertEquals(DifficultyLevel.C1, c1Score.level)
    }

    @Test
    fun `all three built-in curated articles evaluate to B1`() {
        MockArticles.articles.forEach { article ->
            val assessed = FrenchDifficultyAnalyzer.assess(article.paragraphs)
            assertEquals(
                "文章 ${article.id} 评分 ${assessed.score} 应属于 B1",
                DifficultyLevel.B1,
                assessed.level
            )
        }
    }
}
