package com.niko.ai.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.Conversation
import com.niko.ai.domain.model.Message
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val container: AppContainer) : ViewModel() {

    val conversations: StateFlow<List<Conversation>> =
        container.conversationRepository.observeConversations()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedId = MutableStateFlow<Long?>(null)
    val selectedId: StateFlow<Long?> = _selectedId.asStateFlow()

    val selectedMessages: StateFlow<List<Message>> =
        _selectedId.flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else container.conversationRepository.observeMessages(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun select(id: Long) { _selectedId.value = id }
    fun clearSelection() { _selectedId.value = null }

    fun delete(id: Long) {
        viewModelScope.launch {
            container.conversationRepository.deleteConversation(id)
            if (_selectedId.value == id) _selectedId.value = null
        }
    }
}
