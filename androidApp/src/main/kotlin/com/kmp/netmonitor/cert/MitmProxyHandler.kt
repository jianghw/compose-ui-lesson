package com.kmp.netmonitor.cert

import android.util.Log
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * [Compose 教学] MITM 代理处理器 — HTTPS 流量解密
 *
 * MITM 核心流程：
 * 1. 客户端 CONNECT host:443
 * 2. 代理用 CA 签发 host 的 SSL 证书
 * 3. 代理与客户端建立 SSL 连接（伪装为服务器）
 * 4. 客户端发明文 HTTP 请求 → 代理记录并转发
 * 5. 服务器响应 → 代理记录并返回给客户端
 *
 * SSL 模式说明：
 * - useClientMode=false：套接字作为 SSL 服务器
 * - startHandshake()：执行 SSL 握手
 */
class MitmProxyHandler(
    private val repository: AndroidCaptureRepository,
    private val certManager: CertificateManager,
) {
    companion object {
        const val TAG = "MITM"
    }

    /**
     * MITM 解密 HTTPS 连接
     *
     * @param hostname 目标主机
     * @param port 目标端口（443）
     * @param clientSock 客户端 TCP 套接字
     */
    suspend fun handleConnect(
        hostname: String,
        port: Int,
        clientSock: Socket,
    ) = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            // 1. 为目标主机颁发 SSL 证书
            val sslContext = certManager.createServerContext(hostname)
                ?: throw Exception("SSL 上下文创建失败")

            // 2. 回复 200 表示连接已建立
            val clientOutput = clientSock.getOutputStream()
            clientOutput.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
            clientOutput.flush()

            // 3. 将 TCP 套接字包装为 SSL（服务器模式）
            val sslFactory = sslContext.socketFactory as SSLSocketFactory
            val sslSocket = sslFactory.createSocket(
                clientSock, hostname, port, true
            ) as SSLSocket
            sslSocket.useClientMode = false   // 作为 SSL 服务器
            sslSocket.startHandshake()        // SSL 握手

            val sslInput = sslSocket.getInputStream()
            val sslOutput = sslSocket.getOutputStream()

            // 4. 与目标服务器建立 SSL 连接（客户端模式）
            val serverSock = Socket()
            serverSock.connect(InetSocketAddress(hostname, port), 10000)
            val serverSsl = sslFactory.createSocket(
                serverSock, hostname, port, true
            ) as SSLSocket
            serverSsl.useClientMode = true    // 作为 SSL 客户端
            serverSsl.startHandshake()

            val serverInput = serverSsl.getInputStream()
            val serverOutput = serverSsl.getOutputStream()

            // 5. 读取客户端明文 HTTP 请求
            val requestBytes = readUntilDoubleCrLf(sslInput)
            Log.d(TAG, "MITM 请求: ${requestBytes.decodeToString().lines().firstOrNull()}")

            // 6. 转发请求到服务器
            serverOutput.write(requestBytes)
            serverOutput.flush()

            // 7. 读取服务器响应
            val responseBytes = readUntilDoubleCrLf(serverInput)

            // 8. 转发响应回客户端
            sslOutput.write(responseBytes)
            sslOutput.flush()

            // 9. 记录到仓库
            val latency = System.currentTimeMillis() - startTime
            val request = parseRequest(requestBytes, hostname, port)
            val response = parseResponse(responseBytes)
            repository.addPacket(CapturedPacket(
                id = 0, appId = "MITM", appName = "MITM",
                timestamp = startTime, request = request,
                response = response, latencyMs = latency,
            ))
            Log.d(TAG, "MITM OK: $hostname ${response?.statusCode}")

            sslSocket.close()
            serverSsl.close()
        } catch (e: Exception) {
            Log.w(TAG, "MITM 失败 $hostname: ${e.message}")
            // 失败时回退到普通 CONNECT 隧道
            fallbackConnect(clientSock, hostname, port)
        }
    }

    /** 读取 HTTP 头（直到 \r\n\r\n） */
    private fun readUntilDoubleCrLf(input: InputStream): ByteArray {
        val data = mutableListOf<Byte>()
        while (true) {
            val b = input.read()
            if (b < 0) break
            data.add(b.toByte())
            if (data.size >= 4) {
                val tail = data.takeLast(4)
                if (tail[0] == '\r'.code.toByte() && tail[1] == '\n'.code.toByte() &&
                    tail[2] == '\r'.code.toByte() && tail[3] == '\n'.code.toByte()) break
            }
        }
        return data.toByteArray()
    }

    /** 解析 HTTP 请求 */
    private fun parseRequest(data: ByteArray, host: String, port: Int): CapturedRequest {
        val text = data.decodeToString()
        val lines = text.split("\r\n")
        val first = lines.firstOrNull()?.split(" ", limit = 3)
        val method = first?.getOrNull(0) ?: "GET"
        val path = first?.getOrNull(1) ?: "/"
        val headers = lines.drop(1).takeWhile { it.contains(':') }.associate {
            val i = it.indexOf(':'); if (i > 0) it.substring(0, i).trim() to it.substring(i+1).trim() else "" to ""
        }.filterKeys { it.isNotEmpty() }
        return CapturedRequest(
            method = HttpMethod.fromString(method),
            scheme = "https", host = host, port = port,
            path = path, fullPath = "https://$host$path",
            headers = headers, contentType = headers["Content-Type"],
            bodySize = data.size.toLong(),
        )
    }

    /** 解析 HTTP 响应 */
    private fun parseResponse(data: ByteArray): CapturedResponse? {
        val text = data.decodeToString()
        val lines = text.split("\r\n")
        val first = lines.firstOrNull()?.split(" ", limit = 3) ?: return null
        val code = first.getOrNull(1)?.toIntOrNull() ?: return null
        val headers = lines.drop(1).takeWhile { it.contains(':') }.associate {
            val i = it.indexOf(':'); if (i > 0) it.substring(0, i).trim() to it.substring(i+1).trim() else "" to ""
        }.filterKeys { it.isNotEmpty() }
        return CapturedResponse(
            statusCode = code, statusMessage = first.getOrElse(2) { "" },
            headers = headers, contentType = headers["Content-Type"],
            bodySize = data.size.toLong(),
        )
    }

    /** CONNECT 失败回退：普通隧道 */
    private suspend fun fallbackConnect(
        clientSock: Socket, hostname: String, port: Int,
    ) = withContext(Dispatchers.IO) {
        try {
            val remote = Socket()
            remote.connect(InetSocketAddress(hostname, port), 10000)
            val out = clientSock.getOutputStream()
            out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
            out.flush()
            val t1 = Thread {
                try {
                    val buf = ByteArray(8192); var n: Int
                    while (clientSock.getInputStream().read(buf).also { n = it } != -1)
                        remote.getOutputStream().write(buf, 0, n)
                } catch (_: Exception) {} finally { try { remote.close() } catch (_: Exception) {} }
            }
            val t2 = Thread {
                try {
                    val buf = ByteArray(8192); var n: Int
                    while (remote.getInputStream().read(buf).also { n = it } != -1)
                        out.write(buf, 0, n)
                } catch (_: Exception) {} finally { try { clientSock.close() } catch (_: Exception) {} }
            }
            t1.start(); t2.start(); t1.join(); t2.join()
        } catch (_: Exception) {}
    }
}
