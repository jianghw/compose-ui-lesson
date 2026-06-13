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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.ui.components.StatusBar
import com.kmp.netmonitor.ui.theme.*

/**
 * [Compose 教学] Dashboard 首页总览
 *
 * 知识点：
 * - Scaffold：提供 TopAppBar + 内容区域的布局框架
 * - TopAppBar：页面顶部标题栏，可搭配操作按钮
 * - Card 的 elevation/shape：阴影和圆角提升视觉层次
 * - StatCard 与 ClickableStatCard 复用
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
    onActiveAppsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("NetMonitor")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(modifier = modifier.padding(padding).fillMaxSize()) {
            // ── 状态指示条 ──
            StatusBar(state = interceptorState)

            // ── 启停按钮 ──
            val buttonEnabled = interceptorState != InterceptorState.STARTING &&
                    interceptorState != InterceptorState.STOPPING
            Button(
                onClick = if (interceptorState == InterceptorState.RUNNING) onStopIntercept else onStartIntercept,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(48.dp),
                shape = MaterialTheme.shapes.medium,
                enabled = buttonEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = when (interceptorState) {
                        InterceptorState.RUNNING -> NetRed
                        InterceptorState.ERROR -> NetRed.copy(alpha = 0.7f)
                        else -> MaterialTheme.colorScheme.primary
                    },
                ),
            ) {
                Icon(
                    imageVector = when (interceptorState) {
                        InterceptorState.RUNNING -> Icons.Default.Stop
                        InterceptorState.STARTING, InterceptorState.STOPPING -> Icons.Default.HourglassBottom
                        InterceptorState.ERROR -> Icons.Default.Refresh
                        else -> Icons.Default.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (interceptorState) {
                        InterceptorState.IDLE -> "启动拦截"
                        InterceptorState.STARTING -> "VPN 授权中..."
                        InterceptorState.RUNNING -> "停止拦截"
                        InterceptorState.STOPPING -> "停止中..."
                        InterceptorState.ERROR -> "重试启动"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            // ── 统计卡片行 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard("总请求", formatCount(totalRequests), Modifier.weight(1f))
                ClickableStatCard("活跃应用", activeApps.toString(), Modifier.weight(1f), onClick = onActiveAppsClick)
                StatCard("已拦截", formatCount(interceptedCount), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── 最近请求标题 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "最近请求",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (recentPackets.isNotEmpty()) {
                    Text(
                        text = "${recentPackets.size} 条",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ── 请求列表 ──
            if (recentPackets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.WifiOff,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "暂无数据",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "启动拦截后开始捕获网络请求",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(recentPackets, key = { it.id }) { packet ->
                        PacketSummaryCard(
                            packet = packet,
                            onClick = { onPacketClick(packet.id) },
                        )
                    }
                }
            }
        }
    }
}

// ─── 统计卡片 ───

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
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
private fun ClickableStatCard(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// ─── 请求摘要卡片 ───

@Composable
private fun PacketSummaryCard(
    packet: CapturedPacket,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 方法标签
            val methodColor = when (packet.request.method.name) {
                "GET" -> NetGreen
                "POST" -> NetBlue
                "PUT" -> NetOrange
                "DELETE" -> NetRed
                "CONNECT" -> NetPurple
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                color = methodColor.copy(alpha = 0.15f),
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                Text(
                    text = packet.request.method.name,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = methodColor,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // 主机 + 路径
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = packet.request.host,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = packet.request.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // 状态码 + 延迟
            Column(horizontalAlignment = Alignment.End) {
                packet.response?.let { resp ->
                    val codeColor = when {
                        resp.statusCode < 300 -> Status2xx
                        resp.statusCode < 400 -> Status3xx
                        resp.statusCode < 500 -> Status4xx
                        else -> Status5xx
                    }
                    Text(
                        text = resp.statusCode.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = codeColor,
                    )
                }
                packet.latencyMs?.let { ms ->
                    Text(
                        text = "${ms}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
                if (packet.isMocked) {
                    Text(
                        text = "MOCK",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NetPurple,
                    )
                }
            }
        }
    }
}

/** 格式化数量（1000 → "1K"） */
private fun formatCount(count: Long): String = when {
    count < 1000 -> count.toString()
    count < 10000 -> "${"%.1f".format(count / 1000.0)}K"
    else -> "${count / 1000}K"
}
