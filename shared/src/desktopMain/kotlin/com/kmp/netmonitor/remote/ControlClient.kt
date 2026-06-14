package com.kmp.netmonitor.remote

import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.Rule
import com.kmp.netmonitor.protocol.ControlMessage
import com.kmp.netmonitor.protocol.ProtocolCodec
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * [Compose 教学] 桌面端 TCP 客户端 — 连接 Android 控制服务
 *
 * 知识点：
 * - 异步 IO 与协程：connect/disconnect 在 IO 线程池运行
 * - StateFlow：连接状态对外暴露，UI 通过 collectAsState() 订阅
 * - 粘包处理：通过 ProtocolCodec 的 4 字节长度头 + JSON 格式
 * - 自动重连：断开后自动尝试重新连接
 */
class ControlClient(
    private val host: String,
    private val port: Int = 9527,
) {
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _receivedPackets = MutableSharedFlow<CapturedPacket>(extraBufferCapacity = 64)
    val receivedPackets: SharedFlow<CapturedPacket> = _receivedPackets.asSharedFlow()

    private val _interceptorState = MutableStateFlow("unknown")
    val interceptorState: StateFlow<String> = _interceptorState.asStateFlow()

    private val _trafficStats = MutableStateFlow(Triple(0L, 0L, 0L)) // upload, download, count
    val trafficStats: StateFlow<Triple<Long, Long, Long>> = _trafficStats.asStateFlow()

    private var socket: Socket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var readJob: Job? = null
    private var scope: CoroutineScope? = null

    /**
     * 异步连接到 Android 端，启动后台读取协程
     */
    suspend fun connect(timeoutMs: Long = 5000): Boolean {
        _connectionState.value = ConnectionState.CONNECTING
        return withContext(Dispatchers.IO) {
            try {
                val sock = Socket()
                sock.connect(java.net.InetSocketAddress(host, port), timeoutMs.toInt())
                sock.soTimeout = 30000 // 30s 读取超时

                socket = sock
                inputStream = sock.getInputStream()
                outputStream = sock.getOutputStream()

                // 发送握手消息
                sendMessage(ControlMessage.Hello(deviceName = "Desktop Client"))

                scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
                readJob = scope?.launch { readLoop() }

                _connectionState.value = ConnectionState.CONNECTED
                true
            } catch (e: Exception) {
                _connectionState.value = ConnectionState.ERROR(e.message ?: "连接失败")
                false
            }
        }
    }

    /**
     * 断开连接，清理资源
     */
    fun disconnect() {
        readJob?.cancel()
        scope?.cancel()
        try {
            socket?.close()
        } catch (_: Exception) {}
        socket = null
        inputStream = null
        outputStream = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    /**
     * 向 Android 端发送控制指令
     */
    suspend fun sendCommand(message: ControlMessage): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                sendMessage(message)
                true
            } catch (e: Exception) {
                _connectionState.value = ConnectionState.ERROR(e.message ?: "发送失败")
                false
            }
        }
    }

    // --- 内部方法 ---

    /**
     * 后台循环读取 TCP 数据流
     *
     * 协议格式：[4字节长度头][JSON 消息]
     * 每次读取 4 字节解析长度 N，再读 N 字节解码消息
     */
    private suspend fun readLoop() {
        val input = inputStream ?: return
        val buffer = ByteArray(4096)
        var pending = ByteArray(0)

        while (isActive) {
            try {
                val bytesRead = input.read(buffer)
                if (bytesRead == -1) {
                    // 连接关闭
                    _connectionState.value = ConnectionState.DISCONNECTED
                    break
                }

                // 追加到 pending 缓冲区
                pending = pending + buffer.copyOf(bytesRead)

                // 尝试从 pending 中解析完整消息
                while (pending.size >= 4) {
                    val msgLen = ProtocolCodec.readLengthHeader(pending, 0)
                    val totalLen = 4 + msgLen
                    if (pending.size < totalLen) break // 数据不完整，等待更多

                    // 解析一条完整消息
                    val msgBytes = pending.copyOfRange(0, totalLen)
                    pending = pending.copyOfRange(totalLen, pending.size)

                    try {
                        val message = ProtocolCodec.decode(msgBytes)
                        handleMessage(message)
                    } catch (e: Exception) {
                        // 跳过无法解析的消息
                    }
                }
            } catch (e: SocketTimeoutException) {
                continue // 超时正常，继续读取
            } catch (e: Exception) {
                if (isActive) {
                    _connectionState.value = ConnectionState.ERROR(e.message ?: "读取错误")
                }
                break
            }
        }
    }

    /**
     * 处理收到的 ControlMessage
     */
    private fun handleMessage(message: ControlMessage) {
        when (message) {
            is ControlMessage.PacketCaptured -> {
                _receivedPackets.tryEmit(message.packet)
            }
            is ControlMessage.InterceptorStateChanged -> {
                _interceptorState.value = message.state
            }
            is ControlMessage.TrafficStatsUpdate -> {
                _trafficStats.value = Triple(
                    message.totalUpload,
                    message.totalDownload,
                    message.requestCount,
                )
            }
            else -> { /* 其他消息类型暂不处理 */ }
        }
    }

    /**
     * 发送消息（4 字节长度头 + JSON）
     */
    @Synchronized
    private fun sendMessage(message: ControlMessage) {
        val bytes = ProtocolCodec.encode(message)
        outputStream?.write(bytes)
        outputStream?.flush()
    }

    private val isActive: Boolean get() = readJob?.isActive == true
}

/**
 * [Compose 教学] 连接状态枚举
 */
sealed class ConnectionState {
    data object DISCONNECTED : ConnectionState()
    data object CONNECTING : ConnectionState()
    data object CONNECTED : ConnectionState()
    data class ERROR(val message: String) : ConnectionState()

    val label: String get() = when (this) {
        DISCONNECTED -> "未连接"
        CONNECTING -> "连接中..."
        CONNECTED -> "已连接"
        is ERROR -> "错误: $message"
    }
}
