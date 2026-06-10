package com.kmp.netmonitor.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * [Compose 教学] 颜色定义
 *
 * 知识点：
 * - Color：Compose 的颜色类，支持 ARGB
 *   Color(0xFF6200EE) 格式：0xAARRGGBB
 * - 顶层常量：在文件顶层定义，可被其他文件直接引用
 *   例如：NetMonitorTheme 中使用 Purple80
 * - 命名规范：功能命名（Primary/Error/Surface）而非颜色值命名
 *   方便后续修改颜色值而不影响引用处
 */
// 浅色主题颜色
val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

// 深色主题颜色
val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// 自定义品牌色 — 网络监控主题
val NetGreen = Color(0xFF00C853)       // 在线/运行中
val NetOrange = Color(0xFFFF6D00)      // 警告/延迟
val NetRed = Color(0xFFFF1744)         // 错误/阻断
val NetBlue = Color(0xFF2979FF)        // 信息/链接
val NetPurple = Color(0xFFAA00FF)      // Mock/模拟
val NetDarkSurface = Color(0xFF1A1A2E) // 深色背景
val NetDarkCard = Color(0xFF16213E)    // 深色卡片
