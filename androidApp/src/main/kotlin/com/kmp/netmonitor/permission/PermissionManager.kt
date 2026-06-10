package com.kmp.netmonitor.android.permission

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build

/**
 * [Compose 教学] 权限管理器 — VPN 授权 + 通知权限 + 证书引导
 *
 * 知识点：
 * - object：Kotlin 单例，全局唯一实例
 * - VpnService.prepare()：请求 VPN 授权，返回 Intent
 *   首次调用时系统弹出授权对话框
 *   返回 null 表示已授权，非 null 需要启动该 Intent
 * - Activity.startActivityForResult()：启动授权 Activity 并等待结果
 *   在 Compose 中用 rememberLauncherForActivityResult() 替代
 * - Build.VERSION.SDK_INT：运行时版本检查
 *   POST_NOTIFICATIONS 权限仅在 Android 13+ 需要
 * - 伴生对象常量：REQUEST_CODE_VPN 等常量定义在 companion object 中
 *   类似 Java 的 static final 常量
 */
object PermissionManager {

    const val REQUEST_CODE_VPN = 1001
    const val REQUEST_CODE_NOTIFICATIONS = 1002
    const val REQUEST_CODE_CERT_INSTALL = 1003

    /**
     * 检查 VPN 是否已授权
     *
     * @return null 表示已授权，否则需要启动返回的 Intent
     */
    fun getVpnAuthorizationIntent(context: Context): Intent? {
        return VpnService.prepare(context)
    }

    /** VPN 是否已授权 */
    fun isVpnAuthorized(context: Context): Boolean {
        return VpnService.prepare(context) == null
    }

    /** 是否需要请求通知权限（Android 13+） */
    fun needsNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }

    /**
     * 请求 VPN 授权
     *
     * @return true: 需要启动授权 Activity; false: 已授权
     */
    fun requestVpnAuthorization(activity: Activity): Boolean {
        val intent = VpnService.prepare(activity)
        if (intent != null) {
            activity.startActivityForResult(intent, REQUEST_CODE_VPN)
            return true
        }
        return false
    }
}
