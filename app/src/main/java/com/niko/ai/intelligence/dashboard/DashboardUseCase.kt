package com.niko.ai.intelligence.dashboard

import com.niko.ai.core.ConnectivityObserver
import com.niko.ai.core.NetworkStatus
import com.niko.ai.domain.dashboard.DailySnapshot
import com.niko.ai.domain.dashboard.DashboardProject
import com.niko.ai.domain.dashboard.DashboardReminder
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.ProviderType
import com.niko.ai.domain.repository.MemoryRepository
import com.niko.ai.domain.repository.ProjectRepository
import com.niko.ai.domain.repository.ReminderRepository
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.intelligence.proactive.ProactiveUseCase
import com.niko.ai.security.SecureStore
import java.util.Calendar

/**
 * Gathers the real, stored data the Smart Daily Dashboard needs (5.0 §8 & §11) and hands it to the
 * pure [DashboardBuilder] / [AvailabilityEvaluator]. Reads only; creates nothing. The availability
 * is computed from genuine runtime state so the indicator never over-claims.
 */
class DashboardUseCase(
    private val settingsRepository: SettingsRepository,
    private val secureStore: SecureStore,
    private val connectivity: ConnectivityObserver,
    private val reminderRepository: ReminderRepository,
    private val projectRepository: ProjectRepository,
    private val memoryRepository: MemoryRepository,
    private val proactiveUseCase: ProactiveUseCase,
) {

    suspend fun snapshot(now: Long = System.currentTimeMillis()): DailySnapshot {
        val settings = settingsRepository.current()
        val online = connectivity.currentStatus() == NetworkStatus.AVAILABLE

        val capabilities = AvailabilityEvaluator.evaluate(
            AvailabilityEvaluator.Inputs(
                aiConfigured = aiConfigured(settings),
                online = online,
                offlineOnly = settings.offlineOnly,
            ),
        )

        val endOfToday = endOfToday(now)
        val active = reminderRepository.active().sortedBy { it.triggerAtMillis }
        val dueToday = active
            .filter { it.triggerAtMillis <= endOfToday }
            .map { DashboardReminder(it.id, it.title, it.triggerAtMillis, overdue = it.triggerAtMillis < now) }
        val upcoming = active
            .filter { it.triggerAtMillis > endOfToday }
            .take(MAX_UPCOMING)
            .map { DashboardReminder(it.id, it.title, it.triggerAtMillis, overdue = false) }

        val activeProjects = projectRepository.all()
            .filter { it.status == com.niko.ai.domain.model.ProjectStatus.ACTIVE }
            .sortedByDescending { it.updatedAt }
            .map { project ->
                val openTasks = projectRepository.detail(project.id)?.openTasks?.size ?: 0
                DashboardProject(project.id, project.name, openTasks)
            }

        val noteCount = memoryRepository.recent(limit = NOTE_COUNT_CAP).size
        val suggestions = proactiveUseCase.current(now)

        return DashboardBuilder.build(
            DashboardBuilder.Inputs(
                hourOfDay = hourOfDay(now),
                userName = settings.userName,
                dueToday = dueToday,
                upcoming = upcoming,
                activeProjects = activeProjects,
                suggestions = suggestions,
                capabilities = capabilities,
                noteCount = noteCount,
            ),
        )
    }

    /**
     * Whether an AI provider is usable. The backend provider may run without a token, but an
     * OpenAI-compatible provider genuinely needs a key — so we require one to be stored before we
     * claim the AI features work. The key value itself is never read here, only its presence.
     */
    private fun aiConfigured(settings: NikoSettings): Boolean = when (settings.providerType) {
        ProviderType.NONE -> false
        ProviderType.NIKO_BACKEND -> settings.backendBaseUrl.isNotBlank()
        ProviderType.OPENAI_COMPATIBLE ->
            settings.openAiBaseUrl.isNotBlank() &&
                settings.openAiModel.isNotBlank() &&
                secureStore.hasSecret(SecureStore.API_KEY)
    }

    private fun hourOfDay(now: Long): Int =
        Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)

    private fun endOfToday(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    companion object {
        private const val MAX_UPCOMING = 5
        private const val NOTE_COUNT_CAP = 1000
    }
}
