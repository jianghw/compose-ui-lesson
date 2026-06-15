package com.kmp.netmonitor

import android.app.Application
import android.content.pm.PackageManager
import android.util.Log
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.android.server.ControlServer
import com.kmp.netmonitor.android.server.WebServer
import com.kmp.netmonitor.cert.CertificateManager
import com.kmp.netmonitor.engine.MockEngine
import com.kmp.netmonitor.engine.RuleEngine
import com.kmp.netmonitor.repository.CaptureRepository

/**
 * [Compose 教学] Application 类 — 全局依赖初始化
 *
 * 知识点：
 * - Application 生命周期：onCreate 在进程启动时调用
 * - 懒加载（lazy）：属性第一次访问时才初始化，线程安全
 * - 全局单例：通过 companion object 提供全局访问点
 *
 * 扩展功能（MVP+）：
 * - ControlServer：TCP 服务端，供桌面端远程连接控制
 * - WebServer：HTTP + WebSocket 服务端，供浏览器远程管理
 * - 两个服务在后端线程运行，不影响主线程
 */
class NetMonitorApp : Application() {

    companion object {
        const val TAG = "NetMonitorApp"
        @Volatile
        private var instance: NetMonitorApp? = null
        fun getInstance(): NetMonitorApp = instance!!
    }

    val ruleEngine: RuleEngine by lazy { RuleEngine() }
    val mockEngine: MockEngine by lazy { MockEngine() }
    val repository: CaptureRepository by lazy { AndroidCaptureRepository(cacheDir) }
    val certificateManager: CertificateManager by lazy {
        CertificateManager(cacheDir)
    }

    /**
     * TCP 控制服务端 — 桌面端通过 TCP 远程连接
     * 端口 9527，支持 adb forward 和 Wi-Fi 直连
     */
    val controlServer: ControlServer by lazy {
        ControlServer(
            repository = repository,
            ruleEngine = ruleEngine,
            mockEngine = mockEngine,
            interceptor = VpnInterceptorHolder,
            port = 9527,
        )
    }

    /**
     * HTTP + WebSocket 服务端 — 浏览器远程管理
     * 端口 8081，打开 http://<手机IP>:8081/ 即可访问
     */
    val webServer: WebServer by lazy {
        WebServer(
            repository = repository,
            ruleEngine = ruleEngine,
            mockEngine = mockEngine,
            interceptor = VpnInterceptorHolder,
            port = 8081,
        )
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // 预初始化证书管理器
        try {
            val ok = certificateManager.initialize()
            Log.d(TAG, "证书管理器初始化: ${if (ok) "成功" else "失败"}")
        } catch (e: Exception) {
            Log.e(TAG, "证书初始化异常: $e")
        }

        // 启动远程控制服务
        startRemoteServers()
    }

    /**
     * 启动 TCP 和 Web 远程控制服务
     *
     * 这些服务在后台线程运行，不影响 UI 性能
     * 桌面端通过 TCP:9527 端口连接
     * 浏览器通过 HTTP:8080 端口连接
     */
    private fun startRemoteServers() {
        try {
            controlServer.start()
            Log.d(TAG, "ControlServer (TCP:9527) 已启动")
        } catch (e: Exception) {
            Log.e(TAG, "ControlServer 启动失败: $e")
        }

        try {
            webServer.start()
            Log.d(TAG, "WebServer (HTTP:8080) 已启动")
        } catch (e: Exception) {
            Log.e(TAG, "WebServer 启动失败: $e")
        }
    }
}

/**
 * [Compose 教学] VPN 拦截器持有者
 *
 * 知识点：
 * - object：Kotlin 单例，全局唯一的拦截器引用
 * - Interceptor 接口定义在 commonMain
 * - VpnService 启动后设置实际拦截器实例
 *
 * 这样设计的原因：
 * - NetMonitorApp 初始化时 VpnService 还没创建
 * - ControlServer/WebServer 需要引用 Interceptor
 * - 通过持有者模式解耦初始化顺序
 */
object VpnInterceptorHolder : com.kmp.netmonitor.engine.Interceptor {
    private var delegate: com.kmp.netmonitor.engine.Interceptor? = null

    fun setDelegate(interceptor: com.kmp.netmonitor.engine.Interceptor) {
        delegate = interceptor
        // 同步状态
        _state.value = interceptor.state.value
    }

    private val _state = kotlinx.coroutines.flow.MutableStateFlow(com.kmp.netmonitor.engine.InterceptorState.IDLE)

    override fun start(): kotlinx.coroutines.flow.Flow<com.kmp.netmonitor.model.CapturedPacket> {
        return delegate?.start()
            ?: kotlinx.coroutines.flow.emptyFlow()
    }

    override fun stop() {
        delegate?.stop()
        _state.value = com.kmp.netmonitor.engine.InterceptorState.IDLE
    }

    override val state: kotlinx.coroutines.flow.StateFlow<com.kmp.netmonitor.engine.InterceptorState>
        get() = _state
}
