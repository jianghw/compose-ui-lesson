package com.kmp.netmonitor.ui.rules

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.model.*

/**
 * [Compose 教学] 规则编辑页面
 *
 * 知识点：
 * - 表单 UI：TextField + DropdownMenu + Switch 等输入组件
 * - remember + mutableStateOf：管理表单状态
 * - when 表达式：根据选择的动作类型显示不同表单
 * - Arrangement.spacedBy：统一间距
 * - Modifier.fillMaxWidth()：填满宽度
 */
@Composable
fun RuleEditScreen(
    rule: Rule? = null,
    onSave: (Rule) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // 表单状态
    var name by remember { mutableStateOf(rule?.name ?: "") }
    var hostPattern by remember { mutableStateOf(rule?.condition?.hostPatterns?.firstOrNull() ?: "") }
    var pathPattern by remember { mutableStateOf(rule?.condition?.pathPatterns?.firstOrNull() ?: "") }
    var selectedMethod by remember { mutableStateOf(rule?.condition?.methodFilters?.firstOrNull() ?: HttpMethod.GET) }
    var actionType by remember { mutableStateOf(rule?.action?.let { actionToType(it) } ?: "block") }
    var mockStatusCode by remember { mutableStateOf((rule?.action as? RuleAction.Mock)?.response?.statusCode?.toString() ?: "200") }
    var mockBody by remember { mutableStateOf((rule?.action as? RuleAction.Mock)?.response?.bodyAsBase64 ?: "") }
    var redirectHost by remember { mutableStateOf((rule?.action as? RuleAction.Redirect)?.targetHost ?: "") }
    var redirectPort by remember { mutableStateOf((rule?.action as? RuleAction.Redirect)?.targetPort?.toString() ?: "8080") }
    var delayMs by remember { mutableStateOf((rule?.action as? RuleAction.Delay)?.delayMs?.toString() ?: "1000") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 规则名称
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("规则名称") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Text("匹配条件", style = MaterialTheme.typography.titleSmall)

        // 域名模式
        OutlinedTextField(
            value = hostPattern,
            onValueChange = { hostPattern = it },
            label = { Text("域名模式（如 *.example.com）") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        // 路径模式
        OutlinedTextField(
            value = pathPattern,
            onValueChange = { pathPattern = it },
            label = { Text("路径模式（如 /api/**）") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        // HTTP 方法选择
        Text("HTTP 方法", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HttpMethod.entries.forEach { method ->
                FilterChip(
                    selected = selectedMethod == method,
                    onClick = { selectedMethod = method },
                    label = { Text(method.name) },
                )
            }
        }

        HorizontalDivider()

        Text("动作类型", style = MaterialTheme.typography.titleSmall)

        // 动作类型选择
        val actionTypes = listOf("block" to "阻断", "mock" to "模拟", "redirect" to "重定向", "delay" to "延迟", "pass" to "放行")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            actionTypes.forEach { (key, label) ->
                FilterChip(
                    selected = actionType == key,
                    onClick = { actionType = key },
                    label = { Text(label) },
                )
            }
        }

        // 根据动作类型显示额外配置
        when (actionType) {
            "mock" -> {
                OutlinedTextField(
                    value = mockStatusCode,
                    onValueChange = { mockStatusCode = it },
                    label = { Text("状态码") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = mockBody,
                    onValueChange = { mockBody = it },
                    label = { Text("响应体（Base64）") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5,
                )
            }
            "redirect" -> {
                OutlinedTextField(
                    value = redirectHost,
                    onValueChange = { redirectHost = it },
                    label = { Text("目标主机") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = redirectPort,
                    onValueChange = { redirectPort = it },
                    label = { Text("目标端口") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            "delay" -> {
                OutlinedTextField(
                    value = delayMs,
                    onValueChange = { delayMs = it },
                    label = { Text("延迟（毫秒）") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 保存按钮
        Button(
            onClick = {
                val condition = RuleCondition(
                    hostPatterns = if (hostPattern.isNotBlank()) listOf(hostPattern) else emptyList(),
                    pathPatterns = if (pathPattern.isNotBlank()) listOf(pathPattern) else emptyList(),
                    methodFilters = listOf(selectedMethod),
                )
                val action = when (actionType) {
                    "block" -> RuleAction.Block
                    "mock" -> RuleAction.Mock(MockResponse(
                        statusCode = mockStatusCode.toIntOrNull() ?: 200,
                        bodyAsBase64 = mockBody.ifBlank { null },
                    ))
                    "redirect" -> RuleAction.Redirect(
                        targetHost = redirectHost,
                        targetPort = redirectPort.toIntOrNull() ?: 8080,
                    )
                    "delay" -> RuleAction.Delay(delayMs.toLongOrNull() ?: 1000)
                    else -> RuleAction.PassThrough
                }
                onSave(Rule(
                    id = rule?.id ?: 0L,
                    name = name.ifBlank { "未命名规则" },
                    enabled = rule?.enabled ?: true,
                    priority = rule?.priority ?: 0,
                    condition = condition,
                    action = action,
                    createdAt = rule?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                ))
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = name.isNotBlank(),
        ) {
            Text("保存规则")
        }
    }
}

private fun actionToType(action: RuleAction): String = when (action) {
    is RuleAction.Block -> "block"
    is RuleAction.Mock -> "mock"
    is RuleAction.Redirect -> "redirect"
    is RuleAction.Delay -> "delay"
    is RuleAction.ModifyRequest -> "pass"
    is RuleAction.PassThrough -> "pass"
}
