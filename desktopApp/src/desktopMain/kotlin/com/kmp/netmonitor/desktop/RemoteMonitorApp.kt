package com.kmp.netmonitor.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmp.netmonitor.desktop.ui.ConnectionPanel
import com.kmp.netmonitor.desktop.ui.DashboardScreen
import com.kmp.netmonitor.desktop.ui.PacketListScreen
import com.kmp.netmonitor.desktop.ui.RuleListScreen
import com.kmp.netmonitor.desktop.ui.StatsScreen
import com.kmp.netmonitor.desktop.viewmodel.DashboardViewModel

/**
 * [Compose 教学] 桌面端远程监控主界面
 *
 * 知识点：
 * - Navigation/Routing：使用状态变量模拟 tab 切换
 * - Material3：颜色、排版、组件在桌面端同样可用
 * - Scaffold：提供顶栏 + 内容区域的布局骨架
 * - Row/Column：Compose 的基础线性布局
 */
enum class DesktopTab(val label: String, val icon: String) {
    DASHBOARD("总览", "📊"),
    PACKETS("数据包", "📦"),
    RULES("规则", "📋"),
    STATS("统计", "📈"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteMonitorApp(viewModel: DashboardViewModel) {
    val connectionState by viewModel.connectionState.collectAsState()
    val packets by viewModel.packets.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val stats by viewModel.trafficStats.collectAsState()
    val interceptorState by viewModel.interceptorState.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    var selectedTab by remember { mutableStateOf(DesktopTab.DASHBOARD) }
    val snackbarHostState = remember { SnackbarHostState() }

    // 显示提示消息
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Long)
            viewModel.clearStatusMessage()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF3B82F6),
            onPrimary = Color.White,
            secondary = Color(0xFF64748B),
            background = Color(0xFF0F172A),
            surface = Color(0xFF1E293B),
            onBackground = Color(0xFFE2E8F0),
            onSurface = Color(0xFFE2E8F0),
        ),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🔍 NetMonitor 远程控制台", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(16.dp))
                            Surface(
                                color = when {
                                    connectionState.isConnected -> Color(0xFF166534)
                                    connectionState is com.kmp.netmonitor.desktop.model.ConnectionUiState.Connecting -> Color(0xFF854D0E)
                                    else -> Color(0xFF7F1D1D)
                                },
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = connectionState.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF1E293B),
                        titleContentColor = Color.White,
                    ),
                )
            },
            bottomBar = {
                // 底部 Tab 导航
                NavigationBar(
                    containerColor = Color(0xFF1E293B),
                ) {
                    DesktopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Text(tab.icon, fontSize = 18.sp) },
                            label = { Text(tab.label, fontSize = 12.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color(0xFF3B82F6),
                                selectedTextColor = Color(0xFF3B82F6),
                                indicatorColor = Color(0xFF1E293B),
                            ),
                        )
                    }
                }
            },
            containerColor = Color(0xFF0F172A),
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp),
            ) {
                // 连接面板始终显示
                ConnectionPanel(
                    viewModel = viewModel,
                    isConnected = connectionState.isConnected,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))

                // Tab 内容区域
                Box(Modifier.weight(1f)) {
                    when (selectedTab) {
                        DesktopTab.DASHBOARD -> DashboardScreen(
                            interceptorState = interceptorState,
                            packetCount = packets.size,
                            stats = stats,
                            onToggleInterceptor = { viewModel.toggleInterceptor() },
                            modifier = Modifier.fillMaxSize(),
                        )
                        DesktopTab.PACKETS -> PacketListScreen(
                            packets = packets,
                            modifier = Modifier.fillMaxSize(),
                        )
                        DesktopTab.RULES -> RuleListScreen(
                            rules = rules,
                            onAddRule = { rule -> viewModel.addRule(rule) },
                            onDeleteRule = { id -> viewModel.deleteRule(id) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        DesktopTab.STATS -> StatsScreen(
                            uploadBytes = stats.first,
                            downloadBytes = stats.second,
                            packetCount = stats.third,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}
