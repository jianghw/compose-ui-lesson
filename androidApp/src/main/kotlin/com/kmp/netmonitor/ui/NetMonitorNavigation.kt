package com.kmp.netmonitor.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kmp.netmonitor.NetMonitorApp
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.HostStats
import com.kmp.netmonitor.model.TrafficStats
import com.kmp.netmonitor.service.NetMonitorVpnService
import com.kmp.netmonitor.ui.dashboard.DashboardScreen
import com.kmp.netmonitor.ui.dashboard.DashboardViewModel
import com.kmp.netmonitor.ui.monitor.MonitorScreen
import com.kmp.netmonitor.ui.monitor.MonitorViewModel
import com.kmp.netmonitor.ui.monitor.PacketDetailScreen
import com.kmp.netmonitor.ui.recorder.RecorderScreen
import com.kmp.netmonitor.ui.rules.RuleEditScreen
import com.kmp.netmonitor.ui.rules.RuleListScreen
import com.kmp.netmonitor.ui.settings.SettingsScreen
import com.kmp.netmonitor.ui.stats.StatsScreen

// ─── 路由 ───
object Routes {
    const val DASHBOARD = "dashboard"
    const val MONITOR = "monitor"
    const val PACKET_DETAIL = "packet_detail/{packetId}"
    const val ACTIVE_APPS = "active_apps"
    const val RULES = "rules"
    const val RULE_EDIT = "rule_edit/{ruleId}"
    const val RULE_NEW = "rule_edit/new"
    const val RECORDER = "recorder"
    const val STATS = "stats"
    const val SETTINGS = "settings"
}

data class BottomNavItem(val route: String, val label: String, val icon: ImageVector)

val bottomNavItems = listOf(
    BottomNavItem(Routes.DASHBOARD, "总览", Icons.Default.Dashboard),
    BottomNavItem(Routes.MONITOR, "监控", Icons.Default.Monitor),
    BottomNavItem(Routes.RULES, "规则", Icons.Default.Rule),
    BottomNavItem(Routes.RECORDER, "录制", Icons.Default.Videocam),
    BottomNavItem(Routes.STATS, "统计", Icons.Default.BarChart),
    BottomNavItem(Routes.SETTINGS, "设置", Icons.Default.Settings),
)

/** VPN 状态全局持有 */
object VpnStateHolder {
    var state by mutableStateOf(InterceptorState.IDLE)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetMonitorNavigation() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val context = LocalContext.current

    val app = context.applicationContext as NetMonitorApp
    val repository = app.repository as? AndroidCaptureRepository ?: AndroidCaptureRepository()
    val allPackets by repository.recentPackets.collectAsState()

    val showBottomBar = bottomNavItems.any { item ->
        currentDestination?.hierarchy?.any { it.route == item.route } == true
    }

    val interceptorState = VpnStateHolder.state

    val (rules, setRules) = remember { mutableStateOf(listOf<com.kmp.netmonitor.model.Rule>()) }

    // VPN 授权回调
    val vpnAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val intent = Intent(context, NetMonitorVpnService::class.java).apply {
                action = NetMonitorVpnService.ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } else {
            VpnStateHolder.state = InterceptorState.IDLE
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            selected = currentDestination?.hierarchy?.any {
                                it.route == item.route
                            } == true,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.padding(innerPadding),
        ) {
            // ─── 首页 ───
            composable(Routes.DASHBOARD) {
                val vm: DashboardViewModel = viewModel(
                    factory = SimpleFactory { DashboardViewModel(repository) }
                )
                val recentPackets by vm.recentPackets.collectAsState()
                val totalRequests by vm.totalRequests.collectAsState()
                val activeApps by vm.activeApps.collectAsState()
                val interceptedCount by vm.interceptedCount.collectAsState()

                DashboardScreen(
                    interceptorState = interceptorState,
                    totalRequests = totalRequests,
                    activeApps = activeApps,
                    interceptedCount = interceptedCount,
                    recentPackets = recentPackets,
                    onStartIntercept = {
                        VpnStateHolder.state = InterceptorState.STARTING
                        val prepareIntent = VpnService.prepare(context)
                        if (prepareIntent != null) {
                            vpnAuthLauncher.launch(prepareIntent)
                        } else {
                            val intent = Intent(context, NetMonitorVpnService::class.java).apply {
                                action = NetMonitorVpnService.ACTION_START
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                context.startForegroundService(intent)
                            } else {
                                context.startService(intent)
                            }
                        }
                    },
                    onStopIntercept = {
                        VpnStateHolder.state = InterceptorState.STOPPING
                        Intent(context, NetMonitorVpnService::class.java).apply {
                            action = NetMonitorVpnService.ACTION_STOP
                        }.also { context.startService(it) }
                    },
                    onPacketClick = { navController.navigate("packet_detail/$it") },
                    onActiveAppsClick = { navController.navigate(Routes.ACTIVE_APPS) },
                )
            }

            // ─── 监控 ───
            composable(Routes.MONITOR) {
                val vm: MonitorViewModel = viewModel(
                    factory = SimpleFactory { MonitorViewModel(repository) }
                )
                val packets by vm.filteredPackets.collectAsState()
                MonitorScreen(
                    packets = packets,
                    onPacketClick = { navController.navigate("packet_detail/$it") },
                    onRefresh = { vm.refresh() },
                )
            }

            // ─── 活跃应用 ───
            composable(Routes.ACTIVE_APPS) {
                val pm = context.packageManager
                val apps = buildAppList(allPackets, pm)
                AppsScreen(apps = apps, pm = pm, onBack = { navController.popBackStack() })
            }

            // ─── 详情 ───
            composable(
                route = Routes.PACKET_DETAIL,
                arguments = listOf(navArgument("packetId") { type = NavType.LongType }),
            ) { entry ->
                val packet = allPackets.find { it.id == entry.arguments?.getLong("packetId") ?: 0L }
                PacketDetailScreen(packet = packet, onBack = { navController.popBackStack() })
            }

            // ─── 规则列表 ───
            composable(Routes.RULES) {
                RuleListScreen(
                    rules = rules,
                    onEditRule = { navController.navigate("rule_edit/$it") },
                    onAddRule = { navController.navigate(Routes.RULE_NEW) },
                    onToggleRule = { id, enabled ->
                        setRules(rules.map { if (it.id == id) it.copy(enabled = enabled) else it })
                    },
                    onDeleteRule = { id -> setRules(rules.filter { it.id != id }) },
                )
            }

            // ─── 规则编辑 ───
            composable(
                route = Routes.RULE_EDIT,
                arguments = listOf(navArgument("ruleId") { type = NavType.StringType }),
            ) { entry ->
                val ruleId = entry.arguments?.getString("ruleId") ?: "new"
                val isNew = ruleId == "new"
                val rule = if (isNew) null else rules.find { it.id.toString() == ruleId }
                RuleEditScreen(
                    rule = rule,
                    onSave = { saved ->
                        setRules(if (isNew) rules + saved else rules.map { if (it.id == saved.id) saved else it })
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            // ─── 录制回放 ───
            composable(Routes.RECORDER) {
                val recorderVm: com.kmp.netmonitor.ui.recorder.RecorderViewModel = viewModel(
                    factory = SimpleFactory {
                        com.kmp.netmonitor.ui.recorder.RecorderViewModel(repository, app.mockEngine)
                    }
                )
                val sessions by recorderVm.sessions.collectAsState()
                val isRecording by recorderVm.isRecording.collectAsState()
                RecorderScreen(
                    sessions = sessions,
                    isRecording = isRecording,
                    onStartRecording = { name -> recorderVm.startRecording(name) },
                    onStopRecording = { recorderVm.stopRecording() },
                    onReplay = { session -> recorderVm.replay(session.name) },
                    onDelete = { name -> recorderVm.delete(name) },
                )
            }

            // ─── 统计 ───
            composable(Routes.STATS) {
                val vm: com.kmp.netmonitor.ui.stats.StatsViewModel = viewModel(
                    factory = SimpleFactory { com.kmp.netmonitor.ui.stats.StatsViewModel(repository) }
                )
                val stats by vm.stats.collectAsState()
                val totalRequests by vm.totalRequests.collectAsState()
                val totalUpload by vm.totalUpload.collectAsState()
                val totalDownload by vm.totalDownload.collectAsState()
                StatsScreen(
                    stats = stats,
                    totalRequests = totalRequests,
                    totalUpload = totalUpload,
                    totalDownload = totalDownload,
                )
            }

            // ─── 设置 ───
            composable(Routes.SETTINGS) {
                val certManager = app.certificateManager
                val vm: com.kmp.netmonitor.ui.settings.SettingsViewModel = viewModel(
                    factory = SimpleFactory {
                        com.kmp.netmonitor.ui.settings.SettingsViewModel(repository, certManager)
                    }
                )
                val vpnRunning by vm.vpnRunning.collectAsState()
                val caInitialized by vm.caInitialized.collectAsState()
                val caCertPem by vm.caCertPem.collectAsState()
                val exportData by vm.exportData.collectAsState()

                // 导出数据写入 Downloads
                LaunchedEffect(exportData) {
                    val json = exportData ?: return@LaunchedEffect
                    try {
                        if (Build.VERSION.SDK_INT >= 29) {
                            val values = android.content.ContentValues().apply {
                                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, "NetMonitor-Export.json")
                                put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/json")
                                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                            }
                            val uri = context.contentResolver.insert(
                                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                            )
                            if (uri != null) {
                                context.contentResolver.openOutputStream(uri)?.use {
                                    it.write(json.toByteArray())
                                }
                                android.util.Log.d("Export", "导出成功")
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("Export", "导出失败: ${e.message}")
                    }
                }

                SettingsScreen(
                    vpnRunning = vpnRunning,
                    caInitialized = caInitialized,
                    caCertPem = caCertPem,
                    onToggleVpn = { enable ->
                        if (enable) {
                            val pi = VpnService.prepare(context)
                            if (pi != null) vpnAuthLauncher.launch(pi)
                            else {
                                Intent(context, NetMonitorVpnService::class.java).apply {
                                    action = NetMonitorVpnService.ACTION_START
                                }.also {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                                        context.startForegroundService(it) else context.startService(it)
                                }
                            }
                        } else {
                            Intent(context, NetMonitorVpnService::class.java).apply {
                                action = NetMonitorVpnService.ACTION_STOP
                            }.also { context.startService(it) }
                        }
                    },
                    onClearData = { vm.clearData() },
                    onExportData = { vm.exportPackets() },
                    onInstallCert = {
                        val pem = caCertPem
                        if (pem != null && pem.length > 100) {
                            try {
                                if (Build.VERSION.SDK_INT >= 29) {
                                    val values = android.content.ContentValues().apply {
                                        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, "NetMonitor-CA.crt")
                                        put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/x-x509-ca-cert")
                                        put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                                    }
                                    val uri = context.contentResolver.insert(
                                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                                    )
                                    if (uri != null) {
                                        context.contentResolver.openOutputStream(uri)?.use {
                                            it.write(pem.toByteArray())
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                android.util.Log.e("CertInstall", "MediaStore 写入失败: ${e.message}")
                            }
                            Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }.also { context.startActivity(it) }
                        }
                    },
                )
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
// 数据类 & 页面
// ══════════════════════════════════════════════════════════════

/** 应用信息 */
data class AppInfo(
    val name: String,
    val appId: String,
    val requestCount: Int,
    val interceptedCount: Int,
    val isPackageName: Boolean = false,
)

/** 从包名解析可读应用名 */
private fun resolveAppLabel(pm: PackageManager, packageName: String): String? {
    return try {
        val ai = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(ai)?.toString()
    } catch (_: Exception) {
        null
    }
}

/** 构建应用列表（按 appId 分组 + 尝试解析真实名称） */
private fun buildAppList(packets: List<CapturedPacket>, pm: PackageManager): List<AppInfo> {
    val byApp = packets.groupBy { it.appId }
    return byApp.map { (appId, pkts) ->
        val label = resolveAppLabel(pm, appId)
        AppInfo(
            name = label ?: appId,
            appId = appId,
            requestCount = pkts.size,
            interceptedCount = pkts.count { it.isMocked || it.isModified },
            isPackageName = label != null,
        )
    }.sortedByDescending { it.requestCount }
}

/** 活跃应用列表页面 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(
    apps: List<AppInfo> = emptyList(),
    pm: PackageManager,
    onBack: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("活跃应用") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        if (apps.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无应用数据", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(apps, key = { it.appId }) { app ->
                    val iconPainter = remember(app.appId) {
                        try {
                            val drawable = pm.getApplicationIcon(app.appId)
                            if (drawable is BitmapDrawable) {
                                BitmapPainter(drawable.bitmap.asImageBitmap())
                            } else null
                        } catch (_: Exception) { null }
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // 应用图标
                            if (iconPainter != null) {
                                Icon(
                                    painter = iconPainter,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(MaterialTheme.shapes.medium),
                                )
                            } else {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Android,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = if (app.isPackageName) app.appId else "来源: ${app.appId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${app.requestCount} 请求",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (app.interceptedCount > 0) {
                                    Text(
                                        text = "${app.interceptedCount} 已拦截",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 简化 ViewModelProvider.Factory */
private class SimpleFactory<T : ViewModel>(private val create: () -> T) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
}

/** 构建 TrafficStats */
private fun buildTrafficStats(packets: List<CapturedPacket>): List<TrafficStats> {
    val now = System.currentTimeMillis()
    val byApp = packets.groupBy { it.appId }
    return byApp.map { (appId, pktList) ->
        val first = pktList.first()
        TrafficStats(
            appId = appId,
            appName = first.appName,
            totalRequests = pktList.size.toLong(),
            totalUploadBytes = pktList.sumOf { it.request.bodySize ?: 0L },
            totalDownloadBytes = pktList.sumOf { it.response?.bodySize ?: 0L },
            periodStart = pktList.minOfOrNull { it.timestamp } ?: now,
            periodEnd = pktList.maxOfOrNull { it.timestamp } ?: now,
            statsByHost = pktList.groupBy { it.request.host }.map { (host, hp) ->
                HostStats(host, hp.size.toLong(),
                    hp.sumOf { it.request.bodySize ?: 0L },
                    hp.sumOf { it.response?.bodySize ?: 0L })
            }.associateBy { it.host },
        )
    }
}
