package com.kmp.netmonitor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.ui.theme.*

/**
 * [Compose 教学] 拦截状态指示条
 *
 * 知识点：
 * - collectAsState()：将 StateFlow 转为 Compose State
 *   StateFlow 值变化时自动触发 Compose 重组
 *   用法：val state by interceptor.state.collectAsState()
 * - when 表达式：根据状态显示不同颜色和文本
 *   Compose 中 when 经常用于根据状态渲染不同 UI
 * - Modifier.background()：设置背景色
 *   Compose 中背景色通过 Modifier 设置，不是 XML 属性
 * - Row：水平排列组件，类似 LinearLayout(horizontal)
 *   Column：垂直排列组件，类似 LinearLayout(vertical)
 * - Arrangement.Center：子组件居中排列
 * - Alignment.CenterVertically：垂直居中对齐
 */
@Composable
fun StatusBar(
    state: InterceptorState,
    modifier: Modifier = Modifier,
) {
    val (text, color) = when (state) {
        InterceptorState.IDLE -> "已停止" to MaterialTheme.colorScheme.surfaceVariant
        InterceptorState.STARTING -> "启动中..." to NetOrange
        InterceptorState.RUNNING -> "拦截运行中" to NetGreen
        InterceptorState.STOPPING -> "停止中..." to NetOrange
        InterceptorState.ERROR -> "运行出错" to NetRed
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
