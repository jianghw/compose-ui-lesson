package com.kmp.netmonitor

import com.kmp.netmonitor.model.*

/**
 * [Compose 教学] Object - 测试数据工厂
 *
 * 知识点：
 * - 工厂方法模式：提供默认参数的工厂方法，测试时只需覆盖关心的字段
 * - 默认参数 + 具名参数：sampleRequest(host = "other.com") 只修改 host
 * - 这比每次手写完整对象更简洁，也更易于维护
 */
object TestData {

    fun sampleRequest(
        method: HttpMethod = HttpMethod.GET,
        host: String = "api.example.com",
        path: String = "/v1/users",
        port: Int = 443,
        scheme: String = "https",
    ) = CapturedRequest(
        method = method,
        scheme = scheme,
        host = host,
        port = port,
        path = path,
        fullPath = "$scheme://$host:$port$path",
        headers = mapOf("Content-Type" to "application/json"),
        contentType = "application/json",
        bodyAsBase64 = null,
        bodySize = 0,
    )

    fun sampleResponse(
        statusCode: Int = 200,
    ) = CapturedResponse(
        statusCode = statusCode,
        statusMessage = "OK",
        headers = mapOf("Content-Type" to "application/json"),
        contentType = "application/json",
    )

    fun samplePacket(
        id: Long = 1L,
        request: CapturedRequest = sampleRequest(),
        response: CapturedResponse? = sampleResponse(),
        isMocked: Boolean = false,
        isModified: Boolean = false,
    ) = CapturedPacket(
        id = id,
        appId = "com.test.app",
        appName = "TestApp",
        timestamp = 1700000000000L,
        request = request,
        response = response,
        isMocked = isMocked,
        isModified = isModified,
        latencyMs = 150,
    )

    fun sampleRule(
        id: Long = 1L,
        name: String = "Block ads",
        hostPattern: String = "*.adserver.com",
        action: RuleAction = RuleAction.Block,
        priority: Int = 0,
        enabled: Boolean = true,
    ) = Rule(
        id = id,
        name = name,
        enabled = enabled,
        priority = priority,
        condition = RuleCondition(
            hostPatterns = if (hostPattern.isNotEmpty()) listOf(hostPattern) else emptyList(),
        ),
        action = action,
        createdAt = 1700000000000L,
        updatedAt = 1700000000000L,
    )
}
