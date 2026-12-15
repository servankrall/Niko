package com.niko.ai.presentation.research

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.research.ResearchResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Backs Smart Research Mode (4.0 §6). It only ever shows what [com.niko.ai.intelligence.research.ResearchUseCase]
 * returns from a real web search — real sources and, optionally, a grounded summary. It never
 * fabricates sources or results.
 */
class ResearchViewModel(
    private val container: AppContainer,
    initialQuery: String?,
) : ViewModel() {

    data class UiState(
        val query: String = "",
        val loading: Boolean = false,
        val result: ResearchResult? = null,
    )

    private val _state = MutableStateFlow(UiState(query = initialQuery?.trim().orEmpty()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        if (!initialQuery.isNullOrBlank()) research()
    }

    fun onQueryChange(q: String) {
        _state.update { it.copy(query = q) }
    }

    fun research() {
        val q = _state.value.query.trim()
        if (q.isBlank() || _state.value.loading) return
        _state.update { it.copy(loading = true, result = null) }
        viewModelScope.launch {
            val result = container.researchUseCase.research(q)
            _state.update { it.copy(loading = false, result = result) }
        }
    }
}
