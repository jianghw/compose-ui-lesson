package com.kmp.netmonitor.ui.settings

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.netmonitor.cert.CertificateManager
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.repository.CaptureRepository
import com.kmp.netmonitor.ui.VpnStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * [Compose 教学] SettingsViewModel — 设置页面的状态管理
 *
 * 知识点：
 * - ViewModel：Android 架构组件，管理 UI 状态
 *   在配置变更（如屏幕旋转）时自动保留
 * - 状态代理：vpnRunning 直接从 VpnStateHolder 读取
 *   VpnStateHolder 是全局单例，ViewModel 不需要创建自己的状态
 * - CA 证书状态实时更新：通过 CertificateManager 查询
 *   虽然目前是同步查询，但后续可改为 StateFlow 订阅
 */
class SettingsViewModel(
    private val repository: CaptureRepository,
    private val certificateManager: CertificateManager,
) : ViewModel() {

    /** VPN 运行状态 — 代理 VpnStateHolder 的状态 */
    val vpnRunning: StateFlow<Boolean> = snapshotFlow { VpnStateHolder.state }
        .map { state -> state == InterceptorState.RUNNING }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** CA 证书是否已初始化 */
    val caInitialized: StateFlow<Boolean> = MutableStateFlow(certificateManager.isCaInitialized())
        .asStateFlow()

    /** CA 证书 PEM 字符串（用于导出/安装） */
    val caCertPem: StateFlow<String?> = MutableStateFlow(
        if (certificateManager.isCaInitialized()) certificateManager.getCaCertPem() else null
    ).asStateFlow()

    /** 导出的 JSON 数据（由 exportPackets() 填充） */
    private val _exportData = MutableStateFlow<String?>(null)
    val exportData: StateFlow<String?> = _exportData.asStateFlow()

    /**
     * 清除所有捕获的数据
     *
     * [Compose 教学] suspend 函数在 ViewModel 中调用：
     * - viewModelScope.launch 在协程中启动
     * - repository.clearPackets() 是挂起函数
     * - IO 操作自动在后台线程执行
     */
    fun clearData() {
        viewModelScope.launch {
            repository.clearPackets()
        }
    }

    /**
     * 导出数据包为 JSON 字符串
     *
     * 调用 repository.exportPacketsAsJson() 并将结果写入 _exportData StateFlow，
     * Navigation 层可以收集 exportData 并通过 MediaStore/ContentResolver 写入 Downloads。
     */
    fun exportPackets() {
        viewModelScope.launch {
            val json = repository.exportPacketsAsJson()
            _exportData.value = json
        }
    }

    /**
     * 刷新证书状态（安装证书后调用）
     */
    fun refreshCertState() {
        (caInitialized as MutableStateFlow).value = certificateManager.isCaInitialized()
        (caCertPem as MutableStateFlow).value =
            if (certificateManager.isCaInitialized()) certificateManager.getCaCertPem() else null
    }
}
