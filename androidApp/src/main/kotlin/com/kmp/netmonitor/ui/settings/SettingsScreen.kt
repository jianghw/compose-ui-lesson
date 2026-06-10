package com.kmp.netmonitor.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * [Compose 教学] 设置页面
 *
 * 知识点：
 * - Switch：开关控件，onCheckedChange 回调
 * - 分组 Card：将相关设置放在同一个卡片中
 * - remember + mutableStateOf：管理开关状态
 * - Slider：滑块控件，onValueChange 回调
 * - Text + description：每个设置项有标题和描述
 */
@Composable
fun SettingsScreen(
    vpnRunning: Boolean = false,
    onToggleVpn: (Boolean) -> Unit = {},
    onClearData: () -> Unit = {},
    onExportData: () -> Unit = {},
    onInstallCert: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var autoStart by remember { mutableStateOf(false) }
    var cacheSize by remember { mutableStateOf(500f) }
    var showNotifications by remember { mutableStateOf(true) }
    var captureHttps by remember { mutableStateOf(false) }
    var showConfirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // VPN 设置
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("VPN 拦截", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitch(
                    title = "启用拦截",
                    description = if (vpnRunning) "VPN 运行中" else "VPN 未启动",
                    checked = vpnRunning,
                    onCheckedChange = onToggleVpn,
                )
                SettingSwitch(
                    title = "开机自启动",
                    description = "设备启动时自动开启拦截",
                    checked = autoStart,
                    onCheckedChange = { autoStart = it },
                )
            }
        }

        // 拦截设置
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("拦截配置", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitch(
                    title = "HTTPS 拦截",
                    description = "需要安装 CA 证书（实验性功能）",
                    checked = captureHttps,
                    onCheckedChange = { captureHttps = it },
                )
                Text("内存缓存大小: ${cacheSize.toInt()} 条", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = cacheSize,
                    onValueChange = { cacheSize = it },
                    valueRange = 100f..2000f,
                    steps = 9,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 通知设置
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("通知", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SettingSwitch(
                    title = "显示通知",
                    description = "拦截运行时显示状态通知",
                    checked = showNotifications,
                    onCheckedChange = { showNotifications = it },
                )
            }
        }

        // 数据管理
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("数据管理", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onExportData,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("导出数据")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showConfirmClear = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("清除所有数据")
                }
            }
        }

        // 证书管理
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("证书管理", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onInstallCert,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("安装 CA 证书")
                }
                Text(
                    text = "安装后可拦截 HTTPS 流量。证书仅在本地使用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 关于
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("关于", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text("NetMonitor v1.0.0 (MVP)", style = MaterialTheme.typography.bodySmall)
                Text("KMP 网络监控工具", style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    // 清除确认对话框
    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("确认清除") },
            text = { Text("将清除所有捕获的数据和规则，此操作不可撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearData()
                        showConfirmClear = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
