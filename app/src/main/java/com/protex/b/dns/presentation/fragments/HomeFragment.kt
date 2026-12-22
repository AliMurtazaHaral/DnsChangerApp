package com.protex.b.dns.presentation.fragments

import android.app.Activity.RESULT_OK
import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import android.net.VpnService
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.protex.b.dns.R
import com.protex.b.dns.data.models.DnsProfiles
import com.protex.b.dns.databinding.FragmentHomeBinding
import com.protex.b.dns.presentation.vpn.DnsVpnService
import com.protex.b.dns.utils.ads.AdsManager
import com.protex.b.dns.utils.ads.ConnectGate
import com.protex.b.dns.utils.constant.Constants
import com.protex.b.dns.utils.extensions.navigateTo
import com.protex.b.dns.utils.extensions.onBackPressedDispatcher
import com.protex.b.dns.utils.extensions.setDebounceClickListener
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = requireNotNull(_binding)
    private var selectedDnsId: String? = null
    private var isSwitchChanging = false
    private val connectGate get() = ViewModelProvider(this)[ConnectViewModel::class.java].gate
    private var disclosureDialog: androidx.appcompat.app.AlertDialog? = null
    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            val dnsId = selectedDnsId
            selectedDnsId = null
            if (dnsId != null) connectWithAd(dnsId)
        }

    private val requestVpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val selected = selectedDnsId
            selectedDnsId = null
            if (result.resultCode == RESULT_OK && selected != null) {
                prepareNotificationAndConnect(selected)
            } else {
                context?.let { Toast.makeText(it, "VPN permission denied.", Toast.LENGTH_SHORT).show() }
            }
            renderState(DnsVpnService.state.value)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedDnsId = savedInstanceState?.getString("pending_dns_id")
        if (!Constants.backFromDnsChangerFrag) {
            Constants.connectedDns = DnsVpnService.getActiveDnsId()
                ?: requireContext().getSharedPreferences("dns_selection", 0)
                    .getString("selected_id", "google") ?: "google"
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pending_dns_id", selectedDnsId)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        AdsManager.bindBanner(binding.adHomeBanner)
        onBackPressedDispatcher { showMaterialExitDialog() }
        clickListeners()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DnsVpnService.state.collect { renderState(it) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AdsManager.loadInterstitial(requireContext())
        if (Constants.backFromDnsChangerFrag) {
            Constants.backFromDnsChangerFrag = false
            prepareAndStart(DnsProfiles.byId(Constants.connectedDns).id)
        }
        renderState(DnsVpnService.state.value)
    }

    private fun renderState(state: DnsVpnService.State) {
        val views = _binding ?: return
        val busy = (state.connecting && state.error == null) || selectedDnsId != null || connectGate.busy
        isSwitchChanging = true
        views.switchCustom.isChecked = state.connected || state.connecting || busy
        views.switchCustom.isEnabled = !busy
        views.mcvDefaultDns.isEnabled = !busy
        isSwitchChanging = false
        views.tvStatus.text = when {
            busy || state.connecting -> getString(R.string.dns_connecting)
            state.connected -> getString(R.string.connected)
            else -> getString(R.string.disconnected)
        }
        views.tvPrivate.text = when {
            state.error != null -> getString(R.string.dns_connection_error, state.error)
            state.connected -> getString(R.string.dns_active_detail)
            else -> getString(R.string.dns_inactive_detail)
        }
        val id = state.dnsId ?: DnsProfiles.byId(Constants.connectedDns).id
        views.tvDnsName.text = when (id) {
            "cloudflare" -> "Cloudflare DNS"
            "adguard" -> "AdGuard DNS"
            "opendns" -> "Open DNS"
            else -> "Google DNS"
        }
        views.tvDnsPing.text = "${DnsProfiles.byId(id).displayName} over HTTPS"
    }

    private fun clickListeners() {
        binding.switchCustom.setOnCheckedChangeListener { _, checked ->
            if (isSwitchChanging) return@setOnCheckedChangeListener
            if (checked) prepareAndStart(DnsProfiles.byId(Constants.connectedDns).id)
            else DnsVpnService.stop(requireContext())
        }
        binding.ivTopSettings.setDebounceClickListener {
            // Subscription/settings navigation should remain immediate and reliable.
            navigateTo(R.id.homeFragment, R.id.action_homeFragment_to_settingsFragment)
        }
        binding.btnPremium.setDebounceClickListener {
            navigateTo(R.id.homeFragment, R.id.action_homeFragment_to_premiumSubscriptionFragment)
        }
        binding.mcvDefaultDns.setDebounceClickListener {
            navigateTo(R.id.homeFragment, R.id.action_homeFragment_to_changeDnsFragment)
        }
    }

    private fun prepareAndStart(dnsId: String) {
        if (selectedDnsId != null || connectGate.busy || DnsVpnService.state.value.connecting) return
        val consent = requireContext().getSharedPreferences("dns_consent", 0)
        val adGuard = DnsProfiles.byId(dnsId).id == "adguard"
        val profile = DnsProfiles.byId(dnsId)
        val consentKey = if (adGuard) "adguard_doh_v1" else "${profile.id}_doh_v1"
        if (!consent.getBoolean(consentKey, false)) {
            if (disclosureDialog?.isShowing == true) return
            renderState(DnsVpnService.state.value)
            disclosureDialog = MaterialAlertDialogBuilder(requireContext())
                .setTitle(if (adGuard) getString(R.string.vpn_adguard_title) else "Connect DNS through ${profile.displayName}")
                .setMessage(if (adGuard) getString(R.string.vpn_adguard_message) else getString(R.string.vpn_provider_disclosure, profile.displayName))
                .setPositiveButton(R.string.vpn_disclosure_agree) { _, _ ->
                    consent.edit().putBoolean(consentKey, true).apply()
                    prepareAndStart(dnsId)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .setOnDismissListener { renderState(DnsVpnService.state.value) }
                .show()
            return
        }
        Constants.connectedDns = dnsId
        requireContext().getSharedPreferences("dns_selection", 0).edit().putString("selected_id", dnsId).apply()
        try {
            val intent = VpnService.prepare(requireContext())
            if (intent != null) {
                selectedDnsId = dnsId
                renderState(DnsVpnService.state.value)
                requestVpnPermission.launch(intent)
            } else {
                prepareNotificationAndConnect(dnsId)
            }
        } catch (error: Exception) {
            selectedDnsId = null
            renderState(DnsVpnService.State(error = error.message ?: "Unable to request VPN permission"))
        }
    }

    private fun prepareNotificationAndConnect(dnsId: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !requireContext().getSharedPreferences("dns_selection", 0).getBoolean("notification_requested", false)) {
            requireContext().getSharedPreferences("dns_selection", 0).edit().putBoolean("notification_requested", true).apply()
            selectedDnsId = dnsId
            renderState(DnsVpnService.state.value)
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else connectWithAd(dnsId)
    }

    private fun connectWithAd(dnsId: String) {
        if (!isAdded || _binding == null) return
        val notifications = NotificationManagerCompat.from(requireContext())
        val channelBlocked = Build.VERSION.SDK_INT >= 26 &&
            notifications.getNotificationChannel("dns_vpn_channel")?.importance == android.app.NotificationManager.IMPORTANCE_NONE
        if (!notifications.areNotificationsEnabled() || channelBlocked) {
            Toast.makeText(requireContext(), "Android notifications are disabled. The DNS connection notification will not be visible.", Toast.LENGTH_LONG).show()
        }
        val appContext = requireContext().applicationContext
        connectGate.connect(
            showPreloadedAd = { done -> AdsManager.showInterstitial(requireActivity(), done) },
            connect = { DnsVpnService.start(appContext, dnsId) }
        )
        renderState(DnsVpnService.state.value)
    }

    private fun showMaterialExitDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Exit")
            .setMessage("Are you sure you want to exit the app?")
            .setPositiveButton("Yes") { _, _ -> requireActivity().finish() }
            .setNegativeButton("No") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onDestroyView() {
        disclosureDialog?.dismiss()
        disclosureDialog = null
        _binding?.let { AdsManager.releaseBanner(it.adHomeBanner) }
        _binding = null
        super.onDestroyView()
    }
}

