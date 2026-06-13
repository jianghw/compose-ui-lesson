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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.HttpMethod
import com.kmp.netmonitor.ui.theme.*

/**
 * [Compose 教学] 流量监控列表页面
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("流量监控") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Column(modifier = modifier.padding(padding).fillMaxSize()) {
            // 搜索栏
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("搜索域名、路径...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "清除")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )

            // 列表
            if (filteredPackets.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.SearchOff,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (packets.isEmpty()) "暂无捕获数据"
                                   else "无匹配结果",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(
                        items = filteredPackets,
                        key = { it.id },
                    ) { packet ->
                        MonitorListItem(packet = packet, onClick = { onPacketClick(packet.id) })
                    }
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
    Card(
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 方法标签
            val (methodColor, methodBg) = when (packet.request.method) {
                HttpMethod.GET -> NetGreen to NetGreen.copy(alpha = 0.12f)
                HttpMethod.POST -> NetBlue to NetBlue.copy(alpha = 0.12f)
                HttpMethod.PUT -> NetOrange to NetOrange.copy(alpha = 0.12f)
                HttpMethod.DELETE -> NetRed to NetRed.copy(alpha = 0.12f)
                HttpMethod.CONNECT -> NetPurple to NetPurple.copy(alpha = 0.12f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
            }
            Surface(
                color = methodBg,
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                Text(
                    text = packet.request.method.name,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = methodColor,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // URL
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = packet.request.host,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = packet.request.path,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 标记 + 状态码
            Column(horizontalAlignment = Alignment.End) {
                if (packet.isMocked) {
                    Surface(
                        color = NetPurple.copy(alpha = 0.15f),
                        shape = MaterialTheme.shapes.extraSmall,
                    ) {
                        Text(
                            text = "MOCK",
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = NetPurple,
                        )
                    }
                }
                if (packet.isModified) {
                    Surface(
                        color = NetOrange.copy(alpha = 0.15f),
                        shape = MaterialTheme.shapes.extraSmall,
                    ) {
                        Text(
                            text = "MOD",
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = NetOrange,
                        )
                    }
                }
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
                        fontFamily = FontFamily.Monospace,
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
            }
        }
    }
}
