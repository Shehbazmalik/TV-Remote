package com.candyremote.tv.core.wifi

import android.annotation.SuppressLint
import android.content.Context
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Date
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class TlsCertManager(private val context: Context) {

    private val keyStoreFile = File(context.filesDir, "androidtv_client.p12")
    private val keyAlias = "candy_tv_client"
    private val keyPassword = "candy_remote_store".toCharArray()

    private val clientKeyStore: KeyStore by lazy { loadOrCreateKeyStore() }

    val clientCertificate: X509Certificate
        get() = clientKeyStore.getCertificate(keyAlias) as X509Certificate

    private fun loadOrCreateKeyStore(): KeyStore {
        val ks = KeyStore.getInstance("PKCS12")
        if (keyStoreFile.exists()) {
            try {
                keyStoreFile.inputStream().use { ks.load(it, keyPassword) }
                if (ks.containsAlias(keyAlias)) return ks
            } catch (_: Exception) {
                // Regenerate below if corrupted
            }
        }

        ks.load(null, null)
        val keyGen = KeyPairGenerator.getInstance("RSA").apply {
            initialize(2048, SecureRandom())
        }
        val keyPair = keyGen.generateKeyPair()
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 86_400_000L)
        val notAfter = Date(now + 10L * 365 * 86_400_000L)
        val dn = X500Name("CN=CandyTVRemote, O=CandyRemote, C=IN")
        val serial = BigInteger(64, SecureRandom())

        val certBuilder = JcaX509v3CertificateBuilder(
            dn,
            serial,
            notBefore,
            notAfter,
            dn,
            keyPair.public
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
        val cert = JcaX509CertificateConverter().getCertificate(certBuilder.build(signer))

        ks.setKeyEntry(keyAlias, keyPair.private, keyPassword, arrayOf(cert))
        keyStoreFile.outputStream().use { ks.store(it, keyPassword) }
        return ks
    }

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    fun createSslSocketFactory(onServerCert: ((X509Certificate) -> Unit)? = null): SSLSocketFactory {
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(clientKeyStore, keyPassword)

        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                chain.firstOrNull()?.let { onServerCert?.invoke(it) }
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })

        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(kmf.keyManagers, trustAll, SecureRandom())
        return sslContext.socketFactory
    }

    /**
     * Computes Android TV Remote v2 / Polo pairing secret:
     * SHA-256(clientMod, clientExp, serverMod, serverExp, nonce2Bytes)
     * Verifies first byte matches first 2 hex chars of the 6-char PIN.
     */
    fun computePairingSecret(serverCert: X509Certificate, hexPin: String): ByteArray? {
        val clean = hexPin.trim().uppercase()
        if (clean.length != 6 || !clean.all { it in '0'..'9' || it in 'A'..'F' }) {
            return null
        }
        val pinBytes = ByteArray(3) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val expectedCheckByte = pinBytes[0]
        val nonce = pinBytes.copyOfRange(1, 3)

        val clientPub = clientCertificate.publicKey as RSAPublicKey
        val serverPub = serverCert.publicKey as RSAPublicKey

        val digest = MessageDigest.getInstance("SHA-256").apply {
            update(unsignedBytes(clientPub.modulus))
            update(unsignedBytes(clientPub.publicExponent))
            update(unsignedBytes(serverPub.modulus))
            update(unsignedBytes(serverPub.publicExponent))
            update(nonce)
        }.digest()

        if (digest[0] != expectedCheckByte) {
            return null
        }
        return digest
    }

    private fun unsignedBytes(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        return if (raw.size > 1 && raw[0] == 0.toByte()) {
            raw.copyOfRange(1, raw.size)
        } else {
            raw
        }
    }
}
