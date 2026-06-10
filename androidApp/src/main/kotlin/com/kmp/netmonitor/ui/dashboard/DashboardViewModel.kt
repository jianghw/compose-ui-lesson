package com.kmp.netmonitor.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.model.CapturedPacket
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * [Compose 教学] ViewModel - Dashboard State Management
 *
 * 知识点：
 * - ViewModel: Jetpack ViewModel, survives configuration changes (e.g. screen rotation)
 *   Activity is recreated but ViewModel is NOT destroyed
 * - StateFlow: Kotlin coroutine state flow, suitable for ViewModel to expose state
 *   UI subscribes via collectAsState(), data changes auto-trigger Compose recomposition
 * - MutableStateFlow vs StateFlow:
 *   MutableStateFlow: writable, used internally by ViewModel
 *   asStateFlow(): converts to read-only, exposed to UI layer
 * - State hoisting: UI does not hold state, ViewModel manages it
 *   UI only renders, user actions notify ViewModel via callbacks
 *   This is the recommended Compose architecture pattern (unidirectional data flow)
 * - map(): transforms StateFlow data, like Kotlin sequence map
 *   Only recomputes when source changes, efficient
 * - stateIn(): converts cold Flow to hot StateFlow with sharing strategy
 *   SharingStarted.Lazily: start collecting when first subscriber appears
 */
class DashboardViewModel(
    private val repository: AndroidCaptureRepository,
) : ViewModel() {

    /** Interceptor state (IDLE/STARTING/RUNNING/STOPPING/ERROR) */
    private val _interceptorState = MutableStateFlow(InterceptorState.IDLE)
    val interceptorState: StateFlow<InterceptorState> = _interceptorState.asStateFlow()

    /** Recent packets - directly from repository's StateFlow, auto-updates */
    val recentPackets: StateFlow<List<CapturedPacket>> = repository.recentPackets

    /** Total request count - derived from repository packets */
    val totalRequests: StateFlow<Long> = repository.recentPackets.map { it.size.toLong() }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    /** Intercepted (mocked/modified) request count */
    val interceptedCount: StateFlow<Long> = repository.recentPackets.map { packets ->
        packets.count { it.isMocked || it.isModified }.toLong()
    }.stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    /** Active (distinct) app count */
    val activeApps: StateFlow<Int> = repository.recentPackets.map { packets ->
        packets.map { it.appId }.distinct().size
    }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

    fun startIntercept() {
        _interceptorState.value = InterceptorState.STARTING
    }

    fun stopIntercept() {
        _interceptorState.value = InterceptorState.STOPPING
    }

    /** Update interceptor state (called by VPN Service callback) */
    fun updateInterceptorState(state: InterceptorState) {
        _interceptorState.value = state
    }
}
