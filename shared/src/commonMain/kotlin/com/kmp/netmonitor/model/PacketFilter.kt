package com.kmp.netmonitor.model

import kotlinx.serialization.Serializable

/**
 * [Compose 教学] 数据类 - 查询过滤条件
 *
 * 知识点：
 * - 所有参数都有默认值：创建实例时只需指定需要的字段
 * - 用法示例：PacketFilter(hostContains = "google") 只按域名过滤
 * - limit/offset：分页参数，用于 LazyColumn 的增量加载
 */
@Serializable
data class PacketFilter(
    val appId: String? = null,
    val hostContains: String? = null,
    val pathContains: String? = null,
    val method: HttpMethod? = null,
    val timeFrom: Long? = null,
    val timeTo: Long? = null,
    val isMocked: Boolean? = null,
    val statusCode: Int? = null,
    val limit: Int = 100,
    val offset: Int = 0,
)
