package com.kmp.netmonitor.repository

import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.PacketFilter
import com.kmp.netmonitor.model.Rule
import kotlinx.coroutines.flow.StateFlow

/**
 * [Compose 教学] 接口 - 数据仓库抽象
 *
 * 知识点：
 * - interface：定义数据操作的契约，具体实现由平台层提供
 *   shared 模块只定义接口，androidApp 模块提供 SQLDelight 实现
 * - StateFlow<List<CapturedPacket>>：只读热流，UI 直接订阅
 *   数据变化时，所有收集者自动收到新值
 * - suspend：挂起函数标记，只能在协程中调用
 *   挂起时不阻塞线程，其他协程可以继续执行
 * - 面向接口编程：ViewModel 依赖接口而非实现
 *   方便测试（可以用 FakeRepository 替代真实实现）
 */
interface CaptureRepository {

    /** 最近捕获的数据包，UI 通过 collectAsState() 订阅 */
    val recentPackets: StateFlow<List<CapturedPacket>>

    /** 所有规则 */
    val rules: StateFlow<List<Rule>>

    // --- 数据包操作 ---

    /** 添加捕获的数据包 */
    suspend fun addPacket(packet: CapturedPacket)

    /** 根据过滤条件查询数据包 */
    suspend fun queryPackets(filter: PacketFilter): List<CapturedPacket>

    /** 清除所有数据包 */
    suspend fun clearPackets()

    /** 获取数据包总数 */
    suspend fun getPacketCount(): Long

    // --- 规则操作 ---

    /** 添加规则 */
    suspend fun addRule(rule: Rule)

    /** 更新规则 */
    suspend fun updateRule(rule: Rule)

    /** 删除规则 */
    suspend fun deleteRule(id: Long)

    /** 根据 ID 获取规则 */
    suspend fun getRule(id: Long): Rule?

    // --- 流量统计 ---

    /** 获取总上传字节数 */
    suspend fun getTotalUploadBytes(): Long

    /** 获取总下载字节数 */
    suspend fun getTotalDownloadBytes(): Long

    // --- 导出操作 ---

    /** 将所有数据包导出为 JSON 字符串 */
    suspend fun exportPacketsAsJson(): String
}
