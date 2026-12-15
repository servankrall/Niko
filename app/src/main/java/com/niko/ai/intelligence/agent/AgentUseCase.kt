package com.niko.ai.intelligence.agent

import com.niko.ai.core.ConnectivityObserver
import com.niko.ai.core.NetworkStatus
import com.niko.ai.domain.agent.AgentPlan
import com.niko.ai.domain.agent.PlanOutcome
import com.niko.ai.domain.agent.PlanStep
import com.niko.ai.domain.agent.StepOutcome
import com.niko.ai.domain.agent.StepStatus
import com.niko.ai.domain.ai.AiChatRequest
import com.niko.ai.domain.ai.AiStreamEvent
import com.niko.ai.domain.ai.ChatMessage
import com.niko.ai.domain.ai.Role
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.intelligence.providers.ProviderFactory
import com.niko.ai.intelligence.providers.ProviderResolution
import com.niko.ai.intelligence.providers.ProviderUnavailable
import com.niko.ai.offline.OfflineCommandExecutor

/**
 * Drives the autonomous agent (5.0 §1 & §4): it asks the configured AI to PROPOSE a plan of
 * allowlisted tool calls, parses and validates that plan, and — only after the user approves —
 * runs it on the same real execution paths the voice commands use.
 *
 * Honesty & safety:
 *  - planning needs the online AI; offline / no-provider is reported plainly (it does not pretend).
 *  - the plan is validated against [AgentToolCatalog]; anything invented is rejected.
 *  - nothing runs here except via [run], which the UI calls after explicit user approval.
 */
class AgentUseCase(
    private val settingsRepository: SettingsRepository,
    private val providerFactory: ProviderFactory,
    private val connectivity: ConnectivityObserver,
    private val executor: OfflineCommandExecutor,
    private val planRunner: AgentPlanRunner = AgentPlanRunner(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    sealed interface Prepare {
        data class Ready(val plan: AgentPlan, val sensitiveCount: Int) : Prepare
        data class Invalid(val errors: List<String>) : Prepare
        data object Empty : Prepare
        data class Unavailable(val message: String) : Prepare
        data class Failed(val message: String) : Prepare
    }

    /** Asks the AI for a plan and validates it. Does not execute anything. */
    suspend fun plan(goal: String): Prepare {
        if (goal.isBlank()) return Prepare.Failed("Önce ne yapmamı istediğini yaz.")
        val settings = settingsRepository.current()

        if (settings.offlineOnly) {
            return Prepare.Unavailable(
                "Çevrimdışı moddasın. Çok adımlı görev planlaması için yapay zekâya ihtiyacım var; " +
                    "çevrimiçi olunca tekrar dene.",
            )
        }
        if (connectivity.currentStatus() != NetworkStatus.AVAILABLE) {
            return Prepare.Unavailable(
                "Şu an internet yok. Ajan planlaması internet gerektirir; tekil çevrimdışı komutları " +
                    "(saat, hatırlatıcı, hesap, notlar) yine de kullanabilirsin.",
            )
        }
        val resolution = providerFactory.resolve(settings)
        if (resolution !is ProviderResolution.Ready) {
            return Prepare.Unavailable(providerMessage(resolution))
        }

        val fullText = runCatching { requestPlanText(resolution.provider, settings, goal) }
            .getOrElse { return Prepare.Failed("Plan alınırken bir sorun oldu: ${it.message ?: "bilinmeyen hata"}") }
            ?: return Prepare.Failed("Yapay zekâdan plan alınamadı.")

        return when (val parsed = PlanParser.parse(fullText)) {
            is PlanParser.Result.Error -> Prepare.Failed("Planı anlayamadım: ${parsed.message}")
            is PlanParser.Result.Parsed -> when (val v = PlanValidator.validate(goal, parsed.steps)) {
                is PlanValidator.Result.Valid -> Prepare.Ready(v.plan, v.sensitiveCount)
                is PlanValidator.Result.Invalid -> Prepare.Invalid(v.errors)
                PlanValidator.Result.Empty -> Prepare.Empty
            }
        }
    }

    /**
     * Runs an approved plan on the real executor. [confirmSensitive] is consulted before each
     * sensitive step; the UI passes a function reflecting the user's approval.
     */
    suspend fun run(
        plan: AgentPlan,
        confirmSensitive: suspend (PlanStep) -> Boolean = { true },
    ): PlanOutcome {
        val settings = settingsRepository.current()
        val runner = AgentPlanRunner.StepRunner { step -> runStep(step, settings) }
        return planRunner.run(plan, runner, confirmSensitive)
    }

    private suspend fun runStep(step: PlanStep, settings: NikoSettings): StepOutcome {
        val command = AgentStepMapper.toCommand(step, clock())
            ?: return StepOutcome(step, StepStatus.FAILED, "Bu adım çalıştırılamadı (geçersiz veya eksik argüman).")
        val result = runCatching { executor.execute(command, settings) }
            .getOrElse { return StepOutcome(step, StepStatus.FAILED, "Adım hata verdi: ${it.message ?: "bilinmeyen"}") }
        val status = if (result.success) StepStatus.SUCCESS else StepStatus.FAILED
        return StepOutcome(step, status, result.text)
    }

    private suspend fun requestPlanText(
        provider: com.niko.ai.domain.ai.AIProvider,
        settings: NikoSettings,
        goal: String,
    ): String? {
        val request = AiChatRequest(
            messages = listOf(
                ChatMessage(Role.SYSTEM, AgentPromptBuilder.systemPrompt()),
                ChatMessage(Role.USER, AgentPromptBuilder.userPrompt(goal)),
            ),
            model = settings.openAiModel,
            temperature = 0.2f, // low: we want a deterministic, minimal plan
            maxTokens = 700,
            stream = true,
        )
        var text: String? = null
        provider.streamChat(request).collect { event ->
            when (event) {
                is AiStreamEvent.Completed -> text = event.fullText.trim()
                is AiStreamEvent.Failed -> throw IllegalStateException(event.reason)
                is AiStreamEvent.Token -> Unit
            }
        }
        return text
    }

    private fun providerMessage(resolution: ProviderResolution): String {
        val reason = (resolution as? ProviderResolution.Unavailable)?.reason
        return when (reason) {
            ProviderUnavailable.NONE_SELECTED, null ->
                "Henüz bir yapay zekâ sağlayıcısı seçili değil. Ayarlar > Yapay Zekâ'dan bir sağlayıcı seç."
            ProviderUnavailable.BACKEND_URL_MISSING ->
                "Niko Backend adresi girilmemiş. Ayarlar > Yapay Zekâ'dan ekleyebilirsin."
            ProviderUnavailable.API_KEY_MISSING ->
                "API anahtarı eksik. Ayarlar > Yapay Zekâ'dan anahtarını eklersen ajan planlayabilir."
        }
    }
}
