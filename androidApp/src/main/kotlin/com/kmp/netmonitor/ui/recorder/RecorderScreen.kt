package com.kmp.netmonitor.ui.recorder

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

/**
 * [Compose 教学] 录制回放页面
 *
 * 知识点：
 * - FloatingActionButton：悬浮按钮，常用于页面的主要操作
 * - LazyColumn + items：懒加载列表
 * - Icon + IconButton：Material3 图标按钮
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecorderScreen(
    sessions: List<RecordedUiSession>,
    isRecording: Boolean = false,
    onStartRecording: (String) -> Unit = {},
    onStopRecording: () -> Unit = {},
    onReplay: (RecordedUiSession) -> Unit = {},
    onDelete: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showNameDialog by remember { mutableStateOf(false) }
    var sessionName by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        // 录制控制栏
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("录制状态", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (isRecording) "● 录制中" else "○ 未录制",
                        color = if (isRecording) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (isRecording) {
                    FilledTonalButton(
                        onClick = onStopRecording,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("停止录制")
                    }
                } else {
                    Button(onClick = { showNameDialog = true }) {
                        Icon(Icons.Default.FiberManualRecord, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("开始录制")
                    }
                }
            }
        }

        // 录制列表
        Text(
            text = "录制会话 (${sessions.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))

        if (sessions.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无录制会话", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sessions, key = { it.name }) { session ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(session.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${session.packetCount} 个请求 · ${session.durationText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onReplay(session) }) {
                                Icon(Icons.Default.PlayArrow, "回放", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDelete(session.name) }) {
                                Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    // 命名对话框
    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("录制会话名称") },
            text = {
                OutlinedTextField(
                    value = sessionName,
                    onValueChange = { sessionName = it },
                    label = { Text("名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (sessionName.isNotBlank()) {
                        onStartRecording(sessionName)
                        sessionName = ""
                        showNameDialog = false
                    }
                }) { Text("开始录制") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("取消") }
            },
        )
    }
}

/** UI 层录制的会话数据 */
data class RecordedUiSession(
    val name: String,
    val packetCount: Int,
    val durationText: String,
)
