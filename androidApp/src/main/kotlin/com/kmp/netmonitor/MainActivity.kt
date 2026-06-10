package com.kmp.netmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.kmp.netmonitor.ui.NetMonitorNavigation
import com.kmp.netmonitor.ui.theme.NetMonitorTheme

/**
 * [Compose 教学] MainActivity - 应用主入口 Activity
 *
 * 知识点：
 * - ComponentActivity：Jetpack Activity 基类，提供 Lifecycle 等支持
 * - enableEdgeToEdge()：启用边到边显示，内容延伸到状态栏/导航栏
 * - setContent：用 Compose 替代传统 setContentView
 *   这是 Compose 的入口，从此处开始声明式 UI 树
 * - 单 Activity 架构：整个应用只有一个 Activity
 *   页面切换通过 Navigation 组件在 Compose 内完成
 *   不需要为每个页面创建单独的 Activity
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NetMonitorTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NetMonitorNavigation()
                }
            }
        }
    }
}
