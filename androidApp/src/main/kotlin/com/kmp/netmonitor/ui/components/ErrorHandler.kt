package com.kmp.netmonitor.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kmp.netmonitor.model.AppError

/**
 * [Compose 教学] 统一错误展示组件
 *
 * 知识点：
 * - when 穷举 sealed class：编译器保证覆盖所有子类
 *   如果 AppError 新增了子类但没更新 when，编译器会报错
 * - @Composable 函数：描述 UI 的一部分，没有返回值
 *   通过调用其他 @Composable 函数来组合 UI
 * - Modifier：修饰符链，从左到右依次应用
 *   例如 Modifier.padding(16.dp).fillMaxWidth()
 *   先加内边距，再填满宽度
 */
@Composable
fun ErrorHandler(
    error: AppError,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val message = when (error) {
        is AppError.VpnNotAuthorized -> "VPN 未授权：${error.message}"
        is AppError.VpnSetupFailed -> "VPN 启动失败：${error.reason}"
        is AppError.VpnRevoked -> "VPN 权限被撤销：${error.message}"
        is AppError.AnotherVpnRunning -> "其他 VPN 正在运行${error.vpnName?.let { ": $it" } ?: ""}"
        is AppError.CertNotInstalled -> "证书未安装：${error.message}"
        is AppError.CertInstallFailed -> "证书安装失败：${error.reason}"
        is AppError.ProxyStartFailed -> "代理启动失败 (端口 ${error.port})：${error.reason}"
        is AppError.ConnectionFailed -> "连接失败：${error.host}:${error.port}"
        is AppError.InvalidRule -> "无效规则 #${error.ruleId}：${error.reason}"
        is AppError.DatabaseError -> "数据库错误（${error.operation}）：${error.reason}"
        is AppError.StorageFull -> "存储空间不足，剩余 ${error.availableBytes / 1024 / 1024}MB"
    }

    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier,
    )
}
