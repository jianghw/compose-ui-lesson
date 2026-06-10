package com.kmp.netmonitor.model

import kotlinx.serialization.Serializable

/**
 * [Compose 教学] 数据类 - 捕获的网络请求
 *
 * 知识点：
 * - data class：Kotlin 数据类，自动生成 equals/hashCode/toString/copy
 *   适合表示纯数据模型，不需要手写 getter/setter
 * - @Serializable：kotlinx.serialization 注解，使类可序列化为 JSON
 *   Compose 中常用序列化来保存/恢复 UI 状态（SavedStateHandle）
 * - Map<String, String>：键值对集合，用于存储 HTTP headers
 * - String? 可空类型：Kotlin 空安全，? 表示该字段可以为 null
 */
@Serializable
data class CapturedRequest(
    val method: HttpMethod,
    val scheme: String,
    val host: String,
    val port: Int,
    val path: String,
    val fullPath: String,
    val headers: Map<String, String> = emptyMap(),
    val contentType: String? = null,
    /** 请求体用 Base64 编码存储，确保跨平台序列化安全 */
    val bodyAsBase64: String? = null,
    val bodySize: Long = 0,
)
