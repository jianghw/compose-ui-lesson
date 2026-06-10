package com.kmp.netmonitor.proxy

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * [Compose 教学] Object - HTTP Protocol Parser
 *
 * 知识点：
 * - object: Kotlin singleton, only one instance globally
 * - HTTP protocol format:
 *   Request: "GET /path HTTP/1.1\r\nHost: example.com\r\n\r\nbody"
 *   Response: "HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nhello"
 * - CRLF (\r\n): HTTP standard line ending
 * - Content-Length: tells how many bytes to read for body
 * - readLine: reads one line until \r\n, used for headers
 *
 * TCP stick packet problem:
 * TCP is a stream protocol, multiple sends may merge into one recv.
 * Length-header protocol solves this: 4 bytes length + JSON payload.
 * Receiver: read 4 bytes -> parse length N -> read N bytes -> decode JSON
 */
object HttpParser {

    /**
     * Parse HTTP request from InputStream
     *
     * HTTP Request format:
     *   REQUEST_LINE\r\n      (e.g. "GET /path HTTP/1.1")
     *   HEADER1: VALUE1\r\n
     *   HEADER2: VALUE2\r\n
     *   \r\n                 (empty line = end of headers)
     *   BODY                 (optional, length from Content-Length)
     */
    fun parseRequest(input: InputStream): ParsedHttpRequest? {
        val requestLine = readLine(input) ?: return null
        val parts = requestLine.split(" ")
        if (parts.size < 3) return null

        val method = parts[0]
        val rawUri = parts[1]
        val version = parts[2]

        val headers = readHeaders(input)

        // Extract host from Host header
        val hostHeader = headers["Host"] ?: ""
        val port = if (hostHeader.contains(":")) {
            hostHeader.substringAfterLast(":").toIntOrNull() ?: 80
        } else {
            80
        }
        val cleanHost = hostHeader.substringBefore(":")

        // For CONNECT method (HTTPS tunneling), path is empty
        val scheme = if (method == "CONNECT") "https" else "http"
        val path = if (method == "CONNECT") {
            ""
        } else {
            // Raw URI may be full URL (http://host/path) or just path (/path)
            if (rawUri.startsWith("http://") || rawUri.startsWith("https://")) {
                rawUri.substringAfter("://").substringAfter("/", "/")
            } else {
                rawUri
            }
        }

        val body = readBody(input, headers)

        return ParsedHttpRequest(
            method = method,
            scheme = scheme,
            host = cleanHost,
            port = port,
            path = path,
            version = version,
            headers = headers,
            body = body,
        )
    }

    /**
     * Parse HTTP response from InputStream
     *
     * HTTP Response format:
     *   STATUS_LINE\r\n       (e.g. "HTTP/1.1 200 OK")
     *   HEADER1: VALUE1\r\n
     *   \r\n
     *   BODY
     */
    fun parseResponse(input: InputStream): ParsedHttpResponse? {
        val statusLine = readLine(input) ?: return null
        val parts = statusLine.split(" ", limit = 3)
        if (parts.size < 2) return null

        val version = parts[0]
        val statusCode = parts[1].toIntOrNull() ?: return null
        val statusMessage = if (parts.size >= 3) parts[2] else ""

        val headers = readHeaders(input)
        val body = readBody(input, headers)

        return ParsedHttpResponse(
            statusCode = statusCode,
            statusMessage = statusMessage,
            version = version,
            headers = headers,
            body = body,
        )
    }

    /**
     * Read HTTP headers until empty line
     *
     * Headers are key: value pairs, one per line, terminated by empty line (\r\n)
     */
    private fun readHeaders(input: InputStream): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val colonIndex = line.indexOf(':')
            if (colonIndex > 0) {
                val key = line.substring(0, colonIndex).trim()
                val value = line.substring(colonIndex + 1).trim()
                headers[key] = value
            }
        }
        return headers
    }

    /**
     * Read body based on Content-Length header
     *
     * - Content-Length: exact number of bytes to read
     * - If no Content-Length, return null (no body)
     */
    private fun readBody(input: InputStream, headers: Map<String, String>): ByteArray? {
        val contentLength = headers["Content-Length"]?.toLongOrNull() ?: 0L
        if (contentLength <= 0) return null

        val buffer = ByteArrayOutputStream()
        var remaining = contentLength
        val tmp = ByteArray(4096)
        while (remaining > 0) {
            val toRead = minOf(tmp.size.toLong(), remaining).toInt()
            val read = input.read(tmp, 0, toRead)
            if (read <= 0) break
            buffer.write(tmp, 0, read)
            remaining -= read
        }
        return buffer.toByteArray()
    }

    /**
     * Read one line from InputStream (until CRLF \r\n)
     *
     * - CRLF = Carriage Return + Line Feed = \r\n
     * - HTTP standard requires CRLF as line ending
     * - Returns line content without trailing \r
     */
    private fun readLine(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev: Int = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() > 0) baos.toString("UTF-8") else null
            }
            if (prev == '\r'.code && b == '\n'.code) {
                val result = baos.toString("UTF-8")
                // Remove the trailing \r that was written before
                return if (result.isNotEmpty() && result.last() == '\r') {
                    result.substring(0, result.length - 1)
                } else {
                    result
                }
            }
            baos.write(b)
            prev = b
        }
    }
}
