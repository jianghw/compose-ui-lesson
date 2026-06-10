package com.kmp.netmonitor.ui.rules

import androidx.lifecycle.ViewModel
import com.kmp.netmonitor.model.Rule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RuleEditViewModel : ViewModel() {

    private val _currentRule = MutableStateFlow<Rule?>(null)
    val currentRule: StateFlow<Rule?> = _currentRule.asStateFlow()

    fun setRule(rule: Rule?) {
        _currentRule.value = rule
    }
}
