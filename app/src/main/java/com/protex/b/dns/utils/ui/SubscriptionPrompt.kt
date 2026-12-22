package com.protex.b.dns.utils.ui

import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.protex.b.dns.R

fun Fragment.showSubscriptionPrompt(
    onSubscribeNow: () -> Unit,
    onContinueWithAds: () -> Unit
) {
    MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.subscription_required_title)
        .setMessage(R.string.subscription_required_message)
        .setPositiveButton(R.string.subscribe_now) { _, _ -> onSubscribeNow.invoke() }
        .setNegativeButton(R.string.continue_with_ads) { _, _ -> onContinueWithAds.invoke() }
        .setCancelable(true)
        .show()
}