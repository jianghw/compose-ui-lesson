package com.kmp.netmonitor.desktop.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * [Compose 教学] 仪表盘（总览面板）
 *
 * 知识点：
 * - Grid 布局：用 Column + Row 实现网格
 * - Modifier.weight()：等分剩余空间
 * - Surface：带背景和圆角的容器
 */
@Composable
fun DashboardScreen(
    interceptorState: String,
    packetCount: Int,
    stats: Triple<Long, Long, Long>,
    onToggleInterceptor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier.verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 统计卡片
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatCard("拦截状态", interceptorState, Color(0xFF3B82F6), Modifier.weight(1f))
            StatCard("数据包总数", "$packetCount", Color(0xFF22C55E), Modifier.weight(1f))
            StatCard("上行流量", formatBytes(stats.first), Color(0xFFF59E0B), Modifier.weight(1f))
            StatCard("下行流量", formatBytes(stats.second), Color(0xFFEF4444), Modifier.weight(1f))
        }

        // 拦截启停按钮
        Button(
            onClick = onToggleInterceptor,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (interceptorState == "RUNNING") Color(0xFFDC2626) else Color(0xFF3B82F6),
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (interceptorState == "RUNNING") "⏹ 停止拦截" else "▶️ 启动拦截",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }

        // 实时流量
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "实时流量",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFFE2E8F0),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    TrafficItem("上行速率", "${formatBytes(stats.first)}/s", Color(0xFF22C55E))
                    TrafficItem("下行速率", "${formatBytes(stats.second)}/s", Color(0xFF3B82F6))
                    TrafficItem("请求数", "${stats.third}", Color(0xFFF59E0B))
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TrafficItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val i = (Math.log(bytes.toDouble()) / Math.log(1024.0)).toInt().coerceAtMost(3)
    return "%.1f %s".format(bytes / Math.pow(1024.0, i.toDouble()), units[i])
}
