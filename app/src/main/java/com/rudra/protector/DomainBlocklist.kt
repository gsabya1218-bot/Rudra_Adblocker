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

    fun normalize(host: String): String =
        host.trim().trimEnd('.').lowercase(Locale.ROOT)

    fun isValidCustomDomain(value: String): Boolean {
        val domain = normalize(value)
        if (domain.length !in 3..253 || !domain.contains('.')) return false
        if (domain.startsWith('.') || domain.endsWith('.')) return false
        return domain.split('.').all { label ->
            label.length in 1..63 &&
                label.first().isLetterOrDigit() &&
                label.last().isLetterOrDigit() &&
                label.all { it.isLetterOrDigit() || it == '-' }
        }
    }

    private fun matchesDomain(host: String, domain: String): Boolean =
        host == domain || host.endsWith(".$domain")

    fun isBlocked(host: String, allowlistedDomains: Set<String> = emptySet()): Boolean {
        val normalized = normalize(host)
        if (normalized.isEmpty()) return false
        val allowlist = allowlistedDomains.mapTo(mutableSetOf()) { normalize(it) }
        if (allowlist.any { it.isNotEmpty() && matchesDomain(normalized, it) }) return false
        return blocked.any { matchesDomain(normalized, it) }
    }
}
