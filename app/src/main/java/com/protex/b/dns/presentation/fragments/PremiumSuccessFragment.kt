package com.protex.b.dns.presentation.fragments

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.protex.b.dns.R
import com.protex.b.dns.databinding.FragmentPremiumSuccessBinding
import com.protex.b.dns.utils.extensions.setDebounceClickListener

class PremiumSuccessFragment : Fragment() {
    private val binding by lazy { FragmentPremiumSuccessBinding.inflate(layoutInflater) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding.tvSuccessMessage.text = getString(R.string.premium_purchase_complete)
        binding.btnGoHome.setDebounceClickListener {
            findNavController().navigate(R.id.action_premiumSuccessFragment_to_homeFragment)
        }
        return binding.root
    }
}