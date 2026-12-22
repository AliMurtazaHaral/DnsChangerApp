package com.protex.b.dns.billing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException

/** Shared processing for Play callbacks and complete owned-purchase queries. */
internal class PurchaseProcessor(private val knownProducts: Set<String>) {
    enum class Status { PURCHASED, PENDING, UNSPECIFIED }
    data class Item(val token: String, val products: List<String>, val status: Status, val acknowledged: Boolean)
    data class Result(val activeProducts: Set<String>, val pending: Boolean, val hasPurchased: Boolean, val acknowledgementError: String?)

    suspend fun process(items: List<Item>, acknowledge: suspend (String) -> Unit): Result {
        val matching = items.filter { item -> item.products.any { it in knownProducts } }.distinctBy { it.token }
        val active = mutableSetOf<String>()
        var errorMessage: String? = null
        for (item in matching.filter { it.status == Status.PURCHASED }) {
            try {
                if (!item.acknowledged) acknowledge(item.token)
                active += item.products.filter { it in knownProducts }
            } catch (error: Exception) {
                if (error is CancellationException && error !is TimeoutCancellationException) throw error
                errorMessage = error.message ?: "Purchase confirmation failed. Tap Restore to retry."
            }
        }
        return Result(active, matching.any { it.status == Status.PENDING },
            matching.any { it.status == Status.PURCHASED }, errorMessage)
    }
}
