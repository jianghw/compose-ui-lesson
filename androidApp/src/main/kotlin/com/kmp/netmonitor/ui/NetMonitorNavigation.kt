package com.kmp.netmonitor.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

/**
 * [Compose 教学] 导航定义
 *
 * 知识点：
 * - 底部导航栏 + NavHost：Material 3 标准导航模式
 * - NavHost：导航容器，管理页面切换和路由
 * - rememberNavController()：创建并记住导航控制器
 *   remember：Compose 的状态记忆，重组时不会重新创建
 * - composable("route")：注册路由对应的页面 Composable
 * - navArgument：传递参数（如数据包 ID）
 * - BottomNavigation：底部导航栏，Material 3 标准组件
 * - currentBackStackEntryAsState()：订阅当前路由状态
 *   路由变化时自动触发 Compose 重组，更新导航栏选中项
 */

/** 路由常量 */
object Routes {
    const val DASHBOARD = "dashboard"
    const val MONITOR = "monitor"
    const val PACKET_DETAIL = "packet_detail/{packetId}"
    const val RULES = "rules"
    const val RULE_EDIT = "rule_edit/{ruleId}"
    const val RULE_NEW = "rule_edit/new"
    const val STATS = "stats"
    const val SETTINGS = "settings"
}

/** 底部导航项 */
data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

val bottomNavItems = listOf(
    BottomNavItem(Routes.DASHBOARD, "总览", Icons.Default.Dashboard),
    BottomNavItem(Routes.MONITOR, "监控", Icons.Default.Monitor),
    BottomNavItem(Routes.RULES, "规则", Icons.Default.Rule),
    BottomNavItem(Routes.STATS, "统计", Icons.Default.BarChart),
    BottomNavItem(Routes.SETTINGS, "设置", Icons.Default.Settings),
)

/**
 * [Compose 教学] 主导航 Composable
 *
 * 知识点：
 * - Scaffold：Material 3 脚手架，提供标准布局结构
 *   包含 TopAppBar、BottomBar、FloatingActionButton、内容区域
 * - Modifier.padding(innerPadding)：Scaffold 计算的内部边距
 *   避免内容被 TopBar/BottomBar 遮挡
 * - NavHost(startDestination)：设置起始路由
 * - composable(route)：路由 → 页面的映射
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetMonitorNavigation() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // 判断是否显示底部导航栏（详情页/编辑页不显示）
    val showBottomBar = bottomNavItems.any { item ->
        currentDestination?.hierarchy?.any { it.route == item.route } == true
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
                                    // 避免重复创建相同路由的实例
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
            composable(Routes.DASHBOARD) {
                DashboardScreenPlaceholder()
            }
            composable(Routes.MONITOR) {
                MonitorScreenPlaceholder()
            }
            composable(
                route = Routes.PACKET_DETAIL,
                arguments = listOf(navArgument("packetId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val packetId = backStackEntry.arguments?.getLong("packetId") ?: 0L
                PacketDetailScreenPlaceholder(packetId)
            }
            composable(Routes.RULES) {
                RuleListScreenPlaceholder()
            }
            composable(
                route = Routes.RULE_EDIT,
                arguments = listOf(navArgument("ruleId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val ruleId = backStackEntry.arguments?.getString("ruleId") ?: "new"
                RuleEditScreenPlaceholder(ruleId)
            }
            composable(Routes.STATS) {
                StatsScreenPlaceholder()
            }
            composable(Routes.SETTINGS) {
                SettingsScreenPlaceholder()
            }
        }
    }
}

// --- MVP 占位页面（后续 Task 9 替换为完整实现） ---

@Composable
private fun DashboardScreenPlaceholder() {
    Surface {
        Text("总览页面 - 待实现", modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun MonitorScreenPlaceholder() {
    Surface {
        Text("监控页面 - 待实现", modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun PacketDetailScreenPlaceholder(packetId: Long) {
    Surface {
        Text("数据包详情 #$packetId - 待实现", modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun RuleListScreenPlaceholder() {
    Surface {
        Text("规则列表 - 待实现", modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun RuleEditScreenPlaceholder(ruleId: String) {
    Surface {
        Text("规则编辑 $ruleId - 待实现", modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun StatsScreenPlaceholder() {
    Surface {
        Text("统计页面 - 待实现", modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun SettingsScreenPlaceholder() {
    Surface {
        Text("设置页面 - 待实现", modifier = Modifier.padding(16.dp))
    }
}
