package com.kmp.netmonitor.android.db

import com.kmp.netmonitor.model.*
import com.kmp.netmonitor.repository.CaptureRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [Compose 教学] Android 数据仓库实现 — 双层存储
 *
 * 知识点：
 * - 实现接口：class AndroidCaptureRepository : CaptureRepository
 *   必须实现接口中所有方法，编译器会检查
 * - 双层存储架构：
 *   内存层（PacketCache）：快速读写最近数据，UI 直接订阅
 *   数据库层（SQLDelight）：持久化存储，支持查询/分页
 * - by delegate：属性委托，将 packets 的读操作委托给 cache.packets
 *   省去手写 getter 的代码
 * -suspend 函数：标记为挂起函数，可在协程中安全调用 IO 操作
 *   挂起时不阻塞线程，其他协程可以继续执行
 *
 * 注意：SQLDelight 的集成需要在 build.gradle.kts 中配置 SQLDelight 插件
 * 和依赖项。当前 MVP 阶段，数据库操作使用简单的 Map 存储模拟，
 * 后续替换为真实 SQLDelight 实现。
 */
class AndroidCaptureRepository : CaptureRepository {

    // --- 第一层：内存缓存（最近 500 条） ---
    private val cache = PacketCache(maxSize = 500)

    // --- 第二层：持久化存储（MVP 阶段用 Map 模拟，后续替换为 SQLDelight） ---
    private val dbPackets = mutableMapOf<Long, CapturedPacket>()
    private val dbRules = mutableMapOf<Long, Rule>()
    private var nextPacketId = 1L
    private var nextRuleId = 1L

    private val _rules = MutableStateFlow<List<Rule>>(emptyList())

    // --- 实现 CaptureRepository 接口 ---

    override val recentPackets: StateFlow<List<CapturedPacket>> = cache.packets

    override val rules: StateFlow<List<Rule>> = _rules.asStateFlow()

    override suspend fun addPacket(packet: CapturedPacket) {
        val id = nextPacketId++
        val packetWithId = packet.copy(id = id)
        dbPackets[id] = packetWithId
        cache.add(packetWithId)
    }

    override suspend fun queryPackets(filter: PacketFilter): List<CapturedPacket> {
        return dbPackets.values.filter { packet ->
            (filter.appId == null || packet.appId == filter.appId) &&
            (filter.hostContains == null || packet.request.host.contains(filter.hostContains, ignoreCase = true)) &&
            (filter.pathContains == null || packet.request.path.contains(filter.pathContains, ignoreCase = true)) &&
            (filter.method == null || packet.request.method == filter.method) &&
            (filter.timeFrom == null || packet.timestamp >= filter.timeFrom) &&
            (filter.timeTo == null || packet.timestamp <= filter.timeTo) &&
            (filter.isMocked == null || packet.isMocked == filter.isMocked) &&
            (filter.statusCode == null || packet.response?.statusCode == filter.statusCode)
        }.sortedByDescending { it.timestamp }
         .drop(filter.offset)
         .take(filter.limit)
    }

    override suspend fun clearPackets() {
        dbPackets.clear()
        cache.clear()
    }

    override suspend fun getPacketCount(): Long = dbPackets.size.toLong()

    override suspend fun addRule(rule: Rule) {
        val id = nextRuleId++
        val ruleWithId = rule.copy(id = id)
        dbRules[id] = ruleWithId
        _rules.value = dbRules.values.toList()
    }

    override suspend fun updateRule(rule: Rule) {
        dbRules[rule.id] = rule
        _rules.value = dbRules.values.toList()
    }

    override suspend fun deleteRule(id: Long) {
        dbRules.remove(id)
        _rules.value = dbRules.values.toList()
    }

    override suspend fun getRule(id: Long): Rule? = dbRules[id]

    override suspend fun getTotalUploadBytes(): Long =
        dbPackets.values.sumOf { it.request.bodySize }

    override suspend fun getTotalDownloadBytes(): Long =
        dbPackets.values.sumOf { it.response?.bodySize ?: 0 }
}
