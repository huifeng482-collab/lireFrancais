package com.lecrit.frenchreader.data

import android.content.Context
import com.lecrit.frenchreader.model.RssFeedSource
import org.json.JSONArray
import org.json.JSONObject

/**
 * 本地持久化用户的 RSS 订阅源列表：
 * 预置 15 个实测可用的法语优质 RSS/Atom 订阅源，并支持版本升级时平滑合并新源。
 */
class RssFeedStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFeeds(): List<RssFeedSource> {
        val raw = prefs.getString(KEY_FEEDS, null)
        if (raw == null) {
            prefs.edit().putInt(KEY_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION).apply()
            return DEFAULT_FEEDS
        }

        val parsed = runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        RssFeedSource(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            url = obj.getString("url"),
                            category = obj.optString("category", "ACTUALITÉ"),
                            enabled = obj.optBoolean("enabled", true),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                }
            }
        }.getOrElse { DEFAULT_FEEDS }

        val storedVersion = prefs.getInt(KEY_SCHEMA_VERSION, 1)
        if (storedVersion < CURRENT_SCHEMA_VERSION) {
            val existingIds = parsed.map { it.id }.toSet()
            val existingUrls = parsed.map { it.url.lowercase() }.toSet()
            val additions = DEFAULT_FEEDS.filter {
                it.id !in existingIds && it.url.lowercase() !in existingUrls
            }
            val merged = parsed + additions
            saveFeeds(merged)
            prefs.edit().putInt(KEY_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION).apply()
            return merged
        }
        return parsed
    }

    fun saveFeeds(feeds: List<RssFeedSource>) {
        val array = JSONArray()
        feeds.forEach { feed ->
            array.put(
                JSONObject().apply {
                    put("id", feed.id)
                    put("name", feed.name)
                    put("url", feed.url)
                    put("category", feed.category)
                    put("enabled", feed.enabled)
                    put("isDefault", feed.isDefault)
                }
            )
        }
        prefs.edit()
            .putString(KEY_FEEDS, array.toString())
            .putInt(KEY_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "lecrit_rss_prefs"
        private const val KEY_FEEDS = "rss_feeds_json"
        private const val KEY_SCHEMA_VERSION = "rss_schema_version"
        private const val CURRENT_SCHEMA_VERSION = 2

        val DEFAULT_FEEDS: List<RssFeedSource> = listOf(
            // 原 4 个主流默认订阅源
            RssFeedSource(
                id = "franceinfo",
                name = "Franceinfo",
                url = "https://www.franceinfo.fr/titres.rss",
                category = "ACTUALITÉ",
                enabled = true,
                isDefault = true
            ),
            RssFeedSource(
                id = "france24",
                name = "France 24",
                url = "https://www.france24.com/fr/rss",
                category = "MONDE",
                enabled = true,
                isDefault = true
            ),
            RssFeedSource(
                id = "rfi",
                name = "RFI",
                url = "https://www.rfi.fr/fr/rss",
                category = "INTERNATIONAL",
                enabled = true,
                isDefault = true
            ),
            RssFeedSource(
                id = "lemonde",
                name = "Le Monde",
                url = "https://www.lemonde.fr/rss/une.xml",
                category = "PRESSE",
                enabled = true,
                isDefault = true
            ),
            // 新增 5 个默认开启的高质法语订阅源
            RssFeedSource(
                id = "theconversation",
                name = "The Conversation FR",
                url = "https://theconversation.com/fr/articles.atom",
                category = "SAVOIRS",
                enabled = true,
                isDefault = true
            ),
            RssFeedSource(
                id = "20minutes",
                name = "20 Minutes",
                url = "https://www.20minutes.fr/feeds/rss-une.xml",
                category = "ACTUALITÉ",
                enabled = true,
                isDefault = true
            ),
            RssFeedSource(
                id = "slate",
                name = "Slate.fr",
                url = "https://www.slate.fr/rss.xml",
                category = "SOCIÉTÉ",
                enabled = true,
                isDefault = true
            ),
            RssFeedSource(
                id = "numerama",
                name = "Numerama",
                url = "https://www.numerama.com/feed/",
                category = "TECH",
                enabled = true,
                isDefault = true
            ),
            RssFeedSource(
                id = "rfi_facile",
                name = "RFI Français Facile",
                url = "https://www.rfi.fr/fr/podcasts/journal-fran%C3%A7ais-facile/podcast",
                category = "FACILE",
                enabled = true,
                isDefault = true
            ),
            // 新增 6 个细分频道预置源（可在订阅管理弹窗中一键开启）
            RssFeedSource(
                id = "franceinfo_culture",
                name = "Franceinfo Culture",
                url = "https://www.franceinfo.fr/culture.rss",
                category = "CULTURE",
                enabled = false,
                isDefault = true
            ),
            RssFeedSource(
                id = "franceinfo_sciences",
                name = "Franceinfo Sciences",
                url = "https://www.franceinfo.fr/sciences.rss",
                category = "SCIENCES",
                enabled = false,
                isDefault = true
            ),
            RssFeedSource(
                id = "futura_sciences",
                name = "Futura-Sciences",
                url = "https://www.futura-sciences.com/rss/actualites.xml",
                category = "SCIENCES",
                enabled = false,
                isDefault = true
            ),
            RssFeedSource(
                id = "radiocanada",
                name = "Radio-Canada",
                url = "https://ici.radio-canada.ca/rss/4159",
                category = "CANADA",
                enabled = false,
                isDefault = true
            ),
            RssFeedSource(
                id = "lemonde_culture",
                name = "Le Monde Culture",
                url = "https://www.lemonde.fr/culture/rss_full.xml",
                category = "CULTURE",
                enabled = false,
                isDefault = true
            ),
            RssFeedSource(
                id = "courrier_societe",
                name = "Courrier International",
                url = "https://www.courrierinternational.com/feed/rubrique/societe/rss.xml",
                category = "SOCIÉTÉ",
                enabled = false,
                isDefault = true
            )
        )
    }
}
