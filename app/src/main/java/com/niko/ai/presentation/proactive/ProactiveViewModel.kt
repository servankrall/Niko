package com.niko.ai.presentation.proactive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.model.RepeatMode
import com.niko.ai.domain.proactive.Suggestion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Backs the proactive suggestions screen (4.0 §7). Suggestions come only from stored data via
 * [ProactiveUseCase]. Creating a reminder from a suggestion happens **only** when the user
 * confirms in the UI — [createReminder] is wired to that confirmation, never called automatically.
 */
class ProactiveViewModel(private val container: AppContainer) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val suggestions: List<Suggestion> = emptyList(),
        val justCreated: String? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val suggestions = container.proactiveUseCase.current()
            _state.update { it.copy(loading = false, suggestions = suggestions) }
        }
    }

    /** The default time used when the user accepts a proposed reminder. */
    fun defaultTriggerAt(): Long = System.currentTimeMillis() + 60 * 60 * 1000L

    /** Creates a one-hour-from-now reminder — invoked only after explicit user confirmation. */
    fun createReminder(title: String) {
        viewModelScope.launch {
            val reminder = Reminder(
                title = title,
                triggerAtMillis = defaultTriggerAt(),
                repeat = RepeatMode.ONCE,
            )
            val id = container.reminderRepository.add(reminder)
            container.reminderScheduler.schedule(reminder.copy(id = id))
            _state.update { it.copy(justCreated = title) }
            refresh()
        }
    }

    fun consumeJustCreated() {
        _state.update { it.copy(justCreated = null) }
    }
}
