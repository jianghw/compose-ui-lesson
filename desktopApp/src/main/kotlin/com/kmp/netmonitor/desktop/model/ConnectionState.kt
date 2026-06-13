package com.kmp.netmonitor.desktop.model

/**
 * [Compose 教学] 桌面端连接状态枚举
 *
 * 知识点：
 * - sealed interface：类似 sealed class，但支持多继承
 * - 每个状态携带不同的数据，类型安全
 * - label 属性：UI 可直接显示
 */
sealed interface ConnectionUiState {
    data object Disconnected : ConnectionUiState {
        override val label: String get() = "未连接"
        override val isConnected: Boolean get() = false
    }
    data object Connecting : ConnectionUiState {
        override val label: String get() = "连接中..."
        override val isConnected: Boolean get() = false
    }
    data object Connected : ConnectionUiState {
        override val label: String get() = "已连接"
        override val isConnected: Boolean get() = true
    }
    data class Error(val message: String) : ConnectionUiState {
        override val label: String get() = "错误: $message"
        override val isConnected: Boolean get() = false
    }

    val label: String
    val isConnected: Boolean
}
