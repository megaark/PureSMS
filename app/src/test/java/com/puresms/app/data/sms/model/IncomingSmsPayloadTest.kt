package com.puresms.app.data.sms.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingSmsPayloadTest {
    private val payload = IncomingSmsPayload(
        address = "+15550001",
        body = "hello",
        timestamp = 1234L,
        serviceCenter = null,
        subscriptionId = 1
    )

    @Test
    fun exactProviderRecordIsIdentifiedAsDuplicate() {
        assertTrue(payload.matchesStoredMessage("+15550001", 1234L, "hello", 1))
    }

    @Test
    fun differentAddressDateOrBodyIsNotADuplicate() {
        assertFalse(payload.matchesStoredMessage("+15550002", 1234L, "hello"))
        assertFalse(payload.matchesStoredMessage("+15550001", 1235L, "hello"))
        assertFalse(payload.matchesStoredMessage("+15550001", 1234L, "different", 1))
        assertFalse(payload.matchesStoredMessage("+15550001", 1234L, "hello", 2))
    }
}
