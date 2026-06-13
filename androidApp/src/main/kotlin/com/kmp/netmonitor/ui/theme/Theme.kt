package com.kmp.netmonitor.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * [Compose 教学] Material 3 动态色主题
 *
 * 知识点：
 * - dynamicColor: Android 12+ 根据壁纸自动生成配色
 * - lightColorScheme / darkColorScheme: 手动定义明/暗配色
 * - 语义色槽位使用规范：
 *   primary       → 品牌色/主要操作
 *   secondary     → 次要操作
 *   tertiary      → 强调色/高亮
 *   error         → 错误/警告
 *   surface       → 背景
 *   surfaceVariant → 卡片/列表项背景
 *   outline       → 边框/分割线
 *   onPrimary     → primary 上的文字色（必须与 primary 高对比度）
 */
@Composable
fun NetMonitorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = DynamicDarkPrimary,
            onPrimary = DynamicDarkOnPrimary,
            secondary = DynamicDarkSecondary,
            tertiary = DynamicDarkTertiary,
            surface = DynamicDarkSurface,
            surfaceVariant = DynamicDarkSurfaceVariant,
        )
        else -> lightColorScheme(
            primary = DynamicLightPrimary,
            onPrimary = DynamicLightOnPrimary,
            secondary = DynamicLightSecondary,
            tertiary = DynamicLightTertiary,
            surface = DynamicLightSurface,
            surfaceVariant = DynamicLightSurfaceVariant,
        )
    }

    // 状态栏颜色
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                !darkTheme && !isDarkColor(colorScheme.primary)
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}

/** 判断颜色是否为深色（用于状态栏图标颜色决策） */
private fun isDarkColor(color: Color): Boolean {
    val luminance = 0.299 * color.red + 0.587 * color.green + 0.114 * color.blue
    return luminance < 0.5
}

/** 自定义形状 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)
