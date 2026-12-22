package com.protex.b.dns.utils.ads

internal object AdPolicy {
    fun eligible(consent: Boolean, checkedPurchases: Boolean, premium: Boolean) =
        consent && checkedPurchases && !premium

    fun canShow(now: Long, loadedAt: Long, lastShownAt: Long?) =
        now >= loadedAt && now - loadedAt < 55 * 60_000L &&
            (lastShownAt == null || now - lastShownAt >= 120_000L)
}
