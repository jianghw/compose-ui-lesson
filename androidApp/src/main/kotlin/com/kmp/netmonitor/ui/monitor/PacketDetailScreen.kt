package com.kmp.netmonitor.ui.monitor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.model.CapturedPacket

/**
 * [Compose 教学] 数据包详情页面
 *
 * 知识点：
 * - verticalScroll + rememberScrollState()：添加垂直滚动
 *   内容超出屏幕时可滚动
 *   与 LazyColumn 区别：verticalScroll 一次性渲染所有内容
 *   适合内容不多的详情页，LazyColumn 适合长列表
 * - Card：分组展示信息（请求/响应/标记）
 * - Text 的 maxLines / overflow：控制文本溢出
 * - Arrangement.spacedBy：子组件之间的固定间距
 */
@Composable
fun PacketDetailScreen(
    packet: CapturedPacket?,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (packet == null) {
        Box(modifier = modifier.fillMaxSize()) {
            Text("数据包不存在", color = MaterialTheme.colorScheme.error)
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 标记
        if (packet.isMocked || packet.isModified) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (packet.isMocked) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text("MOCK", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                if (packet.isModified) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text("MODIFIED", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
        }

        // 请求信息
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("请求", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(4.dp))
                DetailRow("方法", packet.request.method.name)
                DetailRow("URL", packet.request.fullPath)
                DetailRow("Host", packet.request.host)
                DetailRow("路径", packet.request.path)
                DetailRow("Content-Type", packet.request.contentType ?: "无")
                DetailRow("Body 大小", "${packet.request.bodySize} bytes")
            }
        }

        // 请求头
        if (packet.request.headers.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("请求头", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    packet.request.headers.forEach { (key, value) ->
                        DetailRow(key, value)
                    }
                }
            }
        }

        // 响应信息
        packet.response?.let { response ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("响应", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    DetailRow("状态码", response.statusCode.toString())
                    DetailRow("状态信息", response.statusMessage)
                    DetailRow("Content-Type", response.contentType ?: "无")
                    DetailRow("Body 大小", "${response.bodySize} bytes")
                    response.tlsVersion?.let { DetailRow("TLS 版本", it) }
                }
            }

            // 响应头
            if (response.headers.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("响应头", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        response.headers.forEach { (key, value) ->
                            DetailRow(key, value)
                        }
                    }
                }
            }
        }

        // 元信息
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("元信息", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(4.dp))
                DetailRow("应用", "${packet.appName} (${packet.appId})")
                DetailRow("时间", formatTimestamp(packet.timestamp))
                packet.latencyMs?.let { DetailRow("延迟", "${it}ms") }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
        )
    }
}

private fun formatTimestamp(timestamp: Long): String {
    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.getDefault())
    return sdf.format(java.util.Date(timestamp))
}
