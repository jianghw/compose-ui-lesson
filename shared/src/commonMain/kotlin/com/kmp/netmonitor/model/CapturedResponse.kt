package com.kmp.netmonitor.model

import kotlinx.serialization.Serializable

/**
 * [Compose 教学] 数据类 - 捕获的网络响应
 *
 * 知识点：
 * - 可空类型 String?：Kotlin 空安全，? 表示该字段可以为 null
 *   使用前必须做空检查（?. / ?: / !!），编译器强制保证安全
 * - 默认参数：contentType: String? = null，调用时可省略
 *   Kotlin 默认参数减少了方法重载的需要
 */
@Serializable
data class CapturedResponse(
    val statusCode: Int,
    val statusMessage: String = "",
    val headers: Map<String, String> = emptyMap(),
    val contentType: String? = null,
    val bodyAsBase64: String? = null,
    val bodySize: Long = 0,
    val tlsVersion: String? = null,
    val certificateInfo: CertInfo? = null,
)

/**
 * [Compose 教学] 数据类 - TLS 证书信息
 */
@Serializable
data class CertInfo(
    val issuer: String,
    val subject: String,
    val validFrom: Long,
    val validTo: Long,
    val serialNumber: String,
)
