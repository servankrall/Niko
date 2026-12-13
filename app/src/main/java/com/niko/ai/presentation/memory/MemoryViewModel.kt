package com.niko.ai.presentation.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.Memory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemoryViewModel(private val container: AppContainer) : ViewModel() {

    val memories: StateFlow<List<Memory>> =
        container.memoryRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(memory: Memory) {
        viewModelScope.launch {
            if (memory.id == 0L) container.memoryRepository.save(memory)
            else container.memoryRepository.update(memory)
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { container.memoryRepository.delete(id) }
    }
}
