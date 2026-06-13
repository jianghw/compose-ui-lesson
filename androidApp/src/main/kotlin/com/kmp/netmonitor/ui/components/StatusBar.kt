package com.kmp.netmonitor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kmp.netmonitor.engine.InterceptorState
import com.kmp.netmonitor.ui.theme.NetGreen
import com.kmp.netmonitor.ui.theme.NetOrange
import com.kmp.netmonitor.ui.theme.NetRed

/**
 * [Compose 教学] VPN 状态指示条
 */
@Composable
fun StatusBar(
    state: InterceptorState = InterceptorState.IDLE,
    modifier: Modifier = Modifier,
) {
    val label: String
    val dotColor: Color
    val bgColor: Color

    when (state) {
        InterceptorState.IDLE -> {
            label = "已停止"; dotColor = NetGreen.copy(alpha = 0.4f); bgColor = Color.Transparent
        }
        InterceptorState.STARTING -> {
            label = "启动中..."; dotColor = NetOrange; bgColor = MaterialTheme.colorScheme.tertiaryContainer
        }
        InterceptorState.RUNNING -> {
            label = "运行中"; dotColor = NetGreen; bgColor = MaterialTheme.colorScheme.primaryContainer
        }
        InterceptorState.STOPPING -> {
            label = "停止中..."; dotColor = NetOrange; bgColor = MaterialTheme.colorScheme.tertiaryContainer
        }
        InterceptorState.ERROR -> {
            label = "出错"; dotColor = NetRed; bgColor = MaterialTheme.colorScheme.errorContainer
        }
    }

    val animatedDotColor by animateColorAsState(targetValue = dotColor, label = "dotColor")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color = bgColor)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(animatedDotColor),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state == InterceptorState.RUNNING) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "● 流量拦截中",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}
