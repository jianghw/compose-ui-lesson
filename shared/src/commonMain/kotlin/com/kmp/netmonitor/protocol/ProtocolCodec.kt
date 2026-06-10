package com.kmp.netmonitor.protocol

import com.kmp.netmonitor.model.CapturedPacket
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * [Compose 教学] Object - 通信协议编解码器
 *
 * 知识点：
 * - object：单例工具类，全局唯一实例
 * - 协议格式：[4字节长度头（大端序）] + [JSON 正文]
 *   长度头解决 TCP 粘包问题：接收方先读 4 字节知道消息长度，再读对应字节
 * - 大端序（Big Endian）：高位字节在前，网络协议标准字节序
 * - Json { ... }：kotlinx.serialization 的 JSON 配置
 *   ignoreUnknownKeys：忽略未知字段，兼容协议版本升级
 *   isLenient：宽松模式，允许非标准 JSON 格式
 *
 * TCP 粘包问题：
 * TCP 是流式协议，多次 send 的数据可能合并为一次 recv
 * 长度头协议解决此问题：每条消息前 4 字节标识长度
 * 接收方：读 4 字节 → 解析长度 N → 读 N 字节 → 解码 JSON
 */
object ProtocolCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    /**
     * 编码：ControlMessage → ByteArray
     *
     * 格式：[4字节长度头] + [JSON UTF-8 字节]
     *
     * 知识点：
     * - encodeToString<T>()：泛型序列化，需要 reified 类型参数
     * - toByteArray(Charsets.UTF_8)：字符串转 UTF-8 字节数组
     * - Int 转 4 字节大端序：移位 + 掩码操作
     *   (value shr 24) and 0xFF：取最高字节
     *   (value shr 16) and 0xFF：取次高字节
     *   (value shr 8) and 0xFF：取次低字节
     *   value and 0xFF：取最低字节
     */
    fun encode(message: ControlMessage): ByteArray {
        val jsonBytes = json.encodeToString(message).toByteArray(Charsets.UTF_8)
        val lengthHeader = ByteArray(4)
        val length = jsonBytes.size
        lengthHeader[0] = ((length shr 24) and 0xFF).toByte()
        lengthHeader[1] = ((length shr 16) and 0xFF).toByte()
        lengthHeader[2] = ((length shr 8) and 0xFF).toByte()
        lengthHeader[3] = (length and 0xFF).toByte()
        return lengthHeader + jsonBytes
    }

    /**
     * 解码：ByteArray → ControlMessage
     *
     * @param data 包含 [4字节长度头] + [JSON] 的字节数组
     * @throws IllegalArgumentException 数据不足或解码失败
     */
    fun decode(data: ByteArray): ControlMessage {
        require(data.size >= 4) { "Data too short: ${data.size} bytes, need at least 4 for length header" }
        val length = readLengthHeader(data, 0)
        require(data.size >= 4 + length) { "Data incomplete: expected $length bytes, got ${data.size - 4}" }
        val jsonBytes = data.copyOfRange(4, 4 + length)
        val jsonString = jsonBytes.toString(Charsets.UTF_8)
        return json.decodeFromString<ControlMessage>(jsonString)
    }

    /**
     * 从字节数组读取 4 字节大端序整数（长度头）
     *
     * 知识点：
     * - toInt() and 0xFF：Byte → Int 无符号转换
     *   Kotlin 的 Byte 是有符号的（-128~127），and 0xFF 转为 0~255
     * - shl：左移位操作符，等价于 Java 的 <<
     */
    fun readLengthHeader(data: ByteArray, offset: Int = 0): Int {
        require(data.size >= offset + 4) { "Not enough bytes for length header at offset $offset" }
        return ((data[offset].toInt() and 0xFF) shl 24) or
                ((data[offset + 1].toInt() and 0xFF) shl 16) or
                ((data[offset + 2].toInt() and 0xFF) shl 8) or
                (data[offset + 3].toInt() and 0xFF)
    }
}
