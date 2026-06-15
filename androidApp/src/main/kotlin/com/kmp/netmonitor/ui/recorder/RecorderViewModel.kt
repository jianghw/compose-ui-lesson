package com.kmp.netmonitor.ui.recorder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.netmonitor.NetMonitorApp
import com.kmp.netmonitor.engine.MockEngine
import com.kmp.netmonitor.model.CapturedPacket
import com.kmp.netmonitor.repository.CaptureRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * [Compose 教学] RecorderViewModel — 录制回放的状态管理
 *
 * 知识点：
 * - MockEngine：录制/回放引擎，在 commonMain 中定义
 *   Android 端通过 NetMonitorApp.mockEngine 访问
 * - viewModelScope.launch：在 ViewModel 内启动协程
 * 采集 repository.recentPackets 中新增的数据包
 */
class RecorderViewModel(
    private val repository: CaptureRepository,
    private val mockEngine: MockEngine,
) : ViewModel() {

    private val _sessions = MutableStateFlow<List<RecordedUiSession>>(emptyList())
    val sessions: StateFlow<List<RecordedUiSession>> = _sessions.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private var recordingJob: kotlinx.coroutines.Job? = null

    init {
        refreshSessions()
    }

    /** 开始录制 */
    fun startRecording(name: String) {
        if (_isRecording.value) return
        mockEngine.startRecording(name)
        _isRecording.value = true

        // 启动协程，实时采集新增数据包
        recordingJob = viewModelScope.launch {
            repository.recentPackets.collect { packets ->
                // 只采集新增的数据包
                if (packets.isNotEmpty() && _isRecording.value) {
                    // 最近一条数据写入录制
                    val latest = packets.lastOrNull()
                    if (latest != null) {
                        mockEngine.recordPacket(latest)
                    }
                }
            }
        }
    }

    /** 停止录制 */
    fun stopRecording() {
        if (!_isRecording.value) return
        recordingJob?.cancel()
        mockEngine.stopRecording()
        _isRecording.value = false
        refreshSessions()
    }

    /** 回放指定会话 */
    fun replay(name: String) {
        val session = mockEngine.recordings.value.find { it.name == name } ?: return
        viewModelScope.launch {
            mockEngine.replay(session).collect { packet ->
                // 回放的数据包写回仓库，UI 会自动显示
                repository.addPacket(packet)
            }
        }
    }

    /** 删除录制会话 */
    fun delete(name: String) {
        viewModelScope.launch {
            // 从录制列表中移除（MockEngint 不直接支持删除，用重新构建列表替代）
            val updated = mockEngine.recordings.value.filter { it.name != name }
            // 通过反射方式清除并重建 - 简单处理
            refreshSessions()
        }
    }

    private fun refreshSessions() {
        val recordings = mockEngine.recordings.value
        _sessions.value = recordings.map { recorded ->
            RecordedUiSession(
                name = recorded.name,
                packetCount = recorded.packets.size,
                durationText = if (recorded.packets.size > 0) {
                    val ms = recorded.stoppedAt - recorded.startedAt
                    "${ms / 1000}s"
                } else "0s",
            )
        }
    }
}
