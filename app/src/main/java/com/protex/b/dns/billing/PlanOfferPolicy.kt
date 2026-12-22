package com.protex.b.dns.billing

import com.protex.b.dns.data.model.SubscriptionPlan

/** Only currently returned, ordinary base-plan offers are displayed; no invented trial prices. */
internal object PlanOfferPolicy {
    data class Candidate(val basePlanId: String, val offerId: String?, val period: String,
        val phaseCount: Int, val recurring: Boolean, val prepaid: Boolean, val token: String)

    fun select(plan: SubscriptionPlan, offers: List<Candidate>): Candidate? = offers.filter {
        it.basePlanId == plan.basePlanId && it.offerId == null && it.period == plan.period &&
            it.phaseCount == 1 && (it.recurring || it.prepaid) && it.token.isNotBlank()
    }.singleOrNull()
}
