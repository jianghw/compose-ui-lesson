package com.kmp.netmonitor.engine

import com.kmp.netmonitor.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [Compose 教学] 规则匹配引擎
 *
 * 知识点：
 * - MutableStateFlow / StateFlow：Kotlin 协程的状态容器
 *   MutableStateFlow 可写，asStateFlow() 转为只读暴露给外部
 *   UI 层通过 collectAsState() 订阅，数据变化自动触发 Compose 重组
 * - 单一数据源：规则列表只在 RuleEngine 中维护，外部只读
 * - 匹配语义：维度之间 AND（所有条件都满足），维度内部 OR（任一模式匹配）
 */
class RuleEngine {
    private val rules = MutableStateFlow<List<Rule>>(emptyList())

    /** 只读规则列表，供 UI 订阅 */
    val allRules: StateFlow<List<Rule>> = rules.asStateFlow()

    fun setRules(newRules: List<Rule>) {
        rules.value = newRules
    }

    fun addRule(rule: Rule) {
        rules.value = rules.value + rule
    }

    fun removeRule(id: Long) {
        rules.value = rules.value.filter { it.id != id }
    }

    fun updateRule(rule: Rule) {
        rules.value = rules.value.map { if (it.id == rule.id) rule else it }
    }

    /**
     * 核心匹配：对请求按优先级遍历规则，返回首个匹配结果
     *
     * 匹配逻辑：
     * 1. 过滤掉禁用的规则
     * 2. 按优先级降序排列
     * 3. 逐条检查条件（维度之间 AND 语义，维度内部 OR 语义）
     * 4. 首个匹配即返回，无匹配返回 PassThrough
     */
    fun match(request: CapturedRequest): MatchResult {
        val sortedRules = rules.value
            .filter { it.enabled }
            .sortedByDescending { it.priority }

        for (rule in sortedRules) {
            if (matchesCondition(rule.condition, request)) {
                return MatchResult(
                    matchedRule = rule,
                    action = rule.action,
                )
            }
        }

        return MatchResult(matchedRule = null, action = RuleAction.PassThrough)
    }

    /**
     * 检查请求是否匹配规则条件
     *
     * 匹配语义：
     * - 每个维度（host/path/method/scheme）是 AND 关系
     *   所有非空的维度条件都必须满足
     * - 同一维度内多个模式是 OR 关系
     *   任一模式匹配即可
     */
    private fun matchesCondition(condition: RuleCondition, request: CapturedRequest): Boolean {
        // 域名匹配（OR 语义：任一模式匹配即可）
        if (condition.hostPatterns.isNotEmpty()) {
            val hostMatched = condition.hostPatterns.any { pattern ->
                PatternMatcher.matchesHost(pattern, request.host)
            }
            if (!hostMatched) return false
        }

        // 路径匹配（OR 语义）
        if (condition.pathPatterns.isNotEmpty()) {
            val pathMatched = condition.pathPatterns.any { pattern ->
                PatternMatcher.matchesPath(pattern, request.path)
            }
            if (!pathMatched) return false
        }

        // HTTP 方法过滤
        if (condition.methodFilters.isNotEmpty()) {
            if (request.method !in condition.methodFilters) return false
        }

        // 协议过滤
        if (condition.schemeFilters.isNotEmpty()) {
            if (request.scheme !in condition.schemeFilters) return false
        }

        // 注意：appFilters 在 VPN 层用 uid → 包名映射后匹配，
        // RuleEngine 不处理 appId，由 VpnInterceptor 在调用 match() 前预过滤

        return true
    }
}
