package com.lecrit.frenchreader.data

import android.content.Context
import com.lecrit.frenchreader.model.Article
import com.lecrit.frenchreader.model.ArticleFeedback
import com.lecrit.frenchreader.model.DifficultyFeedback
import com.lecrit.frenchreader.model.DifficultyLevel
import com.lecrit.frenchreader.model.InterestFeedback
import com.lecrit.frenchreader.model.ReadingProfileSummary
import com.lecrit.frenchreader.model.StoredArticleFeedback
import com.lecrit.frenchreader.util.ArticleRecommendationEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 持久化用户的阅读回执（难度感受 / 题材兴趣）与已读记录，并实时产出阅读画像。
 */
class ReadingPreferenceStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _feedbacks = MutableStateFlow(loadFeedbacksFromPrefs())
    val feedbacks: StateFlow<Map<String, StoredArticleFeedback>> = _feedbacks.asStateFlow()

    private val _readArticleIds = MutableStateFlow(loadReadIdsFromPrefs())
    val readArticleIds: StateFlow<Set<String>> = _readArticleIds.asStateFlow()

    private val _profile = MutableStateFlow(
        ArticleRecommendationEngine.computeProfile(_feedbacks.value.values, _readArticleIds.value)
    )
    val profile: StateFlow<ReadingProfileSummary> = _profile.asStateFlow()

    fun getFeedback(articleId: String): ArticleFeedback {
        val stored = _feedbacks.value[articleId]
        return ArticleFeedback(
            articleId = articleId,
            interest = stored?.interest,
            difficulty = stored?.difficulty
        )
    }

    fun saveFeedback(article: Article, feedback: ArticleFeedback) {
        synchronized(lock) {
            val nextMap = _feedbacks.value.toMutableMap()
            if (feedback.interest == null && feedback.difficulty == null) {
                nextMap.remove(article.id)
            } else {
                nextMap[article.id] = StoredArticleFeedback(
                    articleId = article.id,
                    sourceName = article.sourceName,
                    category = article.category,
                    articleDifficulty = article.difficulty,
                    interest = feedback.interest,
                    difficulty = feedback.difficulty,
                    updatedAt = System.currentTimeMillis()
                )
            }
            _feedbacks.value = nextMap
            _profile.value = ArticleRecommendationEngine.computeProfile(nextMap.values, _readArticleIds.value)
            persistFeedbacks(nextMap)
        }
    }

    fun markArticleRead(articleId: String) {
        if (articleId.isBlank()) return
        synchronized(lock) {
            val current = _readArticleIds.value
            if (articleId in current) return
            val ordered = LinkedHashSet<String>(current.size + 1)
            ordered.addAll(current)
            ordered.add(articleId)
            while (ordered.size > MAX_READ_HISTORY) {
                val first = ordered.firstOrNull() ?: break
                ordered.remove(first)
            }
            _readArticleIds.value = ordered
            _profile.value = ArticleRecommendationEngine.computeProfile(_feedbacks.value.values, ordered)
            persistReadIds(ordered)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            prefs.edit().clear().apply()
            _feedbacks.value = emptyMap()
            _readArticleIds.value = emptySet()
            _profile.value = ArticleRecommendationEngine.computeProfile(emptyList(), emptySet())
        }
    }

    private fun loadFeedbacksFromPrefs(): Map<String, StoredArticleFeedback> {
        val raw = prefs.getString(KEY_FEEDBACKS, null) ?: return emptyMap()
        return runCatching {
            val array = JSONArray(raw)
            buildMap {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("articleId", "")
                    if (id.isBlank()) continue
                    val diffLevel = runCatching {
                        DifficultyLevel.valueOf(obj.optString("articleDifficulty", "B1"))
                    }.getOrDefault(DifficultyLevel.B1)
                    val interest = obj.optString("interest", "").takeIf { it.isNotBlank() }?.let { name ->
                        runCatching { InterestFeedback.valueOf(name) }.getOrNull()
                    }
                    val difficulty = obj.optString("difficulty", "").takeIf { it.isNotBlank() }?.let { name ->
                        runCatching { DifficultyFeedback.valueOf(name) }.getOrNull()
                    }
                    put(
                        id,
                        StoredArticleFeedback(
                            articleId = id,
                            sourceName = obj.optString("sourceName", "L'Écrit 精选"),
                            category = obj.optString("category", "ACTUALITÉ"),
                            articleDifficulty = diffLevel,
                            interest = interest,
                            difficulty = difficulty,
                            updatedAt = obj.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun loadReadIdsFromPrefs(): Set<String> {
        val raw = prefs.getString(KEY_READ_IDS, null) ?: return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    val id = array.optString(i, "")
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun persistFeedbacks(map: Map<String, StoredArticleFeedback>) {
        val array = JSONArray()
        map.values.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("articleId", item.articleId)
                    put("sourceName", item.sourceName)
                    put("category", item.category)
                    put("articleDifficulty", item.articleDifficulty.name)
                    put("interest", item.interest?.name ?: "")
                    put("difficulty", item.difficulty?.name ?: "")
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        prefs.edit().putString(KEY_FEEDBACKS, array.toString()).apply()
    }

    private fun persistReadIds(ids: Set<String>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        prefs.edit().putString(KEY_READ_IDS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "lecrit_reading_prefs"
        private const val KEY_FEEDBACKS = "feedbacks_json"
        private const val KEY_READ_IDS = "read_ids_json"
        private const val MAX_READ_HISTORY = 500
    }
}
