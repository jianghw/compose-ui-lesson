package com.kmp.netmonitor.engine

import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.model.CapturedRequest
import com.kmp.netmonitor.model.Rule
import com.kmp.netmonitor.model.RuleAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * [Compose 教学] 接口 - 拦截引擎抽象
 *
 * 知识点：
 * - interface：Kotlin 接口，定义能力契约，具体实现由平台层提供
 *   Android 用 VpnInterceptor 实现，Desktop 用其他方式
 * - Flow<CapturedPacket>：Kotlin 协程的冷流，类似 RxJava 的 Observable
 *   数据源发出数据，收集者（Collector）消费数据
 *   冷流：每次 collect 时重新执行，没有收集者时不工作
 * - StateFlow<InterceptorState>：热流，始终有值，适合表示状态
 *   UI 层 collectAsState() 订阅后，状态变化自动触发 Compose 重组
 */
interface Interceptor {
    /** 启动拦截，返回捕获的数据包流 */
    fun start(): Flow<CapturedPacket>
    /** 停止拦截 */
    fun stop()
    /** 拦截器当前状态，UI 通过 collectAsState() 订阅 */
    val state: StateFlow<InterceptorState>
}

/**
 * [Compose 教学] 枚举 - 拦截器状态
 *
 * UI 根据 state 显示不同样式：
 * - IDLE：显示"启动"按钮
 * - STARTING：显示加载动画
 * - RUNNING：显示"停止"按钮 + 实时数据
 * - STOPPING：显示加载动画
 * - ERROR：显示错误信息 + 重试按钮
 */
enum class InterceptorState {
    IDLE, STARTING, RUNNING, STOPPING, ERROR
}

/**
 * [Compose 教学] 数据类 - 规则匹配结果
 *
 * 知识点：
 * - matchedRule: Rule? 可空：没有匹配到规则时为 null
 * - action: RuleAction 非空：总有默认值 PassThrough（放行）
 * - modifiedRequest: CapturedRequest? 可空：ModifyRequest 动作时有修改后的请求
 */
data class MatchResult(
    val matchedRule: Rule?,
    val action: RuleAction,
    val modifiedRequest: CapturedRequest? = null,
)
