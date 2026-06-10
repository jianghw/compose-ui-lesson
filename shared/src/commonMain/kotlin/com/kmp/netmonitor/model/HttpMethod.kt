package com.kmp.netmonitor.model

/**
 * [Compose 教学] 枚举类 - HTTP 请求方法
 *
 * 知识点：
 * - enum class：Kotlin 枚举，每个值都是单例对象
 * - 枚举自带 name 属性和 entries 列表
 * - companion object：Kotlin 中替代 static 的方式，定义类级别的工厂方法
 */
enum class HttpMethod {
    GET, POST, PUT, DELETE, PATCH, HEAD, OPTIONS, TRACE, CONNECT;

    companion object {
        /** 从字符串解析，不区分大小写，无法识别时返回 GET */
        fun fromString(value: String): HttpMethod =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: GET
    }
}
