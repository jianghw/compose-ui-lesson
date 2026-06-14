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
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket

/**
 * [Compose 教学] Android 端 TCP 控制服务端
 *
 * 知识点：
 * - ServerSocket：Java TCP 服务端，监听端口接收客户端连接
 * - 协程架构：主协程+子协程树，统一管理生命周期
 * - 连接管理：维护所有已连接客户端，支持广播消息
 *
 * 通信流程：
 * 1. 桌面端连接 → 发送 Hello 握手
 * 2. Android 回复 HelloAck 确认
 * 3. 实时推送捕获的数据包
 * 4. 桌面端下发控制指令（启停拦截/规则 CRUD 等）
 *
 * 连接方式：
 * - Wi-Fi：桌面端输入手机 IP:9527
 * - USB：adb forward tcp:9527 tcp:9527，桌面端连接 127.0.0.1:9527
 */
class ControlServer(
    private val repository: CaptureRepository,
    private val ruleEngine: RuleEngine,
    private val mockEngine: MockEngine,
    private val interceptor: Interceptor,
    private val port: Int = 9527,
) {
    companion object {
        private const val TAG = "ControlServer"
    }

    private var serverSocket: ServerSocket? = null
    private val connections = mutableListOf<ClientHandler>()
    private var serverJob: Job? = null
    private var scope: CoroutineScope? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _connectedClients = MutableStateFlow(0)
    val connectedClients: StateFlow<Int> = _connectedClients.asStateFlow()

    /**
     * 启动 TCP 服务端，在 IO 线程池中接受客户端连接
     */
    fun start() {
        if (_isRunning.value) return
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        serverJob = scope?.launch {
            try {
                serverSocket = ServerSocket(port)
                serverSocket?.soTimeout = 0 // 无限等待
                _isRunning.value = true
                Log.d(TAG, "ControlServer 启动在端口 $port")

                // 监听仓库新数据，广播给桌面端
                val packetRelayJob = launch { relayRepositoryPackets() }
                // 监听拦截器状态变化，广播给桌面端
                val stateRelayJob = launch { relayInterceptorState() }

                // 接受连接循环
                while (isActive) {
                    try {
                        val clientSocket = serverSocket?.accept() ?: break
                        Log.d(TAG, "新客户端连接: ${clientSocket.inetAddress.hostAddress}")

                        val handler = ClientHandler(clientSocket)
                        synchronized(connections) {
                            connections.add(handler)
                            _connectedClients.value = connections.size
                        }
                        // 启动客户端消息处理
                        launch { handler.handle() }
                    } catch (e: Exception) {
                        if (isActive) Log.e(TAG, "接受连接异常", e)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "ControlServer 异常", e)
            } finally {
                _isRunning.value = false
                cleanup()
            }
        }
    }

    /**
     * 停止服务端，关闭所有连接
     */
    fun stop() {
        serverJob?.cancel()
        scope?.cancel()
        cleanup()
        _isRunning.value = false
    }

    /**
     * 广播数据包给所有已连接的桌面端
     */
    fun broadcastPacket(packet: CapturedPacket) {
        val message = ControlMessage.PacketCaptured(packet)
        broadcastMessage(message)
    }

    /**
     * 广播拦截器状态
     */
    fun broadcastInterceptorState(state: String) {
        broadcastMessage(ControlMessage.InterceptorStateChanged(state))
    }

    /**
     * 广播流量统计
     */
    fun broadcastTrafficStats(upload: Long, download: Long, count: Long) {
        broadcastMessage(ControlMessage.TrafficStatsUpdate(upload, download, count))
    }

    // --- 内部实现 ---

    /**
     * 监听仓库新数据，实时推送给所有连接的桌面端
     *
     * 替换了 relayInterceptorPackets() — 因为拦截器流可能为空
     * 改为直接监听 CaptureRepository.recentPackets，数据更可靠
     */
    private suspend fun relayRepositoryPackets() {
        var lastCount = 0
        repository.recentPackets.collect { packets ->
            val newCount = packets.size
            if (newCount > lastCount) {
                // 只广播新增的数据包
                for (i in lastCount until newCount) {
                    broadcastPacket(packets[i])
                }
                lastCount = newCount
            }
        }
    }

    /**
     * 监听拦截器状态变化，实时推送给所有连接的桌面端
     */
    private suspend fun relayInterceptorState() {
        interceptor.state.collect { state ->
            broadcastInterceptorState(state.name)
        }
    }

    /**
     * 向所有连接的客户端广播消息
     */
    private fun broadcastMessage(message: ControlMessage) {
        val bytes = ProtocolCodec.encode(message)
        synchronized(connections) {
            val iterator = connections.iterator()
            while (iterator.hasNext()) {
                val handler = iterator.next()
                if (!handler.sendBytes(bytes)) {
                    handler.close()
                    iterator.remove()
                }
            }
            _connectedClients.value = connections.size
        }
    }

    private fun cleanup() {
        synchronized(connections) {
            connections.forEach { it.close() }
            connections.clear()
            _connectedClients.value = 0
        }
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverSocket = null
    }

    /**
     * [Compose 教学] 客户端连接处理器
     *
     * 每个连接的桌面端对应一个 ClientHandler
     * 读取客户端发来的控制指令并处理
     */
    private inner class ClientHandler(private val socket: Socket) {
        private val inputStream: InputStream = socket.getInputStream()
        private val outputStream: OutputStream = socket.getOutputStream()
        private var closed = false

        /**
         * 处理客户端消息循环
         */
        suspend fun handle() {
            val buffer = ByteArray(4096)
            var pending = ByteArray(0)

            try {
                while (!closed) {
                    val bytesRead = inputStream.read(buffer)
                    if (bytesRead == -1) break

                    pending = pending + buffer.copyOf(bytesRead)

                    // 解析完整消息
                    while (pending.size >= 4) {
                        val msgLen = ProtocolCodec.readLengthHeader(pending, 0)
                        val totalLen = 4 + msgLen
                        if (pending.size < totalLen) break

                        val msgBytes = pending.copyOfRange(0, totalLen)
                        pending = pending.copyOfRange(totalLen, pending.size)

                        try {
                            val message = ProtocolCodec.decode(msgBytes)
                            handleCommand(message)
                        } catch (e: Exception) {
                            Log.w(TAG, "消息解析失败", e)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "客户端断开: ${e.message}")
            } finally {
                close()
                synchronized(connections) {
                    connections.remove(this)
                    _connectedClients.value = connections.size
                }
            }
        }

        /**
         * 处理客户端发来的控制指令
         */
        private suspend fun handleCommand(message: ControlMessage) {
            when (message) {
                is ControlMessage.Hello -> {
                    sendMessage(ControlMessage.CommonResponse(
                        success = true,
                        message = "Connected to NetMonitor Android",
                    ))
                    Log.d(TAG, "客户端握手: ${message.deviceName} v${message.version}")
                }

                is ControlMessage.SetInterceptor -> {
                    if (message.running) {
                        // VPN 启动需要在手机端点击授权，远程无法直接启动
                        // 用户需要在手机应用内点击「启动拦截」并授权 VPN 权限
                        sendMessage(ControlMessage.CommonResponse(
                            success = false,
                            message = "请在手机端启动拦截（需要 VPN 授权）",
                        ))
                    } else {
                        interceptor.stop()
                        sendMessage(ControlMessage.CommonResponse(
                            success = true, message = "Interceptor stopped"
                        ))
                    }
                }

                is ControlMessage.AddRule -> {
                    repository.addRule(message.rule)
                    ruleEngine.addRule(message.rule)
                    sendMessage(ControlMessage.CommonResponse(
                        success = true, message = "Rule added"
                    ))
                }

                is ControlMessage.UpdateRule -> {
                    repository.updateRule(message.rule)
                    ruleEngine.updateRule(message.rule)
                    sendMessage(ControlMessage.CommonResponse(
                        success = true, message = "Rule updated"
                    ))
                }

                is ControlMessage.DeleteRule -> {
                    repository.deleteRule(message.ruleId)
                    ruleEngine.removeRule(message.ruleId)
                    sendMessage(ControlMessage.CommonResponse(
                        success = true, message = "Rule deleted"
                    ))
                }

                is ControlMessage.QueryPackets -> {
                    val filter = PacketFilter(limit = message.limit, offset = message.offset)
                    val packets = repository.queryPackets(filter)
                    sendMessage(ControlMessage.PacketsResponse(
                        packets = packets,
                        hasMore = packets.size >= message.limit,
                    ))
                }

                is ControlMessage.Disconnect -> {
                    close()
                }

                else -> {
                    sendMessage(ControlMessage.CommonResponse(
                        success = false,
                        message = "Unknown command: ${message::class.simpleName}",
                    ))
                }
            }
        }

        fun sendBytes(bytes: ByteArray): Boolean {
            return try {
                outputStream.write(bytes)
                outputStream.flush()
                true
            } catch (e: Exception) {
                false
            }
        }

        private fun sendMessage(message: ControlMessage) {
            sendBytes(ProtocolCodec.encode(message))
        }

        fun close() {
            if (closed) return
            closed = true
            try { socket.close() } catch (_: Exception) {}
        }
    }
}
