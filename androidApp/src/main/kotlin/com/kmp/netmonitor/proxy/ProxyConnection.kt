package com.kmp.netmonitor.proxy

import android.util.Base64
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.engine.MatchResult
import com.kmp.netmonitor.engine.MockEngine
import com.kmp.netmonitor.engine.RuleEngine
import com.kmp.netmonitor.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * [Compose 教学] Proxy Connection Handler - Process one HTTP connection
 *
 * 知识点：
 * - suspend fun: Kotlin coroutine function, can be paused without blocking thread
 * - withContext(Dispatchers.IO): Switch to IO thread pool for blocking operations
 *   Network reads/writes are blocking, must not run on main thread
 * - when expression: Kotlin pattern matching, like Java switch but more powerful
 *   Each RuleAction subtype has different handling logic
 * - try/catch in coroutines: Exceptions in coroutines propagate normally
 *   Network errors are common, silently handle to avoid crashes
 *
 * HTTP Proxy flow:
 * 1. Client connects to proxy -> parse HTTP request
 * 2. Match request against rules (RuleEngine)
 * 3. Execute action based on match result:
 *    - PassThrough: forward to real server
 *    - Block: return 403
 *    - Mock: return fake response
 *    - Delay: wait then forward
 *    - Redirect: forward to different server
 *    - ModifyRequest: change headers/body then forward
 * 4. Record request+response to CaptureRepository
 */
class ProxyConnection(
    private val repository: AndroidCaptureRepository,
    private val ruleEngine: RuleEngine,
    private val appTracker: ForegroundAppTracker? = null,
) {
    /** 解析来源 App 名称 */
    private fun resolveAppName(): String {
        val pkg = appTracker?.getForegroundPackage()
        return if (pkg != null) appTracker?.resolveAppName(pkg) ?: pkg else "未知来源"
    }

    /**
     * Handle one client connection
     *
     * @param clientInput: client -> proxy input stream
     * @param clientOutput: proxy -> client output stream
     * @param clientIp: client IP address (for logging)
     */
    suspend fun handle(
        clientInput: InputStream,
        clientOutput: OutputStream,
        clientIp: String = "unknown",
    ) = withContext(Dispatchers.IO) {
        try {
            val parsed = HttpParser.parseRequest(clientInput) ?: run {
                clientOutput.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 11\r\n\r\nBad Request".toByteArray())
                clientOutput.flush()
                return@withContext
            }

            if (parsed.method == "CONNECT") {
                // HTTPS CONNECT tunnel: cannot decrypt, just relay
                handleConnect(parsed, clientInput, clientOutput, clientIp)
            } else {
                // HTTP request: parse, match rules, forward/mock/block
                handleHttp(parsed, clientInput, clientOutput, clientIp)
            }
        } catch (_: Exception) {
            // Connection closed or parse error, silently handle
        }
    }

    /**
     * Handle plain HTTP request
     *
     * Flow: parse -> match rules -> execute action -> record
     */
    private suspend fun handleHttp(
        parsed: ParsedHttpRequest,
        clientInput: InputStream,
        clientOutput: OutputStream,
        clientIp: String,
    ) = withContext(Dispatchers.IO) {
        val capturedRequest = parsed.toCapturedRequest()
        val matchResult = ruleEngine.match(capturedRequest)

        when (val action = matchResult.action) {
            is RuleAction.Block -> {
                val response = CapturedResponse(statusCode = 403, statusMessage = "Blocked by rule")
                val packet = CapturedPacket(
                    id = 0, appId = resolveAppName(), appName = resolveAppName(),
                    timestamp = System.currentTimeMillis(),
                    request = capturedRequest, response = response, isModified = true,
                )
                repository.addPacket(packet)
                writeSimpleResponse(clientOutput, 403, "Forbidden", "Blocked by NetMonitor")
            }
            is RuleAction.Mock -> {
                val mockResp = MockEngine().buildMockResponse(action.response)
                val packet = CapturedPacket(
                    id = 0, appId = resolveAppName(), appName = resolveAppName(),
                    timestamp = System.currentTimeMillis(),
                    request = capturedRequest, response = mockResp, isMocked = true,
                )
                repository.addPacket(packet)
                writeCapturedResponse(clientOutput, mockResp)
            }
            is RuleAction.Delay -> {
                delay(action.delayMs)
                // After delay, fall through to forward request
                forwardRequest(capturedRequest, clientOutput, clientIp, isModified = false)
            }
            is RuleAction.Redirect -> {
                val modified = capturedRequest.copy(
                    host = action.targetHost,
                    port = action.targetPort,
                    fullPath = "http://${action.targetHost}:${action.targetPort}${capturedRequest.path}",
                )
                forwardRequest(modified, clientOutput, clientIp, isModified = true)
            }
            is RuleAction.ModifyRequest -> {
                val modified = applyModifications(capturedRequest, action)
                forwardRequest(modified, clientOutput, clientIp, isModified = true)
            }
            is RuleAction.PassThrough -> {
                forwardRequest(capturedRequest, clientOutput, clientIp, isModified = false)
            }
        }
    }

    /**
     * Forward request to real server and relay response
     *
     * Flow: connect to server -> send request -> read response -> record -> relay
     */
    private suspend fun forwardRequest(
        request: CapturedRequest,
        clientOutput: OutputStream,
        clientIp: String,
        isModified: Boolean,
    ) = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            val socket = Socket()
            socket.connect(InetSocketAddress(request.host, request.port), 10_000)
            socket.soTimeout = 30_000

            val serverOutput = socket.getOutputStream()
            val serverInput = socket.getInputStream()

            // Build and send HTTP request to real server
            val requestBytes = buildHttpRequestBytes(request)
            serverOutput.write(requestBytes)
            serverOutput.flush()

            // Read response from server
            val response = HttpParser.parseResponse(serverInput)
            socket.close()

            val latency = System.currentTimeMillis() - startTime
            val capturedResponse = response?.toCapturedResponse() ?: CapturedResponse(
                statusCode = 502, statusMessage = "Bad Gateway"
            )

            // Record to repository
            val packet = CapturedPacket(
                id = 0, appId = resolveAppName(), appName = resolveAppName(),
                timestamp = startTime,
                request = request, response = capturedResponse,
                isModified = isModified, latencyMs = latency,
            )
            repository.addPacket(packet)

            // Relay response to client
            writeCapturedResponse(clientOutput, capturedResponse)
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startTime
            val response = CapturedResponse(statusCode = 502, statusMessage = "Connection Failed")
            val packet = CapturedPacket(
                id = 0, appId = resolveAppName(), appName = resolveAppName(),
                timestamp = startTime,
                request = request, response = response, latencyMs = latency,
            )
            repository.addPacket(packet)
            writeSimpleResponse(clientOutput, 502, "Bad Gateway", "Connection to ${request.host} failed")
        }
    }

    /**
     * Handle HTTPS CONNECT tunnel
     *
     * HTTPS traffic is encrypted - we cannot read/modify the content.
     * Instead, we establish a tunnel: client <-> proxy <-> remote server
     * We only record the connection metadata (host, port, timing).
     *
     * - Thread: use raw threads for bidirectional relay (simplest approach)
     * - join(): wait for both threads to finish before closing
     */
    private suspend fun handleConnect(
        parsed: ParsedHttpRequest,
        clientInput: InputStream,
        clientOutput: OutputStream,
        clientIp: String,
    ) = withContext(Dispatchers.IO) {
        val capturedRequest = CapturedRequest(
            method = HttpMethod.CONNECT,
            scheme = "https",
            host = parsed.host,
            port = parsed.port,
            path = "",
            fullPath = "${parsed.host}:${parsed.port}",
        )

        val startTime = System.currentTimeMillis()
        try {
            // Connect to remote server
            val remote = Socket()
            remote.connect(InetSocketAddress(parsed.host, parsed.port), 10_000)

            // Tell client the tunnel is established
            clientOutput.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
            clientOutput.flush()

            // Bidirectional relay: client <-> remote
            val t1 = Thread {
                try {
                    val buf = ByteArray(8192)
                    var n: Int
                    while (clientInput.read(buf).also { n = it } != -1) {
                        remote.getOutputStream().write(buf, 0, n)
                        remote.getOutputStream().flush()
                    }
                } catch (_: Exception) { }
            }
            val t2 = Thread {
                try {
                    val buf = ByteArray(8192)
                    var n: Int
                    while (remote.getInputStream().read(buf).also { n = it } != -1) {
                        clientOutput.write(buf, 0, n)
                        clientOutput.flush()
                    }
                } catch (_: Exception) { }
            }
            t1.start(); t2.start()
            t1.join(); t2.join()
            remote.close()

            val latency = System.currentTimeMillis() - startTime
            val response = CapturedResponse(statusCode = 200, statusMessage = "Connection Established")
            val packet = CapturedPacket(
                id = 0, appId = resolveAppName(), appName = resolveAppName(),
                timestamp = startTime,
                request = capturedRequest, response = response, latencyMs = latency,
            )
            repository.addPacket(packet)
        } catch (e: Exception) {
            clientOutput.write("HTTP/1.1 502 Bad Gateway\r\n\r\n".toByteArray())
            clientOutput.flush()
        }
    }

    /**
     * Build raw HTTP request bytes from CapturedRequest
     *
     * Format: "METHOD path HTTP/1.1\r\nHost: host\r\nheaders...\r\n\r\n"
     */
    private fun buildHttpRequestBytes(request: CapturedRequest): ByteArray {
        val sb = StringBuilder()
        sb.append("${request.method.name} ${request.path} HTTP/1.1\r\n")
        sb.append("Host: ${request.host}\r\n")
        for ((key, value) in request.headers) {
            if (key.equals("Host", ignoreCase = true)) continue
            // Skip proxy-specific headers
            if (key.equals("Proxy-Connection", ignoreCase = true)) continue
            if (key.equals("Proxy-Authorization", ignoreCase = true)) continue
            sb.append("$key: $value\r\n")
        }
        sb.append("Connection: close\r\n")
        sb.append("\r\n")

        val headerBytes = sb.toString().toByteArray()

        // Append body if present
        val bodyBytes = request.bodyAsBase64?.let {
            Base64.decode(it, Base64.DEFAULT)
        }

        return if (bodyBytes != null) headerBytes + bodyBytes else headerBytes
    }

    /**
     * Write CapturedResponse to client output stream
     */
    private fun writeCapturedResponse(output: OutputStream, response: CapturedResponse) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ${response.statusCode} ${response.statusMessage}\r\n")
        for ((key, value) in response.headers) {
            // Skip connection-specific headers
            if (key.equals("Transfer-Encoding", ignoreCase = true)) continue
            if (key.equals("Connection", ignoreCase = true)) continue
            sb.append("$key: $value\r\n")
        }
        // Add Content-Length if we have body
        response.bodyAsBase64?.let { b64 ->
            val bodyBytes = Base64.decode(b64, Base64.DEFAULT)
            sb.append("Content-Length: ${bodyBytes.size}\r\n")
            sb.append("Connection: close\r\n")
            sb.append("\r\n")
            output.write(sb.toString().toByteArray())
            output.write(bodyBytes)
        } ?: run {
            sb.append("Connection: close\r\n")
            sb.append("\r\n")
            output.write(sb.toString().toByteArray())
        }
        output.flush()
    }

    /**
     * Write a simple text response (for errors/blocks)
     */
    private fun writeSimpleResponse(output: OutputStream, statusCode: Int, statusMsg: String, body: String) {
        val bodyBytes = body.toByteArray()
        val response = "HTTP/1.1 $statusCode $statusMsg\r\n" +
                "Content-Type: text/plain\r\n" +
                "Content-Length: ${bodyBytes.size}\r\n" +
                "Connection: close\r\n" +
                "\r\n"
        output.write(response.toByteArray())
        output.write(bodyBytes)
        output.flush()
    }

    /**
     * Apply ModifyRequest action to captured request
     */
    private fun applyModifications(request: CapturedRequest, action: RuleAction.ModifyRequest): CapturedRequest {
        val newHeaders = request.headers.toMutableMap()
        for (key in action.removeHeaders) newHeaders.remove(key)
        newHeaders.putAll(action.addHeaders)
        return request.copy(
            headers = newHeaders,
            bodyAsBase64 = action.replaceBodyAsBase64 ?: request.bodyAsBase64,
        )
    }
}
