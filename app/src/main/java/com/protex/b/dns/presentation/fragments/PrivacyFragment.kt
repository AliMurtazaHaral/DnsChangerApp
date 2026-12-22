package com.protex.b.dns.presentation.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.protex.b.dns.R
import com.protex.b.dns.databinding.FragmentPrivacyBinding

class PrivacyFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = FragmentPrivacyBinding.inflate(inflater, container, false)
        binding.privacyText.setText(R.string.privacy_policy)
        binding.privacyText.autoLinkMask = android.text.util.Linkify.WEB_URLS
        return binding.root
    }
}
