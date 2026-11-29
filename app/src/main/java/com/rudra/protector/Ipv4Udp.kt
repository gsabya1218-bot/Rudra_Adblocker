package com.rudra.protector

object Ipv4Udp {
    data class Packet(val sourceIp: ByteArray, val destinationIp: ByteArray,
                      val sourcePort: Int, val destinationPort: Int, val payload: ByteArray)

    fun parse(bytes: ByteArray, length: Int): Packet? {
        if (length < 28 || (bytes[0].toInt() ushr 4 and 15) != 4) return null
        val ihl = (bytes[0].toInt() and 15) * 4
        if (ihl < 20 || length < ihl + 8 || (bytes[9].toInt() and 255) != 17) return null
        val total = u16(bytes, 2)
        if (total > length || total < ihl + 8) return null
        if ((u16(bytes, 6) and 0x3fff) != 0) return null // fragments are not supported yet
        val udpLen = u16(bytes, ihl + 4)
        if (udpLen < 8 || ihl + udpLen > total) return null
        return Packet(bytes.copyOfRange(12, 16), bytes.copyOfRange(16, 20),
            u16(bytes, ihl), u16(bytes, ihl + 2),
            bytes.copyOfRange(ihl + 8, ihl + udpLen))
    }

    fun response(request: Packet, dns: ByteArray): ByteArray {
        val total = 28 + dns.size
        val out = ByteArray(total)
        out[0] = 0x45; out[8] = 64; out[9] = 17
        put16(out, 2, total); put16(out, 6, 0x4000)
        System.arraycopy(request.destinationIp, 0, out, 12, 4)
        System.arraycopy(request.sourceIp, 0, out, 16, 4)
        put16(out, 10, checksum(out, 0, 20))
        put16(out, 20, 53); put16(out, 22, request.sourcePort)
        put16(out, 24, 8 + dns.size); put16(out, 26, 0)
        System.arraycopy(dns, 0, out, 28, dns.size)
        return out
    }

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 255) shl 8) or (b[i + 1].toInt() and 255)
    private fun put16(b: ByteArray, i: Int, v: Int) { b[i] = (v ushr 8).toByte(); b[i + 1] = v.toByte() }
    private fun checksum(b: ByteArray, start: Int, len: Int): Int {
        var sum = 0L; var i = start
        while (i < start + len) {
            val hi = b[i].toInt() and 255
            val lo = if (i + 1 < start + len) b[i + 1].toInt() and 255 else 0
            sum += (hi shl 8) or lo; i += 2
        }
        while ((sum ushr 16) != 0L) sum = (sum and 65535) + (sum ushr 16)
        return sum.inv().toInt() and 65535
    }
}
