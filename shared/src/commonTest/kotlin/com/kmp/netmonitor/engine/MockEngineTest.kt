package com.kmp.netmonitor.engine

import com.kmp.netmonitor.TestData
import com.kmp.netmonitor.model.MockResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MockEngineTest {

    @Test
    fun buildMockResponse_defaultStatusCode() {
        val engine = MockEngine()
        val response = engine.buildMockResponse(MockResponse())
        assertEquals(200, response.statusCode)
        assertEquals("OK", response.statusMessage)
    }

    @Test
    fun buildMockResponse_customStatusCode() {
        val engine = MockEngine()
        val response = engine.buildMockResponse(MockResponse(statusCode = 404))
        assertEquals(404, response.statusCode)
        assertEquals("Not Found", response.statusMessage)
    }

    @Test
    fun buildMockResponse_customHeaders() {
        val engine = MockEngine()
        val response = engine.buildMockResponse(
            MockResponse(
                statusCode = 201,
                headers = mapOf("X-Custom" to "value", "Content-Type" to "text/plain"),
            )
        )
        assertEquals(201, response.statusCode)
        assertEquals("value", response.headers["X-Custom"])
        assertEquals("text/plain", response.contentType)
    }

    @Test
    fun buildMockResponse_withBody() {
        val engine = MockEngine()
        val response = engine.buildMockResponse(
            MockResponse(bodyAsBase64 = "SGVsbG8gV29ybGQ=") // "Hello World"
        )
        assertTrue(response.bodySize > 0)
    }

    @Test
    fun recordingLifecycle() {
        val engine = MockEngine()

        assertFalse(engine.isRecording)
        assertEquals(0, engine.recordings.value.size)

        // 开始录制
        engine.startRecording("test-session")
        assertTrue(engine.isRecording)

        // 录制数据包
        engine.recordPacket(TestData.samplePacket(id = 1))
        engine.recordPacket(TestData.samplePacket(id = 2))

        // 停止录制
        val session = engine.stopRecording()
        assertFalse(engine.isRecording)
        assertEquals("test-session", session?.name)
        assertEquals(2, session?.packets?.size)
        assertEquals(1, engine.recordings.value.size)
    }

    @Test
    fun stopRecordingWithoutStart_returnsNull() {
        val engine = MockEngine()
        val session = engine.stopRecording()
        assertEquals(null, session)
    }

    @Test
    fun recordPacketWithoutActiveSession_isNoOp() {
        val engine = MockEngine()
        // Should not throw
        engine.recordPacket(TestData.samplePacket())
        assertEquals(0, engine.recordings.value.size)
    }
}
