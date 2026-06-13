package com.kmp.netmonitor.desktop

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.kmp.netmonitor.desktop.viewmodel.DashboardViewModel

/**
 * [Compose 教学] 桌面端应用入口
 *
 * 知识点：
 * - Compose Desktop：使用 Compose 构建跨平台桌面应用
 * - Window：桌面窗口，可自定义标题、大小、位置
 * - application { }：Compose Desktop 应用入口块
 *
 * 使用方法：
 * 1. 运行此 Main 类
 * 2. 输入 Android 设备 IP 地址和端口（默认 9527）
 * 3. 连接成功后即可远程监控和管理
 */
fun main() = application {
    var isVisible by remember { mutableStateOf(true) }

    Window(
        onCloseRequest = { isVisible = false },
        title = "NetMonitor 远程控制台",
        state = rememberWindowState(
            width = 1200.dp,
            height = 800.dp,
            position = WindowPosition(Alignment.Center),
        ),
    ) {
        if (isVisible) {
            NetMonitorDesktopApp()
        }
    }
}

/**
 * [Compose 教学] 桌面端主应用
 *
 * 知识点：
 * - remember { }：在 Composable 中保存跨重组的状态
 * - CompositionLocal：提供全局依赖注入
 */
@Composable
fun NetMonitorDesktopApp() {
    var viewModel by remember { mutableStateOf<DashboardViewModel?>(null) }

    // 初始化 ViewModel（只有一次）
    LaunchedEffect(Unit) {
        viewModel = DashboardViewModel()
    }

    viewModel?.let {
        RemoteMonitorApp(viewModel = it)
    }
}
