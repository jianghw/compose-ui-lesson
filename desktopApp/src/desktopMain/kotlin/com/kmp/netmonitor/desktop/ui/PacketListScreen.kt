package com.kmp.netmonitor.desktop.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.HttpMethod
import java.text.SimpleDateFormat
import java.util.*

/**
 * [Compose 教学] 数据包列表页面
 *
 * 知识点：
 * - LazyColumn：高效滚动列表，只渲染可见项
 * - items()：绑定数据列表到 LazyColumn
 * - Modifier.weight()：等分列宽
 * - TextOverflow.Ellipsis：超长文本截断并显示...
 */
@Composable
fun PacketListScreen(
    packets: List<CapturedPacket>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        // 表头
        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF334155)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                TableHeader("时间", 0.15f)
                TableHeader("方法", 0.08f)
                TableHeader("域名", 0.25f)
                TableHeader("路径", 0.25f)
                TableHeader("状态", 0.07f)
                TableHeader("大小", 0.08f)
                TableHeader("标记", 0.12f)
            }
        }

        Spacer(Modifier.height(4.dp))

        // 数据行
        if (packets.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无数据包，启动拦截后将实时显示", color = Color(0xFF64748B))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(packets) { packet ->
                    PacketRow(packet)
                }
            }
        }
    }
}

@Composable
private fun PacketRow(packet: CapturedPacket) {
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()) }
    val bgColor = when {
        packet.isMocked -> Color(0x3321C55E)  // Mock 绿色
        packet.isModified -> Color(0x33F59E0B) // 修改 橙色
        else -> Color.Transparent
    }

    Card(
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 时间
            Text(
                text = timeFormat.format(Date(packet.timestamp)),
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                modifier = Modifier.weight(0.15f),
            )
            // 方法
            Text(
                text = packet.request.method.name,
                color = methodColor(packet.request.method),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(0.08f),
            )
            // 域名
            Text(
                text = packet.request.host,
                color = Color(0xFFE2E8F0),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.25f),
            )
            // 路径
            Text(
                text = packet.request.path,
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.25f),
            )
            // 状态码
            val statusCode = packet.response?.statusCode
            Text(
                text = statusCode?.toString() ?: "...",
                color = if (statusCode != null && statusCode >= 400) Color(0xFFEF4444) else Color(0xFF22C55E),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(0.07f),
            )
            // 大小
            Text(
                text = formatBytes2(packet.response?.bodySize ?: 0),
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                modifier = Modifier.weight(0.08f),
            )
            // 标记
            Text(
                text = when {
                    packet.isMocked -> "👉 Mock"
                    packet.isModified -> "✏️ 修改"
                    else -> ""
                },
                color = if (packet.isMocked) Color(0xFF22C55E) else Color(0xFFF59E0B),
                fontSize = 11.sp,
                modifier = Modifier.weight(0.12f),
            )
        }
    }
}

@Composable
private fun RowScope.TableHeader(text: String, fraction: Float) {
    Text(
        text = text,
        color = Color(0xFF94A3B8),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(fraction),
    )
}

private fun methodColor(method: HttpMethod): Color = when (method) {
    HttpMethod.GET -> Color(0xFF22C55E)
    HttpMethod.POST -> Color(0xFF3B82F6)
    HttpMethod.PUT -> Color(0xFFF59E0B)
    HttpMethod.DELETE -> Color(0xFFEF4444)
    HttpMethod.PATCH -> Color(0xFF8B5CF6)
    HttpMethod.HEAD -> Color(0xFF64748B)
    HttpMethod.OPTIONS -> Color(0xFF64748B)
    else -> Color(0xFF94A3B8)
}

private fun formatBytes2(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val i = (Math.log(bytes.toDouble()) / Math.log(1024.0)).toInt().coerceAtMost(3)
    return "%.1f %s".format(bytes / Math.pow(1024.0, i.toDouble()), units[i])
}
