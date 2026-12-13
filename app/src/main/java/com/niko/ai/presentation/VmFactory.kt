package com.niko.ai.presentation

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/** Creates a ViewModel with a manual constructor, scoped correctly to the composition. */
@Composable
inline fun <reified VM : ViewModel> nikoViewModel(noinline create: () -> VM): VM =
    viewModel(factory = viewModelFactory { initializer { create() } })
