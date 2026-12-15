package com.niko.ai.presentation.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.Memory
import com.niko.ai.intelligence.memory.MemoryRanker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Backs the Smart Personal Knowledge screen (5.0 §5). Lists stored memories and lets the user
 * search them. Search is **keyword + relevance** ranking via the already-tested [MemoryRanker]
 * (importance + recency + category); it runs fully on-device, with no key and no network, and it
 * only ever surfaces what is actually stored — it invents nothing.
 */
class MemoryViewModel(
    private val container: AppContainer,
    initialQuery: String? = null,
) : ViewModel() {

    private val _query = MutableStateFlow(initialQuery.orEmpty())
    val query: StateFlow<String> = _query.asStateFlow()

    /** All stored memories (unfiltered), for the empty-state decision and the default list. */
    val memories: StateFlow<List<Memory>> =
        container.memoryRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * The list actually shown: all memories when the query is blank, otherwise the relevance-ranked
     * matches for the query. Ranking is the same logic Niko uses to ground the AI, so the screen and
     * the assistant agree on what is relevant.
     */
    val results: StateFlow<List<Memory>> =
        combine(memories, _query) { list, q ->
            if (q.isBlank()) list else MemoryRanker.rank(q, list, limit = RESULT_LIMIT)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setQuery(value: String) {
        _query.value = value
    }

    fun save(memory: Memory) {
        viewModelScope.launch {
            if (memory.id == 0L) container.memoryRepository.save(memory)
            else container.memoryRepository.update(memory)
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { container.memoryRepository.delete(id) }
    }

    companion object {
        private const val RESULT_LIMIT = 100
    }
}
