package com.protex.b.dns.presentation.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.protex.b.dns.R
import com.protex.b.dns.databinding.FragmentChangeDnsBinding
import com.protex.b.dns.utils.ads.AdsManager
import com.protex.b.dns.utils.constant.Constants
import com.protex.b.dns.utils.extensions.popFrom
import com.protex.b.dns.utils.extensions.setDebounceClickListener

class ChangeDnsFragment : Fragment() {
    private var _binding: FragmentChangeDnsBinding? = null
    private val binding get() = requireNotNull(_binding)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChangeDnsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        AdsManager.bindBanner(binding.adVpnBanner)
        binding.tvGoogle.setDebounceClickListener { selectDns("google") }
        binding.tvCloud.setDebounceClickListener { selectDns("cloud") }
        binding.tvAdguard.setDebounceClickListener { selectDns("ad") }
        binding.tvOpen.setDebounceClickListener { selectDns("open") }
        // Hostname resolution measures the current resolver, not these providers' latency.
        binding.tvGooglePing.setText(R.string.dns_shared_resolver)
        binding.tvCloudPing.text = "Cloudflare DNS over HTTPS"
        binding.tvOpenPing.text = "OpenDNS over HTTPS"
        binding.tvAdPing.setText(R.string.dns_adguard_resolver)
    }

    private fun selectDns(id: String) {
        Constants.connectedDns = id
        Constants.backFromDnsChangerFrag = true
        popFrom(R.id.changeDnsFragment)
    }

    override fun onDestroyView() {
        _binding?.let { AdsManager.releaseBanner(it.adVpnBanner) }
        _binding = null
        super.onDestroyView()
    }
}


