package com.protex.b.dns.utils.extensions

import android.util.Log
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Simplified: just runs the callback on lifecycleScope.
 * The deprecated withCreated/withStarted/withResumed wrappers are removed
 * to prevent silent swallowing of exceptions in navigation callbacks.
 */
fun LifecycleOwner.launchWhenCreated(callback: () -> Unit) {
    lifecycleScope.launch {
        try {
            callback()
        } catch (e: Exception) {
            Log.e("LifecycleExt", "Error in launchWhenCreated", e)
        }
    }
}
