package com.niko.ai.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.dashboard.DailySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Backs the Smart Daily Dashboard (5.0 §8 & §11). The snapshot is read-only and built purely from
 * stored data and genuine runtime state via [com.niko.ai.intelligence.dashboard.DashboardUseCase].
 */
class DashboardViewModel(private val container: AppContainer) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val snapshot: DailySnapshot? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val snapshot = container.dashboardUseCase.snapshot()
            _state.update { UiState(loading = false, snapshot = snapshot) }
        }
    }
}
