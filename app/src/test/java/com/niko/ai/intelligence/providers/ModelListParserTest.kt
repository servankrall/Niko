package com.niko.ai.intelligence.providers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListParserTest {

    @Test
    fun parsesOpenAiStyleModelList() {
        val body = """
            {"object":"list","data":[
              {"id":"openai/gpt-oss-20b","object":"model"},
              {"id":"openai/gpt-oss-120b","object":"model"},
              {"id":"whisper-large-v3","object":"model"}
            ]}
        """.trimIndent()
        val ids = ModelListParser.parse(body)
        assertEquals(listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "whisper-large-v3"), ids)
    }

    @Test
    fun deduplicatesAndSorts() {
        val body = """{"data":[{"id":"b"},{"id":"a"},{"id":"b"}]}"""
        assertEquals(listOf("a", "b"), ModelListParser.parse(body))
    }

    @Test
    fun ignoresEntriesWithoutStringId() {
        val body = """{"data":[{"id":"ok"},{"id":123},{"name":"no-id"},{"id":""},{"id":"  "}]}"""
        assertEquals(listOf("ok"), ModelListParser.parse(body))
    }

    @Test
    fun malformedOrEmptyYieldsEmptyList() {
        assertTrue(ModelListParser.parse("").isEmpty())
        assertTrue(ModelListParser.parse("not json").isEmpty())
        assertTrue(ModelListParser.parse("{}").isEmpty())
        assertTrue(ModelListParser.parse("""{"data":"nope"}""").isEmpty())
        assertTrue(ModelListParser.parse("""{"data":[]}""").isEmpty())
    }
}
