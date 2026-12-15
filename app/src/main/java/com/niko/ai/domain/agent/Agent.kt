package com.niko.ai.domain.agent

/**
 * Autonomous agent model (5.0 §1 & §4).
 *
 * An agent plan is a sequence of tool calls the AI *proposes*. Nothing here can run on its own:
 * every tool must be in [com.niko.ai.tools.AgentToolCatalog], every argument is validated, the user
 * approves the whole plan before any step runs, and sensitive steps are flagged for confirmation.
 * There is no shell and no arbitrary code — only the fixed catalog.
 */

/** The type of a tool argument, used for validation. */
enum class ArgType { STRING, INT, BOOL }

/** One proposed step: a catalog tool id, its string arguments, and the AI's short rationale. */
data class PlanStep(
    val tool: String,
    val args: Map<String, String> = emptyMap(),
    val rationale: String = "",
)

/** A proposed plan for a user goal. */
data class AgentPlan(
    val goal: String,
    val steps: List<PlanStep>,
)

enum class StepStatus { SUCCESS, FAILED, SKIPPED, CANCELLED }

/** The real result of attempting one step. [message] is shown to the user verbatim. */
data class StepOutcome(
    val step: PlanStep,
    val status: StepStatus,
    val message: String,
)

/** The result of running a whole plan. [completed] is true only when every step succeeded. */
data class PlanOutcome(
    val outcomes: List<StepOutcome>,
    val completed: Boolean,
)
