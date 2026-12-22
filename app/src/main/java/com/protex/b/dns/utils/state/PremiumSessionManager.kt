package com.protex.b.dns.utils.state

import android.content.Context
import android.content.SharedPreferences
import com.protex.b.dns.DnsChangerApplication

class PremiumSessionManager {
    // Process-local grace only. Every fresh app process must query Google Play again.
    private var purchased = false
    private var verifiedAt = 0L
    private var currentProduct = ""

    init {
        DnsChangerApplication.instance.getSharedPreferences("premium_session", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    fun isPremium(): Boolean = EntitlementPolicy.isActive(purchased, verifiedAt, System.currentTimeMillis())

    fun recordPlayResult(active: Boolean, plan: String = "") {
        purchased = active
        currentProduct = plan
        verifiedAt = System.currentTimeMillis()
    }

    fun currentPlan(): String = currentProduct
}
