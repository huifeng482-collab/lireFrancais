package com.lecrit.frenchreader.data

import com.lecrit.frenchreader.model.DifficultyLevel
import com.lecrit.frenchreader.model.RssFeedSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RssParserTest {

    private val sampleFeed = RssFeedSource(
        id = "lemonde",
        name = "Le Monde",
        url = "https://www.lemonde.fr/rss/une.xml",
        category = "PRESSE"
    )

    @Test
    fun `parses RSS 2_0 items with CDATA, entities, and automatic difficulty grading`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Le Monde</title>
                <item>
                  <title><![CDATA[Un café sans téléphone à Lyon]]></title>
                  <link>https://www.lemonde.fr/societe/article/2026/12/05/cafe.html</link>
                  <description><![CDATA[<p>Paul va au café avec son ami. Il boit du thé et lit un livre calme.</p>]]></description>
                  <pubDate>Sat, 05 Dec 2026 10:05:40 +0100</pubDate>
                  <category>Soci&#xE9;t&#xE9;</category>
                </item>
                <item>
                  <title><![CDATA[Réforme institutionnelle européenne]]></title>
                  <link>https://www.lemonde.fr/international/article/2026/12/05/reforme.html</link>
                  <description><![CDATA[<p>L'articulation contemporaine des politiques environnementales et des transformations macroéconomiques soulève des interrogations épistémologiques considérables concernant l'efficacité des mécanismes institutionnels supranationaux.</p>]]></description>
                  <pubDate>Sat, 05 Dec 2026 11:00:00 +0100</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val articles = RssParser.parse(xml, sampleFeed)
        assertEquals(2, articles.size)
        val first = articles[0]
        assertEquals("Un café sans téléphone à Lyon", first.title)
        assertEquals("SOCIÉTÉ", first.category)
        assertEquals("05 Dec", first.publishedAt)
        assertTrue(first.isFromRss)
        assertEquals(DifficultyLevel.A2, first.difficulty)

        val second = articles[1]
        assertTrue(
            "长难学术政治新闻应评为 B2 或 C1，实际为 ${second.difficulty}",
            second.difficulty == DifficultyLevel.B2 || second.difficulty == DifficultyLevel.C1
        )
    }

    @Test
    fun `parses Atom feed entries`() {
        val atom = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>RFI</title>
              <entry>
                <title>La pause déjeuner en France</title>
                <link rel="alternate" href="https://www.rfi.fr/fr/culture/pause.html"/>
                <updated>2026-12-05T12:00:00Z</updated>
                <summary>En France, le repas de midi reste un moment important pour discuter entre collègues.</summary>
              </entry>
            </feed>
        """.trimIndent()

        val articles = RssParser.parse(atom, sampleFeed.copy(id = "rfi", name = "RFI"))
        assertEquals(1, articles.size)
        assertEquals("La pause déjeuner en France", articles.first().title)
        assertEquals("12-05", articles.first().publishedAt)
        assertEquals("https://www.rfi.fr/fr/culture/pause.html", articles.first().sourceUrl)
    }

    @Test
    fun `ArticleContentExtractor strips nav, footer, and newsletter noise`() {
        val html = """
            <html>
              <body>
                <nav><p>Menu principal et abonnement rapide à notre service.</p></nav>
                <article>
                  <p>À Lyon, plusieurs librairies proposent désormais des soirées de lecture sans écran pour les étudiants.</p>
                  <p class="newsletter-box">Recevez nos newsletters chaque matin dans votre boîte mail.</p>
                  <p>Les visiteurs apprécient cette atmosphère paisible qui favorise la concentration et les échanges humains.</p>
                </article>
                <footer><p>Tous droits réservés 2026.</p></footer>
              </body>
            </html>
        """.trimIndent()

        val paragraphs = ArticleContentExtractor.extractParagraphs(html)
        assertEquals(2, paragraphs.size)
        assertTrue(paragraphs[0].startsWith("À Lyon"))
        assertFalse(paragraphs.any { it.contains("newsletters") })
        assertFalse(paragraphs.any { it.contains("Tous droits réservés") })
    }

    @Test
    fun `default RSS feed catalog contains 15 unique HTTPS feeds`() {
        val feeds = RssFeedStore.DEFAULT_FEEDS
        assertEquals(15, feeds.size)
        assertEquals(15, feeds.map { it.id }.toSet().size)
        assertEquals(15, feeds.map { it.url.lowercase() }.toSet().size)
        assertTrue(feeds.all { it.url.startsWith("https://") })
    }
}
