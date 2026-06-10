package com.kmp.netmonitor

import android.app.Application
import com.kmp.netmonitor.android.db.AndroidCaptureRepository
import com.kmp.netmonitor.engine.MockEngine
import com.kmp.netmonitor.engine.RuleEngine
import com.kmp.netmonitor.repository.CaptureRepository

/**
 * [Compose 教学] Application 类 — 全局依赖初始化
 *
 * 知识点：
 * - Application：Android 应用的入口点，进程创建时初始化
 * - 在 AndroidManifest.xml 中通过 android:name 注册
 * - 全局状态管理：Repository/Engine 等单例在此初始化
 *   避免 ViewModel 中重复创建，保证全局唯一
 * - lazy：Kotlin 延迟初始化，首次访问时才创建
 *   适合重量级对象（如数据库），避免启动时卡顿
 * - 依赖注入简化版：手动管理依赖关系
 *   生产环境可替换为 Hilt/Koin 等 DI 框架
 */
class NetMonitorApp : Application() {

    /** 规则引擎：管理拦截规则 */
    val ruleEngine: RuleEngine by lazy { RuleEngine() }

    /** 模拟引擎：Mock 响应 + 录制回放 */
    val mockEngine: MockEngine by lazy { MockEngine() }

    /** 数据仓库：双层存储（内存缓存 + 数据库） */
    val repository: CaptureRepository by lazy { AndroidCaptureRepository() }

    override fun onCreate() {
        super.onCreate()
        // 全局初始化
        instance = this
    }

    companion object {
        @Volatile
        private var instance: NetMonitorApp? = null

        /** 获取 Application 实例 */
        fun getInstance(): NetMonitorApp = instance ?: throw IllegalStateException(
            "NetMonitorApp not initialized. Make sure android:name is set in AndroidManifest.xml"
        )
    }
}
