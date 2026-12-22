package com.protex.b.dns.presentation.vpn

import com.protex.b.dns.data.models.DnsProfiles
import org.junit.Assert.*
import org.junit.Test

class DnsPacketTest {
    private val dns = byteArrayOf(0x12, 0x34, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0,
        7, 101, 120, 97, 109, 112, 108, 101, 3, 99, 111, 109, 0, 0, 1, 0, 1)
    private val client = byteArrayOf(10, 111, 222.toByte(), 1)

    private fun request(): ByteArray = DnsPacket.response(DnsPacket.Query(client, 43210, dns), dns).apply {
        client.copyInto(this, 12)
        byteArrayOf(10, 111, 222.toByte(), 2).copyInto(this, 16)
        this[20] = 0xa8.toByte()
        this[21] = 0xca.toByte()
        this[22] = 0
        this[23] = 53
    }

    @Test fun onlyAdGuardUsesFilteringResolver() {
        assertEquals(listOf("google", "cloudflare", "adguard", "opendns"), DnsProfiles.ALL.map { it.id })
        assertEquals(listOf("Google DNS", "Cloudflare", "AdGuard DNS", "OpenDNS"), DnsProfiles.ALL.map { it.displayName })
        assertEquals("dns.google", DnsProfiles.GOOGLE.dohHost)
        assertEquals(listOf("1.1.1.1", "1.0.0.1"), DnsProfiles.CLOUDFLARE.ipv4)
        assertEquals("cloudflare-dns.com", DnsProfiles.CLOUDFLARE.dohHost)
        assertEquals(listOf("146.112.41.2", "208.67.222.222", "208.67.220.220"), DnsProfiles.OPENDNS.ipv4)
        assertEquals("doh.opendns.com", DnsProfiles.OPENDNS.dohHost)
        assertEquals(listOf("94.140.14.14", "94.140.15.15"), DnsProfiles.ADGUARD.ipv4)
        assertEquals("dns.adguard-dns.com", DnsProfiles.byId("ad").dohHost)
        assertEquals("cloudflare", DnsProfiles.byId("cloud").id)
        assertEquals("adguard", DnsProfiles.byId("ad").id)
        assertEquals("opendns", DnsProfiles.byId("open").id)
        assertEquals("google", DnsProfiles.byId("unknown").id)
    }

    @Test fun parsesQueryWithoutChangingDnsPayload() {
        val packet = request()
        val query = requireNotNull(DnsPacket.parse(packet, packet.size))
        assertArrayEquals(client, query.source)
        assertEquals(43210, query.port)
        assertArrayEquals(dns, query.payload)
    }

    @Test fun rejectsTruncatedAndMalformedPackets() {
        val packet = request()
        for (length in 0 until packet.size) assertNull(DnsPacket.parse(packet, length))
        assertNull(DnsPacket.parse(packet, packet.size + 1))
        assertNull(DnsPacket.parse(packet.copyOf().apply { this[0] = 0x4f }, packet.size))
        assertNull(DnsPacket.parse(packet.copyOf().apply { this[25] = 8 }, packet.size))
    }

    @Test fun ignoresOtherDestinationsProtocolsAndFragments() {
        val packet = request()
        assertNull(DnsPacket.parse(packet.copyOf().apply { this[19] = 3 }, packet.size))
        assertNull(DnsPacket.parse(packet.copyOf().apply { this[23] = 80 }, packet.size))
        assertNull(DnsPacket.parse(packet.copyOf().apply { this[9] = 6 }, packet.size))
        assertNull(DnsPacket.parse(packet.copyOf().apply { this[6] = 0x20 }, packet.size))
        assertNull(DnsPacket.parse(packet.copyOf().apply { this[7] = 1 }, packet.size))
    }

    @Test fun writesResponseAddressesPortsLengthsAndIpChecksum() {
        val query = requireNotNull(DnsPacket.parse(request(), request().size))
        val answer = dns.copyOf().apply { this[2] = 0x81.toByte(); this[3] = 0x80.toByte() }
        val result = DnsPacket.response(query, answer)
        assertArrayEquals(byteArrayOf(10, 111, 222.toByte(), 2), result.copyOfRange(12, 16))
        assertArrayEquals(client, result.copyOfRange(16, 20))
        assertEquals(53, word(result, 20))
        assertEquals(43210, word(result, 22))
        assertEquals(result.size, word(result, 2))
        assertEquals(answer.size + 8, word(result, 24))
        assertArrayEquals(answer, result.copyOfRange(28, result.size))
        var sum = (0 until 20 step 2).sumOf { word(result, it) }
        while (sum > 65535) sum = (sum and 65535) + (sum ushr 16)
        assertEquals(65535, sum)
    }

    @Test fun failureRetainsTransactionAndQuestionForClientRetry() {
        val query = requireNotNull(DnsPacket.parse(request(), request().size))
        val failure = DnsPacket.failure(query)
        assertTrue(DnsPacket.matches(dns, failure))
        assertEquals(2, failure[3].toInt() and 15)
        assertArrayEquals(dns.copyOfRange(4, dns.size), failure.copyOfRange(4, failure.size))
        assertFalse(DnsPacket.matches(dns, failure.copyOf().apply { this[1] = 5 }))
        assertFalse(DnsPacket.matches(dns, dns))
        assertFalse(DnsPacket.matches(dns, byteArrayOf(1, 2)))
    }

    @Test fun acceptsAaaaQuestionsOverTheSameIpv4Transport() {
        val packet = request().apply { this[size - 3] = 28 }
        val query = requireNotNull(DnsPacket.parse(packet, packet.size))
        assertEquals(28, query.payload[query.payload.size - 3].toInt())
    }

    @Test fun healthCheckRequiresSuccessfulAnswer() {
        val query = DnsPacket.healthQuery()
        val answer = query.copyOf().apply { this[2] = 0x81.toByte(); this[3] = 0x80.toByte(); this[7] = 1 }
        assertTrue(DnsPacket.matches(query, answer))
        assertTrue(DnsPacket.successful(answer))
        assertFalse(DnsPacket.successful(answer.copyOf().apply { this[3] = 0x82.toByte() }))
        assertFalse(DnsPacket.successful(answer.copyOf().apply { this[3] = 0x85.toByte() }))
        assertFalse(DnsPacket.successful(query))
        assertFalse(DnsPacket.successful(byteArrayOf()))
    }

    private fun word(packet: ByteArray, offset: Int) =
        ((packet[offset].toInt() and 255) shl 8) or (packet[offset + 1].toInt() and 255)
}

