package com.kmp.netmonitor.model

/**
 * [Compose 教学] Sealed Class - 统一错误模型
 *
 * 知识点：
 * - sealed class 用于受限类层次结构，适合表达有限状态/错误类型
 * - when 表达式配合 sealed class 可编译期检查完整性
 *   如果添加了新的错误类型但没更新 when 分支，编译器会报错
 * - 每个错误子类携带不同的上下文信息
 *   例如：VpnNotAuthorized 有 message，ProxyStartFailed 有 port 和 reason
 */
sealed class AppError {
    data class VpnNotAuthorized(val message: String) : AppError()
    data class VpnSetupFailed(val reason: String) : AppError()
    data class VpnRevoked(val message: String) : AppError()
    data class AnotherVpnRunning(val vpnName: String? = null) : AppError()
    data class CertNotInstalled(val message: String) : AppError()
    data class CertInstallFailed(val reason: String) : AppError()
    data class ProxyStartFailed(val port: Int, val reason: String) : AppError()
    data class ConnectionFailed(val host: String, val port: Int) : AppError()
    data class InvalidRule(val ruleId: Long, val reason: String) : AppError()
    data class DatabaseError(val operation: String, val reason: String) : AppError()
    data class StorageFull(val availableBytes: Long) : AppError()
}
