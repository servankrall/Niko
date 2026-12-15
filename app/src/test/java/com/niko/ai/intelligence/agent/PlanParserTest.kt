package com.niko.ai.intelligence.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanParserTest {

    private fun parsed(raw: String) = PlanParser.parse(raw) as PlanParser.Result.Parsed

    @Test
    fun parsesValidPlan() {
        val raw = """{"steps":[{"tool":"read_time","args":{},"rationale":"saati al"}]}"""
        val r = parsed(raw)
        assertEquals(1, r.steps.size)
        assertEquals("read_time", r.steps[0].tool)
        assertEquals("saati al", r.steps[0].rationale)
    }

    @Test
    fun toleratesProseAndFencesAroundJson() {
        val raw = "Plan asagida:\n```json\n{\"steps\":[{\"tool\":\"read_battery\"}]}\n```\nUmarim yardimci olur."
        val r = parsed(raw)
        assertEquals(1, r.steps.size)
        assertEquals("read_battery", r.steps[0].tool)
    }

    @Test
    fun coercesNumbersAndBooleansToStringArgs() {
        val raw = """{"steps":[{"tool":"set_reminder","args":{"title":"su","delay_minutes":30,"flag":true}}]}"""
        val step = parsed(raw).steps[0]
        assertEquals("30", step.args["delay_minutes"])
        assertEquals("true", step.args["flag"])
        assertEquals("su", step.args["title"])
    }

    @Test
    fun errorsWhenNoJsonPresent() {
        assertTrue(PlanParser.parse("hiç json yok burada") is PlanParser.Result.Error)
    }

    @Test
    fun errorsWhenStepsFieldMissing() {
        assertTrue(PlanParser.parse("""{"plan":[]}""") is PlanParser.Result.Error)
    }

    @Test
    fun skipsStepsWithEmptyToolAndIgnoresUnknownKeys() {
        val raw = """{"steps":[{"tool":""},{"tool":"read_date","extra":"x"}],"note":"hi"}"""
        val r = parsed(raw)
        assertEquals(1, r.steps.size)
        assertEquals("read_date", r.steps[0].tool)
    }

    @Test
    fun emptyStepsListParsesToEmpty() {
        val r = parsed("""{"steps":[]}""")
        assertTrue(r.steps.isEmpty())
    }
}
