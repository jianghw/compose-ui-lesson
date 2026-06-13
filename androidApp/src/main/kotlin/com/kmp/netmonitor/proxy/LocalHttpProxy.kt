package com.kmp.netmonitor.proxy

import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.engine.RuleEngine
import kotlinx.coroutines.*
import java.net.ServerSocket
import java.net.Socket

/**
 * [Compose 教学] Local HTTP Proxy Server
 *
 * 知识点：
 * - ServerSocket: Java TCP server, listens on a port for incoming connections
 *   accept() blocks until a client connects, returns a Socket
 * - CoroutineScope(Dispatchers.IO + SupervisorJob()):
 *   IO dispatcher: thread pool optimized for blocking IO operations
 *   SupervisorJob: child failure does not cancel siblings
 * - scope.launch: launch a new coroutine for each client connection
 *   Each connection runs independently, one failure does not affect others
 * - isActive: check if coroutine is still running
 *   Used to gracefully stop the accept loop
 *
 * Architecture:
 *   VpnService (TUN) -> routes traffic to 127.0.0.1:8080
 *   LocalHttpProxy listens on 8080, accepts connections
 *   Each connection handled by ProxyConnection (parse/match/forward/record)
 */
class LocalHttpProxy(
    private val repository: AndroidCaptureRepository,
    private val ruleEngine: RuleEngine,
    private val port: Int = 8080,
    private val appTracker: ForegroundAppTracker? = null,
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val connectionHandler = ProxyConnection(repository, ruleEngine, appTracker)

    /**
     * Start the proxy server
     *
     * Flow: create ServerSocket -> accept loop -> launch coroutine per connection
     */
    fun start() {
        serverSocket = ServerSocket(port)
        acceptJob = scope.launch {
            while (isActive) {
                try {
                    val client = serverSocket?.accept() ?: break
                    scope.launch {
                        handleClient(client)
                    }
                } catch (_: Exception) {
                    if (isActive) continue else break
                }
            }
        }
    }

    /**
     * Stop the proxy server
     *
     * - Cancel accept loop coroutine
     * - Close server socket (unblocks accept())
     * - Cancel all connection coroutines
     */
    fun stop() {
        acceptJob?.cancel()
        serverSocket?.close()
        scope.cancel()
    }

    /**
     * Handle one client connection
     *
     * - ProxyConnection handles the actual HTTP proxy logic
     * - Always close the client socket when done
     */
    private suspend fun handleClient(client: Socket) {
        try {
            val clientIp = client.inetAddress?.hostAddress ?: "unknown"
            connectionHandler.handle(
                clientInput = client.getInputStream(),
                clientOutput = client.getOutputStream(),
                clientIp = clientIp,
            )
        } catch (_: Exception) {
            // Connection error, silently handle
        } finally {
            try { client.close() } catch (_: Exception) { }
        }
    }
}
