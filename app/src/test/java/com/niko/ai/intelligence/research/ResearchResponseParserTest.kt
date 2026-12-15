package com.niko.ai.intelligence.research

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResearchResponseParserTest {

    @Test
    fun parsesRealResultsAndProviderAnswer() {
        val raw = """
            {
              "query": "istanbul nüfusu",
              "provider": "tavily",
              "answer": "İstanbul'un nüfusu yaklaşık 15,9 milyon.",
              "results": [
                {"title": "TÜİK", "url": "https://tuik.gov.tr/x", "snippet": "2023 verisi"},
                {"title": "Vikipedi", "url": "https://tr.wikipedia.org/wiki/İstanbul", "snippet": "nüfus"}
              ]
            }
        """.trimIndent()
        val parsed = ResearchResponseParser.parse(raw)
        assertEquals("istanbul nüfusu", parsed.query)
        assertEquals("tavily", parsed.provider)
        assertEquals(2, parsed.sources.size)
        assertEquals("https://tuik.gov.tr/x", parsed.sources[0].url)
        assertEquals("TÜİK", parsed.sources[0].title)
        assertTrue(parsed.providerAnswer!!.contains("15,9 milyon"))
    }

    @Test
    fun dropsResultsWithoutARealUrl() {
        val raw = """
            {
              "results": [
                {"title": "Gerçek", "url": "https://a.example", "snippet": "ok"},
                {"title": "Boş url", "url": "", "snippet": "atılmalı"},
                {"title": "Url yok", "snippet": "atılmalı"}
              ]
            }
        """.trimIndent()
        val parsed = ResearchResponseParser.parse(raw)
        assertEquals(1, parsed.sources.size)
        assertEquals("https://a.example", parsed.sources[0].url)
    }

    @Test
    fun jsonNullAnswerBecomesNull() {
        val raw = """{"query":"x","answer":null,"results":[{"url":"https://a.example"}]}"""
        val parsed = ResearchResponseParser.parse(raw)
        assertNull(parsed.providerAnswer)
    }

    @Test
    fun missingAnswerKeyIsNull() {
        val raw = """{"results":[{"url":"https://a.example"}]}"""
        assertNull(ResearchResponseParser.parse(raw).providerAnswer)
    }

    @Test
    fun missingTitleAndSnippetBecomeEmptyNotNull() {
        val raw = """{"results":[{"url":"https://a.example"}]}"""
        val source = ResearchResponseParser.parse(raw).sources.single()
        assertEquals("", source.title)
        assertEquals("", source.snippet)
    }

    @Test
    fun blankBodyYieldsEmptyParse() {
        val parsed = ResearchResponseParser.parse("")
        assertTrue(parsed.sources.isEmpty())
        assertNull(parsed.provider)
        assertNull(parsed.providerAnswer)
    }

    @Test
    fun emptyResultsListYieldsNoSources() {
        val parsed = ResearchResponseParser.parse("""{"query":"x","results":[]}""")
        assertTrue(parsed.sources.isEmpty())
    }
}
