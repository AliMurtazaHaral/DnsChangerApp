package com.protex.b.dns.utils.extensions

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View

fun withDelay(delay: Long = 300, callback: () -> Unit) {
    Handler(Looper.getMainLooper()).postDelayed(callback, delay)
}

fun View.setDebounceClickListener(
    debounceTime: Long = 500L,
    action: () -> Unit
) {
    var lastClickTime = 0L

    setOnClickListener {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime >= debounceTime) {
            lastClickTime = currentTime
            try {
                action.invoke()
            } catch (e: Exception) {
                Log.e("DebounceClick", "Error in click listener", e)
            }
        }
    }
}
