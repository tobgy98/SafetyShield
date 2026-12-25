package com.safetyshield.blocker

import com.safetyshield.blocker.dns.DnsPacketParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DnsPacketParserTest {

    private fun buildIpv4DnsQueryPacket(domain: String, qType: Int = DnsPacketParser.QTYPE_A): ByteArray {
        val dns = ByteArrayOutputStream().apply {
            // Header (12 bytes)
            write(byteArrayOf(0x12, 0x34)) // Transaction ID
            write(byteArrayOf(0x01, 0x00)) // Flags: RD=1, QR=0
            write(byteArrayOf(0x00, 0x01)) // QDCOUNT = 1
            write(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
            // Question name
            for (label in domain.split('.')) {
                write(label.length)
                write(label.toByteArray(Charsets.US_ASCII))
            }
            write(0x00) // End label
            write(byteArrayOf(((qType ushr 8) and 0xFF).toByte(), (qType and 0xFF).toByte()))
            write(byteArrayOf(0x00, 0x01)) // QCLASS = IN
        }.toByteArray()

        val udpLen = 8 + dns.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)
        packet[0] = 0x45.toByte()
        DnsPacketParser.writeUInt16(packet, 2, totalLen)
        packet[8] = 64
        packet[9] = DnsPacketParser.PROTOCOL_UDP.toByte()
        // Src IP 10.10.10.2 -> Dst IP 10.10.10.1
        packet[12] = 10; packet[13] = 10; packet[14] = 10; packet[15] = 2
        packet[16] = 10; packet[17] = 10; packet[18] = 10; packet[19] = 1
        DnsPacketParser.writeUInt16(packet, 10, DnsPacketParser.calculateIpHeaderChecksum(packet, 20))
        DnsPacketParser.writeUInt16(packet, 20, 54321) // srcPort
        DnsPacketParser.writeUInt16(packet, 22, 53)    // dstPort
        DnsPacketParser.writeUInt16(packet, 24, udpLen)
        System.arraycopy(dns, 0, packet, 28, dns.size)
        return packet
    }

    @Test
    fun `parses ipv4 udp dns query and builds blocked 0_0_0_0 response`() {
        val raw = buildIpv4DnsQueryPacket("pornhub.com", DnsPacketParser.QTYPE_A)
        val parsed = DnsPacketParser.parse(raw, raw.size)
        assertNotNull(parsed)
        parsed!!
        assertEquals("pornhub.com", parsed.domain)
        assertEquals(DnsPacketParser.QTYPE_A, parsed.qType)

        val blockedDns = DnsPacketParser.buildBlockedDnsPayload(parsed)
        // QR bit must be 1 (response) and ANCOUNT must be 1
        val flags = DnsPacketParser.readUInt16(blockedDns, 2)
        val anCount = DnsPacketParser.readUInt16(blockedDns, 6)
        assertTrue((flags and 0x8000) != 0)
        assertEquals(1, anCount)
        // Last 4 bytes must be 0.0.0.0
        val len = blockedDns.size
        assertEquals(0, blockedDns[len - 4].toInt())
        assertEquals(0, blockedDns[len - 3].toInt())
        assertEquals(0, blockedDns[len - 2].toInt())
        assertEquals(0, blockedDns[len - 1].toInt())

        // Wrap into UDP response packet and verify src/dst swapped
        val respPacket = DnsPacketParser.buildUdpResponsePacket(parsed, blockedDns)
        assertEquals(10, respPacket[12].toInt())
        assertEquals(1, respPacket[15].toInt()) // Swapped src is 10.10.10.1
        assertEquals(2, respPacket[19].toInt()) // Swapped dst is 10.10.10.2
        assertEquals(53, DnsPacketParser.readUInt16(respPacket, 20))
        assertEquals(54321, DnsPacketParser.readUInt16(respPacket, 22))
    }

    @Test
    fun `builds NXDOMAIN for non-A non-AAAA query types`() {
        val raw = buildIpv4DnsQueryPacket("badsite.xxx", qType = 65) // HTTPS record
        val parsed = DnsPacketParser.parse(raw, raw.size)!!
        val blockedDns = DnsPacketParser.buildBlockedDnsPayload(parsed)
        val rcode = DnsPacketParser.readUInt16(blockedDns, 2) and 0x000F
        assertEquals(3, rcode) // NXDOMAIN
    }
}
