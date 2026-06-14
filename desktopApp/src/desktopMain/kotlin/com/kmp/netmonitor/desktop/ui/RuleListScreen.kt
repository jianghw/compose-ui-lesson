package com.kmp.netmonitor.desktop.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmp.netmonitor.model.Rule
import com.kmp.netmonitor.model.RuleAction
import com.kmp.netmonitor.model.RuleCondition

/**
 * [Compose 教学] 规则管理页面
 *
 * 知识点：
 * - AlertDialog：Material3 对话框组件
 * - OutlinedTextField：带标签的输入框
 * - DropdownMenu：下拉选择菜单
 * - 状态提升：输入状态从 Composable 提升到调用者
 */
@Composable
fun RuleListScreen(
    rules: List<Rule>,
    onAddRule: (Rule) -> Unit,
    onDeleteRule: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        // 标题栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "拦截规则 (${rules.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFFE2E8F0),
            )
            Button(
                onClick = { showDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("+ 添加规则")
            }
        }

        Spacer(Modifier.height(8.dp))

        // 规则列表
        if (rules.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无规则，点击「添加规则」创建", color = Color(0xFF64748B))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(rules) { rule ->
                    RuleCard(rule = rule, onDelete = { onDeleteRule(rule.id) })
                }
            }
        }

        // 添加规则对话框
        if (showDialog) {
            AddRuleDialog(
                onDismiss = { showDialog = false },
                onConfirm = { rule ->
                    onAddRule(rule)
                    showDialog = false
                },
            )
        }
    }
}

@Composable
private fun RuleCard(rule: Rule, onDelete: () -> Unit) {
    val actionLabel = when (rule.action) {
        is RuleAction.Mock -> "Mock"
        is RuleAction.Block -> "阻断"
        is RuleAction.Delay -> "延迟"
        is RuleAction.Redirect -> "重定向"
        is RuleAction.ModifyRequest -> "修改"
        is RuleAction.PassThrough -> "放行"
        else -> "未知"
    }

    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 规则信息
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = rule.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White,
                    )
                    Spacer(Modifier.width(8.dp))
                    ActionBadge(actionLabel)
                    if (rule.enabled) {
                        Spacer(Modifier.width(4.dp))
                        ActionBadge("启用", Color(0xFF166534))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "目标: ${rule.condition.hostPatterns.joinToString(", ")}",
                    color = Color(0xFF64748B),
                    fontSize = 12.sp,
                )
                Text(
                    text = "优先级: ${rule.priority}",
                    color = Color(0xFF475569),
                    fontSize = 11.sp,
                )
            }

            // 删除按钮
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text("删除", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ActionBadge(label: String, bgColor: Color = Color(0xFF334155)) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(4.dp),
    ) {
        Text(
            text = label,
            color = Color(0xFFE2E8F0),
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRuleDialog(
    onDismiss: () -> Unit,
    onConfirm: (Rule) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var hostPattern by remember { mutableStateOf("*") }
    var pathPattern by remember { mutableStateOf("*") }
    var actionType by remember { mutableStateOf("mock") }
    var mockStatusCode by remember { mutableStateOf("200") }
    var mockBody by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加拦截规则") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("规则名称") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = hostPattern,
                    onValueChange = { hostPattern = it },
                    label = { Text("域名模式 (支持 *.example.com)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = pathPattern,
                    onValueChange = { pathPattern = it },
                    label = { Text("路径模式 (/api/*)") },
                    singleLine = true,
                )

                // 动作选择
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = actionType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("动作") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor(),
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        listOf("mock" to "Mock 响应", "block" to "阻断", "delay" to "延迟", "passthrough" to "放行").forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = { actionType = value; expanded = false },
                            )
                        }
                    }
                }

                // Mock 配置
                if (actionType == "mock") {
                    OutlinedTextField(
                        value = mockStatusCode,
                        onValueChange = { mockStatusCode = it },
                        label = { Text("Mock 状态码") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = mockBody,
                        onValueChange = { mockBody = it },
                        label = { Text("Mock Body (可选)") },
                        minLines = 2,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ruleAction = when (actionType) {
                        "block" -> RuleAction.Block
                        "delay" -> RuleAction.Delay(1000)
                        "passthrough" -> RuleAction.PassThrough
                        else -> RuleAction.Mock(
                            com.kmp.netmonitor.model.MockResponse(
                                statusCode = mockStatusCode.toIntOrNull() ?: 200,
                                bodyAsBase64 = mockBody.takeIf { it.isNotBlank() }?.let {
                                    java.util.Base64.getEncoder().encodeToString(it.toByteArray())
                                },
                            )
                        )
                    }
                    val rule = Rule(
                        id = System.currentTimeMillis(),
                        name = name.ifBlank { "Desktop Rule" },
                        enabled = true,
                        priority = 0,
                        condition = RuleCondition(
                            hostPatterns = listOf(hostPattern),
                            pathPatterns = listOf(pathPattern),
                        ),
                        action = ruleAction,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                    )
                    onConfirm(rule)
                },
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
