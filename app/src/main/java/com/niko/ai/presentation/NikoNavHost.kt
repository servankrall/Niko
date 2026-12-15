package com.niko.ai.presentation

import android.Manifest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.niko.ai.di.AppContainer
import com.niko.ai.presentation.agent.AgentScreen
import com.niko.ai.presentation.agent.AgentViewModel
import com.niko.ai.presentation.assistant.AssistantScreen
import com.niko.ai.presentation.assistant.AssistantViewModel
import com.niko.ai.presentation.dashboard.DashboardScreen
import com.niko.ai.presentation.dashboard.DashboardViewModel
import com.niko.ai.presentation.history.HistoryScreen
import com.niko.ai.presentation.history.HistoryViewModel
import com.niko.ai.presentation.memory.MemoryScreen
import com.niko.ai.presentation.memory.MemoryViewModel
import com.niko.ai.presentation.proactive.ProactiveScreen
import com.niko.ai.presentation.proactive.ProactiveViewModel
import com.niko.ai.presentation.projects.ProjectDetailScreen
import com.niko.ai.presentation.projects.ProjectsScreen
import com.niko.ai.presentation.projects.ProjectsViewModel
import com.niko.ai.presentation.reminders.RemindersScreen
import com.niko.ai.presentation.reminders.RemindersViewModel
import com.niko.ai.presentation.research.ResearchScreen
import com.niko.ai.presentation.research.ResearchViewModel
import com.niko.ai.presentation.settings.SettingsScreen
import com.niko.ai.presentation.settings.SettingsViewModel
import com.niko.ai.presentation.document.DocumentScreen
import com.niko.ai.presentation.document.DocumentViewModel
import com.niko.ai.presentation.vision.VisionScreen
import com.niko.ai.presentation.vision.VisionViewModel

object Routes {
    const val ASSISTANT = "assistant"
    const val HISTORY = "history"
    const val MEMORY = "memory"
    const val MEMORY_ROUTE = "memory?q={q}"
    const val REMINDERS = "reminders"
    const val SETTINGS = "settings"
    const val PROJECTS = "projects"
    const val PROJECT_DETAIL = "project/{id}"
    const val VISION = "vision"
    const val DOCUMENT = "document"
    const val SUGGESTIONS = "suggestions"
    const val DASHBOARD = "dashboard"
    const val AGENT = "agent"
    const val AGENT_ROUTE = "agent?goal={goal}"
    const val RESEARCH = "research?q={q}"
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun NikoNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.ASSISTANT) {
        composable(Routes.ASSISTANT) {
            val vm = nikoViewModel { AssistantViewModel(container) }

            val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO) { granted ->
                vm.setMicGranted(granted)
                if (granted) vm.startListening()
            }

            LaunchedEffect(Unit) {
                vm.navEvents.collect { target ->
                    when {
                        target == "memory" || target.startsWith("memory?") ->
                            navController.navigate(target)
                        target == "reminders" -> navController.navigate(Routes.REMINDERS)
                        target == "history" -> navController.navigate(Routes.HISTORY)
                        target == "settings" -> navController.navigate(Routes.SETTINGS)
                        target == "projects" -> navController.navigate(Routes.PROJECTS)
                        target == "vision" -> navController.navigate(Routes.VISION)
                        target == "document" -> navController.navigate(Routes.DOCUMENT)
                        target == "suggestions" -> navController.navigate(Routes.SUGGESTIONS)
                        target == "dashboard" -> navController.navigate(Routes.DASHBOARD)
                        target == "agent" || target.startsWith("agent?") ->
                            navController.navigate(target)
                        target == "research" || target.startsWith("research?") ->
                            navController.navigate(target)
                        target.startsWith("project/") -> navController.navigate(target)
                    }
                }
            }

            AssistantScreen(
                vm = vm,
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenMemory = { navController.navigate(Routes.MEMORY) },
                onOpenProjects = { navController.navigate(Routes.PROJECTS) },
                onOpenVision = { navController.navigate(Routes.VISION) },
                onOpenDocument = { navController.navigate(Routes.DOCUMENT) },
                onOpenSuggestions = { navController.navigate(Routes.SUGGESTIONS) },
                onOpenDashboard = { navController.navigate(Routes.DASHBOARD) },
                onOpenAgent = { navController.navigate(Routes.AGENT) },
                onOpenResearch = { navController.navigate("research") },
                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onMicClick = {
                    if (micPermission.status.isGranted) {
                        vm.onMicPressed()
                    } else {
                        micPermission.launchPermissionRequest()
                    }
                },
            )
        }

        composable(Routes.HISTORY) {
            val vm = nikoViewModel { HistoryViewModel(container) }
            HistoryScreen(vm = vm, onBack = { navController.popBackStack() })
        }

        composable(
            Routes.MEMORY_ROUTE,
            arguments = listOf(
                navArgument("q") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val initialQuery = backStackEntry.arguments?.getString("q")
            val vm = nikoViewModel { MemoryViewModel(container, initialQuery) }
            MemoryScreen(vm = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.REMINDERS) {
            val vm = nikoViewModel { RemindersViewModel(container) }
            RemindersScreen(vm = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            val vm = nikoViewModel { SettingsViewModel(container) }
            SettingsScreen(vm = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.PROJECTS) {
            val vm = nikoViewModel { ProjectsViewModel(container) }
            ProjectsScreen(
                vm = vm,
                onBack = { navController.popBackStack() },
                onOpenProject = { id -> navController.navigate("project/$id") },
            )
        }

        composable(
            Routes.PROJECT_DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: 0L
            val vm = nikoViewModel { ProjectsViewModel(container) }
            ProjectDetailScreen(vm = vm, projectId = id, onBack = { navController.popBackStack() })
        }

        composable(Routes.VISION) {
            val vm = nikoViewModel { VisionViewModel(container) }
            VisionScreen(vm = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.DOCUMENT) {
            val vm = nikoViewModel { DocumentViewModel(container) }
            DocumentScreen(vm = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.SUGGESTIONS) {
            val vm = nikoViewModel { ProactiveViewModel(container) }
            ProactiveScreen(
                vm = vm,
                onBack = { navController.popBackStack() },
                onOpenProject = { id -> navController.navigate("project/$id") },
                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
            )
        }

        composable(
            Routes.AGENT_ROUTE,
            arguments = listOf(
                navArgument("goal") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val initialGoal = backStackEntry.arguments?.getString("goal")
            val vm = nikoViewModel { AgentViewModel(container, initialGoal) }
            AgentScreen(vm = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.DASHBOARD) {
            val vm = nikoViewModel { DashboardViewModel(container) }
            DashboardScreen(
                vm = vm,
                onBack = { navController.popBackStack() },
                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                onOpenProject = { id -> navController.navigate("project/$id") },
                onOpenSuggestions = { navController.navigate(Routes.SUGGESTIONS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(
            Routes.RESEARCH,
            arguments = listOf(
                navArgument("q") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val initialQuery = backStackEntry.arguments?.getString("q")
            val vm = nikoViewModel { ResearchViewModel(container, initialQuery) }
            ResearchScreen(vm = vm, onBack = { navController.popBackStack() })
        }
    }
}
