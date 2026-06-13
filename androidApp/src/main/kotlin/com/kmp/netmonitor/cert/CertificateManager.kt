package com.kmp.netmonitor.cert

import android.util.Log
import java.io.File
import java.math.BigInteger
import java.security.*
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.*
import javax.net.ssl.SSLContext
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.*
import org.bouncycastle.cert.X509v3CertificateBuilder
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder

/**
 * [Compose 教学] MITM 证书管理器 — 使用 BouncyCastle 生成含 CA 扩展的证书
 */
class CertificateManager(private val cacheDir: File) {

    companion object {
        const val TAG = "CertManager"
        const val CA_CERT_FILE = "netmonitor-ca.crt"
        const val CA_KEY_FILE = "netmonitor-ca.key"
    }

    private var caKeyPair: KeyPair? = null
    private var caCert: X509Certificate? = null

    fun isCaInitialized(): Boolean = File(cacheDir, CA_CERT_FILE).exists()

    fun initialize(): Boolean {
        return try {
            if (isCaInitialized()) loadCa() else generateCa()
        } catch (e: Exception) {
            Log.e(TAG, "初始化失败: $e")
            false
        }
    }

    /**
     * 生成含 CA 扩展的自签名证书
     *
     * 使用 BouncyCastle：
     * - BasicConstraints(CA=true) → 标记为 CA 证书
     * - KeyUsage(keyCertSign) → 可签发其他证书
     * - SubjectKeyIdentifier → 证书标识
     */
    private fun generateCa(): Boolean {
        Log.d(TAG, "生成 CA 证书 (BC)...")
        return try {
            val keyGen = KeyPairGenerator.getInstance("RSA")
            keyGen.initialize(2048, SecureRandom())
            caKeyPair = keyGen.generateKeyPair()

            val now = Date()
            val issuerSubject = X500Name("CN=NetMonitor CA, O=NetMonitor, C=CN")
            val serial = BigInteger(64, SecureRandom())

            val builder: X509v3CertificateBuilder = JcaX509v3CertificateBuilder(
                issuerSubject,
                serial,
                now,
                Date(now.time + 3650L * 24 * 3600 * 1000),
                issuerSubject,
                caKeyPair!!.public
            )

            // ★ 关键：标记为 CA 证书（系统安装 CA 证书必须）
            builder.addExtension(Extension.basicConstraints, true, BasicConstraints(true))
            builder.addExtension(Extension.keyUsage, true,
                KeyUsage(KeyUsage.keyCertSign or KeyUsage.cRLSign))
            builder.addExtension(Extension.subjectKeyIdentifier, false,
                SubjectKeyIdentifier(caKeyPair!!.public.encoded))

            val signer = JcaContentSignerBuilder("SHA256WithRSA").build(caKeyPair!!.private)
            val holder = builder.build(signer)

            caCert = JcaX509CertificateConverter().getCertificate(holder)

            // 验证自签名
            caCert!!.verify(caKeyPair!!.public)
            Log.d(TAG, "CA 证书已生成: ${caCert!!.subjectX500Principal.name}")

            // 导出 PEM
            val pem = exportCertPem(caCert!!)
            File(cacheDir, CA_CERT_FILE).writeText(pem)
            exportKeyPem(caKeyPair!!.private, File(cacheDir, CA_KEY_FILE))

            Log.d(TAG, "CA PEM: ${pem.length} chars")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "BC 生成失败: $e")
            e.printStackTrace()
            false
        }
    }

    private fun loadCa(): Boolean {
        return try {
            val pem = File(cacheDir, CA_CERT_FILE).readText()
            caCert = parsePemCertificate(pem)
            Log.d(TAG, "CA 已加载")
            true
        } catch (e: Exception) {
            Log.e(TAG, "加载 CA 失败: $e")
            false
        }
    }

    fun getCaCertPem(): String? {
        val f = File(cacheDir, CA_CERT_FILE)
        return if (f.exists()) f.readText() else null
    }

    fun createServerContext(hostname: String): SSLContext? {
        return null
    }

    private fun exportCertPem(cert: X509Certificate): String {
        val b64 = Base64.getEncoder().encodeToString(cert.encoded)
        val body = b64.chunked(64).joinToString("\n")
        return "-----BEGIN CERTIFICATE-----\n$body\n-----END CERTIFICATE-----"
    }

    private fun exportKeyPem(key: PrivateKey, file: File) {
        val b64 = Base64.getEncoder().encodeToString(key.encoded)
        val body = b64.chunked(64).joinToString("\n")
        file.writeText("-----BEGIN PRIVATE KEY-----\n$body\n-----END PRIVATE KEY-----")
    }

    private fun parsePemCertificate(pem: String): X509Certificate {
        val b64 = pem.replace("-----BEGIN CERTIFICATE-----", "")
            .replace("-----END CERTIFICATE-----", "")
            .replace("\r", "").replace("\n", "")
        val der = Base64.getDecoder().decode(b64)
        return CertificateFactory.getInstance("X.509")
            .generateCertificate(der.inputStream()) as X509Certificate
    }
}
