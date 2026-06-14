package com.kmp.netmonitor.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.HostStats
import com.kmp.netmonitor.model.TrafficStats
import com.kmp.netmonitor.repository.CaptureRepository
import kotlinx.coroutines.flow.*

/**
 * [Compose 教学] StatsViewModel — 流量统计页面的状态管理
 *
 * 知识点：
 * - StateFlow：状态容器，UI 通过 collectAsState() 订阅
 *   ViewModel 管理数据转换逻辑，UI 只负责展示
 * - map 操作符：将 Flow 的一种类型转换为另一种类型
 *   不需要像 LiveData 那样手动 postValue
 * - derivedStateOf 等价方案：用 combine/map 组合多个 Flow
 * - 分组聚合：按 appId 分组计算各应用的流量统计
 *   与 SQL 的 GROUP BY 语义相同
 */
class StatsViewModel(
    private val repository: CaptureRepository,
) : ViewModel() {

    /** 总请求次数 */
    val totalRequests: StateFlow<Long> = repository.recentPackets
        .map { packets -> packets.size.toLong() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** 总上传字节数 */
    val totalUpload: StateFlow<Long> = repository.recentPackets
        .map { packets -> packets.sumOf { it.request.bodySize ?: 0L } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** 总下载字节数 */
    val totalDownload: StateFlow<Long> = repository.recentPackets
        .map { packets -> packets.sumOf { it.response?.bodySize ?: 0L } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /**
     * 按应用分组的流量统计列表
     *
     * [Compose 教学] 数据转换管线：
     * 1. repository.recentPackets 发射 List<CapturedPacket>
     * 2. map 将原始数据转换为分组统计
     * 3. stateIn 将冷流转换为热流 StateFlow
     * 4. UI 通过 collectAsState() 订阅
     */
    val stats: StateFlow<List<TrafficStats>> = repository.recentPackets
        .map { packets -> buildTrafficStats(packets) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * 将捕获的数据包按应用分组聚合为流量统计
     *
     * 分组逻辑：
     * - 按 appId + appName 分组（同一应用不同包名不会合并）
     * - 总请求数 = 该应用所有请求数
     * - 上传流量 = 所有请求体的总和
     * - 下载流量 = 所有响应体的总和
     * - 域名明细 = 按 host 二次分组
     */
    private fun buildTrafficStats(packets: List<CapturedPacket>): List<TrafficStats> {
        val now = System.currentTimeMillis()
        val byApp = packets.groupBy { it.appId }
        return byApp.map { (appId, pktList) ->
            val first = pktList.first()
            TrafficStats(
                appId = appId,
                appName = first.appName,
                totalRequests = pktList.size.toLong(),
                totalUploadBytes = pktList.sumOf { it.request.bodySize ?: 0L },
                totalDownloadBytes = pktList.sumOf { it.response?.bodySize ?: 0L },
                periodStart = pktList.minOfOrNull { it.timestamp } ?: now,
                periodEnd = pktList.maxOfOrNull { it.timestamp } ?: now,
                statsByHost = pktList.groupBy { it.request.host }.map { (host, hp) ->
                    HostStats(
                        host = host,
                        requestCount = hp.size.toLong(),
                        uploadBytes = hp.sumOf { it.request.bodySize ?: 0L },
                        downloadBytes = hp.sumOf { it.response?.bodySize ?: 0L },
                    )
                }.associateBy { it.host },
            )
        }
    }
}
