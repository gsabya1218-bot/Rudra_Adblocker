package com.rudra.protector

import java.util.Locale

object DomainBlocklist {
    // Conservative set of known ad-serving domains, including mobile-game ad SDK endpoints.
    // This is DNS-level filtering: some games use first-party or shared domains for ads,
    // so coverage is intentionally limited to avoid blocking game services unnecessarily.
    private val blocked = setOf(
        // Common web advertising and measurement
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "adnxs.com", "adsrvr.org",
        "scorecardresearch.com", "zedo.com", "taboola.com", "outbrain.com",

        // Mobile app and in-game advertising networks
        "unityads.unity3d.com", "adcolony.com", "applovin.com", "applvn.com",
        "vungle.com", "chartboost.com", "inmobi.com", "ironsrc.com",
        "supersonicads.com", "tapjoy.com", "fyber.com", "appnext.com",
        "startappservice.com", "mopub.com", "mintegral.com", " maio? "
    ).filterNot { it == " maio? " }.toSet()

    fun isBlocked(host: String): Boolean {
        val normalized = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return false
        return blocked.any { normalized == it || normalized.endsWith(".$it") }
    }
}
