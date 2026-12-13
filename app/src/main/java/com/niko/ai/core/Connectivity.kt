package com.niko.ai.core

import kotlinx.coroutines.flow.Flow

enum class NetworkStatus { AVAILABLE, UNAVAILABLE }

/** Observes device connectivity so Niko can switch between online and offline behaviour. */
interface ConnectivityObserver {
    val status: Flow<NetworkStatus>
    fun currentStatus(): NetworkStatus
}
