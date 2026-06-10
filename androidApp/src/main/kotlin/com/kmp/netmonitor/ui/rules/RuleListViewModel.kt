package com.kmp.netmonitor.ui.rules

import androidx.lifecycle.ViewModel
import com.kmp.netmonitor.model.Rule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [Compose 教学] ViewModel — 规则列表状态管理
 */
class RuleListViewModel : ViewModel() {

    private val _rules = MutableStateFlow<List<Rule>>(emptyList())
    val rules: StateFlow<List<Rule>> = _rules.asStateFlow()

    fun setRules(rules: List<Rule>) {
        _rules.value = rules
    }

    fun toggleRule(id: Long, enabled: Boolean) {
        _rules.value = _rules.value.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
    }

    fun deleteRule(id: Long) {
        _rules.value = _rules.value.filter { it.id != id }
    }
}
