package com.protex.b.dns.billing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class PurchaseProcessorTest {
    private val processor = PurchaseProcessor(setOf("premium", "premium"))
    private fun item(token: String = "token", status: PurchaseProcessor.Status = PurchaseProcessor.Status.PURCHASED,
        acknowledged: Boolean = false, product: String = "premium") =
        PurchaseProcessor.Item(token, listOf(product), status, acknowledged)

    @Test fun completedPaymentIsAcknowledgedBeforeGrant() = runBlocking {
        val acknowledgements = mutableListOf<String>()
        val result = processor.process(listOf(item())) { acknowledgements += it }
        assertEquals(listOf("token"), acknowledgements)
        assertEquals(setOf("premium"), result.activeProducts)
        assertFalse(result.pending)
        assertNull(result.acknowledgementError)
    }

    @Test fun pendingPaymentNeverAcknowledgesOrGrants() = runBlocking {
        val result = processor.process(listOf(item(status = PurchaseProcessor.Status.PENDING))) { fail("Pending purchase acknowledged") }
        assertTrue(result.pending)
        assertTrue(result.activeProducts.isEmpty())
        assertFalse(result.hasPurchased)
    }

    @Test fun restoredAcknowledgedPurchaseDoesNotAcknowledgeAgain() = runBlocking {
        val result = processor.process(listOf(item(acknowledged = true))) { fail("Duplicate acknowledgement") }
        assertEquals(setOf("premium"), result.activeProducts)
    }

    @Test fun acknowledgementFailureCanBeRetried() = runBlocking {
        val failed = processor.process(listOf(item())) { throw IOException("offline") }
        assertTrue(failed.activeProducts.isEmpty())
        assertTrue(failed.hasPurchased)
        assertEquals("offline", failed.acknowledgementError)
        val retried = processor.process(listOf(item())) { }
        assertEquals(setOf("premium"), retried.activeProducts)
    }

    @Test fun oneFailedAcknowledgementDoesNotHideAnotherActiveSubscription() = runBlocking {
        val result = processor.process(listOf(item(), item("yearly", acknowledged = true, product = "premium"))) {
            throw IOException("offline")
        }
        assertEquals(setOf("premium"), result.activeProducts)
    }

    @Test fun unknownAndUnspecifiedPurchasesDoNotGrant() = runBlocking {
        val result = processor.process(listOf(item(product = "other"), item("unknown", status = PurchaseProcessor.Status.UNSPECIFIED))) {
            fail("Unrecognized purchase acknowledged")
        }
        assertTrue(result.activeProducts.isEmpty())
        assertFalse(result.hasPurchased)
        assertFalse(result.pending)
    }

    @Test fun duplicateTokensAreProcessedOnce() = runBlocking {
        var calls = 0
        processor.process(listOf(item(), item())) { calls++ }
        assertEquals(1, calls)
    }

    @Test fun cancellationIsNotConvertedToPaymentFailure() = runBlocking {
        try {
            processor.process(listOf(item())) { throw CancellationException("cancelled") }
            fail("Cancellation swallowed")
        } catch (_: CancellationException) { }
    }
}

