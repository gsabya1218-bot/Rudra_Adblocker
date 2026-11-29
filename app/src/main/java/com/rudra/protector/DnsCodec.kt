package com.rudra.protector

import java.io.ByteArrayOutputStream

object DnsCodec {
    data class Question(val name: String, val endOffset: Int)

    fun readQuestion(packet: ByteArray, offset: Int = 12): Question? {
        if (packet.size < offset + 5) return null
        var p = offset
        val labels = mutableListOf<String>()
        var steps = 0
        while (p < packet.size && steps++ < 128) {
            val len = packet[p].toInt() and 0xff
            p++
            if (len == 0) {
                if (p + 4 > packet.size) return null
                return Question(labels.joinToString(".").lowercase(), p + 4)
            }
            if ((len and 0xC0) != 0 || len > 63 || p + len > packet.size) return null
            labels += String(packet, p, len, Charsets.US_ASCII)
            p += len
        }
        return null
    }

    fun nxdomain(query: ByteArray, question: Question): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(query, 0, 2)
        val flags = ((query[2].toInt() and 255) shl 8) or (query[3].toInt() and 255)
        val responseFlags = flags or 0x8000 or 0x0080 or 0x0003
        out.write((responseFlags shr 8) and 255)
        out.write(responseFlags and 255)
        out.write(query, 4, 2)
        out.write(byteArrayOf(0, 0, 0, 0, 0, 0))
        out.write(query, 12, question.endOffset - 12)
        return out.toByteArray()
    }
}
