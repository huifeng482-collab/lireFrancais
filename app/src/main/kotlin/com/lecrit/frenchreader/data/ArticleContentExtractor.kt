package com.lecrit.frenchreader.data

import org.jsoup.Jsoup

/**
 * 新闻网页纯净正文提取器：
 * 自动剔除导航、页脚、订阅弹窗、广告与相关推荐等噪音节点，抽取可读法语正文段落。
 */
object ArticleContentExtractor {

    private val BOILERPLATE_SELECTORS = listOf(
        "script", "style", "noscript", "iframe", "svg", "form", "button",
        "nav", "header", "footer", "aside", "figure", "figcaption",
        "[role=dialog]", "[role=navigation]", ".sr-only",
        "[class*=newsletter]", "[class*=cookie]", "[class*=consent]",
        "[class*=share]", "[class*=social]", "[class*=related]",
        "[class*=comment]", "[class*=banner]", "[class*=promo]",
        "[class*=smartfeed]", "[class*=rebound]"
    ).joinToString(", ")

    private val NOISE_PHRASES = listOf(
        "recevez l'essentiel",
        "recevez nos newsletters",
        "inscription à la newsletter",
        "votre inscription est bien prise en compte",
        "lecture automatique",
        "activez ou désactivez",
        "tous droits réservés",
        "contenus sponsorisés",
        "lire aussi",
        "à lire aussi",
        "sur le même thème",
        "abonnez-vous",
        "connectez-vous"
    )

    fun extractParagraphs(html: String, baseUrl: String = ""): List<String> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)
        doc.select(BOILERPLATE_SELECTORS).remove()

        val containers = listOfNotNull(
            doc.selectFirst("article [itemprop=articleBody]"),
            doc.selectFirst("[itemprop=articleBody]"),
            doc.selectFirst("article"),
            doc.selectFirst("main"),
            doc.body()
        )

        for (container in containers) {
            val paragraphs = container.select("p")
                .map { it.text().replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim() }
                .filter { isReadableParagraph(it) }
                .distinct()

            if (paragraphs.size >= 2 || paragraphs.sumOf { it.length } >= 240) {
                return paragraphs
            }
        }
        return emptyList()
    }

    private fun isReadableParagraph(text: String): Boolean {
        if (text.length < 35) return false
        val lower = text.lowercase()
        if (NOISE_PHRASES.any { lower.contains(it) }) return false
        val letterCount = text.count { it.isLetter() }
        return letterCount >= 25
    }
}
