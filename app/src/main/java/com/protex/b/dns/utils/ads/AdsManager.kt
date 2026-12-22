package com.protex.b.dns.utils.ads

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.Toast
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.protex.b.dns.DnsChangerApplication
import com.protex.b.dns.R
import java.util.WeakHashMap
import android.os.SystemClock
import android.os.Handler
import android.os.Looper

object AdsManager {
    private var consent: ConsentInformation? = null
    private var sdkReady = false
    private var sdkInitializing = false
    private var interstitial: InterstitialAd? = null
    private var loadingInterstitial = false
    private var showingInterstitial = false
    private var loadedAt = 0L
    private var lastShownAt: Long? = null
    private var lastLoadAttempt: Long? = null
    private val banners = WeakHashMap<AdView, Boolean>()

    fun initialize(activity: Activity) {
        consent = UserMessagingPlatform.getConsentInformation(activity)
        consent!!.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            if (!activity.isDestroyed && !activity.isFinishing) {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { updateEligibility(activity.applicationContext) }
            }
        }, { updateEligibility(activity.applicationContext) })
        updateEligibility(activity.applicationContext)
    }

    private fun eligible(): Boolean {
        val billing = DnsChangerApplication.instance.billing.state.value
        return AdPolicy.eligible(consent?.canRequestAds() == true, billing.checkedPurchases, billing.premium)
    }

    private fun updateEligibility(context: Context) {
        if (!eligible()) {
            interstitial = null
            banners.keys.toList().forEach { it.visibility = View.GONE; it.pause() }
            return
        }
        if (!sdkReady && !sdkInitializing) {
            sdkInitializing = true
            MobileAds.initialize(context.applicationContext) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    sdkReady = true
                    sdkInitializing = false
                    banners.keys.toList().forEach { bindBanner(it) }
                    loadInterstitial(context)
                }
            }
        } else if (sdkReady) {
            banners.keys.toList().forEach { bindBanner(it) }
            loadInterstitial(context)
        }
    }

    fun onEntitlementChanged(context: Context) = updateEligibility(context)

    fun bindBanner(adView: AdView) {
        val loaded = banners[adView] == true
        if (!banners.containsKey(adView)) banners[adView] = false
        if (!eligible() || !sdkReady) {
            adView.visibility = View.GONE
            return
        }
        adView.visibility = View.VISIBLE
        adView.resume()
        if (!loaded) {
            banners[adView] = true
            adView.adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) { banners[adView] = false }
                override fun onAdLoaded() {
                    if (!eligible()) { adView.visibility = View.GONE; adView.pause() }
                }
            }
            adView.loadAd(AdRequest.Builder().build())
        }
    }

    fun releaseBanner(adView: AdView) {
        banners.remove(adView)
        adView.destroy()
    }

    fun loadInterstitial(context: Context) {
        if (!eligible() || !sdkReady || loadingInterstitial || showingInterstitial) return
        val now = SystemClock.elapsedRealtime()
        if (interstitial != null && now - loadedAt < 55 * 60_000L) return
        interstitial = null
        if (lastLoadAttempt?.let { now - it < 30_000L } == true) return
        lastLoadAttempt = now
        loadingInterstitial = true
        InterstitialAd.load(context.applicationContext, context.getString(R.string.interstitial_ad_unit_id),
            AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = if (eligible()) ad else null
                    loadedAt = SystemClock.elapsedRealtime()
                    loadingInterstitial = false
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    loadingInterstitial = false
                }
            })
    }

    fun showInterstitial(activity: Activity, onDismissed: (() -> Unit)? = null): Boolean {
        if (!eligible() || showingInterstitial || activity.isFinishing || activity.isDestroyed) return false
        val now = SystemClock.elapsedRealtime()
        // Conservative local cap, in addition to the ad-unit caps configured in AdMob.
        if (now - loadedAt >= 55 * 60_000L) { interstitial = null; loadInterstitial(activity); return false }
        if (!AdPolicy.canShow(now, loadedAt, lastShownAt)) return false
        val ad = interstitial ?: run { loadInterstitial(activity.applicationContext); return false }
        interstitial = null
        showingInterstitial = true
        var completed = false
        var shown = false
        fun complete() {
            if (completed) return
            completed = true
            showingInterstitial = false
            onDismissed?.invoke()
            lastLoadAttempt = null
            loadInterstitial(activity.applicationContext)
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() { shown = true; lastShownAt = SystemClock.elapsedRealtime() }
            override fun onAdDismissedFullScreenContent() { complete() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { complete() }
        }
        try { ad.show(activity) } catch (_: Exception) { complete() }
        Handler(Looper.getMainLooper()).postDelayed({ if (!shown) complete() }, 10_000L)
        return true
    }

    fun showPrivacyOptions(activity: Activity) {
        if (consent?.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                interstitial = null
                banners.keys.toList().forEach { banners[it] = false }
                updateEligibility(activity.applicationContext)
            }
        } else {
            Toast.makeText(activity, "No additional ad privacy options are currently required by Google.", Toast.LENGTH_LONG).show()
        }
    }

    fun shouldShowAds(): Boolean = eligible()
}
