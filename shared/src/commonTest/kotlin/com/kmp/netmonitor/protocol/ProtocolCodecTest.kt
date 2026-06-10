package com.kmp.netmonitor.protocol

import com.kmp.netmonitor.TestData
import com.kmp.netmonitor.model.Rule
import com.kmp.netmonitor.model.RuleAction
import com.kmp.netmonitor.model.RuleCondition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProtocolCodecTest {

    @Test
    fun encodeDecode_PacketCaptured() {
        val packet = TestData.samplePacket()
        val message = ControlMessage.PacketCaptured(packet)
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.PacketCaptured>(decoded)
        assertEquals(packet.id, decoded.packet.id)
        assertEquals(packet.request.host, decoded.packet.request.host)
        assertEquals(packet.request.method, decoded.packet.request.method)
    }

    @Test
    fun encodeDecode_SetInterceptor() {
        val message = ControlMessage.SetInterceptor(running = true)
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.SetInterceptor>(decoded)
        assertTrue(decoded.running)
    }

    @Test
    fun encodeDecode_AddRule() {
        val rule = TestData.sampleRule(action = RuleAction.Block)
        val message = ControlMessage.AddRule(rule)
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.AddRule>(decoded)
        assertEquals(rule.name, decoded.rule.name)
    }

    @Test
    fun encodeDecode_Hello() {
        val message = ControlMessage.Hello(deviceName = "Pixel 7", version = 2)
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.Hello>(decoded)
        assertEquals("Pixel 7", decoded.deviceName)
        assertEquals(2, decoded.version)
    }

    @Test
    fun encodeDecode_Disconnect() {
        val message = ControlMessage.Disconnect
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.Disconnect>(decoded)
    }

    @Test
    fun encodeDecode_CommonResponse() {
        val message = ControlMessage.CommonResponse(success = true, message = "OK", requestId = "req-1")
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.CommonResponse>(decoded)
        assertTrue(decoded.success)
        assertEquals("OK", decoded.message)
        assertEquals("req-1", decoded.requestId)
    }

    @Test
    fun readLengthHeader() {
        val message = ControlMessage.Hello(deviceName = "test")
        val encoded = ProtocolCodec.encode(message)
        val length = ProtocolCodec.readLengthHeader(encoded, 0)
        assertTrue(length > 0)
        // 长度头值应等于 JSON 部分的字节长度
        assertEquals(encoded.size - 4, length)
    }

    @Test
    fun encodedFormat_hasLengthHeader() {
        val message = ControlMessage.SetInterceptor(running = false)
        val encoded = ProtocolCodec.encode(message)
        // 至少 4 字节长度头
        assertTrue(encoded.size >= 4)
    }

    @Test
    fun decode_tooShortData_throws() {
        try {
            ProtocolCodec.decode(ByteArray(2))
            throw AssertionError("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun encodeDecode_PacketsResponse() {
        val packets = listOf(TestData.samplePacket(id = 1), TestData.samplePacket(id = 2))
        val message = ControlMessage.PacketsResponse(packets = packets, hasMore = true)
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.PacketsResponse>(decoded)
        assertEquals(2, decoded.packets.size)
        assertTrue(decoded.hasMore)
    }

    @Test
    fun encodeDecode_MockAction() {
        val rule = TestData.sampleRule(
            action = RuleAction.Mock(
                com.kmp.netmonitor.model.MockResponse(statusCode = 201, bodyAsBase64 = "dGVzdA==")
            )
        )
        val message = ControlMessage.AddRule(rule)
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.AddRule>(decoded)
        assertIs<RuleAction.Mock>(decoded.rule.action)
        assertEquals(201, (decoded.rule.action as RuleAction.Mock).response.statusCode)
    }

    @Test
    fun encodeDecode_RedirectAction() {
        val rule = TestData.sampleRule(
            action = RuleAction.Redirect(targetHost = "mock.local", targetPort = 8080)
        )
        val message = ControlMessage.AddRule(rule)
        val encoded = ProtocolCodec.encode(message)
        val decoded = ProtocolCodec.decode(encoded)
        assertIs<ControlMessage.AddRule>(decoded)
        assertIs<RuleAction.Redirect>(decoded.rule.action)
        assertEquals("mock.local", (decoded.rule.action as RuleAction.Redirect).targetHost)
    }
}
