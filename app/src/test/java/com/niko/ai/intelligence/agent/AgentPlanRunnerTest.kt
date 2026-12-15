package com.niko.ai.intelligence.agent

import com.niko.ai.domain.agent.AgentPlan
import com.niko.ai.domain.agent.PlanStep
import com.niko.ai.domain.agent.StepOutcome
import com.niko.ai.domain.agent.StepStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentPlanRunnerTest {

    private val runner = AgentPlanRunner()

    /** A fake step runner: returns the status mapped for a tool id (default SUCCESS). */
    private fun fakeRunner(fail: Set<String> = emptySet()) = AgentPlanRunner.StepRunner { step ->
        val status = if (step.tool in fail) StepStatus.FAILED else StepStatus.SUCCESS
        StepOutcome(step, status, "msg:${step.tool}")
    }

    private fun plan(vararg tools: PlanStep) = AgentPlan("goal", tools.toList())

    @Test
    fun allStepsSucceed() = runBlocking {
        val outcome = runner.run(plan(PlanStep("read_time"), PlanStep("read_date")), fakeRunner())
        assertTrue(outcome.completed)
        assertEquals(2, outcome.outcomes.size)
        assertTrue(outcome.outcomes.all { it.status == StepStatus.SUCCESS })
    }

    @Test
    fun stopsOnFailureAndSkipsRemaining() = runBlocking {
        val outcome = runner.run(
            plan(PlanStep("read_time"), PlanStep("calculate"), PlanStep("read_date")),
            fakeRunner(fail = setOf("calculate")),
        )
        assertFalse(outcome.completed)
        assertEquals(StepStatus.SUCCESS, outcome.outcomes[0].status)
        assertEquals(StepStatus.FAILED, outcome.outcomes[1].status)
        assertEquals(StepStatus.SKIPPED, outcome.outcomes[2].status)
    }

    @Test
    fun declinedSensitiveStepCancelsAndSkipsRest() = runBlocking {
        val outcome = runner.run(
            plan(PlanStep("set_reminder", mapOf("title" to "x", "delay_minutes" to "5")), PlanStep("read_time")),
            fakeRunner(),
            confirmSensitive = { false },
        )
        assertFalse(outcome.completed)
        assertEquals(StepStatus.CANCELLED, outcome.outcomes[0].status)
        assertEquals(StepStatus.SKIPPED, outcome.outcomes[1].status)
    }

    @Test
    fun approvedSensitiveStepRuns() = runBlocking {
        val outcome = runner.run(
            plan(PlanStep("set_reminder", mapOf("title" to "x", "delay_minutes" to "5"))),
            fakeRunner(),
            confirmSensitive = { true },
        )
        assertTrue(outcome.completed)
        assertEquals(StepStatus.SUCCESS, outcome.outcomes[0].status)
    }

    @Test
    fun nonSensitiveStepsNeverConsultConfirm() = runBlocking {
        var confirmCalled = false
        runner.run(plan(PlanStep("read_time")), fakeRunner(), confirmSensitive = { confirmCalled = true; true })
        assertFalse(confirmCalled)
    }
}
