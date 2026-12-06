package com.lecrit.frenchreader.data

import com.lecrit.frenchreader.model.SentenceAnalysisResult
import com.lecrit.frenchreader.model.SentenceAnalysisUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * DeepSeek 协议拼装与解析工具（纯 Kotlin，可脱离 Android 单元测试）。
 */
object DeepSeekProtocol {

    fun resolveEndpoint(baseUrl: String): String {
        val clean = baseUrl.trim().ifBlank { DeepSeekConfigStore.DEFAULT_BASE_URL }.trimEnd('/')
        return if (clean.endsWith("/chat/completions")) {
            clean
        } else {
            "$clean/chat/completions"
        }
    }

    fun buildAnalysisRequestJson(model: String, word: String, sentence: String): String {
        val cleanModel = model.trim().ifBlank { DeepSeekConfigStore.DEFAULT_MODEL }
        val systemPrompt = """
            你是精炼的法语阅读助手。请用简体中文解析用户提供的法语原句及目标词，并只输出一个合法 JSON 对象，不要输出 Markdown 代码块或任何多余说明。
            JSON 字段严格为：
            {"translation":"自然流畅的中文整句译文","context_meaning":"目标词在本句中的精确语境含义（简短）","grammar_note":"1~2句核心语法/搭配/指代点拨"}
        """.trimIndent()

        val userPrompt = "目标词：$word\n法语原句：$sentence"

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }

        return JSONObject().apply {
            put("model", cleanModel)
            put("messages", messages)
            put("temperature", 0.2)
            put("max_tokens", 280)
        }.toString()
    }

    fun buildConnectionTestJson(model: String): String {
        val cleanModel = model.trim().ifBlank { DeepSeekConfigStore.DEFAULT_MODEL }
        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "user")
                put("content", "Reply OK")
            })
        }
        return JSONObject().apply {
            put("model", cleanModel)
            put("messages", messages)
            put("max_tokens", 16)
        }.toString()
    }

    fun parseAnalysisResponse(responseBody: String): SentenceAnalysisResult? {
        val root = runCatching { JSONObject(responseBody) }.getOrNull() ?: return null
        val content = root.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content", "")
            ?.trim()
            .orEmpty()

        if (content.isBlank()) return null

        val unwrapped = stripCodeFences(content)
        val parsedJson = parseJsonCandidate(unwrapped)
        if (parsedJson != null) {
            val translation = parsedJson.optString("translation", "").trim()
            val contextMeaning = parsedJson.optString("context_meaning", "").trim()
            val grammarNote = parsedJson.optString("grammar_note", "").trim()
            if (translation.isNotEmpty() || contextMeaning.isNotEmpty() || grammarNote.isNotEmpty()) {
                return SentenceAnalysisResult(
                    translation = translation.ifEmpty { unwrapped },
                    contextMeaning = contextMeaning,
                    grammarNote = grammarNote
                )
            }
        }

        return SentenceAnalysisResult(translation = unwrapped)
    }

    fun extractErrorMessage(responseBody: String, httpCode: Int): String {
        val message = runCatching {
            JSONObject(responseBody)
                .optJSONObject("error")
                ?.optString("message", "")
                ?.trim()
        }.getOrNull().orEmpty()

        return if (message.isNotEmpty()) {
            "DeepSeek 错误（HTTP $httpCode）：$message"
        } else {
            "DeepSeek 请求失败（HTTP $httpCode）"
        }
    }

    private fun stripCodeFences(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val lines = trimmed.lines()
        if (lines.size < 2) return trimmed.removePrefix("```").removeSuffix("```").trim()
        val endIdx = if (lines.last().trim().startsWith("```")) lines.lastIndex else lines.size
        return lines.subList(1, endIdx).joinToString("\n").trim()
    }

    private fun parseJsonCandidate(text: String): JSONObject? {
        runCatching { JSONObject(text) }.getOrNull()?.let { return it }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull()
        }
        return null
    }
}

/**
 * 按需调用的 DeepSeek 原句翻译与语法拆解服务（国内直连，内置同句内存缓存）。
 */
class DeepSeekSentenceService(
    private val configStore: DeepSeekConfigStore,
    private val client: OkHttpClient = defaultOkHttpClient()
) {
    private val cache = ConcurrentHashMap<String, SentenceAnalysisResult>()

    suspend fun analyzeSentence(word: String, sentence: String): SentenceAnalysisUiState =
        withContext(Dispatchers.IO) {
            val config = configStore.config.value
            if (!config.isConfigured) {
                return@withContext SentenceAnalysisUiState.NeedApiKey
            }

            val cleanSentence = sentence.trim().ifBlank { word.trim() }
            if (cleanSentence.isEmpty()) {
                return@withContext SentenceAnalysisUiState.Error("未能提取到有效原句")
            }

            val cacheKey = "${word.trim().lowercase()}::$cleanSentence"
            cache[cacheKey]?.let { cached ->
                return@withContext SentenceAnalysisUiState.Success(cached)
            }

            try {
                val endpoint = DeepSeekProtocol.resolveEndpoint(config.baseUrl)
                val payload = DeepSeekProtocol.buildAnalysisRequestJson(config.model, word, cleanSentence)
                val request = Request.Builder()
                    .url(endpoint)
                    .header("Authorization", "Bearer ${config.apiKey}")
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val message = when (response.code) {
                            401, 403 -> "API Key 无效、无权限或账户余额不足（HTTP ${response.code}）"
                            else -> DeepSeekProtocol.extractErrorMessage(body, response.code)
                        }
                        return@withContext SentenceAnalysisUiState.Error(message)
                    }

                    val parsed = DeepSeekProtocol.parseAnalysisResponse(body)
                    if (parsed != null) {
                        cache[cacheKey] = parsed
                        SentenceAnalysisUiState.Success(parsed)
                    } else {
                        SentenceAnalysisUiState.Error("DeepSeek 返回内容格式异常，请稍后重试")
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: IOException) {
                SentenceAnalysisUiState.Error("无法连接 DeepSeek 接口，请检查网络或 Base URL")
            } catch (_: Throwable) {
                SentenceAnalysisUiState.Error("原句译析时发生异常，请稍后重试")
            }
        }

    suspend fun testConnection(config: DeepSeekConfig): Result<String> = withContext(Dispatchers.IO) {
        val key = config.apiKey.trim()
        val baseUrl = config.baseUrl.trim().ifBlank { DeepSeekConfigStore.DEFAULT_BASE_URL }
        if (key.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请先填写 API Key"))
        }
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Base URL 需以 http:// 或 https:// 开头"))
        }

        return@withContext try {
            val endpoint = DeepSeekProtocol.resolveEndpoint(baseUrl)
            val payload = DeepSeekProtocol.buildConnectionTestJson(config.model)
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $key")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Result.success("连接成功，已就绪")
                } else {
                    Result.failure(IOException(DeepSeekProtocol.extractErrorMessage(body, response.code)))
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: IOException) {
            Result.failure(IOException("无法连接到该接口地址，请检查网络或 Base URL"))
        } catch (e: Throwable) {
            Result.failure(IllegalStateException(e.message ?: "连接测试失败"))
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
