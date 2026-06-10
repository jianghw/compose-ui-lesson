package com.kmp.netmonitor.service

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.engine.RuleEngine
import com.kmp.netmonitor.proxy.LocalHttpProxy
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [Compose 教学] Android VPN Service - Network Interception Core
 *
 * 知识点：
 * - VpnService: Android base class for VPN, allows intercepting network traffic
 *   The ONLY way to monitor network on non-rooted phones
 * - ParcelFileDescriptor: VPN virtual network interface file descriptor
 *   Read from it (intercept) and write to it (forward/modify) IP packets
 * - CoroutineScope(Dispatchers.IO): coroutine scope on IO thread pool
 *   VPN read/write are blocking IO, must not run on main thread
 * - SupervisorJob: child coroutine failure does not cancel siblings
 *   One connection error should not affect others
 *
 * VPN Interception Flow:
 * 1. User clicks "Start Intercept" -> VpnService.prepare() requests authorization
 * 2. After authorization, establish VPN connection -> system routes all TCP traffic to VPN interface
 * 3. VPN reads IP packets -> parse -> forward to local proxy
 * 4. Local proxy processes request (match rules/execute action) -> writes back response
 *
 * MVP Simplification:
 * - Only supports HTTP traffic (plaintext), HTTPS only records domain and traffic
 * - Local proxy is simplified, full implementation needs TcpHandler state machine
 * - VPN TUN loop just passes through packets, routing relies on Android VPN route table
 */
class NetMonitorVpnService : VpnService() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var vpnInterface: ParcelFileDescriptor? = null
    private var proxyJob: Job? = null

    private val _state = MutableStateFlow(InterceptorState.IDLE)
    val state = _state.asStateFlow()

    private var proxy: LocalHttpProxy? = null

    companion object {
        const val ACTION_START = "com.kmp.netmonitor.action.START"
        const val ACTION_STOP = "com.kmp.netmonitor.action.STOP"
        const val VPN_ADDRESS = "10.0.0.2"
        const val VPN_ROUTE = "0.0.0.0"
        const val VPN_DNS = "8.8.8.8"
        const val LOCAL_PROXY_PORT = 8080
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startVpn()
            ACTION_STOP -> stopVpn()
        }
        return START_STICKY
    }

    /**
     * Establish VPN connection
     *
     * 知识点：
     * - VpnService.Builder(): build VPN connection configuration
     * - addAddress: VPN interface IP address
     * - addRoute: route rule, 0.0.0.0 means all traffic
     * - addDnsServer: DNS server address
     * - addDisallowedApplication: exclude self to avoid infinite loop
     *   Without this, VPN traffic would be intercepted by VPN again
     * - establish(): establish connection, returns file descriptor
     */
    private fun startVpn() {
        if (_state.value == InterceptorState.RUNNING) return

        _state.value = InterceptorState.STARTING

        try {
            // Get dependencies from Application
            val app = applicationContext as? com.kmp.netmonitor.NetMonitorApp
            val repo = (app?.repository as? AndroidCaptureRepository) ?: AndroidCaptureRepository()
            val engine = app?.ruleEngine ?: RuleEngine()

            // Start local HTTP proxy server FIRST
            proxy = LocalHttpProxy(repo, engine, LOCAL_PROXY_PORT)
            proxy?.start()

            // Establish VPN connection
            vpnInterface = Builder()
                .addAddress(VPN_ADDRESS, 24)
                .addRoute(VPN_ROUTE, 0)
                .addDnsServer(VPN_DNS)
                .addDisallowedApplication(packageName)
                .setSession("NetMonitor VPN")
                .setBlocking(true)
                .establish()

            if (vpnInterface == null) {
                _state.value = InterceptorState.ERROR
                proxy?.stop()
                proxy = null
                return
            }

            _state.value = InterceptorState.RUNNING

            // Show foreground notification (required by Android for VPN services)
            VpnNotificationHelper.showForegroundNotification(this)

            // Start TUN read/write loop
            startTunLoop()

        } catch (e: Exception) {
            _state.value = InterceptorState.ERROR
        }
    }

    /**
     * Start TUN interface read/write loop
     *
     * MVP: Read packets from TUN, write them back (pass-through)
     * The real traffic routing happens via Android's VPN route table:
     * - All TCP connections go through VPN interface
     * - System routes them to our local proxy (127.0.0.1:8080)
     * - Proxy handles HTTP parsing, rule matching, forwarding
     * - We just pass through the TUN packets here
     *
     * Full implementation would need:
     * - IP packet parsing (IPv4 header: version, IHL, total length, protocol)
     * - TCP state machine (SYN, SYN+ACK, ACK, data, FIN)
     * - NAT table (map client:port -> remote:port)
     * - Packet reassembly and forwarding
     */
    private fun startTunLoop() {
        proxyJob = scope.launch {
            val fd = vpnInterface?.fileDescriptor ?: return@launch
            val inputStream = java.io.FileInputStream(fd)
            val outputStream = java.io.FileOutputStream(fd)
            val buffer = ByteArray(32767)

            try {
                while (isActive && _state.value == InterceptorState.RUNNING) {
                    val length = inputStream.read(buffer)
                    if (length > 0) {
                        // MVP: Simple pass-through
                        // In production, parse IP/TCP headers and manage NAT
                        outputStream.write(buffer, 0, length)
                    }
                }
            } catch (_: Exception) {
                if (_state.value == InterceptorState.RUNNING) {
                    _state.value = InterceptorState.ERROR
                }
            }
        }
    }

    private fun stopVpn() {
        _state.value = InterceptorState.STOPPING
        proxyJob?.cancel()
        proxy?.stop()
        proxy = null
        vpnInterface?.close()
        vpnInterface = null
        _state.value = InterceptorState.IDLE
        VpnNotificationHelper.cancelNotification(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        proxy?.stop()
        vpnInterface?.close()
        vpnInterface = null
    }

    override fun onRevoke() {
        // VPN permission revoked by system (user disabled VPN in settings)
        stopVpn()
    }
}
