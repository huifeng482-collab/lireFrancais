package com.lecrit.frenchreader.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DeepSeekConfig(
    val apiKey: String = "",
    val baseUrl: String = DeepSeekConfigStore.DEFAULT_BASE_URL,
    val model: String = DeepSeekConfigStore.DEFAULT_MODEL
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank()
}

/**
 * 本地持久化 DeepSeek API 配置（兼容任意 OpenAI 格式接口与模型名称）。
 */
class DeepSeekConfigStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadFromPrefs())
    val config: StateFlow<DeepSeekConfig> = _config.asStateFlow()

    fun save(apiKey: String, baseUrl: String, model: String) {
        val clean = DeepSeekConfig(
            apiKey = apiKey.trim(),
            baseUrl = baseUrl.trim().ifBlank { DEFAULT_BASE_URL },
            model = model.trim().ifBlank { DEFAULT_MODEL }
        )
        prefs.edit()
            .putString(KEY_API_KEY, clean.apiKey)
            .putString(KEY_BASE_URL, clean.baseUrl)
            .putString(KEY_MODEL, clean.model)
            .apply()
        _config.value = clean
    }

    private fun loadFromPrefs(): DeepSeekConfig = DeepSeekConfig(
        apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
        baseUrl = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL).orEmpty().ifBlank { DEFAULT_BASE_URL },
        model = prefs.getString(KEY_MODEL, DEFAULT_MODEL).orEmpty().ifBlank { DEFAULT_MODEL }
    )

    companion object {
        private const val PREFS_NAME = "lecrit_deepseek_prefs"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"

        const val DEFAULT_BASE_URL = "https://api.deepseek.com"
        const val DEFAULT_MODEL = "deepseek-chat"
    }
}
