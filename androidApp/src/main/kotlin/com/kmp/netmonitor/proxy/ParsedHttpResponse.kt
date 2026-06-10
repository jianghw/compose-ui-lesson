package com.kmp.netmonitor.proxy

/**
 * [Compose 教学] data class - Parsed HTTP Response
 *
 * 知识点：
 * - data class: auto-generates equals/hashCode/toString/copy
 * - HTTP proxy response model: parsed from remote server InputStream
 * - statusCode: HTTP status code (200, 404, 500, etc.)
 * - headers: response headers map
 * - body: response body bytes (may be large for downloads)
 */
data class ParsedHttpResponse(
    val statusCode: Int,
    val statusMessage: String,
    val version: String,
    val headers: Map<String, String>,
    val body: ByteArray? = null,
) {
    /** Convert parsed response to domain model CapturedResponse */
    fun toCapturedResponse(): com.kmp.netmonitor.model.CapturedResponse {
        return com.kmp.netmonitor.model.CapturedResponse(
            statusCode = statusCode,
            statusMessage = statusMessage,
            headers = headers,
            contentType = headers["Content-Type"],
            bodyAsBase64 = body?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) },
            bodySize = body?.size?.toLong() ?: 0L,
        )
    }

    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}
