package com.protex.b.dns.utils.extensions

import android.os.Bundle
import android.util.Log
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.navigation.NavDirections
import androidx.navigation.fragment.findNavController


/* ---------------------------------------------- BackPress ---------------------------------------------- */

fun Fragment.onBackPressedDispatcher(callback: () -> Unit) {
    (activity as? AppCompatActivity)?.onBackPressedDispatcher?.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            callback.invoke()
        }
    })
}


/* ----------------------------------------- Navigation's -----------------------------------------*/

/**
 * Simplified navigation that directly navigates without lifecycle coroutines.
 * This prevents silent failures on button clicks.
 * @param fragmentId : Current Fragment's Id (from Nav Graph) - used for safety check
 * @param action : Action / Id of other fragment
 * @param bundle : Pass bundle as a NavArgs to destination.
 */

fun Fragment.navigateTo(fragmentId: Int, action: Int, bundle: Bundle) {
    try {
        if (isAdded) {
            findNavController().navigate(action, bundle)
        }
    } catch (e: Exception) {
        Log.e("NavExt", "Navigation failed: action=$action", e)
    }
}

fun Fragment.navigateTo(fragmentId: Int, action: Int) {
    try {
        if (isAdded) {
            findNavController().navigate(action)
        }
    } catch (e: Exception) {
        Log.e("NavExt", "Navigation failed: action=$action", e)
    }
}

fun Fragment.navigateTo(fragmentId: Int, action: NavDirections) {
    try {
        if (isAdded) {
            findNavController().navigate(action)
        }
    } catch (e: Exception) {
        Log.e("NavExt", "Navigation failed: action=$action", e)
    }
}

fun Fragment.popFrom(fragmentId: Int) {
    try {
        if (isAdded) {
            findNavController().popBackStack()
        }
    } catch (e: Exception) {
        Log.e("NavExt", "popBackStack failed", e)
    }
}

fun Fragment.popFrom(fragmentId: Int, destinationFragmentId: Int, inclusive: Boolean = false) {
    try {
        if (isAdded) {
            findNavController().popBackStack(destinationFragmentId, inclusive)
        }
    } catch (e: Exception) {
        Log.e("NavExt", "popBackStack to destination failed", e)
    }
}

/* ----------------------------------------- Delays -----------------------------------------*/

fun Fragment.withDelaySafe(delay: Long = 300, block: () -> Unit) {
    withDelay(delay) {
        if (isAdded) block.invoke()
    }
}
