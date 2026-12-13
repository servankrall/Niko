package com.niko.ai.presentation

import android.Manifest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.niko.ai.di.AppContainer
import com.niko.ai.presentation.assistant.AssistantScreen
import com.niko.ai.presentation.assistant.AssistantViewModel
import com.niko.ai.presentation.history.HistoryScreen
import com.niko.ai.presentation.history.HistoryViewModel
import com.niko.ai.presentation.memory.MemoryScreen
import com.niko.ai.presentation.memory.MemoryViewModel
import com.niko.ai.presentation.reminders.RemindersScreen
import com.niko.ai.presentation.reminders.RemindersViewModel
import com.niko.ai.presentation.settings.SettingsScreen
import com.niko.ai.presentation.settings.SettingsViewModel

object Routes {
    const val ASSISTANT = "assistant"
    const val HISTORY = "history"
    const val MEMORY = "memory"
    const val REMINDERS = "reminders"
    const val SETTINGS = "settings"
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
                    when (target) {
                        "memory" -> navController.navigate(Routes.MEMORY)
                        "reminders" -> navController.navigate(Routes.REMINDERS)
                        "history" -> navController.navigate(Routes.HISTORY)
                        "settings" -> navController.navigate(Routes.SETTINGS)
                    }
                }
            }

            AssistantScreen(
                vm = vm,
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenMemory = { navController.navigate(Routes.MEMORY) },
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

        composable(Routes.MEMORY) {
            val vm = nikoViewModel { MemoryViewModel(container) }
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
    }
}
