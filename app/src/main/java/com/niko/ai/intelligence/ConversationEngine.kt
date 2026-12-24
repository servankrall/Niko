package com.niko.ai.intelligence

import com.niko.ai.domain.ai.AiChatRequest
import com.niko.ai.domain.ai.AiStreamEvent
import com.niko.ai.domain.ai.ChatMessage
import com.niko.ai.domain.ai.Role
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ResponseLength
import com.niko.ai.domain.model.ProjectDetail
import com.niko.ai.domain.model.ResponseSource
import com.niko.ai.domain.repository.MemoryRepository
import com.niko.ai.domain.repository.ProjectRepository
import com.niko.ai.intelligence.context.ContextPromptBuilder
import com.niko.ai.intelligence.context.SituationalContext
import com.niko.ai.intelligence.context.TimeOfDay
import com.niko.ai.intelligence.providers.ProviderFactory
import com.niko.ai.intelligence.providers.ProviderResolution
import com.niko.ai.intelligence.providers.ProviderUnavailable
import com.niko.ai.intelligence.providers.ReasoningPolicy
import com.niko.ai.offline.OfflineCommandExecutor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Streaming output of a single Niko turn, consumed by the ViewModel. */
sealed interface EngineEvent {
    data class Token(val delta: String) : EngineEvent
    data class Final(
        val text: String,
        val source: ResponseSource,
        val navTarget: String? = null,
        val success: Boolean = true,
    ) : EngineEvent

    data class Failure(val message: String) : EngineEvent
}

/**
 * Orchestrates one user turn: route → (local command | online AI | honest unavailable),
 * grounding the AI with persona + relevant memories + recent history.
 */
class ConversationEngine(
    private val router: TaskRouter,
    private val executor: OfflineCommandExecutor,
    private val providerFactory: ProviderFactory,
    private val memoryRepository: MemoryRepository,
    private val projectRepository: ProjectRepository,
) {

    fun respond(
        input: String,
        settings: NikoSettings,
        isOnline: Boolean,
        history: List<ChatMessage>,
    ): Flow<EngineEvent> = flow {
        val resolution = providerFactory.resolve(settings)
        val providerReady = resolution is ProviderResolution.Ready

        when (val routing = router.route(input, settings, isOnline, providerReady)) {
            is Routing.Local -> {
                val result = executor.execute(routing.command, settings)
                emit(EngineEvent.Final(result.text, result.source, result.navTarget, result.success))
            }

            is Routing.Unavailable -> when (routing.reason) {
                UnavailableReason.OFFLINE_NO_LLM -> emit(
                    EngineEvent.Final(
                        "Bu soru için internete ve yapay zekâya ihtiyacım var ama şu an çevrimdışıyım. " +
                            "İstersen saat, tarih, hatırlatıcı, notlar ve hesaplama gibi çevrimdışı komutları kullanabilirsin.",
                        ResponseSource.OFFLINE,
                    ),
                )

                UnavailableReason.PROVIDER_NOT_READY -> emit(
                    EngineEvent.Final(providerMessage(resolution), ResponseSource.SYSTEM, success = false),
                )
            }

            is Routing.Ai -> {
                val provider = (resolution as ProviderResolution.Ready).provider
                val memories = runCatching { memoryRepository.findRelevant(input, 5) }.getOrDefault(emptyList())
                val projectContext = runCatching { projectContextFor(input) }.getOrNull()
                val situation = runCatching { situationalContext(settings, isOnline) }.getOrNull()
                val system = NikoPersona.buildSystemPrompt(settings, memories, projectContext, situation)
                val messages = buildList {
                    add(ChatMessage(Role.SYSTEM, system))
                    addAll(history.takeLast(10))
                    add(ChatMessage(Role.USER, input))
                }
                // Reasoning models (e.g. gpt-oss) need the budget raised and reasoning kept low, or
                // they spend it all thinking and return an empty answer.
                val baseTokens = maxTokensFor(settings.responseLength)
                val request = AiChatRequest(
                    messages = messages,
                    model = settings.openAiModel,
                    temperature = temperatureFor(settings.personality),
                    maxTokens = ReasoningPolicy.adjustedMaxTokens(settings.openAiModel, baseTokens),
                    stream = true,
                    reasoningEffort = ReasoningPolicy.effortFor(settings.openAiModel),
                )

                var finished = false
                provider.streamChat(request).collect { event ->
                    when (event) {
                        is AiStreamEvent.Token -> emit(EngineEvent.Token(event.delta))
                        is AiStreamEvent.Completed -> {
                            finished = true
                            val text = event.fullText.trim()
                            if (text.isEmpty()) {
                                emit(
                                    EngineEvent.Failure(
                                        "Model boş bir yanıt verdi. Ayarlar > Yapay Zekâ > " +
                                            "\"Modelleri getir\" ile başka bir model (ör. gpt-oss-120b) " +
                                            "seçmeyi dene.",
                                    ),
                                )
                            } else {
                                emit(EngineEvent.Final(text, ResponseSource.ONLINE))
                            }
                        }

                        is AiStreamEvent.Failed -> {
                            finished = true
                            emit(EngineEvent.Failure(event.reason))
                        }
                    }
                }
                if (!finished) emit(EngineEvent.Failure("Bağlantı beklenmedik şekilde kesildi."))
            }
        }
    }

    /**
     * Builds an honest situational snapshot for the system prompt (5.0 §2). Time of day comes from
     * the device clock, the connection state from the caller, offline-only from settings, and the
     * active project from the store — all real, nothing invented.
     */
    private suspend fun situationalContext(settings: NikoSettings, isOnline: Boolean): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val activeProject = runCatching { projectRepository.mostRecentActive()?.name }.getOrNull()
        return ContextPromptBuilder.build(
            SituationalContext(
                timeOfDay = TimeOfDay.fromHour(hour),
                isOnline = isOnline,
                offlineOnly = settings.offlineOnly,
                activeProjectName = activeProject,
            ),
        )
    }

    /** Finds a project the user's message refers to and renders its stored facts for grounding. */
    private suspend fun projectContextFor(input: String): String? {
        val project = projectRepository.findByName(input) ?: return null
        val detail = projectRepository.detail(project.id) ?: return null
        return formatProject(detail)
    }

    private fun formatProject(detail: ProjectDetail): String {
        val p = detail.project
        return buildString {
            append("Proje: ${p.name}")
            if (p.description.isNotBlank()) append(" — ${p.description.take(200)}")
            detail.lastSessionSummary?.let { append("\nSon oturum özeti: ${it.content.take(200)}") }
            if (detail.stages.isNotEmpty()) {
                append("\nAşamalar: " + detail.stages.takeLast(3).joinToString("; ") { it.content.take(80) })
            }
            val open = detail.openTasks
            if (open.isNotEmpty()) {
                append("\nAçık görevler: " + open.take(5).joinToString("; ") { it.content.take(80) })
            }
            if (detail.decisions.isNotEmpty()) {
                append("\nKararlar: " + detail.decisions.takeLast(3).joinToString("; ") { it.content.take(80) })
            }
        }
    }

    private fun providerMessage(resolution: ProviderResolution): String {
        val reason = (resolution as? ProviderResolution.Unavailable)?.reason
        return when (reason) {
            ProviderUnavailable.NONE_SELECTED, null ->
                "Henüz bir yapay zekâ sağlayıcısı seçili değil. Ayarlar > Yapay Zekâ bölümünden bir sağlayıcı seçebilirsin."
            ProviderUnavailable.BACKEND_URL_MISSING ->
                "Niko Backend adresi girilmemiş. Ayarlar > Yapay Zekâ bölümünden backend adresini ekleyebilirsin."
            ProviderUnavailable.API_KEY_MISSING ->
                "API anahtarı eksik. Ayarlar > Yapay Zekâ bölümünden anahtarını eklersen seninle sohbet edebilirim."
        }
    }

    // Kept moderate so smaller models stay on-topic and relevant (high temperature made weak
    // models ramble and drift off the question). Personality still comes through via the prompt.
    private fun temperatureFor(personality: Personality): Float = when (personality) {
        Personality.WITTY -> 0.6f
        Personality.WARM -> 0.55f
        Personality.PROFESSIONAL -> 0.4f
    }

    private fun maxTokensFor(length: ResponseLength): Int = when (length) {
        ResponseLength.SHORT -> 250
        ResponseLength.MEDIUM -> 600
        ResponseLength.LONG -> 1100
    }
}
