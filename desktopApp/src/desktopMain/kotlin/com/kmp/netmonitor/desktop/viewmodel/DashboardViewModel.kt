package com.kmp.netmonitor.desktop.viewmodel

import com.kmp.netmonitor.desktop.model.ConnectionUiState
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.Rule
import com.kmp.netmonitor.model.RuleAction
import com.kmp.netmonitor.model.RuleCondition
import com.kmp.netmonitor.protocol.ControlMessage
import com.kmp.netmonitor.remote.ControlClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [Compose 教学] 桌面端主 ViewModel
 *
 * 知识点：
 * - ViewModel 模式：状态集中管理，UI 只做展示
 * - StateFlow：热流，UI 通过 collectAsState() 订阅
 * - CoroutineScope：管理协程生命周期，与 UI 绑定
 * - 与 ControlClient 交互：TCP 通信在 IO 线程执行
 */
class DashboardViewModel {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var client: ControlClient? = null

    private val _connectionState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Disconnected)
    val connectionState: StateFlow<ConnectionUiState> = _connectionState.asStateFlow()

    private val _packets = MutableStateFlow<List<CapturedPacket>>(emptyList())
    val packets: StateFlow<List<CapturedPacket>> = _packets.asStateFlow()

    private val _rules = MutableStateFlow<List<Rule>>(emptyList())
    val rules: StateFlow<List<Rule>> = _rules.asStateFlow()

    private val _trafficStats = MutableStateFlow(Triple(0L, 0L, 0L))
    val trafficStats: StateFlow<Triple<Long, Long, Long>> = _trafficStats.asStateFlow()

    private val _interceptorState = MutableStateFlow("unknown")
    val interceptorState: StateFlow<String> = _interceptorState.asStateFlow()

    /** 远程操作提示消息 */
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _host = MutableStateFlow("127.0.0.1")
    val host: StateFlow<String> = _host.asStateFlow()

    private val _port = MutableStateFlow("9527")
    val port: StateFlow<String> = _port.asStateFlow()

    /**
     * 连接到 Android 设备
     */
    fun connect(hostStr: String, portStr: String) {
        if (connectionState.value.isConnected || connectionState.value is ConnectionUiState.Connecting) return

        _host.value = hostStr
        _port.value = portStr
        _connectionState.value = ConnectionUiState.Connecting

        scope.launch {
            val c = ControlClient(hostStr, portStr.toIntOrNull() ?: 9527)
            client = c

            // 订阅连接状态
            launch {
                c.connectionState.collect { cs ->
                    _connectionState.value = when (cs) {
                        is com.kmp.netmonitor.remote.ConnectionState.DISCONNECTED -> ConnectionUiState.Disconnected
                        is com.kmp.netmonitor.remote.ConnectionState.CONNECTING -> ConnectionUiState.Connecting
                        is com.kmp.netmonitor.remote.ConnectionState.CONNECTED -> ConnectionUiState.Connected
                        is com.kmp.netmonitor.remote.ConnectionState.ERROR -> ConnectionUiState.Error(cs.message)
                    }
                }
            }

            // 订阅数据包
            launch {
                c.receivedPackets.collect { packet ->
                    _packets.value = listOf(packet) + _packets.value.take(199)
                }
            }

            // 订阅流量统计
            launch {
                c.trafficStats.collect { stats ->
                    _trafficStats.value = stats
                }
            }

            // 订阅拦截器状态
            launch {
                c.interceptorState.collect { state ->
                    _interceptorState.value = state
                }
            }

            // 发起连接
            val ok = c.connect()
            if (ok) {
                // 连接成功，获取已有规则
                c.sendCommand(ControlMessage.QueryPackets(limit = 50, offset = 0))
            }
        }
    }

    /**
     * 断开连接
     */
    fun disconnect() {
        scope.launch {
            client?.sendCommand(ControlMessage.Disconnect)
            client?.disconnect()
            client = null
        }
        _connectionState.value = ConnectionUiState.Disconnected
    }

    /**
     * 切换拦截器状态
     *
     * 注意：启动拦截需要在手机端授权 VPN 权限，远程只能停止
     */
    fun toggleInterceptor() {
        scope.launch {
            val running = _interceptorState.value == "RUNNING"
            if (!running) {
                // 远程无法启动 VPN（需要在手机端点击授权）
                _statusMessage.value = "请在手机端先启动拦截（授权 VPN 权限）"
                return@launch
            }
            client?.sendCommand(ControlMessage.SetInterceptor(false))
            _statusMessage.value = null
        }
    }

    /** 清除状态提示消息 */
    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    /**
     * 添加规则
     */
    fun addRule(rule: Rule) {
        scope.launch {
            client?.sendCommand(ControlMessage.AddRule(rule))
            _rules.value = _rules.value + rule
        }
    }

    /**
     * 删除规则
     */
    fun deleteRule(id: Long) {
        scope.launch {
            client?.sendCommand(ControlMessage.DeleteRule(id))
            _rules.value = _rules.value.filter { it.id != id }
        }
    }

    fun onDestroy() {
        scope.cancel()
        client?.disconnect()
        client = null
    }
}
