package com.rudra.protector

import org.junit.Assert.*
import org.junit.Test

class DnsCodecTest {
    @Test fun parsesDnsQuestionAndCreatesNxdomain() {
        val qname = byteArrayOf(7) + "example".toByteArray() + byteArrayOf(3) +
            "com".toByteArray() + byteArrayOf(0, 0, 1, 0, 1)
        val query = ByteArray(12) + qname
        query[5] = 1
        val question = DnsCodec.readQuestion(query)
        assertNotNull(question)
        assertEquals("example.com", question!!.name)
        val response = DnsCodec.nxdomain(query, question)
        assertEquals(query[0], response[0])
        assertTrue((response[2].toInt() and 0x80) != 0)
        assertEquals(3, response[3].toInt() and 15)
    }

    @Test fun rejectsTruncatedQuestion() {
        assertNull(DnsCodec.readQuestion(ByteArray(14)))
    }
}
