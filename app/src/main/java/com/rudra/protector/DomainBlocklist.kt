package com.rudra.protector
import java.util.Locale
object DomainBlocklist {
    private val blocked = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "adnxs.com", "adsrvr.org", "scorecardresearch.com", "zedo.com", "taboola.com", "outbrain.com",
        "unityads.unity3d.com", "adcolony.com", "applovin.com", "applvn.com", "vungle.com",
        "chartboost.com", "inmobi.com", "ironsrc.com", "supersonicads.com", "tapjoy.com",
        "fyber.com", "appnext.com", "startappservice.com", "mopub.com", "mintegral.com"
    )
    fun isBlocked(host: String): Boolean {
        val normalized = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return false
        return blocked.any { normalized == it || normalized.endsWith(".$it") }
    }
}
