package com.niko.ai.presentation.agent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.agent.AgentPlan
import com.niko.ai.domain.agent.StepOutcome
import com.niko.ai.intelligence.agent.AgentUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Backs the autonomous Agent screen (5.0 §1 & §4). Flow: the user states a goal → Niko asks the AI
 * for a plan of allowlisted tool calls → the user reviews it (sensitive steps flagged) → on explicit
 * approval, Niko runs it and shows the real per-step results. Nothing runs without that approval.
 */
class AgentViewModel(
    private val container: AppContainer,
    initialGoal: String? = null,
) : ViewModel() {

    enum class Phase { IDLE, PLANNING, PLAN_READY, RUNNING, RESULTS, BLOCKED }

    data class UiState(
        val goal: String = "",
        val phase: Phase = Phase.IDLE,
        val plan: AgentPlan? = null,
        val sensitiveCount: Int = 0,
        val message: String? = null,
        val errors: List<String> = emptyList(),
        val outcomes: List<StepOutcome> = emptyList(),
        val completed: Boolean? = null,
    )

    private val _state = MutableStateFlow(UiState(goal = initialGoal.orEmpty()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        if (!initialGoal.isNullOrBlank()) generatePlan()
    }

    fun setGoal(value: String) {
        _state.update { it.copy(goal = value) }
    }

    fun generatePlan() {
        val goal = _state.value.goal.trim()
        _state.update {
            it.copy(phase = Phase.PLANNING, plan = null, errors = emptyList(), message = null, outcomes = emptyList(), completed = null)
        }
        viewModelScope.launch {
            when (val prepare = container.agentUseCase.plan(goal)) {
                is AgentUseCase.Prepare.Ready -> _state.update {
                    it.copy(phase = Phase.PLAN_READY, plan = prepare.plan, sensitiveCount = prepare.sensitiveCount)
                }
                is AgentUseCase.Prepare.Invalid -> _state.update {
                    it.copy(phase = Phase.BLOCKED, errors = prepare.errors, message = "Bu planı güvenle çalıştıramam:")
                }
                AgentUseCase.Prepare.Empty -> _state.update {
                    it.copy(phase = Phase.BLOCKED, message = "Bu görevi elimdeki araçlarla yapamıyorum. Daha basit bir şey dener misin?")
                }
                is AgentUseCase.Prepare.Unavailable -> _state.update {
                    it.copy(phase = Phase.BLOCKED, message = prepare.message)
                }
                is AgentUseCase.Prepare.Failed -> _state.update {
                    it.copy(phase = Phase.BLOCKED, message = prepare.message)
                }
            }
        }
    }

    /** Runs the approved plan. The user has already seen the plan incl. sensitive steps, so approval
     *  here is the confirmation for those steps. */
    fun approveAndRun() {
        val plan = _state.value.plan ?: return
        _state.update { it.copy(phase = Phase.RUNNING) }
        viewModelScope.launch {
            val outcome = container.agentUseCase.run(plan, confirmSensitive = { true })
            _state.update {
                it.copy(phase = Phase.RESULTS, outcomes = outcome.outcomes, completed = outcome.completed)
            }
        }
    }

    fun reset() {
        _state.update { UiState(goal = it.goal) }
    }
}
