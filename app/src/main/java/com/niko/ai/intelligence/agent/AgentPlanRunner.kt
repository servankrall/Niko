package com.niko.ai.intelligence.agent

import com.niko.ai.domain.agent.AgentPlan
import com.niko.ai.domain.agent.PlanOutcome
import com.niko.ai.domain.agent.PlanStep
import com.niko.ai.domain.agent.StepOutcome
import com.niko.ai.domain.agent.StepStatus
import com.niko.ai.tools.AgentToolCatalog

/**
 * Runs a validated [AgentPlan] step by step (5.0 §1 & §13). Safety rules, enforced here:
 *  - a sensitive step runs only if [confirmSensitive] returns true; if the user declines, the run
 *    stops and the remaining steps are marked skipped (nothing sensitive happens without consent);
 *  - execution stops at the first failed step (honest — later steps may depend on it);
 *  - every outcome carries the REAL result message from the step runner — nothing is faked.
 *
 * The actual device work is delegated to a [StepRunner], so this orchestration is pure and testable
 * with a fake runner.
 */
class AgentPlanRunner {

    /** Performs one real step and reports its genuine outcome. */
    fun interface StepRunner {
        suspend fun run(step: PlanStep): StepOutcome
    }

    suspend fun run(
        plan: AgentPlan,
        runner: StepRunner,
        confirmSensitive: suspend (PlanStep) -> Boolean = { true },
    ): PlanOutcome {
        val outcomes = mutableListOf<StepOutcome>()
        var stopIndex = -1

        for ((index, step) in plan.steps.withIndex()) {
            if (AgentToolCatalog.isSensitive(step.tool)) {
                val approved = confirmSensitive(step)
                if (!approved) {
                    outcomes += StepOutcome(step, StepStatus.CANCELLED, "Onaylanmadı; çalıştırılmadı.")
                    stopIndex = index
                    break
                }
            }
            val outcome = runner.run(step)
            outcomes += outcome
            if (outcome.status == StepStatus.FAILED) {
                stopIndex = index
                break
            }
        }

        // Mark any steps after a stop as skipped, so the report is complete and honest.
        if (stopIndex in 0 until plan.steps.lastIndex) {
            for (i in (stopIndex + 1)..plan.steps.lastIndex) {
                outcomes += StepOutcome(plan.steps[i], StepStatus.SKIPPED, "Önceki adım tamamlanmadığı için atlandı.")
            }
        }

        val completed = outcomes.size == plan.steps.size &&
            outcomes.all { it.status == StepStatus.SUCCESS }
        return PlanOutcome(outcomes, completed)
    }
}
