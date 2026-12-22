package com.protex.b.dns.data.model

enum class SubscriptionPlan(val displayName: String, val basePlanId: String, val period: String, val periodLabel: String) {
    WEEKLY("Weekly", "weekly", "P1W", "week"),
    MONTHLY("Monthly", "monthly", "P1M", "month"),
    SIX_MONTHS("6 Months", "six-month", "P6M", "6 months"),
    YEARLY("Yearly", "yearly", "P1Y", "year");

    val productId: String get() = PRODUCT_ID
    companion object { const val PRODUCT_ID = "premium" }
}
