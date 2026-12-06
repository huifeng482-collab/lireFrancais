package com.lecrit.frenchreader.data

import android.content.Context
import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.FavoriteArticleItem
import com.lecrit.frenchreader.model.LastReadingSession
import com.lecrit.frenchreader.model.ReadingHistoryItem
import com.lecrit.frenchreader.model.SavedReadingPosition
import com.lecrit.frenchreader.util.ReadingArchiveCodec
import com.lecrit.frenchreader.util.ReadingArchiveSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * 持久化管理阅读历史、收藏夹（均包含完整正文快照以支持离线查看）以及上次停止阅读的文章和滚动位置。
 */
class ReadingArchiveStore(context: Context) {

    private val appContext = context.applicationContext
    private val archiveFile = File(appContext.filesDir, ARCHIVE_FILE_NAME)
    private val sessionPrefs = appContext.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private var snapshot: ReadingArchiveSnapshot = loadSnapshotFromDisk()

    private val _history = MutableStateFlow(snapshot.history)
    val history: StateFlow<List<ReadingHistoryItem>> = _history.asStateFlow()

    private val _favorites = MutableStateFlow(snapshot.favorites)
    val favorites: StateFlow<List<FavoriteArticleItem>> = _favorites.asStateFlow()

    private val _favoriteIds = MutableStateFlow(snapshot.favorites.map { it.article.id }.toSet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    fun getLastReadingSession(): LastReadingSession? {
        synchronized(lock) {
            val articleId = sessionPrefs.getString(KEY_LAST_ARTICLE_ID, null).orEmpty()
            if (articleId.isBlank()) return null
            return LastReadingSession(
                articleId = articleId,
                scrollOffsetPx = sessionPrefs.getInt(KEY_LAST_SCROLL_PX, 0).coerceAtLeast(0),
                scrollProgress = sessionPrefs.getFloat(KEY_LAST_SCROLL_PROGRESS, 0f).coerceIn(0f, 1f),
                updatedAt = sessionPrefs.getLong(KEY_LAST_UPDATED_AT, 0L)
            )
        }
    }

    fun getSavedPosition(articleId: String): SavedReadingPosition {
        synchronized(lock) {
            snapshot.history.firstOrNull { it.article.id == articleId }?.let { item ->
                if (item.scrollOffsetPx > 0 || item.scrollProgress > 0f) {
                    return SavedReadingPosition(
                        scrollOffsetPx = item.scrollOffsetPx,
                        scrollProgress = item.scrollProgress
                    )
                }
            }
            val session = getLastReadingSession()
            if (session != null && session.articleId == articleId) {
                return SavedReadingPosition(
                    scrollOffsetPx = session.scrollOffsetPx,
                    scrollProgress = session.scrollProgress
                )
            }
            return SavedReadingPosition()
        }
    }

    fun findArchivedArticle(articleId: String): Article? {
        synchronized(lock) {
            return snapshot.history.firstOrNull { it.article.id == articleId }?.article
                ?: snapshot.favorites.firstOrNull { it.article.id == articleId }?.article
        }
    }

    fun isFavorite(articleId: String): Boolean =
        _favoriteIds.value.contains(articleId)

    fun recordArticleOpened(article: Article) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val preservedPosition = getSavedPosition(article.id)
            val nextHistory = ReadingArchiveCodec.upsertHistory(
                history = snapshot.history,
                article = article,
                nowMs = now
            )
            snapshot = snapshot.copy(history = nextHistory)
            publishAndPersistSnapshotLocked()

            writeLastSessionLocked(
                LastReadingSession(
                    articleId = article.id,
                    scrollOffsetPx = preservedPosition.scrollOffsetPx,
                    scrollProgress = preservedPosition.scrollProgress,
                    updatedAt = now
                ),
                flushImmediately = true
            )
        }
    }

    fun saveReadingProgress(
        article: Article,
        scrollOffsetPx: Int,
        scrollProgress: Float,
        flushImmediately: Boolean = false
    ) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val safeOffset = scrollOffsetPx.coerceAtLeast(0)
            val safeProgress = scrollProgress.coerceIn(0f, 1f)

            writeLastSessionLocked(
                LastReadingSession(
                    articleId = article.id,
                    scrollOffsetPx = safeOffset,
                    scrollProgress = safeProgress,
                    updatedAt = now
                ),
                flushImmediately = flushImmediately
            )

            val nextHistory = ReadingArchiveCodec.updateHistoryProgress(
                history = snapshot.history,
                article = article,
                scrollOffsetPx = safeOffset,
                scrollProgress = safeProgress,
                nowMs = now
            )
            snapshot = snapshot.copy(history = nextHistory)
            publishAndPersistSnapshotLocked()
        }
    }

    fun updateArticleSnapshot(updatedArticle: Article) {
        synchronized(lock) {
            val hasMatch = snapshot.history.any { it.article.id == updatedArticle.id } ||
                snapshot.favorites.any { it.article.id == updatedArticle.id }
            if (!hasMatch) return

            snapshot = ReadingArchiveCodec.updateArticleInArchive(snapshot, updatedArticle)
            publishAndPersistSnapshotLocked()
        }
    }

    fun toggleFavorite(article: Article): Boolean {
        synchronized(lock) {
            val (nextFavorites, isNowFavorite) = ReadingArchiveCodec.toggleFavorite(
                favorites = snapshot.favorites,
                article = article,
                nowMs = System.currentTimeMillis()
            )
            snapshot = snapshot.copy(favorites = nextFavorites)
            publishAndPersistSnapshotLocked()
            return isNowFavorite
        }
    }

    fun removeHistoryItem(articleId: String) {
        synchronized(lock) {
            snapshot = snapshot.copy(
                history = snapshot.history.filterNot { it.article.id == articleId }
            )
            publishAndPersistSnapshotLocked()

            if (sessionPrefs.getString(KEY_LAST_ARTICLE_ID, null) == articleId) {
                sessionPrefs.edit().clear().apply()
            }
        }
    }

    fun clearHistory() {
        synchronized(lock) {
            snapshot = snapshot.copy(history = emptyList())
            publishAndPersistSnapshotLocked()
            sessionPrefs.edit().clear().apply()
        }
    }

    private fun publishAndPersistSnapshotLocked() {
        _history.value = snapshot.history
        _favorites.value = snapshot.favorites
        _favoriteIds.value = snapshot.favorites.map { it.article.id }.toSet()
        writeSnapshotToDiskLocked(snapshot)
    }

    private fun writeLastSessionLocked(session: LastReadingSession, flushImmediately: Boolean) {
        val editor = sessionPrefs.edit()
            .putString(KEY_LAST_ARTICLE_ID, session.articleId)
            .putInt(KEY_LAST_SCROLL_PX, session.scrollOffsetPx)
            .putFloat(KEY_LAST_SCROLL_PROGRESS, session.scrollProgress)
            .putLong(KEY_LAST_UPDATED_AT, session.updatedAt)
        if (flushImmediately) {
            editor.commit()
        } else {
            editor.apply()
        }
    }

    private fun loadSnapshotFromDisk(): ReadingArchiveSnapshot {
        if (!archiveFile.exists()) return ReadingArchiveSnapshot()
        return runCatching {
            val raw = archiveFile.readText(Charsets.UTF_8)
            ReadingArchiveCodec.decodeSnapshot(raw)
        }.getOrDefault(ReadingArchiveSnapshot())
    }

    private fun writeSnapshotToDiskLocked(current: ReadingArchiveSnapshot) {
        runCatching {
            archiveFile.parentFile?.mkdirs()
            val tmpFile = File(archiveFile.parentFile, "$ARCHIVE_FILE_NAME.tmp")
            val json = ReadingArchiveCodec.encodeSnapshot(current)
            tmpFile.writeText(json, Charsets.UTF_8)
            if (archiveFile.exists()) {
                archiveFile.delete()
            }
            if (!tmpFile.renameTo(archiveFile)) {
                archiveFile.writeText(json, Charsets.UTF_8)
                tmpFile.delete()
            }
        }
    }

    companion object {
        private const val ARCHIVE_FILE_NAME = "reading_archive_v1.json"
        private const val SESSION_PREFS_NAME = "lecrit_last_session"
        private const val KEY_LAST_ARTICLE_ID = "last_article_id"
        private const val KEY_LAST_SCROLL_PX = "last_scroll_px"
        private const val KEY_LAST_SCROLL_PROGRESS = "last_scroll_progress"
        private const val KEY_LAST_UPDATED_AT = "last_updated_at"
    }
}
