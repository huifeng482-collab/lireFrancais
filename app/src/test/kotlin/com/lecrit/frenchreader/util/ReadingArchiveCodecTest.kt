package com.lecrit.frenchreader.util

import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.DifficultyLevel
import com.lecrit.frenchreader.model.FavoriteArticleItem
import com.lecrit.frenchreader.model.ReadingHistoryItem
import com.lecrit.frenchreader.model.SavedReadingPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingArchiveCodecTest {

    private fun sampleArticle(
        id: String,
        paragraphs: List<String> = listOf("Premier paragraphe en français.", "Deuxième paragraphe."),
        isFullTextLoaded: Boolean = true
    ) = Article(
        id = id,
        title = "Article $id",
        category = "CULTURE",
        difficulty = DifficultyLevel.B2,
        readingMinutes = 4,
        paragraphs = paragraphs,
        sourceName = "Le Monde",
        sourceUrl = "https://example.com/$id",
        publishedAt = "2026-12-06",
        isFromRss = true,
        isFullTextLoaded = isFullTextLoaded
    )

    @Test
    fun `encode and decode snapshot round-trip all article fields, history progress, and favorites`() {
        val a1 = sampleArticle("a1")
        val a2 = sampleArticle("a2", paragraphs = listOf("Texte complet."))
        val snapshot = ReadingArchiveSnapshot(
            history = listOf(
                ReadingHistoryItem(
                    article = a1,
                    lastOpenedAt = 1_700_000_000_000L,
                    scrollOffsetPx = 640,
                    scrollProgress = 0.42f
                )
            ),
            favorites = listOf(
                FavoriteArticleItem(
                    article = a2,
                    savedAt = 1_700_000_100_000L
                )
            )
        )

        val encoded = ReadingArchiveCodec.encodeSnapshot(snapshot)
        val decoded = ReadingArchiveCodec.decodeSnapshot(encoded)

        assertEquals(1, decoded.history.size)
        assertEquals("a1", decoded.history[0].article.id)
        assertEquals(DifficultyLevel.B2, decoded.history[0].article.difficulty)
        assertEquals(listOf("Premier paragraphe en français.", "Deuxième paragraphe."), decoded.history[0].article.paragraphs)
        assertEquals(640, decoded.history[0].scrollOffsetPx)
        assertEquals(0.42f, decoded.history[0].scrollProgress, 0.001f)

        assertEquals(1, decoded.favorites.size)
        assertEquals("a2", decoded.favorites[0].article.id)
        assertEquals("https://example.com/a2", decoded.favorites[0].article.sourceUrl)
        assertEquals(1_700_000_100_000L, decoded.favorites[0].savedAt)
    }

    @Test
    fun `upsertHistory preserves saved scroll progress on reopen and enforces max capacity`() {
        val a1 = sampleArticle("a1")
        val a2 = sampleArticle("a2")
        val a3 = sampleArticle("a3")

        val step1 = ReadingArchiveCodec.updateHistoryProgress(
            history = emptyList(),
            article = a1,
            scrollOffsetPx = 520,
            scrollProgress = 0.35f,
            nowMs = 100L
        )
        val step2 = ReadingArchiveCodec.upsertHistory(step1, a2, nowMs = 200L)
        assertEquals(listOf("a2", "a1"), step2.map { it.article.id })

        val reopened = ReadingArchiveCodec.upsertHistory(step2, a1, nowMs = 300L)
        assertEquals(listOf("a1", "a2"), reopened.map { it.article.id })
        assertEquals(520, reopened.first().scrollOffsetPx)
        assertEquals(0.35f, reopened.first().scrollProgress, 0.001f)

        val capped = ReadingArchiveCodec.upsertHistory(reopened, a3, nowMs = 400L, maxItems = 2)
        assertEquals(listOf("a3", "a1"), capped.map { it.article.id })
    }

    @Test
    fun `toggleFavorite adds and removes cleanly while updateArticleInArchive refreshes snapshots`() {
        val preview = sampleArticle("rss1", paragraphs = listOf("Résumé court."), isFullTextLoaded = false)
        val full = sampleArticle(
            "rss1",
            paragraphs = listOf("Résumé court.", "Corps complet extrait du site web."),
            isFullTextLoaded = true
        )

        val (addedList, isFav1) = ReadingArchiveCodec.toggleFavorite(emptyList(), preview, nowMs = 500L)
        assertTrue(isFav1)
        assertEquals(1, addedList.size)

        val snapshot = ReadingArchiveSnapshot(
            history = listOf(ReadingHistoryItem(article = preview, lastOpenedAt = 400L)),
            favorites = addedList
        )
        val refreshed = ReadingArchiveCodec.updateArticleInArchive(snapshot, full)
        assertTrue(refreshed.history.first().article.isFullTextLoaded)
        assertEquals(2, refreshed.history.first().article.paragraphs.size)
        assertTrue(refreshed.favorites.first().article.isFullTextLoaded)

        val (removedList, isFav2) = ReadingArchiveCodec.toggleFavorite(refreshed.favorites, full, nowMs = 600L)
        assertFalse(isFav2)
        assertTrue(removedList.isEmpty())
    }

    @Test
    fun `resolveRestoreScrollOffset uses exact px when valid and falls back to proportional progress`() {
        assertEquals(
            0,
            ReadingArchiveCodec.resolveRestoreScrollOffset(SavedReadingPosition(300, 0.5f), maxScrollPx = 0)
        )
        assertEquals(
            420,
            ReadingArchiveCodec.resolveRestoreScrollOffset(SavedReadingPosition(420, 0.5f), maxScrollPx = 1000)
        )
        assertEquals(
            300,
            ReadingArchiveCodec.resolveRestoreScrollOffset(SavedReadingPosition(1200, 0.5f), maxScrollPx = 600)
        )
        assertEquals(
            250,
            ReadingArchiveCodec.resolveRestoreScrollOffset(SavedReadingPosition(0, 0.25f), maxScrollPx = 1000)
        )
    }
}
