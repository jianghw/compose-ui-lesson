package com.kmp.netmonitor.engine

import com.kmp.netmonitor.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

/**
 * [Compose 教学] 模拟引擎 — Mock 响应构造 + 录制回放
 *
 * 知识点：
 * - flow { } 构建器：创建冷流，每次 collect 时执行 block
 *   适合一次性数据源（如回放录制的请求序列）
 * - MutableStateFlow：热流，始终有最新值
 *   适合状态管理，UI 通过 collectAsState() 订阅
 * - 数据类 copy()：Kotlin data class 自动生成 copy 方法
 *   可以只修改部分字段：packet.copy(isMocked = true)
 */
class MockEngine {

    /** 录制中的会话（null 表示未在录制） */
    private var activeRecording: RecordingSession? = null
    private val _recordings = MutableStateFlow<List<RecordedSession>>(emptyList())
    val recordings = _recordings.asStateFlow()

    /**
     * 根据 Mock 配置构造响应
     *
     * @param mock MockResponse 配置
     * @return 构造的 CapturedResponse
     */
    fun buildMockResponse(mock: MockResponse): CapturedResponse {
        return CapturedResponse(
            statusCode = mock.statusCode,
            statusMessage = when (mock.statusCode) {
                200 -> "OK"
                201 -> "Created"
                204 -> "No Content"
                301 -> "Moved Permanently"
                302 -> "Found"
                400 -> "Bad Request"
                401 -> "Unauthorized"
                403 -> "Forbidden"
                404 -> "Not Found"
                500 -> "Internal Server Error"
                else -> "Unknown"
            },
            headers = mock.headers,
            contentType = mock.headers["Content-Type"],
            bodyAsBase64 = mock.bodyAsBase64,
            bodySize = mock.bodyAsBase64?.let { decodeBase64Size(it) } ?: 0,
        )
    }

    // --- 录制管理 ---

    fun startRecording(name: String) {
        activeRecording = RecordingSession(
            name = name,
            startedAt = System.currentTimeMillis(),
            packets = mutableListOf(),
        )
    }

    fun recordPacket(packet: CapturedPacket) {
        activeRecording?.packets?.add(packet)
    }

    fun stopRecording(): RecordedSession? {
        val session = activeRecording ?: return null
        val recorded = RecordedSession(
            name = session.name,
            startedAt = session.startedAt,
            stoppedAt = System.currentTimeMillis(),
            packets = session.packets.toList(),
        )
        _recordings.value = _recordings.value + recorded
        activeRecording = null
        return recorded
    }

    val isRecording: Boolean get() = activeRecording != null

    /**
     * 删除指定名称的录制会话
     */
    fun deleteRecording(name: String) {
        _recordings.value = _recordings.value.filter { it.name != name }
    }

    // --- 回放 ---

    /**
     * 回放录制的会话，返回 Flow<CapturedPacket>
     *
     * 知识点：
     * - flow { } 构建器：创建冷流
     *   每次 collect 时，按原始时间间隔重新发射数据包
     * - emit()：向流中发射一个值，收集者会收到
     * - delay()：协程挂起函数，不阻塞线程
     */
    fun replay(session: RecordedSession): Flow<CapturedPacket> = flow {
        val sortedPackets = session.packets.sortedBy { it.timestamp }
        for ((index, packet) in sortedPackets.withIndex()) {
            if (index > 0) {
                val delayMs = packet.timestamp - sortedPackets[index - 1].timestamp
                val clamped = delayMs.coerceIn(0, 5000) // 限制最大延迟 5s
                kotlinx.coroutines.delay(clamped)
            }
            // 标记为 Mock 响应
            emit(packet.copy(isMocked = true))
        }
    }

    private fun decodeBase64Size(base64: String): Long {
        // Base64 编码后大小约为原始数据的 4/3
        return (base64.length * 3L / 4).coerceAtLeast(0)
    }
}

/**
 * [Compose 教学] 数据类 - 录制会话（进行中）
 *
 * 知识点：
 * - MutableList：可变列表，用于在录制过程中追加数据包
 *   与 List（不可变）的区别：List 只能读取，MutableList 可以增删
 */
data class RecordingSession(
    val name: String,
    val startedAt: Long,
    val packets: MutableList<CapturedPacket>,
)

/**
 * [Compose 教学] 数据类 - 录制完成的会话
 *
 * 知识点：
 * - packets: List<CapturedPacket> 不可变列表
 *   录制完成后不再修改，用不可变列表保证数据安全
 * - 与 RecordingSession 的区别：packets 类型从 MutableList 变为 List
 *   这体现了"不可变优先"的设计原则
 */
data class RecordedSession(
    val name: String,
    val startedAt: Long,
    val stoppedAt: Long,
    val packets: List<CapturedPacket>,
)
