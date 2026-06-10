package com.kmp.netmonitor.ui.monitor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.HttpMethod

/**
 * [Compose 教学] 流量监控列表页面
 *
 * 知识点：
 * - LazyColumn：高效列表组件，只渲染可见项
 *   类似 RecyclerView，但 API 更简洁
 *   items()：遍历数据列表，每个元素渲染一个 Composable
 *   key：指定唯一键，帮助 Compose 识别列表项变化
 *   contentPadding：列表内边距
 * - remember：记忆状态，重组时不会重新创建
 * - mutableStateOf：创建可观察状态
 *   值变化时自动触发包含它的 Composable 重组
 * - derivedStateOf：派生状态，依赖值变化时才重新计算
 *   比在每次重组中计算更高效
 * - TextField：Material 3 输入框
 *   value：当前文本
 *   onValueChange：文本变化回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorScreen(
    packets: List<CapturedPacket> = emptyList(),
    onPacketClick: (Long) -> Unit = {},
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }

    // [教学] derivedStateOf：只在 searchQuery 或 packets 变化时重新过滤
    val filteredPackets by remember {
        derivedStateOf {
            if (searchQuery.isBlank()) packets
            else packets.filter { packet ->
                packet.request.host.contains(searchQuery, ignoreCase = true) ||
                packet.request.path.contains(searchQuery, ignoreCase = true) ||
                packet.appName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 搜索栏
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text("搜索域名、路径或应用名") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
        )

        // 请求列表
        if (filteredPackets.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (packets.isEmpty()) "暂无数据" else "无匹配结果",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(
                    items = filteredPackets,
                    key = { it.id },
                ) { packet ->
                    MonitorListItem(
                        packet = packet,
                        onClick = { onPacketClick(packet.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MonitorListItem(
    packet: CapturedPacket,
    onClick: () -> Unit,
) {
    Card(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 方法标签
            Surface(
                color = when (packet.request.method) {
                    HttpMethod.GET -> MaterialTheme.colorScheme.primaryContainer
                    HttpMethod.POST -> MaterialTheme.colorScheme.secondaryContainer
                    HttpMethod.PUT -> MaterialTheme.colorScheme.tertiaryContainer
                    HttpMethod.DELETE -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                Text(
                    text = packet.request.method.name,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${packet.request.host}${packet.request.path}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
                Row {
                    Text(
                        text = packet.appName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (packet.isMocked) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "MOCK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (packet.isModified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "MODIFIED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            // 状态码 + 延迟
            Column(horizontalAlignment = Alignment.End) {
                packet.response?.let { resp ->
                    Text(
                        text = resp.statusCode.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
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
