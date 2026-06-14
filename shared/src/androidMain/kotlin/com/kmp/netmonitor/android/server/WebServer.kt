package com.kmp.netmonitor.android.server

import android.util.Log
import com.kmp.netmonitor.engine.Interceptor
import com.kmp.netmonitor.engine.MockEngine
import com.kmp.netmonitor.engine.RuleEngine
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.PacketFilter
import com.kmp.netmonitor.model.Rule
import com.kmp.netmonitor.protocol.ControlMessage
import com.kmp.netmonitor.protocol.ProtocolCodec
import com.kmp.netmonitor.repository.CaptureRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

/**
 * [Compose 教学] Android 端 HTTP + WebSocket 服务端
 *
 * 提供 REST API 和 WebSocket，让浏览器（Web 端）和
 * 其他 HTTP 客户端可以监控和控制拦截器。
 *
 * 功能：
 * - GET /api/status → 拦截器状态，流量统计
 * - GET /api/packets → 历史数据包列表（支持分页和过滤）
 * - GET /api/rules → 规则列表
 * - POST /api/rules → 添加规则
 * - PUT /api/rules → 更新规则
 * - DELETE /api/rules/{id} → 删除规则
 * - POST /api/interceptor/start → 启动拦截
 * - POST /api/interceptor/stop → 停止拦截
 * - /ws → WebSocket 实时推送
 * - /index.html → 静态 Web 管理页面
 *
 * 端口：8081（避免与 VPN 本地代理 8080 端口冲突）
 */
class WebServer(
    private val repository: CaptureRepository,
    private val ruleEngine: RuleEngine,
    private val mockEngine: MockEngine,
    private val interceptor: Interceptor,
    private val port: Int = 8081,
) {
    companion object {
        private const val TAG = "WebServer"
        private val json = Json { prettyPrint = false; encodeDefaults = true; ignoreUnknownKeys = true }
    }

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var scope: CoroutineScope? = null
    private val wsClients = mutableListOf<WebSocketHandler>()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start() {
        if (_isRunning.value) return
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        serverJob = scope?.launch {
            try {
                serverSocket = ServerSocket(port)
                _isRunning.value = true
                Log.d(TAG, "WebServer 启动在端口 $port")
                Log.d(TAG, "浏览器打开 http://<手机IP>:$port/")

                // 监听仓库新数据，通过 WebSocket 推送给浏览器
                val relayJob = launch { relayRepositoryPackets() }
                // 监听拦截器状态变化，通过 WebSocket 推送给浏览器
                val stateRelayJob = launch { relayWebSocketState() }

                while (isActive) {
                    try {
                        val client = serverSocket?.accept() ?: break
                        launch { handleHttpClient(client) }
                    } catch (e: Exception) {
                        if (isActive) Log.e(TAG, "接受 HTTP 连接异常", e)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "WebServer 异常", e)
            } finally {
                _isRunning.value = false
            }
        }
    }

    fun stop() {
        serverJob?.cancel()
        scope?.cancel()
        synchronized(wsClients) { wsClients.forEach { it.close() }; wsClients.clear() }
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        _isRunning.value = false
    }

    /**
     * 通知所有 WebSocket 客户端有新数据包
     */
    fun broadcastPacket(packet: CapturedPacket) {
        val msg = json.encodeToString(packet)
        synchronized(wsClients) {
            wsClients.forEach { it.send("{\"type\":\"packet\",\"data\":$msg}") }
        }
    }

    // --- 内部实现 ---

    /**
     * 监听仓库新数据，通过 WebSocket 推送给浏览器
     *
     * 替换了 relayToWebSocket()，不依赖拦截器流
     * 直接从 CaptureRepository 读取新数据推送
     */
    private suspend fun relayRepositoryPackets() {
        var lastCount = 0
        repository.recentPackets.collect { packets ->
            val newCount = packets.size
            if (newCount > lastCount) {
                for (i in lastCount until newCount) {
                    val packet = packets[i]
                    val msg = json.encodeToString(packet)
                    synchronized(wsClients) {
                        wsClients.forEach { it.send("{\"type\":\"packet\",\"data\":$msg}") }
                    }
                }
                lastCount = newCount
            }
            // 广播统计
            val upload = repository.getTotalUploadBytes()
            val download = repository.getTotalDownloadBytes()
            val count = repository.getPacketCount()
            val statsMsg = """{"type":"stats","upload":$upload,"download":$download,"count":$count}"""
            synchronized(wsClients) {
                wsClients.forEach { it.send(statsMsg) }
            }
        }
    }

    /**
     * 监听拦截器状态变化，通过 WebSocket 推送给浏览器
     */
    private suspend fun relayWebSocketState() {
        interceptor.state.collect { state ->
            val msg = """{"type":"state","state":"${state.name}"}"""
            synchronized(wsClients) {
                wsClients.forEach { it.send(msg) }
            }
        }
    }

    /**
     * 处理 HTTP 请求（原始 HTTP 解析）
     */
    private suspend fun handleHttpClient(client: Socket) {
        try {
            client.soTimeout = 10000
            val input = client.getInputStream()
            val output = client.getOutputStream()

            // 读取请求行和头部
            val requestBytes = input.readNBytes(4096)
            val requestStr = String(requestBytes, Charsets.UTF_8)
            if (requestStr.isBlank()) return

            val lines = requestStr.lines()
            val requestLine = lines.firstOrNull() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return

            val method = parts[0]
            val path = parts[1].split("?").firstOrNull()?.trimEnd('/') ?: "/"

            // 检查是否是 WebSocket 升级请求
            if (requestStr.contains("Upgrade: websocket", ignoreCase = true)) {
                handleWebSocket(client, output, requestStr)
                return
            }

            // 路由处理
            when {
                path.startsWith("/api/") -> handleApi(method, path, requestStr, client, output)
                path == "/" || path == "/index.html" -> serveFile(output, "index.html", "text/html")
                path.endsWith(".js") -> serveFile(output, path.trimStart('/'), "application/javascript")
                path.endsWith(".css") -> serveFile(output, path.trimStart('/'), "text/css")
                else -> serveFile(output, "index.html", "text/html")
            }
        } catch (e: Exception) {
            Log.d(TAG, "HTTP 客户端处理异常: ${e.message}")
        } finally {
            try { client.close() } catch (_: Exception) {}
        }
    }

    // ======================== REST API 处理 ========================

    private suspend fun handleApi(method: String, path: String, request: String, client: Socket, output: OutputStream) {
        try {
            val body = parseBody(request)
            val responseJson = when {
                path == "/api/status" && method == "GET" -> handleGetStatus()
                path == "/api/packets" && method == "GET" -> handleGetPackets(request)
                path == "/api/rules" && method == "GET" -> handleGetRules()
                path == "/api/rules" && method == "POST" -> handleAddRule(body)
                path.startsWith("/api/rules/") && method == "DELETE" -> handleDeleteRule(path)
                path == "/api/interceptor/start" && method == "POST" -> handleInterceptorStart()
                path == "/api/interceptor/stop" && method == "POST" -> handleInterceptorStop()
                else -> """{"error":"not_found","message":"$method $path not found"}"""
            }
            writeResponse(output, 200, "application/json", responseJson)
        } catch (e: Exception) {
            writeResponse(output, 400, "application/json", """{"error":"${e.message}"}""")
        }
    }

    private fun handleGetStatus(): String {
        val running = interceptor.state.value.name
        val upload = runBlocking { repository.getTotalUploadBytes() }
        val download = runBlocking { repository.getTotalDownloadBytes() }
        val count = runBlocking { repository.getPacketCount() }
        return """{"interceptorState":"$running","uploadBytes":$upload,"downloadBytes":$download,"packetCount":$count}"""
    }

    private fun handleGetPackets(request: String): String {
        val params = parseQueryParams(request)
        val filter = PacketFilter(
            limit = params["limit"]?.toIntOrNull() ?: 50,
            offset = params["offset"]?.toIntOrNull() ?: 0,
            hostContains = params["host"],
        )
        val packets = runBlocking { repository.queryPackets(filter) }
        return json.encodeToString(packets)
    }

    private fun handleGetRules(): String {
        val rules = runBlocking { repository.rules.value }
        return json.encodeToString(rules)
    }

    private fun handleAddRule(body: String): String {
        val rule = json.decodeFromString<Rule>(body)
        runBlocking {
            repository.addRule(rule)
            ruleEngine.addRule(rule)
        }
        return """{"success":true}"""
    }

    private fun handleDeleteRule(path: String): String {
        val id = path.removePrefix("/api/rules/").toLongOrNull() ?: return """{"success":false,"error":"invalid id"}"""
        runBlocking {
            repository.deleteRule(id)
            ruleEngine.removeRule(id)
        }
        return """{"success":true}"""
    }

    private fun handleInterceptorStart(): String {
        // VPN 启动需要在手机端授权，远程无法直接启动
        return """{"success":false,"message":"请在手机端启动拦截（需要 VPN 授权）"}"""
    }

    private fun handleInterceptorStop(): String {
        interceptor.stop()
        return """{"success":true,"message":"Interceptor stopped"}"""
    }

    // ======================== WebSocket 处理 ========================

    /**
     * [Compose 教学] 简易 WebSocket 处理
     *
     * 实现了 WebSocket RFC 6455 协议版本 13
     * 支持：文本帧（opcode 0x1）、Ping/Pong（0x9/0xA）、关闭帧（0x8）
     */
    private fun handleWebSocket(client: Socket, output: OutputStream, request: String) {
        try {
            val key = request.lines().firstOrNull { it.startsWith("Sec-WebSocket-Key:", ignoreCase = true) }
                ?.substringAfter(":")?.trim() ?: return

            // WebSocket 握手响应
            val acceptKey = computeWebSocketAccept(key)
            val handshakeResponse = """
                |HTTP/1.1 101 Switching Protocols
                |Upgrade: websocket
                |Connection: Upgrade
                |Sec-WebSocket-Accept: $acceptKey
                |
            """.trimMargin().replace("\n", "\r\n")
            output.write(handshakeResponse.toByteArray(Charsets.UTF_8))
            output.flush()

            val handler = WebSocketHandler(client, output)
            synchronized(wsClients) { wsClients.add(handler) }

            // 开始读取 WebSocket 帧
            val input = client.getInputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break

                val frame = parseWebSocketFrame(buffer, read) ?: break
                when (frame.opcode) {
                    0x8 -> { handler.close(); break }  // Close frame
                    0x9 -> handler.sendPong()           // Ping → Pong
                    0xA -> { /* Pong received */ }
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "WebSocket 断开: ${e.message}")
        } finally {
            synchronized(wsClients) { wsClients.removeAll { it.client === client } }
            try { client.close() } catch (_: Exception) {}
        }
    }

    data class WsFrame(val opcode: Int, val payload: ByteArray, val mask: Boolean)

    private fun parseWebSocketFrame(data: ByteArray, len: Int): WsFrame? {
        if (len < 2) return null
        val opcode = data[0].toInt() and 0x0F
        val masked = (data[1].toInt() and 0x80) != 0
        var payloadLen = data[1].toInt() and 0x7F
        var offset = 2

        if (payloadLen == 126) {
            if (len < 4) return null
            payloadLen = ((data[2].toInt() and 0xFF) shl 8) or (data[3].toInt() and 0xFF)
            offset = 4
        } else if (payloadLen == 127) {
            if (len < 10) return null
            payloadLen = 0 // 简化处理，不支持超长帧
            offset = 10
        }

        val maskKey = if (masked) {
            if (len < offset + 4) return null
            data.copyOfRange(offset, offset + 4).also { offset += 4 }
        } else null

        if (len < offset + payloadLen) return null
        var payload = data.copyOfRange(offset, offset + payloadLen)

        // 解码掩码
        if (masked && maskKey != null) {
            payload = ByteArray(payloadLen) { (payload[it].toInt() xor maskKey[it % 4].toInt()).toByte() }
        }

        return WsFrame(opcode, payload, masked)
    }

    private fun computeWebSocketAccept(key: String): String {
        val magic = "258EAFA5-E914-47DA-95CA-5AB5A0BD85B2"
        val sha1 = java.security.MessageDigest.getInstance("SHA-1")
        sha1.update((key + magic).toByteArray(Charsets.UTF_8))
        return java.util.Base64.getEncoder().encodeToString(sha1.digest())
    }

    // ======================== 静态文件服务 ========================

    private fun serveFile(output: OutputStream, fileName: String, mimeType: String) {
        val content = WebStaticAssets.getAsset(fileName)
        if (content != null) {
            writeResponse(output, 200, mimeType, content)
        } else {
            writeResponse(output, 404, "text/plain", "Not Found")
        }
    }

    // ======================== HTTP 工具方法 ========================

    private fun writeResponse(output: OutputStream, status: Int, mimeType: String, body: String) {
        val statusText = when (status) { 200 -> "OK"; 400 -> "Bad Request"; 404 -> "Not Found"; else -> "Unknown" }
        val bytes = body.toByteArray(Charsets.UTF_8)
        val response = "HTTP/1.1 $status $statusText\r\n" +
                "Content-Type: $mimeType; charset=utf-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS\r\n" +
                "Access-Control-Allow-Headers: Content-Type\r\n" +
                "Connection: close\r\n" +
                "\r\n"
        output.write(response.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun parseBody(request: String): String {
        // 解析 body（简化的 HTTP 请求体提取）
        val parts = request.split("\r\n\r\n")
        return if (parts.size >= 2) parts.drop(1).joinToString("\r\n") else ""
    }

    private fun parseQueryParams(request: String): Map<String, String> {
        val pathLine = request.lines().firstOrNull() ?: return emptyMap()
        val queryStr = pathLine.split(" ").getOrNull(1)?.split("?")?.getOrNull(1) ?: return emptyMap()
        return queryStr.split("&").mapNotNull { part ->
            val kv = part.split("=", limit = 2)
            if (kv.size == 2) URLDecoder.decode(kv[0], "UTF-8") to URLDecoder.decode(kv[1], "UTF-8")
            else null
        }.toMap()
    }

    inner class WebSocketHandler(val client: Socket, private val output: OutputStream) {
        @Synchronized
        fun send(text: String) {
            try {
                val bytes = text.toByteArray(Charsets.UTF_8)
                val frame = ByteArray(2 + bytes.size)
                frame[0] = 0x81.toByte() // FIN + text opcode
                if (bytes.size < 126) {
                    frame[1] = bytes.size.toByte()
                    bytes.copyInto(frame, 2)
                } else {
                    frame[1] = 126.toByte()
                    frame[2] = (bytes.size shr 8).toByte()
                    frame[3] = (bytes.size and 0xFF).toByte()
                    bytes.copyInto(frame, 4)
                }
                output.write(frame)
                output.flush()
            } catch (_: Exception) {}
        }

        fun sendPong() {
            try {
                output.write(byteArrayOf(0x8A.toByte(), 0x00)) // FIN + pong
                output.flush()
            } catch (_: Exception) {}
        }

        fun close() {
            try {
                output.write(byteArrayOf(0x88.toByte(), 0x00)) // FIN + close
                output.flush()
            } catch (_: Exception) {}
        }
    }
}
