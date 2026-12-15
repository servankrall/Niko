package com.niko.ai.intelligence.agent

import com.niko.ai.domain.agent.AgentPlan
import com.niko.ai.domain.agent.ArgType
import com.niko.ai.domain.agent.PlanStep
import com.niko.ai.tools.AgentToolCatalog

/**
 * Validates a proposed plan against the [AgentToolCatalog] (5.0 §4). This is the security gate:
 * a plan is rejected unless EVERY step names a known tool and supplies valid, correctly-typed
 * required arguments. Unknown tools (anything the model might invent, including shell-like calls)
 * are refused. The plan is also capped in length. Pure and unit-tested.
 */
object PlanValidator {

    const val MAX_STEPS = 8

    sealed interface Result {
        /** The sanitized, runnable plan plus how many of its steps are sensitive. */
        data class Valid(val plan: AgentPlan, val sensitiveCount: Int) : Result

        /** Why the plan cannot run. [errors] is human-readable (Turkish). */
        data class Invalid(val errors: List<String>) : Result

        /** The model produced no steps — the goal can't be done with the available tools. */
        data object Empty : Result
    }

    private val truthy = setOf("true", "1", "evet", "on", "ac", "aç", "yes")
    private val falsy = setOf("false", "0", "hayir", "hayır", "off", "kapat", "no")

    fun validate(goal: String, steps: List<PlanStep>): Result {
        if (steps.isEmpty()) return Result.Empty

        val errors = mutableListOf<String>()
        if (steps.size > MAX_STEPS) {
            errors += "Plan çok uzun (${steps.size} adım); en fazla $MAX_STEPS adım kabul ediyorum."
        }

        val sanitized = mutableListOf<PlanStep>()
        steps.forEachIndexed { index, step ->
            val n = index + 1
            val spec = AgentToolCatalog.find(step.tool)
            if (spec == null) {
                errors += "$n. adım: '${step.tool}' tanımlı bir araç değil; izin listesinde yok."
                return@forEachIndexed
            }
            val cleanArgs = mutableMapOf<String, String>()
            for (arg in spec.args) {
                val value = step.args[arg.name]?.trim()
                if (value.isNullOrEmpty()) {
                    if (arg.required) {
                        errors += "$n. adım (${spec.titleTr}): '${arg.name}' değeri eksik."
                    }
                    continue
                }
                val normalized = normalize(arg.type, value)
                if (normalized == null) {
                    errors += "$n. adım (${spec.titleTr}): '${arg.name}' değeri '${arg.type}' türüne uymuyor."
                } else {
                    cleanArgs[arg.name] = normalized
                }
            }
            sanitized += step.copy(args = cleanArgs)
        }

        if (errors.isNotEmpty()) return Result.Invalid(errors)

        val sensitiveCount = sanitized.count { AgentToolCatalog.isSensitive(it.tool) }
        return Result.Valid(AgentPlan(goal = goal, steps = sanitized), sensitiveCount)
    }

    /** Returns the canonical value for the type, or null when it does not fit. */
    private fun normalize(type: ArgType, value: String): String? = when (type) {
        ArgType.STRING -> value.ifBlank { null }
        ArgType.INT -> value.toIntOrNull()?.toString()
        ArgType.BOOL -> when (value.lowercase()) {
            in truthy -> "true"
            in falsy -> "false"
            else -> null
        }
    }
}
