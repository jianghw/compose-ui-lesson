package com.kmp.netmonitor.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * [Compose 教学] 主题 Composable — Material 3 动态颜色
 *
 * 知识点：
 * - @Composable：标记可组合函数，Compose 的核心注解
 *   只能在其他 @Composable 函数中调用
 *   Compose 编译器会自动管理重组（Recomposition）
 * - MaterialTheme：Material 3 主题容器
 *   包含 colorScheme（颜色）、typography（排版）、shapes（形状）
 *   子组件自动继承主题设置
 * - dynamicColor：Android 12+ 的动态颜色
 *   根据用户壁纸自动生成配色方案
 *   isSystemInDarkTheme()：检查系统暗色模式
 * - SideEffect：Compose 副作用 API
 *   在每次成功重组后执行，用于设置状态栏颜色等一次性操作
 * - LocalView / LocalContext：Compose 的 CompositionLocal
 *   隐式向下传递的值，不需要通过参数逐层传递
 *   类似 React 的 Context
 */
@Composable
fun NetMonitorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    // --- 颜色方案 ---
    val colorScheme = when {
        // Android 12+ 支持动态颜色（根据壁纸生成配色）
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = Purple80,
            secondary = PurpleGrey80,
            tertiary = Pink80,
            surface = NetDarkSurface,
            surfaceVariant = NetDarkCard,
        )
        else -> lightColorScheme(
            primary = Purple40,
            secondary = PurpleGrey40,
            tertiary = Pink40,
        )
    }

    // --- 状态栏颜色 ---
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    // --- 应用主题 ---
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
