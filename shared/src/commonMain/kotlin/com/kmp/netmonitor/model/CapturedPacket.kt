package com.kmp.netmonitor.model

import kotlinx.serialization.Serializable

/**
 * [Compose 教学] 数据类 - 一次完整的网络交互记录
 *
 * 知识点：
 * - 组合模式：CapturedPacket 包含 CapturedRequest 和 CapturedResponse?
 *   一个请求可能还没有收到响应（response 为 null）
 * - 布尔标记：isMocked / isModified 标记数据状态，UI 可据此显示不同样式
 *   例如：被 Mock 的请求用紫色标记，被修改的用橙色标记
 * - Long? 可空延迟：请求尚未收到响应时延迟为 null
 */
@Serializable
data class CapturedPacket(
    val id: Long,
    val appId: String,
    val appName: String,
    val timestamp: Long,
    val request: CapturedRequest,
    val response: CapturedResponse? = null,
    val isMocked: Boolean = false,
    val isModified: Boolean = false,
    val latencyMs: Long? = null,
)
