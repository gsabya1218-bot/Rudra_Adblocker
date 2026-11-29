package com.rudra.protector

import org.junit.Assert.*
import org.junit.Test

class Ipv4UdpTest {
    @Test fun rejectsNonIpv4AndShortPackets() {
        assertNull(Ipv4Udp.parse(ByteArray(10), 10))
        val packet = ByteArray(40)
        packet[0] = 0x60
        assertNull(Ipv4Udp.parse(packet, packet.size))
    }
}
