package com.protex.b.dns.billing

import com.protex.b.dns.data.model.SubscriptionPlan
import org.junit.Assert.*
import org.junit.Test

class PlanOfferPolicyTest {
    private fun offer(plan: SubscriptionPlan, recurring: Boolean = true) = PlanOfferPolicy.Candidate(
        plan.basePlanId, null, plan.period, 1, recurring, !recurring, "${plan.basePlanId}-token")

    @Test fun matchesExistingProductAndBasePlans() {
        assertEquals(setOf("premium"), SubscriptionPlan.entries.map { it.productId }.toSet())
        assertEquals(listOf("weekly", "monthly", "six-month", "yearly"), SubscriptionPlan.entries.map { it.basePlanId })
        val offers = SubscriptionPlan.entries.map { offer(it, it != SubscriptionPlan.MONTHLY) }
        SubscriptionPlan.entries.forEach { assertEquals(it.basePlanId, PlanOfferPolicy.select(it, offers)?.basePlanId) }
    }
    @Test fun monthlyPrepaidIsPurchasableWithoutClaimingRenewal() {
        val monthly = offer(SubscriptionPlan.MONTHLY, false)
        assertEquals(monthly, PlanOfferPolicy.select(SubscriptionPlan.MONTHLY, listOf(monthly)))
        assertFalse(monthly.recurring)
        assertTrue(monthly.prepaid)
    }
    @Test fun missingOrDraftPlanIsNeverInvented() {
        assertNull(PlanOfferPolicy.select(SubscriptionPlan.WEEKLY, listOf(offer(SubscriptionPlan.YEARLY))))
    }
    @Test fun introductoryOfferDoesNotReplaceBasePrice() {
        val normal = offer(SubscriptionPlan.MONTHLY, false)
        val trial = normal.copy(offerId = "trial", phaseCount = 2, token = "trial-token")
        assertEquals(normal, PlanOfferPolicy.select(SubscriptionPlan.MONTHLY, listOf(trial, normal)))
    }
    @Test fun wrongPeriodAndUnsupportedPaymentModeAreRejected() {
        val normal = offer(SubscriptionPlan.MONTHLY)
        assertNull(PlanOfferPolicy.select(SubscriptionPlan.MONTHLY, listOf(normal.copy(period = "P1W"))))
        assertNull(PlanOfferPolicy.select(SubscriptionPlan.MONTHLY, listOf(normal.copy(recurring = false, prepaid = false))))
    }
    @Test fun ambiguousOrMissingTokensDoNotLaunchWrongOffer() {
        val normal = offer(SubscriptionPlan.WEEKLY)
        assertNull(PlanOfferPolicy.select(SubscriptionPlan.WEEKLY, listOf(normal, normal.copy(token = "second"))))
        assertNull(PlanOfferPolicy.select(SubscriptionPlan.WEEKLY, listOf(normal.copy(token = ""))))
    }
}
