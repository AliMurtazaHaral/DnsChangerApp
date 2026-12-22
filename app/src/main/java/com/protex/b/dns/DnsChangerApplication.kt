package com.protex.b.dns

import android.app.Application
import com.protex.b.dns.billing.BillingManager

class DnsChangerApplication : Application() {
    val billing: BillingManager by lazy { BillingManager(this) }
    override fun onCreate() {
        super.onCreate()
        instance = this
    }
    companion object {
        lateinit var instance: DnsChangerApplication
            private set
    }
}
