package com.lecrit.frenchreader.data

import com.lecrit.frenchreader.model.TranslationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OfflineDictionaryIndexTest {

    private fun resolveAssetFile(name: String): File? {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        )
        return candidates.firstOrNull { it.exists() }
    }

    @Test
    fun `bundled sqlite dictionary asset exists with valid header and no gzip asset`() {
        val dbFile = resolveAssetFile("french_zh_dict.db")
        assertNotNull("找不到 prebuilt SQLite 词典 assets/french_zh_dict.db", dbFile)
        val file = dbFile!!
        assertTrue("SQLite 词典文件应大于 5 MB，实际为 ${file.length()} bytes", file.length() > 5L * 1024L * 1024L)

        val header = file.inputStream().use { input ->
            ByteArray(16).also { buf ->
                val read = input.read(buf)
                assertEquals(16, read)
            }
        }
        assertEquals("SQLite format 3\u0000", header.decodeToString())

        val staleGzip = resolveAssetFile("french_zh_dict.tsv.gz")
        assertFalse(
            "不应保留会被 AAPT2 自动剥离后缀的 french_zh_dict.tsv.gz",
            staleGzip != null && staleGzip.exists()
        )
    }

    @Test
    fun `offline lookup resolves exact match, base lemma chains, stems, and apostrophes`() {
        val entries = mapOf(
            "histoire" to TranslationResult(
                lemma = "histoire",
                pos = "n.f.",
                meaning = "历史；故事",
                pron = "is.twaʁ",
                source = "离线词典"
            ),
            "évoluer" to TranslationResult(
                lemma = "évoluer",
                pos = "v.",
                meaning = "演变；发展",
                source = "离线词典"
            ),
            "évoluent" to TranslationResult(
                lemma = "évoluer",
                pos = "v.",
                meaning = "évoluer 的第三人称复数现在时直陈式/虚拟式",
                source = "离线词典"
            ),
            "craindre" to TranslationResult(
                lemma = "craindre",
                pos = "v.",
                meaning = "害怕；担心",
                source = "离线词典"
            ),
            "craignent" to TranslationResult(
                lemma = "craindre",
                pos = "v.",
                meaning = "craindre 的第三人称复数现在时直陈式/虚拟式",
                source = "离线词典"
            ),
            "vendange" to TranslationResult(
                lemma = "vendange",
                pos = "n.f.",
                meaning = "葡萄收获",
                source = "离线词典"
            ),
            "vendanges" to TranslationResult(
                lemma = "vendange",
                pos = "n.",
                meaning = "vendange 的复数",
                source = "离线词典"
            ),
            "aujourd'hui" to TranslationResult(
                lemma = "aujourd'hui",
                pos = "adv.",
                meaning = "今天；今日",
                source = "离线词典"
            ),
            "parler" to TranslationResult(
                lemma = "parler",
                pos = "v.",
                meaning = "说话；交谈",
                source = "离线词典"
            )
        )
        val index = OfflineDictionaryIndex.fromMap(entries)

        val histoire = index.lookup("histoire")
        assertNotNull(histoire)
        assertEquals("n.f.", histoire?.pos)
        assertTrue(histoire?.meaning?.contains("历史") == true)

        val evoluent = index.lookup("évoluent")
        assertNotNull(evoluent)
        assertEquals("évoluer", evoluent?.lemma)
        assertTrue(evoluent?.note?.contains("第三人称") == true)
        assertTrue(evoluent?.meaning?.contains("演变") == true)

        val craignent = index.lookup("craignent")
        assertNotNull(craignent)
        assertEquals("craindre", craignent?.lemma)
        assertTrue(craignent?.meaning?.contains("害怕") == true)

        val vendanges = index.lookup("vendanges")
        assertNotNull(vendanges)
        assertEquals("vendange", vendanges?.lemma)
        assertTrue(vendanges?.meaning?.contains("葡萄") == true)

        val aujourdhui = index.lookup("Aujourd’hui")
        assertNotNull(aujourdhui)
        assertEquals("aujourd'hui", aujourdhui?.lemma)

        val parlaient = index.lookup("parlaient")
        assertNotNull(parlaient)
        assertEquals("parler", parlaient?.lemma)
        assertTrue(parlaient?.note?.contains("词形还原") == true)

        assertNull(index.lookup("motinexistantxyz"))
    }
}
