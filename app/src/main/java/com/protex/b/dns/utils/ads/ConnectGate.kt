package com.protex.b.dns.utils.ads

/** One user action can complete at most once, even if an SDK sends duplicate callbacks. */
class ConnectGate {
    var busy = false
        private set
    private var generation = 0

    fun connect(showPreloadedAd: (() -> Unit) -> Boolean, connect: () -> Unit) {
        if (busy) return
        busy = true
        val request = ++generation
        val complete: () -> Unit = {
            if (busy && request == generation) {
                busy = false
                connect()
            }
        }
        try {
            if (!showPreloadedAd(complete)) complete()
        } catch (_: Exception) {
            complete()
        }
    }

    fun cancel() { busy = false; generation++ }
}
