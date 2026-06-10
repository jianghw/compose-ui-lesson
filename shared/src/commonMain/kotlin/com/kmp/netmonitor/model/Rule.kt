package com.kmp.netmonitor.model

import kotlinx.serialization.Serializable

/**
 * [Compose 教学] Sealed Class - 规则动作类型
 *
 * 知识点：
 * - sealed class：密封类，子类只能在同一文件中定义
 *   编译器知道所有可能的子类，when 表达式可确保覆盖所有情况，无需 else
 * - 每个 RuleAction 子类携带不同的数据，类型安全
 *   例如：Mock 需要响应数据，Redirect 需要目标地址，Block 不需要数据
 * - data object：Kotlin 1.9+ 语法，单例对象可做数据比较
 *   Block 和 PassThrough 是无数据的单例，用 data object 定义
 * - @Serializable：支持跨平台序列化，用于规则持久化和端间传输
 */
@Serializable
sealed class RuleAction {
    /** 模拟返回自定义响应 */
    @Serializable
    data class Mock(val response: MockResponse) : RuleAction()

    /** 修改请求（添加/删除 headers，替换 body） */
    @Serializable
    data class ModifyRequest(
        val addHeaders: Map<String, String> = emptyMap(),
        val removeHeaders: List<String> = emptyList(),
        val replaceBodyAsBase64: String? = null,
    ) : RuleAction()

    /** 重定向到其他地址 */
    @Serializable
    data class Redirect(val targetHost: String, val targetPort: Int) : RuleAction()

    /** 延迟请求（模拟网络延迟） */
    @Serializable
    data class Delay(val delayMs: Long) : RuleAction()

    /** 阻断请求（不发送到服务器） */
    @Serializable
    data object Block : RuleAction()

    /** 放行请求（不做任何处理） */
    @Serializable
    data object PassThrough : RuleAction()
}

/**
 * [Compose 教学] 数据类 - Mock 响应配置
 */
@Serializable
data class MockResponse(
    val statusCode: Int = 200,
    val headers: Map<String, String> = emptyMap(),
    val bodyAsBase64: String? = null,
    val delayMs: Long = 0,
)

/**
 * [Compose 教学] 数据类 - 规则匹配条件
 *
 * 知识点：
 * - 所有字段有默认值：创建实例时只需指定需要的字段
 * - 匹配语义：维度之间 AND（所有条件都满足），维度内部 OR（任一模式匹配）
 *   例如：hostPatterns=["*.example.com"] + methodFilters=[POST]
 *   意味着：域名匹配 *.example.com **且** 方法是 POST
 */
@Serializable
data class RuleCondition(
    /** 应用包名过滤（OR 语义） */
    val appFilters: List<String> = emptyList(),
    /** 域名模式过滤（OR 语义，支持通配符） */
    val hostPatterns: List<String> = emptyList(),
    /** 路径模式过滤（OR 语义，支持通配符） */
    val pathPatterns: List<String> = emptyList(),
    /** HTTP 方法过滤（OR 语义） */
    val methodFilters: List<HttpMethod> = emptyList(),
    /** 协议过滤（OR 语义：http/https） */
    val schemeFilters: List<String> = emptyList(),
)

/**
 * [Compose 教学] 数据类 - 拦截规则
 */
@Serializable
data class Rule(
    val id: Long,
    val name: String,
    val enabled: Boolean = true,
    /** 优先级：数值越大优先级越高，优先匹配 */
    val priority: Int = 0,
    val condition: RuleCondition,
    val action: RuleAction,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)
