package com.safetyshield.blocker.dns

import java.nio.ByteBuffer

/**
 * Pure Kotlin IPv4/IPv6 + UDP + DNS packet parser and response builder.
 * Handles DNS name extraction (including compression pointers),
 * builds fast synthetic blocked responses (`0.0.0.0` / `::` / `NXDOMAIN`),
 * and wraps upstream DNS responses back into valid IP/UDP TUN packets.
 */
object DnsPacketParser {

    const val PROTOCOL_UDP = 17
    const val DNS_PORT = 53
    const val QTYPE_A = 1
    const val QTYPE_AAAA = 28

    data class ParsedDnsQuery(
        val isIpv6: Boolean,
        val ipHeaderLength: Int,
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val dnsPayload: ByteArray,
        val questionEndOffset: Int, // Offset within dnsPayload right after QTYPE + QCLASS
        val domain: String,
        val qType: Int,
        val qClass: Int
    )

    fun parse(packet: ByteArray, length: Int): ParsedDnsQuery? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F

        val isIpv6: Boolean
        val ipHeaderLen: Int
        val protocol: Int
        val srcIp: ByteArray
        val dstIp: ByteArray

        when (version) {
            4 -> {
                isIpv6 = false
                ipHeaderLen = (packet[0].toInt() and 0x0F) * 4
                if (ipHeaderLen < 20 || length < ipHeaderLen + 8) return null
                protocol = packet[9].toInt() and 0xFF
                srcIp = packet.copyOfRange(12, 16)
                dstIp = packet.copyOfRange(16, 20)
            }
            6 -> {
                isIpv6 = true
                ipHeaderLen = 40
                if (length < ipHeaderLen + 8) return null
                protocol = packet[6].toInt() and 0xFF
                srcIp = packet.copyOfRange(8, 24)
                dstIp = packet.copyOfRange(24, 40)
            }
            else -> return null
        }

        if (protocol != PROTOCOL_UDP) return null

        val srcPort = readUInt16(packet, ipHeaderLen)
        val dstPort = readUInt16(packet, ipHeaderLen + 2)
        if (dstPort != DNS_PORT) return null

        val udpLength = readUInt16(packet, ipHeaderLen + 4)
        val dnsOffset = ipHeaderLen + 8
        val dnsLength = minOf(length - dnsOffset, udpLength - 8)
        if (dnsLength < 12) return null

        val dnsPayload = packet.copyOfRange(dnsOffset, dnsOffset + dnsLength)
        // Check QR bit == 0 (query) and QDCOUNT >= 1
        val flags = readUInt16(dnsPayload, 2)
        if ((flags and 0x8000) != 0) return null
        val qdCount = readUInt16(dnsPayload, 4)
        if (qdCount < 1) return null

        val (domain, afterNameOffset) = decodeDnsName(dnsPayload, 12) ?: return null
        if (afterNameOffset + 4 > dnsPayload.size) return null

        val qType = readUInt16(dnsPayload, afterNameOffset)
        val qClass = readUInt16(dnsPayload, afterNameOffset + 2)
        val questionEndOffset = afterNameOffset + 4

        return ParsedDnsQuery(
            isIpv6 = isIpv6,
            ipHeaderLength = ipHeaderLen,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            questionEndOffset = questionEndOffset,
            domain = domain,
            qType = qType,
            qClass = qClass
        )
    }

    /**
     * Decodes a DNS wire-format domain name supporting RFC 1035 compression pointers.
     * Returns pair of (domain, offset right after the non-jumped name bytes).
     */
    fun decodeDnsName(dns: ByteArray, startOffset: Int): Pair<String, Int>? {
        val labels = mutableListOf<String>()
        var offset = startOffset
        var jumped = false
        var endOffset = startOffset
        var safetyCounter = 0

        while (offset < dns.size && safetyCounter++ < 128) {
            val len = dns[offset].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endOffset = offset + 1
                break
            }
            // Compression pointer: top two bits are 11
            if ((len and 0xC0) == 0xC0) {
                if (offset + 1 >= dns.size) return null
                val ptr = ((len and 0x3F) shl 8) or (dns[offset + 1].toInt() and 0xFF)
                if (!jumped) endOffset = offset + 2
                offset = ptr
                jumped = true
                continue
            }
            offset++
            if (offset + len > dns.size) return null
            val label = String(dns, offset, len, Charsets.US_ASCII)
            labels.add(label)
            offset += len
        }

        if (labels.isEmpty()) return null
        return labels.joinToString(".").lowercase() to endOffset
    }

    /**
     * Builds a synthetic DNS response payload for blocked domains.
     * - For A queries: returns `0.0.0.0` (TTL 60s) so browsers fail instantly without retry delays.
     * - For AAAA queries: returns `::` (TTL 60s).
     * - For all other query types (HTTPS, CNAME, etc.): returns NXDOMAIN (RCODE 3).
     */
    fun buildBlockedDnsPayload(query: ParsedDnsQuery): ByteArray {
        val headerAndQuestion = query.dnsPayload.copyOfRange(0, query.questionEndOffset)
        val buffer = ByteBuffer.allocate(headerAndQuestion.size + 32)
        buffer.put(headerAndQuestion)

        // Transaction ID stays the same (bytes 0..1)
        val rdBit = readUInt16(query.dnsPayload, 2) and 0x0100
        when (query.qType) {
            QTYPE_A -> {
                // QR=1, AA=0, RD copied, RA=1, RCODE=0 (NOERROR)
                buffer.putShort(2, (0x8080 or rdBit).toShort())
                buffer.putShort(4, 1) // QDCOUNT
                buffer.putShort(6, 1) // ANCOUNT
                buffer.putShort(8, 0) // NSCOUNT
                buffer.putShort(10, 0) // ARCOUNT
                // Answer record: pointer to question name (0xC00C)
                buffer.putShort(0xC00C.toShort())
                buffer.putShort(QTYPE_A.toShort())
                buffer.putShort(1) // IN class
                buffer.putInt(60) // TTL 60 seconds
                buffer.putShort(4) // RDLENGTH
                buffer.put(byteArrayOf(0, 0, 0, 0))
            }
            QTYPE_AAAA -> {
                buffer.putShort(2, (0x8080 or rdBit).toShort())
                buffer.putShort(4, 1)
                buffer.putShort(6, 1)
                buffer.putShort(8, 0)
                buffer.putShort(10, 0)
                buffer.putShort(0xC00C.toShort())
                buffer.putShort(QTYPE_AAAA.toShort())
                buffer.putShort(1)
                buffer.putInt(60)
                buffer.putShort(16) // RDLENGTH for IPv6
                buffer.put(ByteArray(16)) // ::
            }
            else -> {
                // RCODE = 3 (NXDOMAIN)
                buffer.putShort(2, (0x8083 or rdBit).toShort())
                buffer.putShort(4, 1)
                buffer.putShort(6, 0)
                buffer.putShort(8, 0)
                buffer.putShort(10, 0)
            }
        }

        return buffer.array().copyOf(buffer.position())
    }

    /**
     * Builds a SERVFAIL response when upstream DNS temporarily fails.
     */
    fun buildServFailDnsPayload(query: ParsedDnsQuery): ByteArray {
        val headerAndQuestion = query.dnsPayload.copyOfRange(0, query.questionEndOffset)
        val rdBit = readUInt16(query.dnsPayload, 2) and 0x0100
        writeUInt16(headerAndQuestion, 2, 0x8082 or rdBit) // RCODE = 2 (SERVFAIL)
        writeUInt16(headerAndQuestion, 4, 1)
        writeUInt16(headerAndQuestion, 6, 0)
        writeUInt16(headerAndQuestion, 8, 0)
        writeUInt16(headerAndQuestion, 10, 0)
        return headerAndQuestion
    }

    /**
     * Wraps a DNS response payload into a complete IPv4 or IPv6 UDP response packet
     * with source/destination swapped to send back into the Android VPN TUN interface.
     */
    fun buildUdpResponsePacket(query: ParsedDnsQuery, dnsResponse: ByteArray): ByteArray {
        val udpLength = 8 + dnsResponse.size
        return if (!query.isIpv6) {
            val totalLength = 20 + udpLength
            val out = ByteArray(totalLength)
            // IPv4 header
            out[0] = 0x45.toByte() // Version 4, IHL 5 (20 bytes)
            out[1] = 0x00
            writeUInt16(out, 2, totalLength)
            writeUInt16(out, 4, 0) // Identification
            writeUInt16(out, 6, 0x4000) // Don't fragment
            out[8] = 64 // TTL
            out[9] = PROTOCOL_UDP.toByte()
            writeUInt16(out, 10, 0) // Checksum placeholder
            System.arraycopy(query.dstIp, 0, out, 12, 4) // Swapped src
            System.arraycopy(query.srcIp, 0, out, 16, 4) // Swapped dst
            writeUInt16(out, 10, calculateIpHeaderChecksum(out, 20))

            // UDP header
            writeUInt16(out, 20, query.dstPort)
            writeUInt16(out, 22, query.srcPort)
            writeUInt16(out, 24, udpLength)
            writeUInt16(out, 26, 0) // Optional checksum = 0 valid in IPv4 UDP

            // DNS payload
            System.arraycopy(dnsResponse, 0, out, 28, dnsResponse.size)
            out
        } else {
            val totalLength = 40 + udpLength
            val out = ByteArray(totalLength)
            // IPv6 header
            out[0] = 0x60.toByte() // Version 6
            writeUInt16(out, 4, udpLength) // Payload length
            out[6] = PROTOCOL_UDP.toByte() // Next header
            out[7] = 64 // Hop limit
            System.arraycopy(query.dstIp, 0, out, 8, 16) // Swapped src
            System.arraycopy(query.srcIp, 0, out, 24, 16) // Swapped dst

            // UDP header
            writeUInt16(out, 40, query.dstPort)
            writeUInt16(out, 42, query.srcPort)
            writeUInt16(out, 44, udpLength)
            writeUInt16(out, 46, 0)

            // DNS payload
            System.arraycopy(dnsResponse, 0, out, 48, dnsResponse.size)

            // IPv6 UDP checksum is mandatory per RFC 8200
            val checksum = calculateIpv6UdpChecksum(
                srcIp = query.dstIp,
                dstIp = query.srcIp,
                udpSegment = out,
                udpOffset = 40,
                udpLength = udpLength
            )
            writeUInt16(out, 46, checksum)
            out
        }
    }

    fun calculateIpHeaderChecksum(header: ByteArray, length: Int): Int {
        var sum = 0L
        var i = 0
        while (i < length) {
            if (i == 10) {
                i += 2
                continue
            }
            sum += readUInt16(header, i)
            i += 2
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv().toInt() and 0xFFFF
    }

    private fun calculateIpv6UdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        udpSegment: ByteArray,
        udpOffset: Int,
        udpLength: Int
    ): Int {
        var sum = 0L
        for (i in 0 until 16 step 2) sum += readUInt16(srcIp, i)
        for (i in 0 until 16 step 2) sum += readUInt16(dstIp, i)
        sum += udpLength
        sum += PROTOCOL_UDP

        var i = 0
        while (i < udpLength) {
            val high = udpSegment[udpOffset + i].toInt() and 0xFF
            val low = if (i + 1 < udpLength) udpSegment[udpOffset + i + 1].toInt() and 0xFF else 0
            sum += (high shl 8) or low
            i += 2
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val result = sum.inv().toInt() and 0xFFFF
        return if (result == 0) 0xFFFF else result
    }

    fun readUInt16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    fun writeUInt16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }
}
