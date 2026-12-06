package com.lecrit.frenchreader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YoudaoFrenchParserTest {

    @Test
    fun `parses Youdao formal French dictionary entry with lemma, pos, phone, and meanings`() {
        val json = """
            {
              "fc": {
                "word": [
                  {
                    "trs": [
                      {
                        "pos": "v.i.",
                        "tr": [
                          {
                            "l": {
                              "i": ["演变，进化，变化，发展", "变换位置"]
                            }
                          }
                        ]
                      }
                    ],
                    "phone": "evɔlчe",
                    "return-phrase": {
                      "l": {
                        "i": "évoluer"
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val result = YoudaoFrenchParser.parse(json, "évoluent")
        assertNotNull(result)
        assertEquals("évoluer", result?.lemma)
        assertEquals("v.i.", result?.pos)
        assertEquals("evɔlчe", result?.pron)
        assertTrue(result?.meaning?.contains("演变") == true)
        assertEquals("有道词典", result?.source)
    }

    @Test
    fun `falls back to web_trans when formal fc section is absent`() {
        val json = """
            {
              "web_trans": {
                "web-translation": [
                  {
                    "@same": "true",
                    "key": "télétravail",
                    "trans": [
                      { "value": "远程办公" },
                      { "value": "居家办公" }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val result = YoudaoFrenchParser.parse(json, "télétravail")
        assertNotNull(result)
        assertEquals("télétravail", result?.lemma)
        assertTrue(result?.meaning?.contains("远程办公") == true)
        assertEquals("网络释义", result?.note)
        assertEquals("有道词典", result?.source)
    }

    @Test
    fun `returns null when neither fc nor web_trans contains meanings`() {
        assertNull(YoudaoFrenchParser.parse("""{"result":{"code":404}}""", "xyz"))
    }
}
