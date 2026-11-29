package com.rudra.protector

import org.junit.Assert.*
import org.junit.Test

class DomainBlocklistTest {
    @Test fun blocksExactAndSubdomains() {
        assertTrue(DomainBlocklist.isBlocked("doubleclick.net"))
        assertTrue(DomainBlocklist.isBlocked("ads.doubleclick.net"))
        assertTrue(DomainBlocklist.isBlocked("DOUBLECLICK.NET."))
    }
    @Test fun doesNotBlockLookalikes() {
        assertFalse(DomainBlocklist.isBlocked("notdoubleclick.net"))
        assertFalse(DomainBlocklist.isBlocked("example.com"))
    }
}
