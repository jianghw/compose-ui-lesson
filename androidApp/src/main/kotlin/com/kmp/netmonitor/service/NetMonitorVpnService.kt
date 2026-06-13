package com.kmp.netmonitor.service

import android.content.Intent
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.engine.RuleEngine
import com.kmp.netmonitor.proxy.ForegroundAppTracker
import com.kmp.netmonitor.proxy.LocalHttpProxy
import com.kmp.netmonitor.proxy.TcpRelay
import com.kmp.netmonitor.ui.VpnStateHolder
import com.kmp.netmonitor.VpnInterceptorHolder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * [Compose 教学] Android VPN Service - Network Interception Core
 *
 * 知识点：
 * - VpnService: Android VPN 基础类，允许拦截网络流量
 *   非 Root 手机上唯一能监控所有应用网络的方式
 * - ParcelFileDescriptor: VPN 虚拟网卡文件描述符
 *   读 = 拦截出站包，写 = 注入响应包
 * - CoroutineScope(Dispatchers.IO): IO 线程池上的协程作用域
 *   VPN 读写是阻塞 IO，不能在主线程执行
 * - SupervisorJob: 子协程失败不取消兄弟协程
 *   一条连接出错不影响其他连接
 *
 * 两种拦截策略（并行使用）：
 * 1. setHttpProxy: Android 系统级 HTTP 代理（方案 B，快速生效）
 *    系统自动将 HTTP 流量路由到本地代理 :8080
 *    不支持所有 App（部分 App 不遵守系统代理）
 *
 * 2. TcpRelay: TUN 数据包级别 TCP 中继（方案 A，全面拦截）
 *    解析 IP/TCP 头，提取 TCP 数据流
 *    HTTP(80) → 本地代理 :8080
 *    其他端口 → 透传
 *
 * VPN 拦截流程：
 * 1. 用户点击"启动拦截" → VpnService.prepare() 请求授权
 * 2. 授权后建立 VPN 连接 → 系统路由所有流量到 VPN 接口
 * 3. TUN 读取 IP 包 → TcpRelay 解析/中继
 * 4. 本地代理处理请求（规则匹配/执行动作）
 * 5. 回复封装为 TCP 包写回 TUN
 */
class NetMonitorVpnService : VpnService() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var vpnInterface: ParcelFileDescriptor? = null
    private var tunReadLoop: Job? = null

    private val _state = MutableStateFlow(InterceptorState.IDLE)
    val state = _state.asStateFlow()

    private var proxy: LocalHttpProxy? = null
    private var tcpRelay: TcpRelay? = null

    companion object {
        const val TAG = "NetMonitorVPN"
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
        // START_NOT_STICKY：服务被杀死后不自动重启
        // 避免 VPN 在意外断开后自动循环重连
        return START_NOT_STICKY
    }

    /**
     * 建立 VPN 连接
     *
     * [Compose 教学] VPN Builder 配置
     *
     * VpnService.Builder():
     * - addAddress: VPN 接口 IP 地址（虚拟网卡 IP）
     * - addRoute: 路由规则，0.0.0.0 表示所有流量
     * - addDnsServer: DNS 服务器地址
     * - addDisallowedApplication: 排除自身，避免无限循环
     *   VPN 流量如果又被自己拦截会死循环
     * - setHttpProxy: ★ 关键 ★ 设置系统 HTTP 代理
     *   系统会将 HTTP 请求自动转发到该代理
     *   ProxyInfo.HTTP: HTTP 代理
     *   127.0.0.1:8080: 我们本地代理服务器
     *   listOf("*"): 代理所有域名（不限定范围）
     * - establish(): 建立连接，返回文件描述符
     */
    private fun startVpn() {
        if (_state.value == InterceptorState.RUNNING || _state.value == InterceptorState.STARTING) {
            Log.d(TAG, "VPN 已在运行或启动中，忽略重复请求")
            return
        }
        _state.value = InterceptorState.STARTING
        VpnStateHolder.state = InterceptorState.STARTING

        try {
            val app = applicationContext as? com.kmp.netmonitor.NetMonitorApp
            val repo = (app?.repository as? AndroidCaptureRepository) ?: AndroidCaptureRepository()
            val engine = app?.ruleEngine ?: RuleEngine()

            // 1. 启动本地 HTTP 代理服务器（附带前台 App 追踪）
            Log.d(TAG, "启动本地代理 :$LOCAL_PROXY_PORT...")
            val appTracker = ForegroundAppTracker(this)
            proxy = LocalHttpProxy(repo, engine, LOCAL_PROXY_PORT, appTracker)
            proxy?.start()
            Log.d(TAG, "本地代理已启动")

            // 设置 VPN 拦截器代理，供远程控制服务使用
            VpnInterceptorHolder.setDelegate(object : com.kmp.netmonitor.engine.Interceptor {
                override fun start(): kotlinx.coroutines.flow.Flow<com.kmp.netmonitor.model.CapturedPacket> {
                    return emptyFlow() // VPN 自带拦截
                }
                override fun stop() {
                    stopVpn()
                }
                override val state: kotlinx.coroutines.flow.StateFlow<InterceptorState> = _state
            })

            // 2. 初始化 TCP 中继引擎
            tcpRelay = TcpRelay("127.0.0.1", LOCAL_PROXY_PORT)
            tcpRelay?.bindScope(scope)

            // 3. 建立 VPN 连接
            val builder = Builder()
                .addAddress(VPN_ADDRESS, 24)
                .addRoute(VPN_ROUTE, 0)
                .addDnsServer(VPN_DNS)
                .addDisallowedApplication(packageName)
                .setSession("NetMonitor VPN")
                .setBlocking(true)

            // === 方案 B：系统 HTTP 代理（快速生效）===
            // ProxyInfo.buildDirectProxy 需要 API 26+
            // 将所有 HTTP 流量自动路由到本地代理 :8080
            val httpProxySupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            if (httpProxySupported) {
                builder.setHttpProxy(
                    android.net.ProxyInfo.buildDirectProxy("127.0.0.1", LOCAL_PROXY_PORT)
                )
                Log.d(TAG, "系统 HTTP 代理已配置 (API 26+)")
            } else {
                Log.d(TAG, "系统 HTTP 代理跳过 (API < 26)")
            }

            vpnInterface = builder.establish()

            if (vpnInterface == null) {
                Log.e(TAG, "VPN 建立失败：返回 null")
                cleanup("VPN establishment failed")
                return
            }

            _state.value = InterceptorState.RUNNING
            VpnStateHolder.state = InterceptorState.RUNNING
            Log.d(TAG, "VPN 已建立成功")
            VpnNotificationHelper.showForegroundNotification(this)

            // 启动 TUN 数据包处理
            startTunLoop()

        } catch (e: Exception) {
            cleanup("Error: ${e.message}")
        }
    }

    /**
     * TUN 数据包处理主循环
     *
     * [Compose 教学] TUN 接口数据包处理
     *
     * TUN 接口工作在网络层（IP 包级别），不是传输层（TCP 流级别）。
     * 每次 read() 返回一个完整的 IP 数据包。
     *
     * 处理模式：
     * 1. TCP 连接（HTTP/HTTPS）→ TcpRelay 中继到本地代理
     * 2. 其他流量 → 透传（直接写回 TUN 输出）
     *
     * TcpRelay.handlePacket() 返回 true = 已消费，不再写回
     * 返回 false = 未处理，透传写回
     */
    private fun startTunLoop() {
        Log.d(TAG, "启动 TUN 数据包处理循环...")
        tunReadLoop = scope.launch {
            val fd = vpnInterface?.fileDescriptor ?: return@launch
            val tunInput = FileInputStream(fd)
            val tunOutput = FileOutputStream(fd)
            val buffer = ByteArray(32767)
            val relay = tcpRelay
            var packetCount = 0

            try {
                while (isActive && _state.value == InterceptorState.RUNNING) {
                    val length = tunInput.read(buffer)
                    if (length <= 0) break
                    packetCount++

                    if (relay != null) {
                        val consumed = relay.handlePacket(buffer, length, tunOutput)
                        if (!consumed) {
                            tunOutput.write(buffer, 0, length)
                        }
                    } else {
                        tunOutput.write(buffer, 0, length)
                    }

                    if (packetCount % 100 == 0) {
                        Log.v(TAG, "已处理 $packetCount 个数据包")
                    }
                }
            } catch (e: java.io.InterruptedIOException) {
                Log.d(TAG, "TUN 循环结束 (cancelled)")
            } catch (e: java.io.IOException) {
                Log.d(TAG, "TUN 接口关闭: ${e.message}")
            } catch (e: Exception) {
                Log.e(TAG, "TUN 循环异常: $e")
            }
        }
    }

    /** 停止 VPN */
    private fun stopVpn() {
        _state.value = InterceptorState.STOPPING
        cleanup(null)
        _state.value = InterceptorState.IDLE
        VpnStateHolder.state = InterceptorState.IDLE
    }

    /** 清理所有资源 */
    private fun cleanup(errorMsg: String? = null) {
        if (errorMsg != null) {
            Log.e(TAG, "清理: $errorMsg")
            if (_state.value == InterceptorState.STARTING) {
                _state.value = InterceptorState.ERROR
                VpnStateHolder.state = InterceptorState.ERROR
            }
        } else {
            Log.d(TAG, "清理资源...")
        }
        tunReadLoop?.cancel()
        tunReadLoop = null
        tcpRelay?.stopAll()
        tcpRelay = null
        proxy?.stop()
        proxy = null
        vpnInterface?.close()
        vpnInterface = null
        VpnNotificationHelper.cancelNotification(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanup(null)
        scope.cancel()
    }

    override fun onRevoke() {
        stopVpn()
    }
}
