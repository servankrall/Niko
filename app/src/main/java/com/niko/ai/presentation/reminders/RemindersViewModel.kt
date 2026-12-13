package com.niko.ai.presentation.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.model.RepeatMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RemindersViewModel(private val container: AppContainer) : ViewModel() {

    val reminders: StateFlow<List<Reminder>> =
        container.reminderRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(title: String, triggerAt: Long, repeat: RepeatMode) {
        viewModelScope.launch {
            val reminder = Reminder(title = title.ifBlank { "Hatırlatıcı" }, triggerAtMillis = triggerAt, repeat = repeat)
            val id = container.reminderRepository.add(reminder)
            container.reminderScheduler.schedule(reminder.copy(id = id))
        }
    }

    fun toggleEnabled(reminder: Reminder) {
        viewModelScope.launch {
            val updated = reminder.copy(enabled = !reminder.enabled)
            container.reminderRepository.update(updated)
            container.reminderScheduler.schedule(updated)
        }
    }

    fun setCompleted(reminder: Reminder, completed: Boolean) {
        viewModelScope.launch {
            container.reminderRepository.setCompleted(reminder.id, completed)
            if (completed) container.reminderScheduler.cancel(reminder.id)
        }
    }

    fun delete(reminder: Reminder) {
        viewModelScope.launch {
            container.reminderScheduler.cancel(reminder.id)
            container.reminderRepository.delete(reminder.id)
        }
    }
}
