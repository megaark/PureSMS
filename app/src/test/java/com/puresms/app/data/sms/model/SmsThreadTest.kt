package com.puresms.app.data.sms.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SmsThreadTest {
    private val threads = listOf(
        SmsThread(address = "+15550001", body = "Meeting at noon", date = 2L, unread = true),
        SmsThread(address = "Alex", body = "See you soon", date = 1L, unread = false)
    )

    @Test
    fun matchingBlankQueryReturnsAllThreads() {
        assertEquals(threads, threads.matching("  "))
    }

    @Test
    fun matchingSearchIsCaseInsensitiveAcrossAddressAndBody() {
        assertEquals(listOf(threads[0]), threads.matching("NOON"))
        assertEquals(listOf(threads[1]), threads.matching("alex"))
    }

    @Test
    fun matchingUnknownQueryReturnsNoThreads() {
        assertEquals(emptyList<SmsThread>(), threads.matching("missing"))
    }
}
