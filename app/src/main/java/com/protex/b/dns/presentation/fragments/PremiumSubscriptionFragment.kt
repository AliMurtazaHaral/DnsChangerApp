package com.protex.b.dns.presentation.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.protex.b.dns.DnsChangerApplication
import com.protex.b.dns.R
import com.protex.b.dns.billing.BillingManager
import com.protex.b.dns.data.model.SubscriptionPlan
import com.protex.b.dns.databinding.FragmentPremiumSubscriptionBinding
import com.protex.b.dns.databinding.ItemSubscriptionPlanCardBinding
import com.protex.b.dns.utils.extensions.setDebounceClickListener
import kotlinx.coroutines.launch

open class PremiumSubscriptionFragment : Fragment() {
    private var _binding: FragmentPremiumSubscriptionBinding? = null
    private val binding get() = requireNotNull(_binding)
    private val billing get() = DnsChangerApplication.instance.billing
    private var selectedPlan = SubscriptionPlan.MONTHLY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedPlan = SubscriptionPlan.entries.firstOrNull { it.name == savedInstanceState?.getString("plan") } ?: SubscriptionPlan.MONTHLY
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPremiumSubscriptionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.ivClose.setOnClickListener { findNavController().popBackStack() }
        cards().forEach { (plan, pair) -> pair.first.setDebounceClickListener {
            selectedPlan = plan
            render(billing.state.value)
        } }
        binding.btnBuy.setDebounceClickListener { billing.buy(requireActivity(), selectedPlan) }
        binding.btnRestore.setDebounceClickListener { billing.refresh(true) }
        binding.btnManageSubscription.setDebounceClickListener { billing.manageSubscriptions(requireActivity()) }
        binding.btnPrivacyPolicy.setDebounceClickListener { showDocument(R.string.privacy_information, R.string.privacy_policy) }
        binding.btnSubscriptionTerms.setDebounceClickListener { showDocument(R.string.terms_and_conditions, R.string.subscription_terms) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                billing.state.collect { render(it) }
            }
        }
        billing.refresh()
    }

    private fun cards(): Map<SubscriptionPlan, Pair<MaterialCardView, ItemSubscriptionPlanCardBinding>> = mapOf(
        SubscriptionPlan.WEEKLY to (binding.cardWeekly to binding.planWeeklyContent),
        SubscriptionPlan.MONTHLY to (binding.cardMonthly to binding.planMonthlyContent),
        SubscriptionPlan.SIX_MONTHS to (binding.cardSixMonths to binding.planSixMonthsContent),
        SubscriptionPlan.YEARLY to (binding.cardYearly to binding.planYearlyContent)
    )

    private fun render(state: BillingManager.State) {
        if (_binding == null) return
        val selectedOffer = state.offers[selectedPlan]
        binding.btnBuy.isEnabled = !state.loading && !state.premium && !state.pendingPurchase && state.checkedPurchases && selectedOffer != null
        binding.btnBuy.text = when {
            state.premium -> getString(R.string.premium_active)
            state.pendingPurchase -> "Payment pending"
            selectedOffer != null -> if (selectedOffer.recurring)
                "Subscribe · ${selectedOffer.price} / ${selectedPlan.periodLabel}"
                else "Buy · ${selectedOffer.price} / ${selectedPlan.periodLabel} (prepaid)"
            else -> getString(R.string.premium_buy)
        }
        binding.btnRestore.isEnabled = !state.loading
        binding.progressBar.visibility = if (state.loading) View.VISIBLE else View.GONE
        binding.tvRestoreResult.visibility = View.VISIBLE
        binding.tvRestoreResult.text = state.message.ifBlank {
            if (state.premium) getString(R.string.premium_active) else if (state.loading) "Checking Google Play…" else ""
        }
        binding.tvSubscriptionDisclosure.text = when {
            selectedOffer == null -> "Select an available plan to see its Google Play price and payment terms."
            selectedOffer.recurring -> getString(R.string.subscription_disclosure)
            else -> "Prepaid ${selectedPlan.displayName.lowercase()} access. One payment of ${selectedOffer.price}; does not renew automatically. Access ends when the paid period expires. Manage available top-ups in Google Play."
        }
        cards().forEach { (plan, pair) ->
            val (card, content) = pair
            val offer = state.offers[plan]
            val selected = selectedPlan == plan
            card.strokeColor = ContextCompat.getColor(requireContext(), if (selected) R.color.premium_green else R.color.premium_card_stroke)
            content.ivPlanSelection.setImageResource(if (selected) R.drawable.ic_radio_selected else R.drawable.ic_radio_unselected)
            content.tvPlanTitle.text = plan.displayName
            content.tvPlanPrice.text = offer?.price ?: if (state.loading) "…" else "Unavailable"
            content.tvPlanBilling.text = when {
                offer == null -> "Unavailable"
                offer.recurring -> "Renews every ${plan.periodLabel}"
                else -> "Prepaid · does not auto-renew"
            }
            content.tvPlanSubPrice.text = "per ${plan.periodLabel}"
            content.tvPlanSaveBadge.visibility = View.GONE
            content.tvPlanDuration.text = when (plan) {
                SubscriptionPlan.SIX_MONTHS -> "6"
                SubscriptionPlan.YEARLY -> "12"
                else -> "1"
            }
            content.tvPlanDurationUnit.text = if (plan == SubscriptionPlan.WEEKLY) "WEEK" else "MONTHS"
        }
    }

    private fun showDocument(title: Int, text: Int) {
        MaterialAlertDialogBuilder(requireContext()).setTitle(title).setMessage(text)
            .setPositiveButton(android.R.string.ok, null).show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("plan", selectedPlan.name)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}

