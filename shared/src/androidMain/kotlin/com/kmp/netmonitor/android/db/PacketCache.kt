package com.kmp.netmonitor.android.db

import com.kmp.netmonitor.model.CapturedPacket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [Compose 教学] 环形缓冲区 — 内存缓存最近捕获的数据包
 *
 * 知识点：
 * - ArrayDeque：Kotlin 双端队列，首尾插入/删除都是 O(1)
 *   比 LinkedList 更高效，内存连续
 * - MutableStateFlow：可变状态流，value 属性直接读写
 *   每次修改后，所有 collectAsState() 订阅者自动收到新值
 * - 双层存储架构：
 *   第一层：PacketCache（内存），快速访问最近 N 条数据
 *   第二层：SQLDelight 数据库，持久化存储所有数据
 *   UI 优先读内存缓存，查询历史时读数据库
 * - synchronized：线程安全，VPN 线程写、UI 线程读
 *   也可以用 Mutex（协程互斥锁）替代
 */
class PacketCache(private val maxSize: Int = 500) {

    private val buffer = ArrayDeque<CapturedPacket>(maxSize)
    private val _packets = MutableStateFlow<List<CapturedPacket>>(emptyList())

    /** 只读数据包流，供 UI 订阅 */
    val packets: StateFlow<List<CapturedPacket>> = _packets.asStateFlow()

    /** 添加数据包到缓存头部 */
    @Synchronized
    fun add(packet: CapturedPacket) {
        buffer.addFirst(packet)
        while (buffer.size > maxSize) {
            buffer.removeLast()
        }
        _packets.value = buffer.toList()
    }

    /** 批量添加 */
    @Synchronized
    fun addAll(packets: List<CapturedPacket>) {
        for (packet in packets) {
            buffer.addFirst(packet)
        }
        while (buffer.size > maxSize) {
            buffer.removeLast()
        }
        _packets.value = buffer.toList()
    }

    /** 清空缓存 */
    @Synchronized
    fun clear() {
        buffer.clear()
        _packets.value = emptyList()
    }

    /** 当前缓存数量 */
    @Synchronized
    fun size(): Int = buffer.size

    /** 获取所有缓存数据（快照） */
    @Synchronized
    fun snapshot(): List<CapturedPacket> = buffer.toList()
}
