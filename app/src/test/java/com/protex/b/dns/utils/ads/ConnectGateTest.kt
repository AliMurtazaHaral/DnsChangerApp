package com.protex.b.dns.utils.ads

import org.junit.Assert.*
import org.junit.Test

class ConnectGateTest {
    @Test fun unavailableAdConnectsImmediately() {
        val gate = ConnectGate(); var count = 0
        gate.connect({ false }, { count++ })
        assertEquals(1, count); assertFalse(gate.busy)
    }
    @Test fun dismissedOrFailedAdConnectsExactlyOnce() {
        val gate = ConnectGate(); var count = 0; var done: (() -> Unit)? = null
        gate.connect({ done = it; true }, { count++ })
        assertTrue(gate.busy); assertEquals(0, count)
        done!!(); done!!()
        assertEquals(1, count); assertFalse(gate.busy)
    }
    @Test fun repeatedTapsDoNotShowMoreAdsOrStartMoreConnections() {
        val gate = ConnectGate(); var shows = 0; var count = 0; var done: (() -> Unit)? = null
        repeat(5) { gate.connect({ shows++; done = it; true }, { count++ }) }
        assertEquals(1, shows); done!!(); assertEquals(1, count)
    }
    @Test fun sdkExceptionFallsBackToConnection() {
        val gate = ConnectGate(); var count = 0
        gate.connect({ throw IllegalStateException("ad unavailable") }, { count++ })
        assertEquals(1, count); assertFalse(gate.busy)
    }
    @Test fun cancelledOldCallbackCannotCompleteNewConnection() {
        val gate = ConnectGate(); var count = 0; var old: (() -> Unit)? = null; var current: (() -> Unit)? = null
        gate.connect({ old = it; true }, { count++ }); gate.cancel()
        gate.connect({ current = it; true }, { count++ }); old!!()
        assertEquals(0, count); current!!(); assertEquals(1, count)
    }
    @Test fun synchronousAdFailureCannotConnectTwice() {
        val gate = ConnectGate(); var count = 0
        gate.connect({ it(); false }, { count++ }); assertEquals(1, count)
    }
    @Test fun premiumOrUnverifiedOrUnconsentedUserNeverRequestsAds() {
        assertFalse(AdPolicy.eligible(true, true, true))
        assertFalse(AdPolicy.eligible(true, false, false))
        assertFalse(AdPolicy.eligible(false, true, false))
        assertTrue(AdPolicy.eligible(true, true, false))
    }
    @Test fun adFrequencyAndExpirationAreEnforced() {
        assertTrue(AdPolicy.canShow(10_000, 0, null))
        assertFalse(AdPolicy.canShow(10_000, 0, 0))
        assertTrue(AdPolicy.canShow(120_000, 0, 0))
        assertFalse(AdPolicy.canShow(55 * 60_000L, 0, null))
    }
}
