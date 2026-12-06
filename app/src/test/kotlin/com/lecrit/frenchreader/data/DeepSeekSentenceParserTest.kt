package com.lecrit.frenchreader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekSentenceParserTest {

    @Test
    fun `resolveEndpoint normalizes base urls with or without trailing slash`() {
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            DeepSeekProtocol.resolveEndpoint("https://api.deepseek.com")
        )
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            DeepSeekProtocol.resolveEndpoint("https://api.deepseek.com/")
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            DeepSeekProtocol.resolveEndpoint("https://api.deepseek.com/v1/")
        )
        assertEquals(
            "https://custom.example.com/v1/chat/completions",
            DeepSeekProtocol.resolveEndpoint("https://custom.example.com/v1/chat/completions")
        )
    }

    @Test
    fun `parseAnalysisResponse extracts structured json even inside markdown fences`() {
        val body = """
            {
              "choices": [
                {
                  "message": {
                    "content": "```json\n{\"translation\":\"尽管下着雨，我们还是去了博物馆。\",\"context_meaning\":\"尽管（后接虚拟式）\",\"grammar_note\":\"bien que 引导让步状语从句，后动词需用虚拟式。\"}\n```"
                  }
                }
              ]
            }
        """.trimIndent()

        val result = DeepSeekProtocol.parseAnalysisResponse(body)
        assertNotNull(result)
        assertEquals("尽管下着雨，我们还是去了博物馆。", result?.translation)
        assertEquals("尽管（后接虚拟式）", result?.contextMeaning)
        assertTrue(result?.grammarNote?.contains("虚拟式") == true)
    }

    @Test
    fun `parseAnalysisResponse falls back cleanly on plain text and extracts error messages`() {
        val plainBody = """
            {
              "choices": [
                {
                  "message": {
                    "content": "这句话的意思是：今天天气真好。"
                  }
                }
              ]
            }
        """.trimIndent()
        val plainResult = DeepSeekProtocol.parseAnalysisResponse(plainBody)
        assertEquals("这句话的意思是：今天天气真好。", plainResult?.translation)

        assertNull(DeepSeekProtocol.parseAnalysisResponse("not json"))

        val errBody = """{"error":{"message":"Authentication Fails"}}"""
        assertEquals(
            "DeepSeek 错误（HTTP 401）：Authentication Fails",
            DeepSeekProtocol.extractErrorMessage(errBody, 401)
        )
        assertEquals(
            "DeepSeek 请求失败（HTTP 502）",
            DeepSeekProtocol.extractErrorMessage("{}", 502)
        )
    }
}
