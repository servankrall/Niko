package com.niko.ai.intelligence.agent

import com.niko.ai.domain.agent.PlanStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanValidatorTest {

    private fun validate(steps: List<PlanStep>) = PlanValidator.validate("goal", steps)

    @Test
    fun emptyStepsYieldEmpty() {
        assertTrue(validate(emptyList()) is PlanValidator.Result.Empty)
    }

    @Test
    fun knownToolsWithValidArgsAreValid() {
        val r = validate(
            listOf(
                PlanStep("read_time"),
                PlanStep("set_reminder", mapOf("title" to "su iç", "delay_minutes" to "30")),
            ),
        )
        assertTrue(r is PlanValidator.Result.Valid)
        r as PlanValidator.Result.Valid
        assertEquals(2, r.plan.steps.size)
        assertEquals(1, r.sensitiveCount) // set_reminder is sensitive
    }

    @Test
    fun unknownToolIsRejected() {
        val r = validate(listOf(PlanStep("run_shell", mapOf("cmd" to "rm -rf /"))))
        assertTrue(r is PlanValidator.Result.Invalid)
        r as PlanValidator.Result.Invalid
        assertTrue(r.errors.any { it.contains("run_shell") })
    }

    @Test
    fun missingRequiredArgIsRejected() {
        val r = validate(listOf(PlanStep("calculate", emptyMap())))
        assertTrue(r is PlanValidator.Result.Invalid)
        r as PlanValidator.Result.Invalid
        assertTrue(r.errors.any { it.contains("expression") })
    }

    @Test
    fun badIntArgIsRejected() {
        val r = validate(listOf(PlanStep("set_reminder", mapOf("title" to "x", "delay_minutes" to "yarım saat"))))
        assertTrue(r is PlanValidator.Result.Invalid)
    }

    @Test
    fun boolArgIsNormalized() {
        val r = validate(listOf(PlanStep("toggle_flashlight", mapOf("on" to "evet"))))
        assertTrue(r is PlanValidator.Result.Valid)
        r as PlanValidator.Result.Valid
        assertEquals("true", r.plan.steps[0].args["on"])
    }

    @Test
    fun badBoolArgIsRejected() {
        val r = validate(listOf(PlanStep("toggle_flashlight", mapOf("on" to "belki"))))
        assertTrue(r is PlanValidator.Result.Invalid)
    }

    @Test
    fun unknownArgsAreStrippedKeepingOnlySpecArgs() {
        val r = validate(listOf(PlanStep("calculate", mapOf("expression" to "2+2", "sneaky" to "x")))) as PlanValidator.Result.Valid
        assertEquals(setOf("expression"), r.plan.steps[0].args.keys)
    }

    @Test
    fun tooManyStepsAreRejected() {
        val many = (1..(PlanValidator.MAX_STEPS + 1)).map { PlanStep("read_time") }
        val r = validate(many)
        assertTrue(r is PlanValidator.Result.Invalid)
    }
}
