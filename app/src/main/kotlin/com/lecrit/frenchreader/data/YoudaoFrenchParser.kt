package com.lecrit.frenchreader.data

import com.lecrit.frenchreader.model.TranslationResult
import org.json.JSONArray
import org.json.JSONObject

/**
 * 中国境内免代理直连有道法汉词典 JSON 解析器：
 * 优先提取 `fc`（《现代法汉汉法词典》）的词性、音标、原形与核心释义；
 * 若 `fc` 缺失，则回退提取 `web_trans` 网络释义。
 */
object YoudaoFrenchParser {

    fun parse(jsonBody: String, queriedWord: String): TranslationResult? {
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return null

        parseFormalFrenchDict(root, queriedWord)?.let { return it }
        parseWebTranslations(root, queriedWord)?.let { return it }

        return null
    }

    private fun parseFormalFrenchDict(root: JSONObject, queriedWord: String): TranslationResult? {
        val wordArray = root.optJSONObject("fc")?.optJSONArray("word") ?: return null
        if (wordArray.length() == 0) return null

        val wordObj = wordArray.optJSONObject(0) ?: return null
        val lemma = extractReturnPhrase(wordObj).ifBlank { queriedWord }
        val pron = wordObj.optString("phone", "").trim()

        val trsArray = wordObj.optJSONArray("trs") ?: return null
        val posList = mutableListOf<String>()
        val meanings = mutableListOf<String>()

        for (i in 0 until trsArray.length()) {
            val trGroup = trsArray.optJSONObject(i) ?: continue
            val pos = trGroup.optString("pos", "").trim()
            if (pos.isNotEmpty() && pos !in posList) {
                posList += pos
            }

            val trList = trGroup.optJSONArray("tr") ?: continue
            for (j in 0 until trList.length()) {
                val trObj = trList.optJSONObject(j) ?: continue
                val lObj = trObj.optJSONObject("l") ?: continue
                val iNode = lObj.opt("i")
                when (iNode) {
                    is JSONArray -> {
                        for (k in 0 until iNode.length()) {
                            val text = iNode.optString(k, "").trim()
                            if (text.isNotEmpty() && text !in meanings && meanings.size < 4) {
                                meanings += text
                            }
                        }
                    }
                    is String -> {
                        val text = iNode.trim()
                        if (text.isNotEmpty() && text !in meanings && meanings.size < 4) {
                            meanings += text
                        }
                    }
                }
            }
        }

        if (meanings.isEmpty()) return null

        return TranslationResult(
            lemma = lemma,
            pos = posList.take(2).joinToString(" / "),
            meaning = meanings.joinToString("；"),
            pron = pron,
            source = "有道词典"
        )
    }

    private fun parseWebTranslations(root: JSONObject, queriedWord: String): TranslationResult? {
        val list = root.optJSONObject("web_trans")?.optJSONArray("web-translation") ?: return null
        if (list.length() == 0) return null

        var targetItem: JSONObject? = null
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val same = item.optString("@same", "")
            val key = item.optString("key", "")
            if (same == "true" || key.equals(queriedWord, ignoreCase = true)) {
                targetItem = item
                break
            }
        }
        val chosen = targetItem ?: return null
        val transArray = chosen.optJSONArray("trans") ?: return null
        val meanings = mutableListOf<String>()

        for (i in 0 until transArray.length()) {
            val value = transArray.optJSONObject(i)?.optString("value", "")?.trim().orEmpty()
            if (value.isNotEmpty() && value !in meanings && meanings.size < 3) {
                meanings += value
            }
        }
        if (meanings.isEmpty()) return null

        return TranslationResult(
            lemma = queriedWord,
            pos = "",
            meaning = meanings.joinToString("；"),
            note = "网络释义",
            source = "有道词典"
        )
    }

    private fun extractReturnPhrase(wordObj: JSONObject): String {
        val lObj = wordObj.optJSONObject("return-phrase")?.optJSONObject("l") ?: return ""
        val iNode = lObj.opt("i")
        return when (iNode) {
            is String -> iNode.trim()
            is JSONArray -> iNode.optString(0, "").trim()
            else -> ""
        }
    }
}
