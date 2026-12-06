package com.lecrit.frenchreader.data

import android.content.Context
import com.lecrit.frenchreader.model.LookupUiState
import com.lecrit.frenchreader.model.TranslationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 双层法汉词典仓库：
 * 1. 优先查询内置 16 万+ 词条 SQLite 离线词库（french_zh_dict.db），零延迟秒出且内存极省；
 * 2. 离线未命中时，自动调用中国境内直连可达的有道法汉词典接口，并在内存中缓存结果。
 */
class FrenchDictionaryRepository(
    context: Context,
    private val client: OkHttpClient = defaultOkHttpClient()
) {
    private val appContext = context.applicationContext
    private val sqliteStore = SqliteOfflineDictionaryStore(appContext)
    private val indexMutex = Mutex()

    @Volatile
    private var offlineIndex: OfflineDictionaryIndex? = null

    private val memoryCache = ConcurrentHashMap<String, TranslationResult>()

    suspend fun preload() = withContext(Dispatchers.IO) {
        runCatching { getOrLoadOfflineIndex() }
    }

    suspend fun lookup(word: String): LookupUiState = withContext(Dispatchers.IO) {
        val key = OfflineDictionaryIndex.normalize(word)
        if (key.isEmpty()) return@withContext LookupUiState.NotFound(word)

        memoryCache[key]?.let { cached ->
            return@withContext LookupUiState.Found(cached)
        }

        val offlineHit = try {
            getOrLoadOfflineIndex().lookup(word)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
        if (offlineHit != null) {
            memoryCache[key] = offlineHit
            return@withContext LookupUiState.Found(offlineHit)
        }

        try {
            val onlineHit = fetchYoudao(word) ?: fetchYoudao(key)
            if (onlineHit != null) {
                memoryCache[key] = onlineHit
                LookupUiState.Found(onlineHit)
            } else {
                LookupUiState.NotFound(word)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: IOException) {
            LookupUiState.Error("离线词典未收录「$word」，且在线有道词典连接失败")
        } catch (_: Throwable) {
            LookupUiState.Error("查询「$word」时出现异常，请稍后重试")
        }
    }

    private suspend fun getOrLoadOfflineIndex(): OfflineDictionaryIndex {
        offlineIndex?.let { return it }
        return indexMutex.withLock {
            offlineIndex?.let { return@withLock it }
            val loaded = sqliteStore.openIndex()
            offlineIndex = loaded
            loaded
        }
    }

    private fun fetchYoudao(query: String): TranslationResult? {
        val url = YOUDAO_API_URL.toHttpUrl().newBuilder()
            .addQueryParameter("doctype", "json")
            .addQueryParameter("jsonversion", "4")
            .addQueryParameter("le", "fr")
            .addQueryParameter("q", query.replace('\u2019', '\''))
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            return YoudaoFrenchParser.parse(body, query)
        }
    }

    companion object {
        private const val YOUDAO_API_URL = "https://dict.youdao.com/jsonapi_s"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36"

        private fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
