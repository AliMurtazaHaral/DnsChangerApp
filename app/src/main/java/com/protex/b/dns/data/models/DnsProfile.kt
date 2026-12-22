package com.protex.b.dns.data.models

data class DnsProfile(
    val id: String,
    val displayName: String,
    val ipv4: List<String>,
    val ipv6: List<String>,
    val dohHost: String = "dns.google"
)

object DnsProfiles {
    val GOOGLE = DnsProfile("google", "Google DNS", listOf("8.8.8.8", "8.8.4.4"), emptyList())
    val CLOUDFLARE = GOOGLE.copy(id = "cloudflare", displayName = "Cloudflare", ipv4 = listOf("1.1.1.1", "1.0.0.1"), dohHost = "cloudflare-dns.com")
    val ADGUARD = GOOGLE.copy(id = "adguard", displayName = "AdGuard DNS", ipv4 = listOf("94.140.14.14", "94.140.15.15"), dohHost = "dns.adguard-dns.com")
    val OPENDNS = GOOGLE.copy(id = "opendns", displayName = "OpenDNS", ipv4 = listOf("146.112.41.2", "208.67.222.222", "208.67.220.220"), dohHost = "doh.opendns.com")
    val ALL = listOf(GOOGLE, CLOUDFLARE, ADGUARD, OPENDNS)

    fun byId(id: String): DnsProfile = ALL.firstOrNull { it.id == canonicalId(id) } ?: GOOGLE

    private fun canonicalId(id: String) = when (id) {
        "cloud" -> "cloudflare"
        "ad" -> "adguard"
        "open" -> "opendns"
        else -> id
    }
}

