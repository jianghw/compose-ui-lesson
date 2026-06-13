package com.kmp.netmonitor.proxy

import android.util.Log
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * [Compose 教学] TCP 连接中继 — 管理一条 TCP 连接的数据转发
 *
 * 知识点：
 * - TCP 状态机：SYN → ESTABLISHED → FIN/RST → CLOSED
 * - IP/TCP 包头手动构造：计算校验和、序列号管理
 * - 中继模式：app ↔ TUN ↔ 本地代理(:8080) ↔ 互联网
 * - 序列号追踪：客户端和服务器各有自己的序列号空间
 *   中继需要维护两套序列号的映射关系
 *
 * 工作流：
 * 1. 客户端 SYN → 创建中继 → 连接代理 → 回 SYN+ACK
 * 2. 客户端数据(PSH+ACK) → 提取负载 → 写入代理 Socket
 * 3. 代理响应 → 封装为 TCP 包 → 写入 TUN
 * 4. 客户端 FIN → 通知代理关闭 → 回 FIN+ACK
 */
class TcpRelayConnection(
    val clientAddr: Int,        // 客户端 IP (10.0.0.2)
    val clientPort: Int,        // 客户端端口 (随机)
    val serverAddr: Int,        // 目标服务器 IP
    val serverPort: Int,        // 目标服务器端口 (80)
    val proxyHost: String,      // 代理主机 (127.0.0.1)
    val proxyPort: Int,         // 代理端口 (8080)
    initClientSeq: Int,         // 客户端初始序列号 (SYN 中的 seq)
    private val onResponsePacket: (ByteArray) -> Unit,  // 响应包回调
) {
    /** TCP 标志位 */
    companion object {
        const val TAG = "TcpRelayConn"
        const val TCP_SYN = 0x02
        const val TCP_SYN_ACK = 0x12
        const val TCP_ACK = 0x10
        const val TCP_PSH_ACK = 0x18
        const val TCP_FIN_ACK = 0x11
        const val TCP_RST = 0x04
        const val TCP_RST_ACK = 0x14
    }

    private var socket: Socket? = null
    var established = false
        private set

    /** 序列号追踪 */
    var currentClientSeq = initClientSeq
        private set
    var currentClientAck = 0     // 期望收到的下一个服务器字节
        private set
    var currentServerSeq = 0     // 服务器初始序列号（由我们选择）
        private set
    var currentServerAck = initClientSeq + 1  // 期望收到的下一个客户端字节
        private set

    /** 建立连接到代理服务器 */
    fun connectToProxy(): Boolean {
        return try {
            val sock = Socket()
            sock.connect(InetSocketAddress(proxyHost, proxyPort), 5000)
            sock.soTimeout = 30000
            socket = sock
            established = true
            Log.d(TAG, "连接代理成功: :$proxyPort")
            true
        } catch (e: Exception) {
            Log.w(TAG, "连接代理失败: $e")
            false
        }
    }

    /**
     * 发送 CONNECT 握手（HTTPS 隧道需要）
     *
     * 代理协议要求：HTTPS 连接必须先发送 CONNECT 请求建立隧道
     * 格式：
     *   CONNECT host:port HTTP/1.1\r\n
     *   Host: host:port\r\n
     *   \r\n
     *
     * 代理回复：
     *   HTTP/1.1 200 Connection Established\r\n
     *   \r\n
     */
    fun sendConnectHandshake(): Boolean {
        return try {
            val connectReq = "CONNECT ${intToIp(serverAddr)}:$serverPort HTTP/1.1\r\nHost: ${intToIp(serverAddr)}:$serverPort\r\n\r\n"
            socket?.getOutputStream()?.write(connectReq.toByteArray())
            socket?.getOutputStream()?.flush()

            // 读取代理的 200 响应（逐行读取直到空行）
            val input = socket?.getInputStream() ?: return false
            val sb = StringBuilder()
            while (true) {
                val c = input.read()
                if (c < 0) break
                sb.append(c.toChar())
                if (sb.endsWith("\r\n\r\n")) break
            }
            val response = sb.toString()
            val ok = response.contains("200") || response.contains("OK")
            Log.d(TAG, "CONNECT 握手: ${if (ok) "成功" else "失败"} ($response)")
            ok
        } catch (e: Exception) {
            Log.w(TAG, "CONNECT 握手失败: $e")
            false
        }
    }

    /** 获取代理输入流 */
    fun getProxyInputStream(): InputStream? = socket?.getInputStream()

    /** 获取代理输出流 */
    fun getProxyOutputStream(): OutputStream? = socket?.getOutputStream()

    /** 客户端数据到达（从 TUN 读取到 HTTP 请求数据） */
    fun onClientData(data: ByteArray) {
        socket?.getOutputStream()?.write(data)
        socket?.getOutputStream()?.flush()
        currentClientSeq += data.size
    }

    /** 处理从代理读取的响应数据 */
    fun onProxyResponse(data: ByteArray) {
        val response = buildTcpPacket(
            srcIp = serverAddr, dstIp = clientAddr,
            srcPort = serverPort, dstPort = clientPort,
            seqNum = currentServerSeq, ackNum = currentClientSeq,
            flags = TCP_PSH_ACK, payload = data,
        )
        currentServerSeq += data.size
        onResponsePacket(response)
    }

    /**
     * 构建 SYN+ACK 响应包
     * 模拟服务器接受连接
     */
    fun buildSynAck(): ByteArray {
        val serverInitSeq = (1000000..2000000).random()
        currentServerSeq = serverInitSeq
        currentClientAck = currentClientSeq + 1

        return buildTcpPacket(
            srcIp = serverAddr, dstIp = clientAddr,
            srcPort = serverPort, dstPort = clientPort,
            seqNum = currentServerSeq, ackNum = currentClientAck,
            flags = TCP_SYN_ACK,
        )
    }

    /**
     * 构建 FIN+ACK 响应包
     * 模拟服务器关闭连接
     */
    fun buildFinAck(): ByteArray {
        currentServerSeq += 1
        return buildTcpPacket(
            srcIp = serverAddr, dstIp = clientAddr,
            srcPort = serverPort, dstPort = clientPort,
            seqNum = currentServerSeq, ackNum = currentClientSeq,
            flags = TCP_FIN_ACK,
        )
    }

    /**
     * 构建 RST 响应包
     * 连接被拒绝或出错
     */
    fun buildRst(): ByteArray {
        return buildTcpPacket(
            srcIp = serverAddr, dstIp = clientAddr,
            srcPort = serverPort, dstPort = clientPort,
            seqNum = currentServerSeq, ackNum = currentClientSeq,
            flags = TCP_RST,
        )
    }

    /** 关闭连接 */
    fun close() {
        established = false
        try { socket?.close() } catch (_: Exception) {}
    }

    // ============================================================
    // IP/TCP 数据包构造（校验和计算）
    // ============================================================

    /**
     * 构建完整的 IPv4 + TCP 数据包
     *
     * IP Header (20 bytes) + TCP Header (20 bytes) + TCP Payload
     *
     *  0                   1                   2                   3
     *  0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1
     * +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
     * |Ver| IHL |DSCP| ECN |          TotalLength                    |
     * +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
     * |        Identification        |Flags|    FragmentOffset       |
     * +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
     * |  TimeToLive |    Protocol   |        HeaderChecksum          |
     * +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
     * |                       SourceAddress                           |
     * +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
     * |                    DestinationAddress                         |
     * +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
     */
    fun buildTcpPacket(
        srcIp: Int, dstIp: Int,
        srcPort: Int, dstPort: Int,
        seqNum: Int, ackNum: Int,
        flags: Int, payload: ByteArray = ByteArray(0),
    ): ByteArray {
        val ipHeaderLen = 20
        val tcpHeaderLen = 20
        val totalLen = ipHeaderLen + tcpHeaderLen + payload.size

        val packet = ByteArray(totalLen)

        // === IP Header ===
        put(packet, 0, 0x45)                     // V=4, IHL=5
        put(packet, 1, 0)                        // DSCP+ECN
        putShort(packet, 2, totalLen)             // Total Length
        putShort(packet, 4, 0)                    // ID
        putShort(packet, 6, 0x4000)               // Don't Fragment
        put(packet, 8, 64)                        // TTL
        put(packet, 9, 6)                         // TCP
        putShort(packet, 10, 0)                   // Checksum (placeholder)
        putInt(packet, 12, srcIp)
        putInt(packet, 16, dstIp)

        // Compute IP checksum
        val ipSum = internetChecksum(packet, 0, 20)
        putShort(packet, 10, ipSum.toInt())

        // === TCP Header ===
        putShort(packet, 20, srcPort)
        putShort(packet, 22, dstPort)
        putInt(packet, 24, seqNum)
        putInt(packet, 28, ackNum)
        put(packet, 32, 0x50)      // Data Offset = 20 bytes (5 * 4)
        put(packet, 33, flags)
        putShort(packet, 34, 65535) // Window
        putShort(packet, 36, 0)     // Checksum (placeholder, with pseudo-header)
        putShort(packet, 38, 0)     // Urgent Pointer

        // === Payload ===
        if (payload.isNotEmpty()) {
            System.arraycopy(payload, 0, packet, 40, payload.size)
        }

        // TCP Checksum (pseudo-header + TCP segment)
        val tcpLen = tcpHeaderLen + payload.size
        val tcpSum = tcpChecksum(srcIp, dstIp, packet, 20, tcpLen)
        putShort(packet, 36, tcpSum.toInt())

        return packet
    }

    /** TCP 伪头部校验和计算 */
    private fun tcpChecksum(srcIp: Int, dstIp: Int, data: ByteArray, off: Int, len: Int): Int {
        // Pseudo header: src(4) + dst(4) + zero(1) + proto(1) + tcpLen(2)
        val totalLen = 12 + len
        val padded = if (totalLen % 2 == 1) totalLen + 1 else totalLen
        val buf = ByteArray(padded)
        putInt(buf, 0, srcIp)
        putInt(buf, 4, dstIp)
        put(buf, 8, 0)
        put(buf, 9, 6)            // TCP protocol
        putShort(buf, 10, len)
        System.arraycopy(data, off, buf, 12, len)
        if (padded > totalLen) buf[totalLen] = 0
        return internetChecksum(buf, 0, padded)
    }

    /** Internet 16-bit 校验和（返回 0~65535 的无符号值） */
    private fun internetChecksum(data: ByteArray, off: Int, len: Int): Int {
        var sum = 0L
        var i = off
        val end = off + len
        while (i < end - 1) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) sum += (data[i].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return ((sum.inv() and 0xFFFF).toInt())
    }

    private fun put(buf: ByteArray, i: Int, v: Int) { buf[i] = (v and 0xFF).toByte() }
    private fun putShort(buf: ByteArray, i: Int, v: Int) {
        buf[i] = (v shr 8).toByte()
        buf[i + 1] = (v and 0xFF).toByte()
    }
    private fun putInt(buf: ByteArray, i: Int, v: Int) {
        buf[i] = (v shr 24).toByte()
        buf[i + 1] = (v shr 16).toByte()
        buf[i + 2] = (v shr 8).toByte()
        buf[i + 3] = (v and 0xFF).toByte()
    }
}

/** IP 地址字符串 → 32位无符号整数 */
fun ipToInt(ip: String): Int {
    val parts = ip.split(".")
    return parts.fold(0) { acc, s -> (acc shl 8) or (s.toInt() and 0xFF) }
}
