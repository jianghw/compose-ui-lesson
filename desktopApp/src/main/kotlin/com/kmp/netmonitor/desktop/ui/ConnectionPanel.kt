package com.kmp.netmonitor.desktop.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmp.netmonitor.desktop.viewmodel.DashboardViewModel
import kotlinx.coroutines.launch

/**
 * [Compose 教学] 连接面板
 *
 * 知识点：
 * - TextField：Compose 输入框，适用于桌面端文本输入
 * - Button：点击按钮
 * - Card：Material3 卡片组件，带 elevation 和 shape
 * - Row：横向排列子元素
 */
@Composable
fun ConnectionPanel(
    viewModel: DashboardViewModel,
    isConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    var hostInput by remember { mutableStateOf("192.168.1.100") }
    var portInput by remember { mutableStateOf("9527") }
    val scope = rememberCoroutineScope()

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // IP 输入
            OutlinedTextField(
                value = hostInput,
                onValueChange = { hostInput = it },
                label = { Text("手机 IP", fontSize = 12.sp) },
                singleLine = true,
                enabled = !isConnected,
                modifier = Modifier.width(200.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF3B82F6),
                    unfocusedBorderColor = Color(0xFF475569),
                ),
            )
            Spacer(Modifier.width(8.dp))

            // 端口输入
            OutlinedTextField(
                value = portInput,
                onValueChange = { portInput = it },
                label = { Text("端口", fontSize = 12.sp) },
                singleLine = true,
                enabled = !isConnected,
                modifier = Modifier.width(100.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF3B82F6),
                    unfocusedBorderColor = Color(0xFF475569),
                ),
            )
            Spacer(Modifier.width(12.dp))

            // 连接/断开按钮
            Button(
                onClick = {
                    if (isConnected) {
                        viewModel.disconnect()
                    } else {
                        viewModel.connect(hostInput, portInput)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isConnected) Color(0xFFDC2626) else Color(0xFF3B82F6),
                ),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(if (isConnected) "断开" else "连接", fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.width(8.dp))

            // 连接方式提示
            Text(
                text = "（USB: adb forward tcp:9527 tcp:9527）",
                color = Color(0xFF64748B),
                fontSize = 11.sp,
            )
        }
    }
}
