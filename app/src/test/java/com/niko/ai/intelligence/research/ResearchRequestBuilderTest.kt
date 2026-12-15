package com.niko.ai.intelligence.research

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ResearchRequestBuilderTest {

    @Test
    fun buildsQueryAndMaxResults() {
        val obj = ResearchRequestBuilder.build("istanbul nüfusu", 5)
        assertEquals("istanbul nüfusu", obj["query"]!!.jsonPrimitive.content)
        assertEquals(5, obj["max_results"]!!.jsonPrimitive.int)
    }

    @Test
    fun trimsQuery() {
        val obj = ResearchRequestBuilder.build("   iklim   ", 3)
        assertEquals("iklim", obj["query"]!!.jsonPrimitive.content)
    }

    @Test
    fun coercesMaxResultsIntoRange() {
        assertEquals(10, ResearchRequestBuilder.build("x", 99)["max_results"]!!.jsonPrimitive.int)
        assertEquals(1, ResearchRequestBuilder.build("x", 0)["max_results"]!!.jsonPrimitive.int)
    }

    @Test
    fun defaultMaxResultsIsUsed() {
        val obj = ResearchRequestBuilder.build("x")
        assertEquals(
            ResearchRequestBuilder.DEFAULT_MAX_RESULTS,
            obj["max_results"]!!.jsonPrimitive.int,
        )
    }
}
