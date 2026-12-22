package com.protex.b.dns.utils.state

/** A short offline cache, never a lifetime subscription or a fabricated expiry date. */
object EntitlementPolicy {
    const val CACHE_TTL_MS = 24 * 60 * 60 * 1000L
    fun isActive(purchased: Boolean, verifiedAt: Long, now: Long): Boolean =
        purchased && verifiedAt > 0 && now >= verifiedAt && now - verifiedAt < CACHE_TTL_MS
}
