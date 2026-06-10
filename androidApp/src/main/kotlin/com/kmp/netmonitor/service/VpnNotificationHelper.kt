package com.kmp.netmonitor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.kmp.netmonitor.MainActivity

/**
 * [Compose 教学] VPN 前台通知管理
 *
 * 知识点：
 * - 前台 Service 必须显示通知，否则系统会杀掉 Service
 *   这是 Android 8.0+ 的要求
 * - NotificationChannel：Android 8.0+ 必须创建通知渠道
 *   用户可以在系统设置中按渠道管理通知
 * - PendingIntent：延迟执行的 Intent
 *   点击通知时启动 MainActivity
 * - Build.VERSION.SDK_INT：运行时 API 版本检查
 *   不同 Android 版本的通知 API 有差异
 */
object VpnNotificationHelper {

    private const val CHANNEL_ID = "netmonitor_vpn"
    private const val NOTIFICATION_ID = 1

    fun showForegroundNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Android 8.0+ 需要创建通知渠道
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VPN 拦截服务",
                NotificationManager.IMPORTANCE_LOW, // 低优先级：不发出声音
            ).apply {
                description = "显示网络拦截状态"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification = buildNotification(context, "网络拦截运行中")
        // 启动前台 Service
        if (context is android.app.Service) {
            context.startForeground(NOTIFICATION_ID, notification)
        }
    }

    fun updateNotification(context: Context, text: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = buildNotification(context, text)
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    fun cancelNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun buildNotification(context: Context, text: String): Notification {
        // 点击通知打开 MainActivity
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return Notification.Builder(context, CHANNEL_ID)
            .setContentTitle("NetMonitor")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // MVP: 使用系统图标
            .setContentIntent(pendingIntent)
            .setOngoing(true) // 不可滑动清除
            .build()
    }
}
