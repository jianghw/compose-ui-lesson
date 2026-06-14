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
 * [Compose 教学] 流量统计页面
 *
 * 知识点：
 * - Simple bar chart：使用 Canvas 绘制简单柱状图
 * - Modifier.fillMaxWidth()：自适应宽度
 * - 纯 Compose 实现统计展示，无需额外图表库
 */
@Composable
fun StatsScreen(
    uploadBytes: Long,
    downloadBytes: Long,
    packetCount: Long,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier.verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 标题
        Text(
            text = "📈 流量统计",
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = Color(0xFFE2E8F0),
        )

        // 主要统计卡片
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatCard2("总请求数", "$packetCount", Color(0xFF3B82F6), Modifier.weight(1f))
            StatCard2("总上行", formatBytes(uploadBytes), Color(0xFF22C55E), Modifier.weight(1f))
            StatCard2("总下行", formatBytes(downloadBytes), Color(0xFFF59E0B), Modifier.weight(1f))
        }

        // 流量对比图
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "流量对比",
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE2E8F0),
                )
                Spacer(Modifier.height(16.dp))

                // 简单柱状图
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val maxBytes = maxOf(uploadBytes, downloadBytes, 1L)

                    // 上行柱
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = formatBytes(uploadBytes),
                            color = Color(0xFF22C55E),
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        val uploadHeight = ((uploadBytes.toFloat() / maxBytes) * 150f).coerceAtLeast(8f)
                        Surface(
                            modifier = Modifier
                                .width(48.dp)
                                .height(uploadHeight.dp),
                            color = Color(0xFF22C55E),
                            shape = RoundedCornerShape(4.dp),
                        ) {}
                        Spacer(Modifier.height(4.dp))
                        Text("上行", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }

                    // 下行柱
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = formatBytes(downloadBytes),
                            color = Color(0xFF3B82F6),
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        val downloadHeight = ((downloadBytes.toFloat() / maxBytes) * 150f).coerceAtLeast(8f)
                        Surface(
                            modifier = Modifier
                                .width(48.dp)
                                .height(downloadHeight.dp),
                            color = Color(0xFF3B82F6),
                            shape = RoundedCornerShape(4.dp),
                        ) {}
                        Spacer(Modifier.height(4.dp))
                        Text("下行", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }

                    // 数据包柱
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "$packetCount",
                            color = Color(0xFFF59E0B),
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        val countHeight = ((packetCount.toFloat() / maxOf(packetCount, 1L)) * 150f).coerceIn(8f, 150f)
                        Surface(
                            modifier = Modifier
                                .width(48.dp)
                                .height(countHeight.dp),
                            color = Color(0xFFF59E0B),
                            shape = RoundedCornerShape(4.dp),
                        ) {}
                        Spacer(Modifier.height(4.dp))
                        Text("请求数", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                }
            }
        }

        // 详细信息
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "详细信息",
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE2E8F0),
                )
                Spacer(Modifier.height(8.dp))
                DetailRow("请求总数", "$packetCount")
                DetailRow("上行流量总计", formatBytes(uploadBytes))
                DetailRow("下行流量总计", formatBytes(downloadBytes))
                DetailRow("平均请求大小", if (packetCount > 0) formatBytes(uploadBytes / packetCount) else "0 B")
                DetailRow("平均响应大小", if (packetCount > 0) formatBytes(downloadBytes / packetCount) else "0 B")
            }
        }
    }
}

@Composable
private fun StatCard2(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 13.sp)
        Text(value, color = Color(0xFFE2E8F0), fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val i = (Math.log(bytes.toDouble()) / Math.log(1024.0)).toInt().coerceAtMost(3)
    return "%.1f %s".format(bytes / Math.pow(1024.0, i.toDouble()), units[i])
}
