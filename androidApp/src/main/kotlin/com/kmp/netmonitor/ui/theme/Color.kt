package com.kmp.netmonitor.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * [Compose 教学] Material 3 动态色 + 网络专用色
 *
 * 核心思想：保留 Android 12+ 动态取色（壁纸色），
 * 同时叠加网络监控专用语义色（运行/警告/错误/Mock）
 *
 * 配色层级：
 * 1. primary/secondary/tertiary → 动态色（用户壁纸）
 * 2. error → 红色（系统错误色）
 * 3. 自定义语义色 → 网络状态指示
 *    - NetGreen: VPN 运行中、200 OK
 *    - NetOrange: 延迟高、429/503
 *    - NetRed: 错误、阻断、4xx/5xx
 *    - NetBlue: 信息、跳转、3xx
 *    - NetPurple: Mock/模拟请求
 */
// ─── 动态色兜底（无动态色支持时使用）───
val DynamicLightPrimary = Color(0xFF2962FF)
val DynamicLightOnPrimary = Color(0xFFFFFFFF)
val DynamicLightSecondary = Color(0xFF5C6BC0)
val DynamicLightTertiary = Color(0xFF00BFA5)
val DynamicLightSurface = Color(0xFFF5F5FF)
val DynamicLightSurfaceVariant = Color(0xFFE8EAF6)

val DynamicDarkPrimary = Color(0xFF82B1FF)
val DynamicDarkOnPrimary = Color(0xFF0039CB)
val DynamicDarkSecondary = Color(0xFF7986CB)
val DynamicDarkTertiary = Color(0xFF64FFDA)
val DynamicDarkSurface = Color(0xFF121220)
val DynamicDarkSurfaceVariant = Color(0xFF1E1E30)

// ─── 网络语义色（亮色）───
val NetGreen = Color(0xFF00C853)
val NetOrange = Color(0xFFFF6D00)
val NetRed = Color(0xFFFF1744)
val NetBlue = Color(0xFF2979FF)
val NetPurple = Color(0xFFAA00FF)
val NetTeal = Color(0xFF00BFA5)

// ─── 网络语义色（暗色）───
val NetGreenDark = Color(0xFF69F0AE)
val NetOrangeDark = Color(0xFFFFAB40)
val NetRedDark = Color(0xFFFF5252)
val NetBlueDark = Color(0xFF448AFF)
val NetPurpleDark = Color(0xFFE040FB)

// ─── 状态码颜色映射 ───
val Status2xx = Color(0xFF00C853)  // 成功 - 绿
val Status3xx = Color(0xFF2979FF)  // 跳转 - 蓝
val Status4xx = Color(0xFFFF6D00)  // 客户端错误 - 橙
val Status5xx = Color(0xFFFF1744)  // 服务端错误 - 红
