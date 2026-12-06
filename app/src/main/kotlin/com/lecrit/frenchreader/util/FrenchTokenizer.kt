package com.lecrit.frenchreader.util

import com.lecrit.frenchreader.model.WordExtractionResult
import java.util.Locale

/**
 * 精准法语分词与上下文句子提取工具：
 * 1. 剥离法语常见省音前缀（l'histoire -> histoire, d'accord -> accord, qu'il -> il, s'appelle -> appelle）
 * 2. 完整保留连字符复合词（peut-être, c'est-à-dire, week-end）及不可拆分的固定缩合词（aujourd'hui）
 * 3. 自动忽略首尾标点符号（含法语引号 « »、括号、逗号、句号等）
 * 4. 提取包含当前单词的完整句子
 */
object FrenchTokenizer {

    private val ELISION_PREFIXES = setOf(
        "l", "d", "j", "m", "t", "s", "n", "c",
        "qu", "jusqu", "lorsqu", "puisqu", "quoiqu"
    )

    private val PROTECTED_COMPOUNDS = setOf(
        "aujourd'hui",
        "c'est-à-dire",
        "qu'est-ce",
        "n'est-ce",
        "quelqu'un",
        "quelqu'une",
        "quelqu'uns",
        "quelqu'unes",
        "presqu'île",
        "entr'aide",
        "s'il-vous-plaît",
        "s'il-te-plaît"
    )

    private fun Char.isApostrophe(): Boolean = this == '\'' || this == '\u2019'

    private fun Char.isHyphen(): Boolean = this == '-'

    private fun Char.isWordConnector(text: String, index: Int): Boolean {
        if (!isApostrophe() && !isHyphen()) return false
        val hasPrevLetter = index - 1 >= 0 && text[index - 1].isLetter()
        val hasNextLetter = index + 1 < text.length && text[index + 1].isLetter()
        return hasPrevLetter && hasNextLetter
    }

    private fun Char.isWordChar(text: String, index: Int): Boolean =
        isLetter() || isWordConnector(text, index)

    fun extractWordAt(text: String, offset: Int): WordExtractionResult? {
        if (text.isEmpty() || offset !in text.indices) return null

        val targetIndex = resolveInitialLetterIndex(text, offset) ?: return null

        var rawStart = targetIndex
        while (rawStart > 0 && text[rawStart - 1].isWordChar(text, rawStart - 1)) {
            rawStart--
        }

        var rawEnd = targetIndex + 1
        while (rawEnd < text.length && text[rawEnd].isWordChar(text, rawEnd)) {
            rawEnd++
        }

        while (rawStart < rawEnd && !text[rawStart].isLetter()) {
            rawStart++
        }
        while (rawEnd > rawStart && !text[rawEnd - 1].isLetter()) {
            rawEnd--
        }
        if (rawStart >= rawEnd) return null

        var wordStart = rawStart
        val wordEnd = rawEnd

        while (wordStart < wordEnd) {
            val normalized = text.substring(wordStart, wordEnd)
                .replace('\u2019', '\'')
                .lowercase(Locale.FRENCH)

            if (normalized in PROTECTED_COMPOUNDS) {
                break
            }

            val apostropheIndex = (wordStart until wordEnd).firstOrNull { text[it].isApostrophe() }
                ?: break

            val prefix = text.substring(wordStart, apostropheIndex).lowercase(Locale.FRENCH)
            if (prefix in ELISION_PREFIXES && apostropheIndex + 1 < wordEnd) {
                wordStart = apostropheIndex + 1
            } else {
                break
            }
        }

        val extractedWord = text.substring(wordStart, wordEnd)
        if (extractedWord.isBlank() || extractedWord.none { it.isLetter() }) return null

        val sentence = extractSentence(text, wordStart, wordEnd)
        return WordExtractionResult(
            word = extractedWord,
            highlightStart = wordStart,
            highlightEnd = wordEnd,
            sentence = sentence
        )
    }

    private fun resolveInitialLetterIndex(text: String, offset: Int): Int? {
        val ch = text[offset]
        if (ch.isLetter()) return offset
        if (ch.isWordConnector(text, offset)) return offset + 1
        return null
    }

    fun extractSentence(text: String, wordStart: Int, wordEnd: Int): String {
        if (text.isEmpty()) return ""
        val safeStart = wordStart.coerceIn(0, text.length)
        val safeEnd = wordEnd.coerceIn(safeStart, text.length)

        var sentenceStart = safeStart
        while (sentenceStart > 0) {
            val prev = text[sentenceStart - 1]
            if (prev == '.' || prev == '!' || prev == '?' || prev == '…' || prev == '\n') {
                break
            }
            sentenceStart--
        }

        var sentenceEnd = safeEnd
        while (sentenceEnd < text.length) {
            val curr = text[sentenceEnd]
            if (curr == '\n') {
                break
            }
            sentenceEnd++
            if (curr == '.' || curr == '!' || curr == '?' || curr == '…') {
                while (sentenceEnd < text.length && (text[sentenceEnd] == '»' || text[sentenceEnd] == '"')) {
                    sentenceEnd++
                }
                break
            }
        }

        return text.substring(sentenceStart, sentenceEnd)
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
