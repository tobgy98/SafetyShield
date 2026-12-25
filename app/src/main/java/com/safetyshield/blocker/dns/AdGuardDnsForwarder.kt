package com.safetyshield.blocker.dns

import android.net.VpnService
import android.util.Log
import com.safetyshield.blocker.data.AppConfig
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Forwards allowed DNS queries to AdGuard DNS (`dns.adguard.com` by default)
 * using encrypted DNS-over-TLS (DoT, port 853) so ads, trackers, and malvertising
 * are blocked automatically across the whole phone.
 *
 * Falls back gracefully to AdGuard UDP resolvers (94.140.14.14 / 94.140.15.15)
 * if a Wi-Fi network blocks outbound TCP port 853.
 */
class AdGuardDnsForwarder(
    private val vpnService: VpnService,
    private val onStatusUpdate: (String) -> Unit
) {
    private val sslFactory: SSLSocketFactory = SSLSocketFactory.getDefault() as SSLSocketFactory

    @Volatile
    private var cachedHost: String? = null
    @Volatile
    private var cachedIp: InetAddress? = null

    fun forward(
        dnsQueryPayload: ByteArray,
        dnsHost: String,
        fallbackIps: List<String>
    ): ByteArray? {
        val targetHost = dnsHost.trim().ifBlank { AppConfig.DEFAULT_ADGUARD_DNS_HOST }

        // 1. Primary path: Encrypted DNS-over-TLS to `dns.adguard.com:853` (or selected host)
        val dotResponse = forwardOverTls(dnsQueryPayload, targetHost, fallbackIps)
        if (dotResponse != null) {
            onStatusUpdate("$targetHost (DoT مشفّر)")
            return dotResponse
        }

        // 2. Fallback path: AdGuard UDP DNS (94.140.14.14 / 94.140.15.15)
        for (ip in fallbackIps) {
            val udpResponse = forwardOverUdp(dnsQueryPayload, ip)
            if (udpResponse != null) {
                onStatusUpdate("$targetHost (احتياطي UDP $ip)")
                return udpResponse
            }
        }

        onStatusUpdate("$targetHost (تعذر الاتصال مؤقتاً)")
        return null
    }

    private fun forwardOverTls(
        dnsQueryPayload: ByteArray,
        host: String,
        fallbackIps: List<String>
    ): ByteArray? {
        var sslSocket: SSLSocket? = null
        return try {
            val targetIp = resolveHostIp(host, fallbackIps) ?: return null

            val rawSocket = java.net.Socket()
            vpnService.protect(rawSocket)
            rawSocket.soTimeout = TIMEOUT_MS
            rawSocket.connect(InetSocketAddress(targetIp, AppConfig.DOT_PORT), TIMEOUT_MS)

            sslSocket = sslFactory.createSocket(rawSocket, host, AppConfig.DOT_PORT, true) as SSLSocket
            val sslParams = sslSocket.sslParameters
            sslParams.endpointIdentificationAlgorithm = "HTTPS"
            sslParams.serverNames = listOf(SNIHostName(host))
            sslSocket.sslParameters = sslParams
            sslSocket.soTimeout = TIMEOUT_MS
            sslSocket.startHandshake()

            val out = DataOutputStream(sslSocket.outputStream)
            val input = DataInputStream(sslSocket.inputStream)

            // RFC 7858 / RFC 1035 TCP framing: 2-byte big-endian length prefix
            out.writeShort(dnsQueryPayload.size)
            out.write(dnsQueryPayload)
            out.flush()

            val responseLength = input.readUnsignedShort()
            if (responseLength <= 0 || responseLength > 65535) return null
            val responseBytes = ByteArray(responseLength)
            input.readFully(responseBytes)
            responseBytes
        } catch (e: Exception) {
            Log.w(TAG, "DoT forward failed for $host: ${e.message}")
            // Invalidate cached IP on failure
            if (cachedHost == host) {
                cachedHost = null
                cachedIp = null
            }
            null
        } finally {
            runCatching { sslSocket?.close() }
        }
    }

    private fun forwardOverUdp(dnsQueryPayload: ByteArray, ip: String): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            vpnService.protect(socket)
            socket.soTimeout = TIMEOUT_MS

            val address = InetAddress.getByName(ip)
            val requestPacket = DatagramPacket(
                dnsQueryPayload,
                dnsQueryPayload.size,
                address,
                AppConfig.DNS_PORT
            )
            socket.send(requestPacket)

            val responseBuffer = ByteArray(4096)
            val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
            socket.receive(responsePacket)
            responseBuffer.copyOf(responsePacket.length)
        } catch (e: Exception) {
            Log.w(TAG, "UDP fallback failed for $ip: ${e.message}")
            null
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun resolveHostIp(host: String, fallbackIps: List<String>): InetAddress? {
        if (cachedHost == host && cachedIp != null) {
            return cachedIp
        }
        // Use known fast AdGuard anycast IPs immediately without extra DNS lookup
        val knownIp = when (host) {
            AppConfig.DEFAULT_ADGUARD_DNS_HOST -> AppConfig.ADGUARD_DEFAULT_IP_PRIMARY
            AppConfig.FAMILY_ADGUARD_DNS_HOST -> AppConfig.ADGUARD_FAMILY_IP_PRIMARY
            else -> null
        }
        if (knownIp != null) {
            return InetAddress.getByName(knownIp).also {
                cachedHost = host
                cachedIp = it
            }
        }
        return runCatching {
            InetAddress.getByName(host).also {
                cachedHost = host
                cachedIp = it
            }
        }.getOrElse {
            fallbackIps.firstOrNull()?.let { ip -> InetAddress.getByName(ip) }
        }
    }

    companion object {
        private const val TAG = "AdGuardDnsForwarder"
        private const val TIMEOUT_MS = 4500
    }
}
