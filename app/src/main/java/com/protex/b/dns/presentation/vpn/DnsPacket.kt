package com.protex.b.dns.presentation.vpn

/** IPv4/UDP framing for the DNS-only TUN. Other traffic bypasses the tunnel. */
internal object DnsPacket {
    const val ADDRESS = "10.111.222.2"
    private val address = byteArrayOf(10, 111, 222.toByte(), 2)
    data class Query(val source: ByteArray, val port: Int, val payload: ByteArray)

    fun healthQuery(): ByteArray = byteArrayOf(0x50, 0x42, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0,
        7, 101, 120, 97, 109, 112, 108, 101, 3, 99, 111, 109, 0, 0, 1, 0, 1)

    fun successful(response: ByteArray): Boolean = response.size >= 12 &&
        response[3].toInt() and 15 == 0 && word(response, 6) > 0

    fun parse(packet: ByteArray, length: Int): Query? {
        if (length < 40 || length > packet.size || (packet[0].toInt() and 0xf0) != 0x40) return null
        val header = (packet[0].toInt() and 15) * 4
        if (header < 20 || header + 20 > length || packet[9].toInt() != 17) return null
        val total = word(packet, 2)
        if (total > length || total < header + 20 || word(packet, 6) and 0x3fff != 0) return null
        if (!packet.copyOfRange(16, 20).contentEquals(address) || word(packet, header + 2) != 53) return null
        val udpLength = word(packet, header + 4)
        if (udpLength < 20 || header + udpLength != total) return null
        val payload = packet.copyOfRange(header + 8, total)
        if (payload[2].toInt() and 0x80 != 0) return null
        return Query(packet.copyOfRange(12, 16), word(packet, header), payload)
    }

    fun response(query: Query, payload: ByteArray): ByteArray {
        require(payload.size in 12..65507)
        val packet = ByteArray(28 + payload.size)
        packet[0] = 0x45
        putWord(packet, 2, packet.size)
        packet[8] = 64
        packet[9] = 17
        address.copyInto(packet, 12)
        query.source.copyInto(packet, 16)
        putWord(packet, 20, 53)
        putWord(packet, 22, query.port)
        putWord(packet, 24, payload.size + 8)
        // A zero UDP checksum is valid for IPv4.
        payload.copyInto(packet, 28)
        var sum = 0
        for (i in 0 until 20 step 2) sum += word(packet, i)
        while (sum > 0xffff) sum = (sum and 0xffff) + (sum ushr 16)
        putWord(packet, 10, sum.inv() and 0xffff)
        return packet
    }

    fun failure(query: Query): ByteArray = query.payload.copyOf().apply {
        this[0] = query.payload[0]
        this[1] = query.payload[1]
        this[2] = ((query.payload[2].toInt() and 0x79) or 0x80).toByte()
        this[3] = 0x82.toByte() // Response, recursion available, SERVFAIL.
    }

    fun matches(query: ByteArray, response: ByteArray): Boolean =
        response.size >= 12 && response[0] == query[0] && response[1] == query[1] &&
            response[2].toInt() and 0x80 != 0

    private fun word(bytes: ByteArray, offset: Int) =
        ((bytes[offset].toInt() and 255) shl 8) or (bytes[offset + 1].toInt() and 255)

    private fun putWord(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value ushr 8).toByte()
        bytes[offset + 1] = value.toByte()
    }
}
