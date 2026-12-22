package com.protex.b.dns.presentation.fragments

import androidx.lifecycle.ViewModel
import com.protex.b.dns.utils.ads.ConnectGate

class ConnectViewModel : ViewModel() {
    val gate = ConnectGate()
    override fun onCleared() { gate.cancel() }
}
