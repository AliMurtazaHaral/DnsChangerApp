package com.protex.b.dns.presentation.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.protex.b.dns.R
import com.protex.b.dns.databinding.FragmentSplashBinding
import com.protex.b.dns.utils.extensions.navigateTo
import com.protex.b.dns.utils.extensions.withDelay


class SplashFragment : Fragment() {
    private val binding by lazy {
        FragmentSplashBinding.inflate(layoutInflater)
    }
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        inIt()
        return binding.root
    }

    private fun inIt() {
        withDelay(2000) {
            navigateTo(R.id.splashFragment, R.id.action_splashFragment_to_homeFragment)
        }
    }
}
