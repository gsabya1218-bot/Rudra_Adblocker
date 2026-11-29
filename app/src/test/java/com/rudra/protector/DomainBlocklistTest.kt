package com.rudra.protector

import org.junit.Assert.*
import org.junit.Test

class DomainBlocklistTest {
    @Test fun blocksExactAndSubdomains() {
        assertTrue(DomainBlocklist.isBlocked("doubleclick.net"))
        assertTrue(DomainBlocklist.isBlocked("ads.doubleclick.net"))
        assertTrue(DomainBlocklist.isBlocked("DOUBLECLICK.NET."))
    }

    @Test fun blocksKnownMobileGameAdNetworks() {
        assertTrue(DomainBlocklist.isBlocked("unityads.unity3d.com"))
        assertTrue(DomainBlocklist.isBlocked("auction.applovin.com"))
        assertTrue(DomainBlocklist.isBlocked("ads.vungle.com"))
        assertTrue(DomainBlocklist.isBlocked("serve.chartboost.com"))
        assertTrue(DomainBlocklist.isBlocked("ads.inmobi.com"))
        assertTrue(DomainBlocklist.isBlocked("ads.ironsrc.com"))
        assertTrue(DomainBlocklist.isBlocked("placements.tapjoy.com"))
    }

    @Test fun doesNotBlockLookalikesOrOrdinaryGameHosts() {
        assertFalse(DomainBlocklist.isBlocked("notdoubleclick.net"))
        assertFalse(DomainBlocklist.isBlocked("example.com"))
        assertFalse(DomainBlocklist.isBlocked("game.example.com"))
        assertFalse(DomainBlocklist.isBlocked("unity3d.com"))
    }
}
