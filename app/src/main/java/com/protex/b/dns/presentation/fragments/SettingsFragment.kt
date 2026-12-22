package com.protex.b.dns.presentation.fragments

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import com.protex.b.dns.DnsChangerApplication
import com.protex.b.dns.R
import com.protex.b.dns.databinding.FragmentSettingsBinding

import com.protex.b.dns.utils.extensions.navigateTo
import com.protex.b.dns.utils.extensions.setDebounceClickListener
import com.protex.b.dns.utils.ui.showSubscriptionPrompt

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = requireNotNull(_binding)


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        inIt()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DnsChangerApplication.instance.billing.state.collect { state ->
                    binding.tvAuthState.setText(if (state.premium) R.string.premium_active else R.string.free_user)
                }
            }
        }
    }

        private fun inIt() {
        clickListeners()
        binding.tvVersion.text = getAppVersionName(requireActivity())
        binding.tvAuthState.text = if (DnsChangerApplication.instance.billing.state.value.premium) getString(R.string.premium_active) else getString(R.string.free_user)
        binding.tvAuthAction.visibility = View.VISIBLE
        binding.tvAuthAction.text = getString(R.string.ad_privacy_options)
    }

    override fun onResume() {
        super.onResume()
        binding.tvAuthState.text = if (DnsChangerApplication.instance.billing.state.value.premium) getString(R.string.premium_active) else getString(R.string.free_user)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun clickListeners() {
        binding.apply {
            tvAbout.setDebounceClickListener {
                navigateTo(R.id.settingsFragment, R.id.action_settingsFragment_to_aboutUsFragment)
            }
            tvPrivacy.setDebounceClickListener {
                navigateTo(R.id.settingsFragment, R.id.action_settingsFragment_to_privacyFragment)
            }
            tvTerms.setDebounceClickListener {
                navigateTo(R.id.settingsFragment, R.id.action_settingsFragment_to_termsFragment)
            }
            tvRemoveAds.setDebounceClickListener {
                showSubscriptionPrompt(
                    onSubscribeNow = {
                        navigateTo(R.id.settingsFragment, R.id.action_settingsFragment_to_subscriptionPlansFragment)
                    },
                    onContinueWithAds = {
                        Toast.makeText(requireContext(), R.string.continue_with_ads, Toast.LENGTH_SHORT).show()
                    }
                )
            }
            tvAuthAction.setDebounceClickListener { com.protex.b.dns.utils.ads.AdsManager.showPrivacyOptions(requireActivity()) }
        }
    }

    fun getAppVersionName(context: Context): String? {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
            null
        }
    }
}

