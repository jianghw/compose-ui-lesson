package com.kmp.netmonitor.android.permission

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * [Compose 教学] 权限引导页面
 *
 * 知识点：
 * - Column：垂直排列，modifier 控制间距和填充
 * - verticalScroll：添加滚动，内容超出屏幕时可滚动
 *   rememberScrollState()：记住滚动位置
 * - Card：Material 3 卡片容器，自动带圆角和阴影
 * - Icon + Text：图标 + 文字的组合，Material 3 标准用法
 * - Button(onClick)：点击事件处理
 *   在 Compose 中，点击是 lambda 回调，不是 XML 中的 setOnClickListener
 * - LocalContext.current：获取 Android Context
 *   Compose 中访问 Context 的标准方式
 */
@Composable
fun PermissionGuideScreen(
    onVpnAuthorized: () -> Unit,
    onAllGranted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isVpnAuthorized = PermissionManager.isVpnAuthorized(context)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 标题
        Text(
            text = "权限设置",
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = "NetMonitor 需要以下权限才能正常工作",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(8.dp))

        // VPN 授权卡片
        PermissionCard(
            icon = Icons.Default.VpnKey,
            title = "VPN 授权",
            description = "拦截网络流量需要 VPN 权限。系统会弹出授权对话框。",
            isGranted = isVpnAuthorized,
            onGrant = onVpnAuthorized,
        )

        // 通知权限卡片
        PermissionCard(
            icon = Icons.Default.Notifications,
            title = "通知权限",
            description = "前台服务需要显示通知，以保持 VPN 连接稳定运行。",
            isGranted = true, // MVP: 简化处理
            onGrant = {},
        )

        // 证书安装卡片
        PermissionCard(
            icon = Icons.Default.Security,
            title = "CA 证书（HTTPS 拦截）",
            description = "拦截 HTTPS 流量需要安装自签 CA 证书。此功能为可选。",
            isGranted = false,
            onGrant = {},
        )

        Spacer(modifier = Modifier.weight(1f))

        // 继续按钮
        Button(
            onClick = onAllGranted,
            modifier = Modifier.fillMaxWidth(),
            enabled = isVpnAuthorized,
        ) {
            Text("继续")
        }
    }
}

@Composable
private fun PermissionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    onGrant: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isGranted) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isGranted) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "已授权",
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                TextButton(onClick = onGrant) {
                    Text("授权")
                }
            }
        }
    }
}
