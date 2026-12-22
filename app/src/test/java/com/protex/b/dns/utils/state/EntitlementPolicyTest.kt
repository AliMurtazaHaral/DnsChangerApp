package com.protex.b.dns.utils.state

import org.junit.Assert.*
import org.junit.Test

class EntitlementPolicyTest {
    private val verified = 1_000_000L
    @Test fun purchasedAndRecentlyVerifiedAllowsOfflineAccess() {
        assertTrue(EntitlementPolicy.isActive(true, verified, verified + 1000))
    }
    @Test fun cachedSubscriptionIsNotPermanent() {
        assertFalse(EntitlementPolicy.isActive(true, verified, verified + EntitlementPolicy.CACHE_TTL_MS))
    }
    @Test fun legacyUnverifiedPremiumCannotSurviveForever() {
        assertFalse(EntitlementPolicy.isActive(true, 0, verified))
    }
    @Test fun successfulEmptyRestoreRevokesEvenAFreshCache() {
        assertFalse(EntitlementPolicy.isActive(false, verified, verified + 1))
    }
    @Test fun clockRollbackDoesNotExtendEntitlement() {
        assertFalse(EntitlementPolicy.isActive(true, verified, verified - 1))
    }
}

