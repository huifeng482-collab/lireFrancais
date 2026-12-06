package com.lecrit.frenchreader.util

import com.lecrit.frenchreader.model.DifficultyLevel
import java.util.Locale
import kotlin.math.max

/**
 * 纯离线法语 CEFR 难度分级器：
 * 结合法语专属 Kandel–Moles 可读性公式（平均句长 + 法语音节密度）
 * 与长难词占比，在毫秒内为法语短文/RSS 文章评定 A2 / B1 / B2 / C1 等级。
 */
object FrenchDifficultyAnalyzer {

    data class DifficultyAssessment(
        val level: DifficultyLevel,
        val score: Double,
        val avgSentenceLength: Double,
        val avgSyllablesPerWord: Double,
        val longWordRatio: Double
    )

    private val SENTENCE_SPLIT_REGEX = Regex("""[.!?…;\n]+""")
    private val WORD_REGEX = Regex("""\p{L}+(?:['’]\p{L}+)*""")
    private val ELISION_PREFIX_REGEX = Regex("""^(?:l|d|j|m|t|s|n|c|qu|jusqu|lorsqu|puisqu|quoiqu)['’](.+)$""")
    private val VOWEL_GROUP_REGEX = Regex("""[aeiouyàâäéèêëîïôöùûüœæ]+""")

    fun assess(paragraphs: List<String>): DifficultyAssessment {
        val text = paragraphs.filter { it.isNotBlank() }.joinToString("\n")
        if (text.isBlank()) {
            return DifficultyAssessment(DifficultyLevel.B1, 55.0, 0.0, 0.0, 0.0)
        }

        val sentences = SENTENCE_SPLIT_REGEX.split(text)
            .map { it.trim() }
            .filter { segment -> WORD_REGEX.findAll(segment).count() >= 2 }

        val words = WORD_REGEX.findAll(text)
            .map { match -> stripElisionPrefix(match.value.lowercase(Locale.FRENCH)) }
            .filter { it.isNotEmpty() }
            .toList()

        if (words.isEmpty()) {
            return DifficultyAssessment(DifficultyLevel.B1, 55.0, 0.0, 0.0, 0.0)
        }

        val sentenceCount = max(1, sentences.size)
        val totalWords = words.size
        val totalSyllables = words.sumOf { countFrenchSyllables(it) }
        val longWordCount = words.count { it.length >= 9 }

        val avgSentenceLength = totalWords.toDouble() / sentenceCount
        val avgSyllablesPerWord = totalSyllables.toDouble() / totalWords
        val longWordRatio = longWordCount.toDouble() / totalWords

        val kandelMoles = 207.0 - (1.015 * avgSentenceLength) - (73.6 * avgSyllablesPerWord)
        val compositeScore = kandelMoles - (longWordRatio * 35.0)

        val level = when {
            compositeScore >= 66.0 -> DifficultyLevel.A2
            compositeScore >= 46.0 -> DifficultyLevel.B1
            compositeScore >= 22.0 -> DifficultyLevel.B2
            else -> DifficultyLevel.C1
        }

        return DifficultyAssessment(
            level = level,
            score = compositeScore,
            avgSentenceLength = avgSentenceLength,
            avgSyllablesPerWord = avgSyllablesPerWord,
            longWordRatio = longWordRatio
        )
    }

    fun classify(paragraphs: List<String>): DifficultyLevel = assess(paragraphs).level

    fun countFrenchSyllables(rawWord: String): Int {
        val clean = stripElisionPrefix(rawWord.lowercase(Locale.FRENCH))
            .filter { it.isLetter() }
        if (clean.isEmpty()) return 1

        var groups = VOWEL_GROUP_REGEX.findAll(clean).count()
        if (groups <= 1) return 1

        // 法语词尾哑音 -e / -es / -ent 规则（排除 -ée/-ie/-ue 与 -ment 副词）
        val hasSilentFinalE = when {
            clean.endsWith("e") && !clean.endsWith("ée") && !clean.endsWith("ie") && !clean.endsWith("ue") -> true
            clean.endsWith("es") && !clean.endsWith("ées") && !clean.endsWith("ies") && !clean.endsWith("ues") -> true
            clean.length >= 5 && clean.endsWith("ent") && !clean.endsWith("ment") -> true
            else -> false
        }
        if (hasSilentFinalE) {
            groups -= 1
        }

        return max(1, groups)
    }

    private fun stripElisionPrefix(word: String): String {
        val match = ELISION_PREFIX_REGEX.matchEntire(word)
        return match?.groupValues?.get(1) ?: word
    }
}
