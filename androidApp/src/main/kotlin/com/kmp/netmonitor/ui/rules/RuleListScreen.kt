package com.kmp.netmonitor.ui.rules

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.model.Rule
import com.kmp.netmonitor.model.RuleAction

/**
 * [Compose 教学] 规则列表页面
 *
 * 知识点：
 * - FloatingActionButton：Material 3 浮动按钮，用于主要操作
 * - Scaffold 的 floatingActionButton 槽位
 * - Switch：Material 3 开关，onCheckedChange 回调
 * - DismissDirection / SwipeToDismiss：滑动删除
 *   MVP 简化：使用删除按钮替代滑动
 * - when 表达式：根据 RuleAction 类型显示不同摘要
 */
@Composable
fun RuleListScreen(
    rules: List<Rule> = emptyList(),
    onToggleRule: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteRule: (Long) -> Unit = {},
    onAddRule: () -> Unit = {},
    onEditRule: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (rules.isEmpty()) {
            // 空状态
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Default.Rule,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "暂无规则",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "点击右下角按钮添加规则",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = rules, key = { it.id }) { rule ->
                    RuleCard(
                        rule = rule,
                        onToggle = { enabled -> onToggleRule(rule.id, enabled) },
                        onDelete = { onDeleteRule(rule.id) },
                        onClick = { onEditRule(rule.id) },
                    )
                }
            }
        }

        // FAB
        FloatingActionButton(
            onClick = onAddRule,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = "添加规则")
        }
    }
}

@Composable
private fun RuleCard(
    rule: Rule,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
) {
    Card(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 动作图标
            Icon(
                imageVector = when (rule.action) {
                    is RuleAction.Block -> Icons.Default.Block
                    is RuleAction.Mock -> Icons.Default.Science
                    is RuleAction.Redirect -> Icons.Default.SwapHoriz
                    is RuleAction.Delay -> Icons.Default.Schedule
                    is RuleAction.ModifyRequest -> Icons.Default.Edit
                    is RuleAction.PassThrough -> Icons.Default.CheckCircle
                },
                contentDescription = null,
                tint = if (rule.enabled) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (rule.enabled) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = summarizeCondition(rule),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = summarizeAction(rule.action),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            // 启用/禁用开关
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
            )

            // 删除按钮
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun summarizeCondition(rule: Rule): String {
    val parts = mutableListOf<String>()
    if (rule.condition.hostPatterns.isNotEmpty()) parts.add("域名: ${rule.condition.hostPatterns.joinToString()}")
    if (rule.condition.pathPatterns.isNotEmpty()) parts.add("路径: ${rule.condition.pathPatterns.joinToString()}")
    if (rule.condition.methodFilters.isNotEmpty()) parts.add("方法: ${rule.condition.methodFilters.joinToString()}")
    if (rule.condition.appFilters.isNotEmpty()) parts.add("应用: ${rule.condition.appFilters.joinToString()}")
    return if (parts.isEmpty()) "所有请求" else parts.joinToString(" & ")
}

private fun summarizeAction(action: RuleAction): String = when (action) {
    is RuleAction.Block -> "阻断"
    is RuleAction.Mock -> "Mock ${action.response.statusCode}"
    is RuleAction.Redirect -> "重定向 → ${action.targetHost}:${action.targetPort}"
    is RuleAction.Delay -> "延迟 ${action.delayMs}ms"
    is RuleAction.ModifyRequest -> "修改请求"
    is RuleAction.PassThrough -> "放行"
}
