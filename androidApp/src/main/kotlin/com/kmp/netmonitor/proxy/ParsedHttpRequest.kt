package com.kmp.netmonitor.proxy

import com.kmp.netmonitor.model.HttpMethod

/**
 * [Compose 教学] data class - Parsed HTTP Request
 *
 * 知识点：
 * - data class: Kotlin data class, auto-generates equals/hashCode/toString/copy
 * - HTTP proxy request model: parsed from raw InputStream
 * - Map<String, String>: key-value headers, used for HTTP headers
 * - ByteArray?: nullable body, POST/PUT requests have body
 */
data class ParsedHttpRequest(
    val method: String,
    val scheme: String,
    val host: String,
    val port: Int,
    val path: String,
    val version: String,
    val headers: Map<String, String>,
    val body: ByteArray? = null,
) {
    /** Convert parsed request to domain model CapturedRequest */
    fun toCapturedRequest(): com.kmp.netmonitor.model.CapturedRequest {
        return com.kmp.netmonitor.model.CapturedRequest(
            method = HttpMethod.fromString(method),
            scheme = scheme,
            host = host,
            port = port,
            path = path,
            fullPath = "$scheme://$host${if (port != 80 && port != 443) ":$port" else ""}$path",
            headers = headers,
            contentType = headers["Content-Type"],
            bodyAsBase64 = body?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) },
            bodySize = body?.size?.toLong() ?: 0L,
        )
    }

    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}
