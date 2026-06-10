package com.kmp.netmonitor.ui.monitor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.model.CapturedPacket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * [Compose 教学] ViewModel - Monitor Page State Management
 *
 * 知识点：
 * - ViewModel responsibility: manage UI state, handle user actions
 *   No UI rendering logic, no Compose component references
 * - Pagination: limit + offset parameters control query range
 *   LazyColumn scrolls to bottom -> load more
 * - Search filter: executed in ViewModel, UI only displays results
 *   Avoid complex computation in Composable (may cause jank)
 * - StateFlow from repository: directly subscribe to repository's live data
 *   No need to manually sync state between ViewModel and Repository
 * - combine(): merge multiple StateFlows into one, re-emit when any source changes
 *   Like Kotlin sequence zip, but for reactive streams
 * - stateIn(): convert cold Flow to hot StateFlow
 *   SharingStarted.Lazily: start collecting when first subscriber appears
 *   Must add correct imports: kotlinx.coroutines.flow.combine, stateIn, SharingStarted
 */
class MonitorViewModel(
    private val repository: AndroidCaptureRepository,
) : ViewModel() {

    /** Live packet list - directly from repository, auto-updates */
    val packets: StateFlow<List<CapturedPacket>> = repository.recentPackets

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /**
     * Filtered packets based on search query
     *
     * combine(packets, searchQuery) { ... }:
     * - When either packets or searchQuery changes, re-compute result
     * - Like Excel: if A1 or B1 changes, C1 = A1 + B1 auto-updates
     * - stateIn(): convert Flow (cold) to StateFlow (hot, always has value)
     */
    val filteredPackets: StateFlow<List<CapturedPacket>> = combine(
        packets, _searchQuery
    ) { packetList, query ->
        if (query.isBlank()) packetList
        else packetList.filter { packet ->
            packet.request.host.contains(query, ignoreCase = true) ||
            packet.request.path.contains(query, ignoreCase = true) ||
            packet.appId.contains(query, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    /** Update search query */
    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    /** Load more data (pagination) */
    fun loadMore() {
        viewModelScope.launch {
            _isLoading.value = true
            // MVP: All data comes from cache, no DB query needed yet
            _isLoading.value = false
        }
    }

    /** Refresh data */
    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            // MVP: Cache auto-updates via repository.addPacket()
            _isLoading.value = false
        }
    }
}
