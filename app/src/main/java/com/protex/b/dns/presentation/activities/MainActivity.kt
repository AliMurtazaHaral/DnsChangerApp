package com.protex.b.dns.presentation.activities

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.protex.b.dns.DnsChangerApplication
import com.protex.b.dns.R
import com.protex.b.dns.utils.ads.AdsManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        AdsManager.initialize(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    DnsChangerApplication.instance.billing.state.collect { AdsManager.onEntitlementChanged(applicationContext) }
                }
                launch {
                    while (true) {
                        delay(15 * 60_000L)
                        DnsChangerApplication.instance.billing.refresh()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DnsChangerApplication.instance.billing.refresh()
    }
}
