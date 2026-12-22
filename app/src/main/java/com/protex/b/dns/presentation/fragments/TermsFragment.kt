package com.protex.b.dns.presentation.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.protex.b.dns.R
import com.protex.b.dns.databinding.FragmentTermsBinding

class TermsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = FragmentTermsBinding.inflate(inflater, container, false)
        binding.termsText.setText(R.string.subscription_terms)
        return binding.root
    }
}
