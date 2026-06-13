package com.kmp.netmonitor.proxy

import android.util.Log
import kotlinx.coroutines.*
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * [Compose 教学] TCP 中继引擎 — TUN 数据包处理核心
 *
 * 知识点：
 * - NAT (Network Address Translation)：网络地址转换
 *   TUN 侧虚拟 IP (10.0.0.2:xxxxx) → 代理连接/直连
 * - ConcurrentHashMap：线程安全的哈希表
 *   多条连接可能在不同协程中同时读写
 * - IP/TCP 包头解析：从原始字节流中提取关键字段
 *   TUN 接口以 IP 包为单位读写，不是 TCP 流
 * - SupervisorJob：子协程失败不影响其他协程
 *   某条连接断开不会影响其他连接
 *
 * 工作流程：
 * ┌──────────┐    IP包     ┌──────────────┐   TCP数据   ┌──────────┐
 * │   App    │ ─────────→ │  TcpRelay    │ ──────────→ │  Proxy   │
 * │ 浏览器   │ ←───────── │  (NAT+转发)  │ ←────────── │ (:8080)  │
 * └──────────┘   IP包     └──────────────┘   TCP数据   └──────────┘
 *
 * 数据包处理流：
 *   read(TUN) → parseIpHeader → parseTcpHeader → lookupNat(ConnectionId)
 *     ├── SYN → createRelay → connectToProxy → write(TUN, SYN+ACK)
 *     ├── DATA → extractPayload → write(proxy.socket)
 *     ├── FIN → closeRelay → write(TUN, FIN+ACK)
 *     └── RST → removeRelay
 *
 * 响应处理流：
 *   read(proxy.socket) → wrapInTcpPacket → write(TUN)
 */
class TcpRelay(
    private val proxyHost: String = "127.0.0.1",
    private val proxyPort: Int = 8080,
) {
    companion object {
        const val TAG = "TcpRelay"
        const val PROTO_TCP = 6
    }

    /** NAT 表：ConnectionId → TcpRelayConnection */
    private val connections = ConcurrentHashMap<Long, TcpRelayConnection>()

    /** 协程作用域（由外部启动时绑定到 VPN Service 生命周期） */
    private var scope: CoroutineScope? = null

    /**
     * 连接标识符（用于 NAT 表查找）
     * 五元组：(srcIp, dstIp, srcPort, dstPort, protocol)
     * 注意：TUN 侧看到的是虚拟 IP，所以 srcIp 是固定的 10.0.0.2
     * 不同 app 的不同连接通过 srcPort 区分
     */
    data class ConnectionId(
        val srcIp: Int,
        val dstIp: Int,
        val srcPort: Int,
        val dstPort: Int,
    ) {
        /** 将五元组编码为 Long 作为 Map Key */
        fun toKey(): Long {
            // 使用简单的 XOR 哈希组合
            var h = srcIp.toLong()
            h = h * 31 + dstIp.toLong()
            h = h * 31 + srcPort.toLong()
            h = h * 31 + dstPort.toLong()
            return h
        }
    }

    /** 从 IP 包中快速解析 ConnectionId */
    private fun parseConnectionId(ipPacket: ByteArray, offset: Int, length: Int): ConnectionId? {
        if (length < 40) return null // 20(IP) + 20(TCP)
        val ipHeaderLen = (ipPacket[offset].toInt() and 0x0F) * 4
        if (ipHeaderLen < 20 || length < ipHeaderLen + 20) return null

        val proto = ipPacket[offset + 9].toInt() and 0xFF
        if (proto != PROTO_TCP) return null

        val srcIp = readInt(ipPacket, offset + 12)
        val dstIp = readInt(ipPacket, offset + 16)

        val tcpOff = offset + ipHeaderLen
        val srcPort = readShort(ipPacket, tcpOff)
        val dstPort = readShort(ipPacket, tcpOff + 2)

        return ConnectionId(srcIp, dstIp, srcPort, dstPort)
    }

    /**
     * 处理一个从 TUN 读取的 IP 包
     *
     * @param ipPacket 完整 IP 包
     * @param length 有效数据长度
     * @return true 表示包已被处理（消费），不会进一步传递给 TUN 输出
     *         false 表示透传（不做处理，直接写入 TUN 输出）
     */
    fun handlePacket(
        ipPacket: ByteArray,
        length: Int,
        tunOutput: OutputStream,
    ): Boolean {
        if (length < 20) return false

        val ipHeaderLen = (ipPacket[0].toInt() and 0x0F) * 4
        if (ipHeaderLen < 20 || length < ipHeaderLen + 20) return false

        val proto = ipPacket[9].toInt() and 0xFF
        if (proto != PROTO_TCP) return false

        val connId = parseConnectionId(ipPacket, 0, length) ?: return false
        val tcpFlags = parseTcpFlags(ipPacket, ipHeaderLen)

        return when {
            // ===== SYN (新连接请求) =====
            tcpFlags and TcpRelayConnection.TCP_SYN != 0 &&
            tcpFlags and TcpRelayConnection.TCP_ACK == 0 -> {
                handleSyn(connId, ipPacket, ipHeaderLen, tunOutput)
                true
            }

            // ===== FIN (关闭连接) =====
            tcpFlags and 0x01 != 0 -> { // FIN flag is bit 0
                val relay = connections.remove(connId.toKey())
                relay?.let { r ->
                    try { writeSynAck(tunOutput, r.buildFinAck()) } catch (_: Exception) {}
                    r.close()
                }
                true
            }

            // ===== RST (重置连接) =====
            tcpFlags and 0x04 != 0 -> {
                connections.remove(connId.toKey())?.close()
                true
            }

            // ===== DATA (PSH+ACK) =====
            tcpFlags and 0x18 != 0 -> {
                val relay = connections[connId.toKey()]
                if (relay != null && relay.established) {
                    val tcpHeaderLen = ((ipPacket[ipHeaderLen + 12].toInt() shr 4) and 0x0F) * 4
                    val payloadOffset = ipHeaderLen + tcpHeaderLen
                    val payloadLen = length - payloadOffset
                    if (payloadLen > 0) {
                        val payload = ByteArray(payloadLen)
                        System.arraycopy(ipPacket, payloadOffset, payload, 0, payloadLen)
                        relay.onClientData(payload)
                    }
                }
                true
            }

            // ===== ACK only (确认包) =====
            tcpFlags == 0x10 -> {
                // ACK-only 包，通常不包含数据，忽略
                true
            }

            else -> false
        }
    }

    /**
     * 处理 SYN 包：创建中继连接，连接代理，回复 SYN+ACK
     *
     * 只有 HTTP (80) 和 HTTPS (443) 的流量才重定向到代理
     * 其他端口的流量透传（直接写入 TUN 输出）
     */
    private fun handleSyn(
        connId: ConnectionId,
        ipPacket: ByteArray,
        ipHeaderLen: Int,
        tunOutput: OutputStream,
    ) {
        val clientSeq = readInt(ipPacket, ipHeaderLen + 4)
        val isHttp = connId.dstPort == 80 || connId.dstPort == 8080
        val isHttps = connId.dstPort == 443

        Log.d(TAG, "SYN: ${intToIp(connId.srcIp)}:${connId.srcPort} → " +
                "${intToIp(connId.dstIp)}:${connId.dstPort} " +
                "[${if (isHttp) "HTTP" else if (isHttps) "HTTPS" else "其他:$isHttp/$isHttps"}]")

        if (!isHttp && !isHttps) {
            // 非 HTTP/HTTPS 流量透传
            return
        }

        // 创建中继连接
        val relay = TcpRelayConnection(
            clientAddr = connId.srcIp,
            clientPort = connId.srcPort,
            serverAddr = connId.dstIp,
            serverPort = connId.dstPort,
            proxyHost = proxyHost,
            proxyPort = proxyPort,
            initClientSeq = clientSeq,
            onResponsePacket = { response ->
                try { tunOutput.write(response) } catch (e: Exception) {
                    Log.w(TAG, "写入TUN失败: $e")
                }
            },
        )

        val connected = relay.connectToProxy()

        if (connected) {
            connections[connId.toKey()] = relay

            // HTTPS 需要先发 CONNECT 握手建立隧道
            if (isHttps) {
                val handshakeOk = relay.sendConnectHandshake()
                if (!handshakeOk) {
                    Log.w(TAG, "HTTPS CONNECT 握手失败")
                    relay.close()
                    return
                }
            }

            writeSynAck(tunOutput, relay.buildSynAck())
            startProxyReader(relay)
            Log.d(TAG, "中继已建立: ${intToIp(connId.dstIp)}:${connId.dstPort}")
        } else {
            writeSynAck(tunOutput, relay.buildRst())
            Log.w(TAG, "中继建立失败: ${intToIp(connId.dstIp)}:${connId.dstPort}")
        }
    }

    /**
     * 启动代理响应的后台读取协程
     *
     * 每个中继连接有一个独立的协程，循环读取代理的响应数据
     * 读取到的数据通过 onResponsePacket 回调封装为 TCP 包写入 TUN
     */
    private fun startProxyReader(relay: TcpRelayConnection) {
        val currentScope = scope ?: return
        currentScope.launch(Dispatchers.IO) {
            val input = relay.getProxyInputStream() ?: return@launch
            val buf = ByteArray(65535)
            try {
                while (isActive && relay.established) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    relay.onProxyResponse(buf.copyOf(n))
                }
            } catch (_: Exception) {
                // 连接关闭
            } finally {
                // 代理断开 → 通知客户端
                relay.close()
            }
        }
    }

    /** 解析 TCP 标志位 */
    private fun parseTcpFlags(ipPacket: ByteArray, ipHeaderLen: Int): Int {
        return ipPacket[ipHeaderLen + 13].toInt() and 0xFF
    }

    /**
     * 安全写入 TUN 输出（处理写入异常）
     * SYN+ACK 必须加小延迟让客户端准备接收
     */
    private fun writeSynAck(output: OutputStream, packet: ByteArray) {
        try { output.write(packet); output.flush() } catch (_: Exception) {}
    }

    /** 启动时绑定 CoroutineScope（由 VPN Service 传入） */
    fun bindScope(scope: CoroutineScope) {
        this.scope = scope
    }

    /** 停止时关闭所有连接 */
    fun stopAll() {
        connections.values.forEach { it.close() }
        connections.clear()
        scope = null
    }

    // ======== 字节读取工具 ========

    private fun readInt(buf: ByteArray, off: Int): Int {
        return ((buf[off].toInt() and 0xFF) shl 24) or
               ((buf[off + 1].toInt() and 0xFF) shl 16) or
               ((buf[off + 2].toInt() and 0xFF) shl 8) or
               (buf[off + 3].toInt() and 0xFF)
    }

    private fun readShort(buf: ByteArray, off: Int): Int {
        return ((buf[off].toInt() and 0xFF) shl 8) or (buf[off + 1].toInt() and 0xFF)
    }
}

/** 32位整数 → IP 地址字符串 */
fun intToIp(addr: Int): String {
    return "${(addr shr 24) and 0xFF}.${(addr shr 16) and 0xFF}.${(addr shr 8) and 0xFF}.${addr and 0xFF}"
}
