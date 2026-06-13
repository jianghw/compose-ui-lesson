package com.kmp.netmonitor.proxy

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

/**
 * [Compose 教学] 前台应用追踪器 - 推测网络请求的来源 App
 *
 * 原理：
 * 非 Root 设备上 TUN 接口无法获取数据包的 UID。
 * 替代方案：通过 UsageStatsManager 查询当前前台应用，
 * 合理解释：用户正在使用的 App 就是网络请求的发起者。
 *
 * 准确率约 70-80%，后台服务（如推送、同步）无法正确识别。
 *
 * 需要权限：PACKAGE_USAGE_STATS（设置 → 特殊访问 → 使用情况访问）
 * 如未授权，返回 null，显示为 "未知来源"
 */
class ForegroundAppTracker(private val context: Context) {

    companion object {
        const val TAG = "AppTracker"
    }

    private val pm: PackageManager = context.packageManager

    /**
     * 获取当前前台 App 的包名
     *
     * 使用 UsageStatsManager.queryUsageStats() 查询最近 5 秒的使用记录，
     * 取最后使用的 app 作为前台应用。
     */
    fun getForegroundPackage(): String? {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
            val endTime = System.currentTimeMillis()
            val beginTime = endTime - 5000 // 最近 5 秒
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, beginTime, endTime)
            if (stats.isNullOrEmpty()) return null

            // 取 lastTimeUsed 最新的
            stats.maxByOrNull { it.lastTimeUsed }?.packageName
        } catch (e: SecurityException) {
            // 没有 PACKAGE_USAGE_STATS 权限
            Log.w(TAG, "无使用情况访问权限")
            null
        } catch (e: Exception) {
            Log.w(TAG, "查询前台应用失败: $e")
            null
        }
    }

    /**
     * 解析包名为可读应用名
     */
    fun resolveAppName(packageName: String): String {
        return try {
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai)?.toString() ?: packageName
        } catch (_: Exception) {
            packageName
        }
    }

    /**
     * 获取应用图标（Drawable 资源ID）
     */
    fun resolveAppIconResource(packageName: String): Int? {
        return try {
            val ai = pm.getApplicationInfo(packageName, 0)
            ai.icon.takeIf { it != 0 }
        } catch (_: Exception) {
            null
        }
    }
}
