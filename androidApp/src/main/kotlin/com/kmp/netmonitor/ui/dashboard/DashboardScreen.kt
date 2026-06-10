package com.kmp.netmonitor.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.ui.components.StatusBar

/**
 * [Compose 教学] Dashboard 首页总览
 *
 * 知识点：
 * - @Composable 函数：描述 UI 的声明式函数
 *   不返回值，通过调用其他 Composable 组合 UI
 * - remember：在重组中保持状态
 *   Compose 可能随时重组（重新执行）Composable 函数
 *   remember 保存的值在重组中不会丢失
 * - mutableStateOf：创建可观察的状态
 *   值变化时自动触发 Compose 重组
 * - LazyColumn：高效列表，只渲染可见项
 *   类似 RecyclerView，但用声明式 API
 * - Modifier.fillMaxWidth()：填满父容器宽度
 * - Card：Material 3 卡片，带圆角和阴影
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    interceptorState: InterceptorState = InterceptorState.IDLE,
    totalRequests: Long = 0,
    activeApps: Int = 0,
    interceptedCount: Long = 0,
    recentPackets: List<CapturedPacket> = emptyList(),
    onStartIntercept: () -> Unit = {},
    onStopIntercept: () -> Unit = {},
    onPacketClick: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        // 状态条
        StatusBar(state = interceptorState)

        // 启动/停止按钮
        Button(
            onClick = if (interceptorState == InterceptorState.RUNNING) onStopIntercept else onStartIntercept,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = if (interceptorState == InterceptorState.RUNNING) {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            } else {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            },
        ) {
            Icon(
                imageVector = if (interceptorState == InterceptorState.RUNNING) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (interceptorState == InterceptorState.RUNNING) "停止拦截" else "启动拦截")
        }

        // 统计卡片行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatCard("总请求", totalRequests.toString(), Modifier.weight(1f))
            StatCard("活跃应用", activeApps.toString(), Modifier.weight(1f))
            StatCard("已拦截", interceptedCount.toString(), Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 最近请求
        Text(
            text = "最近请求",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (recentPackets.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "暂无数据，启动拦截后开始捕获",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(recentPackets) { packet ->
                    PacketSummaryCard(
                        packet = packet,
                        onClick = { onPacketClick(packet.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PacketSummaryCard(
    packet: CapturedPacket,
    onClick: () -> Unit,
) {
    Card(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 方法标签
            Surface(
                color = when (packet.request.method.name) {
                    "GET" -> MaterialTheme.colorScheme.primaryContainer
                    "POST" -> MaterialTheme.colorScheme.secondaryContainer
                    "PUT" -> MaterialTheme.colorScheme.tertiaryContainer
                    "DELETE" -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = packet.request.method.name,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // URL
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = packet.request.host,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    text = packet.request.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            // 状态码 + 延迟
            Column(horizontalAlignment = Alignment.End) {
                packet.response?.let { resp ->
                    Text(
                        text = resp.statusCode.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            resp.statusCode < 300 -> MaterialTheme.colorScheme.primary
                            resp.statusCode < 400 -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.error
                        },
                    )
                }
                packet.latencyMs?.let { ms ->
                    Text(
                        text = "${ms}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
