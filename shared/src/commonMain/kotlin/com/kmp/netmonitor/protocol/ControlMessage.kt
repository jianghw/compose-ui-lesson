package com.kmp.netmonitor.protocol

import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.Rule
import kotlinx.serialization.Serializable

/**
 * [Compose 教学] Sealed Class - 端间通信消息
 *
 * 知识点：
 * - sealed class：限定子类，when 可穷举所有消息类型
 *   Android 端和桌面端通过这些消息类型通信
 * - 消息方向：
 *   AndroidToDesktop：Android→桌面，推送捕获数据
 *   DesktopToAndroid：桌面→Android，下发控制指令
 *   CommonResponse：通用响应
 * - @Serializable：支持 JSON 序列化，通过 ProtocolCodec 编解码
 *
 * 使用场景：
 * - USB 连接：通过 adb forward 端口转发
 * - LAN 连接：通过 TCP Socket
 * - 两种连接方式使用相同的消息协议
 */
@Serializable
sealed class ControlMessage {

    // --- Android → 桌面 ---

    /** 推送新捕获的数据包 */
    @Serializable
    data class PacketCaptured(val packet: CapturedPacket) : ControlMessage()

    /** 拦截器状态变更通知 */
    @Serializable
    data class InterceptorStateChanged(val state: String) : ControlMessage()

    /** 流量统计更新 */
    @Serializable
    data class TrafficStatsUpdate(
        val totalUpload: Long,
        val totalDownload: Long,
        val requestCount: Long,
    ) : ControlMessage()

    /** 连接握手 */
    @Serializable
    data class Hello(val deviceName: String, val version: Int = 1) : ControlMessage()

    // --- 桌面 → Android ---

    /** 启动/停止拦截 */
    @Serializable
    data class SetInterceptor(val running: Boolean) : ControlMessage()

    /** 添加规则 */
    @Serializable
    data class AddRule(val rule: Rule) : ControlMessage()

    /** 删除规则 */
    @Serializable
    data class DeleteRule(val ruleId: Long) : ControlMessage()

    /** 更新规则 */
    @Serializable
    data class UpdateRule(val rule: Rule) : ControlMessage()

    /** 请求历史数据包 */
    @Serializable
    data class QueryPackets(val limit: Int = 100, val offset: Int = 0) : ControlMessage()

    /** 断开连接 */
    @Serializable
    data object Disconnect : ControlMessage()

    // --- 通用响应 ---

    /** 操作结果 */
    @Serializable
    data class CommonResponse(
        val success: Boolean,
        val message: String = "",
        val requestId: String? = null,
    ) : ControlMessage()

    /** 批量数据包响应 */
    @Serializable
    data class PacketsResponse(
        val packets: List<CapturedPacket>,
        val hasMore: Boolean,
    ) : ControlMessage()
}
