package com.niko.ai.di

import android.content.Context
import androidx.room.Room
import com.niko.ai.core.ConnectivityObserver
import com.niko.ai.data.db.NikoDatabase
import com.niko.ai.data.networking.ConnectivityObserverImpl
import com.niko.ai.data.repository.ConversationRepositoryImpl
import com.niko.ai.data.repository.MemoryRepositoryImpl
import com.niko.ai.data.repository.ProjectRepositoryImpl
import com.niko.ai.data.repository.ReminderRepositoryImpl
import com.niko.ai.data.settings.SettingsRepositoryImpl
import com.niko.ai.domain.repository.ConversationRepository
import com.niko.ai.domain.repository.MemoryRepository
import com.niko.ai.domain.repository.ProjectRepository
import com.niko.ai.domain.repository.ReminderRepository
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.intelligence.agent.AgentUseCase
import com.niko.ai.intelligence.dashboard.DashboardUseCase
import com.niko.ai.intelligence.memory.ConversationSummaryUseCase
import com.niko.ai.intelligence.proactive.ProactiveUseCase
import com.niko.ai.intelligence.ConversationEngine
import com.niko.ai.intelligence.TaskRouter
import com.niko.ai.intelligence.net.SseChatClient
import com.niko.ai.intelligence.providers.ProviderFactory
import com.niko.ai.intelligence.research.ResearchClient
import com.niko.ai.intelligence.research.ResearchUseCase
import com.niko.ai.intelligence.vision.MlKitOcr
import com.niko.ai.intelligence.vision.VisionClient
import com.niko.ai.intelligence.document.DocumentExtractor
import com.niko.ai.intelligence.document.DocumentUseCase
import com.niko.ai.intelligence.vision.VisionUseCase
import com.niko.ai.offline.OfflineCommandExecutor
import com.niko.ai.offline.OfflineCommandParser
import com.niko.ai.security.SecureStore
import com.niko.ai.tools.AndroidTools
import com.niko.ai.background.ReminderScheduler
import com.niko.ai.voice.SpeechRecognizerManager
import com.niko.ai.voice.TextToSpeechManager
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

/**
 * Manual dependency-injection container (service locator). Keeps the build fast and free of
 * annotation processing while still giving us single-instance, constructor-injected
 * repositories and services (Clean Architecture, Part 1).
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    // --- Data ---
    val database: NikoDatabase by lazy {
        Room.databaseBuilder(appContext, NikoDatabase::class.java, NikoDatabase.NAME)
            .fallbackToDestructiveMigration()
            .build()
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(appContext) }
    val memoryRepository: MemoryRepository by lazy { MemoryRepositoryImpl(database.memoryDao()) }
    val conversationRepository: ConversationRepository by lazy {
        ConversationRepositoryImpl(database.conversationDao(), database.messageDao())
    }
    val reminderRepository: ReminderRepository by lazy { ReminderRepositoryImpl(database.reminderDao()) }
    val projectRepository: ProjectRepository by lazy {
        ProjectRepositoryImpl(database.projectDao(), database.projectEntryDao())
    }
    val secureStore: SecureStore by lazy { SecureStore(appContext) }
    val connectivityObserver: ConnectivityObserver by lazy { ConnectivityObserverImpl(appContext) }

    // --- Networking / AI ---
    val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
            // Omit null fields from requests, so optional params (e.g. reasoning_effort) are only
            // sent when set — a null would otherwise be rejected by strict providers like OpenAI.
            explicitNulls = false
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            // BASIC never logs headers/bodies, so API keys are never written to logs (Part 15).
            level = if (com.niko.ai.BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS) // streaming: no overall cap
            .retryOnConnectionFailure(true)
            .addInterceptor(logging)
            .build()
    }

    val sseChatClient: SseChatClient by lazy { SseChatClient(okHttpClient, json) }
    val modelCatalogClient: com.niko.ai.intelligence.providers.ModelCatalogClient by lazy {
        com.niko.ai.intelligence.providers.ModelCatalogClient(okHttpClient)
    }
    val providerFactory: ProviderFactory by lazy { ProviderFactory(secureStore, sseChatClient) }

    // --- Visual intelligence (4.0 §5): online vision via the same provider, offline OCR on-device ---
    val visionClient: VisionClient by lazy { VisionClient(okHttpClient, json) }
    val mlKitOcr: MlKitOcr by lazy { MlKitOcr() }
    val visionUseCase: VisionUseCase by lazy {
        VisionUseCase(
            appContext = appContext,
            settingsRepository = settingsRepository,
            connectivity = connectivityObserver,
            providerFactory = providerFactory,
            visionClient = visionClient,
            ocr = mlKitOcr,
        )
    }

    // --- Document Analysis (5.0 §7): on-device text extraction + optional grounded AI summary ---
    val documentUseCase: DocumentUseCase by lazy {
        DocumentUseCase(
            settingsRepository = settingsRepository,
            connectivity = connectivityObserver,
            providerFactory = providerFactory,
            extractor = DocumentExtractor(appContext),
        )
    }

    // --- Tools / background ---
    val androidTools: AndroidTools by lazy { AndroidTools(appContext) }
    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(appContext) }

    // --- Offline + routing + engine ---
    val offlineParser: OfflineCommandParser by lazy { OfflineCommandParser() }
    val offlineExecutor: OfflineCommandExecutor by lazy {
        OfflineCommandExecutor(
            tools = androidTools,
            reminderRepository = reminderRepository,
            reminderScheduler = reminderScheduler,
            memoryRepository = memoryRepository,
            projectRepository = projectRepository,
            settingsRepository = settingsRepository,
        )
    }
    val taskRouter: TaskRouter by lazy { TaskRouter(offlineParser) }
    val conversationEngine: ConversationEngine by lazy {
        ConversationEngine(taskRouter, offlineExecutor, providerFactory, memoryRepository, projectRepository)
    }

    val conversationSummaryUseCase: ConversationSummaryUseCase by lazy {
        ConversationSummaryUseCase(conversationRepository, memoryRepository)
    }

    val proactiveUseCase: ProactiveUseCase by lazy {
        ProactiveUseCase(projectRepository, reminderRepository)
    }

    // --- Autonomous Agent (5.0 §1 & §4): AI proposes an allowlisted plan, user approves, we run it ---
    val agentUseCase: AgentUseCase by lazy {
        AgentUseCase(
            settingsRepository = settingsRepository,
            providerFactory = providerFactory,
            connectivity = connectivityObserver,
            executor = offlineExecutor,
        )
    }

    // --- Smart Daily Dashboard (5.0 §8 & §11): daily snapshot + honest availability indicator ---
    val dashboardUseCase: DashboardUseCase by lazy {
        DashboardUseCase(
            settingsRepository = settingsRepository,
            secureStore = secureStore,
            connectivity = connectivityObserver,
            reminderRepository = reminderRepository,
            projectRepository = projectRepository,
            memoryRepository = memoryRepository,
            proactiveUseCase = proactiveUseCase,
        )
    }

    // --- Smart Research Mode (4.0 §6): real web search via the backend; sources never faked ---
    val researchClient: ResearchClient by lazy { ResearchClient(okHttpClient, json) }
    val researchUseCase: ResearchUseCase by lazy {
        ResearchUseCase(
            settingsRepository = settingsRepository,
            connectivity = connectivityObserver,
            providerFactory = providerFactory,
            researchClient = researchClient,
        )
    }

    // --- Voice (app-scoped singletons) ---
    val tts: TextToSpeechManager by lazy { TextToSpeechManager(appContext) }
    val speech: SpeechRecognizerManager by lazy { SpeechRecognizerManager(appContext) }
}
