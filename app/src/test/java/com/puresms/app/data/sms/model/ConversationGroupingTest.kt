package com.puresms.app.data.sms.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationGroupingTest {
    @Test
    fun groupsFormattedAddressesAndUsesLatestActivity() {
        val messages = listOf(
            record(1, "+1 (555) 010-1234", "older", 100L, unread = true),
            record(2, "+15550101234", "latest", 300L, unread = true),
            record(3, "Alex", "other", 200L, unread = false)
        )

        val result = groupSmsMessages(messages)

        assertEquals(2, result.size)
        assertEquals("+15550101234", result.first().address)
        assertEquals("latest", result.first().latestMessage.body)
        val numberConversation = result.first()
        assertEquals(2, numberConversation.addressAliases.size)
        assertEquals("latest", numberConversation.latestMessage.body)
        assertEquals(2, numberConversation.unreadCount)
        assertEquals("other", result.last().latestMessage.body)
    }

    @Test
    fun usesContactNameForDisplayAndKeepsNumberFallback() {
        val message = record(1, "+1 (555) 010-1234", "hi", 100L, false)
        val key = normalizeConversationAddress(message.address)
        val withContact = groupSmsMessages(listOf(message), mapOf(key to "Morgan")).single()
        val withoutContact = groupSmsMessages(listOf(message)).single()

        assertEquals("Morgan", withContact.displayName)
        assertEquals(message.address, withoutContact.displayName)
    }

    @Test
    fun normalizesDigitsButKeepsAlphanumericSendersDistinct() {
        assertEquals(
            normalizeConversationAddress("+1 (555) 010-1234"),
            normalizeConversationAddress("+15550101234")
        )
        assertTrue(normalizeConversationAddress("Shop-123") != normalizeConversationAddress("123"))
    }

    @Test
    fun messagesAreOrderedOldestToNewestWithIdTieBreak() {
        val ordered = orderSmsChronologically(listOf(
            record(3, "Alex", "new", 200L, false),
            record(2, "Alex", "same-time-later-id", 100L, false),
            record(1, "Alex", "same-time-first", 100L, false)
        ))

        assertEquals(listOf(1L, 2L, 3L), ordered.map { it.id })
    }

    private fun record(id: Long, address: String, body: String, date: Long, unread: Boolean) =
        SmsRecord(id, address, body, date, type = 1, status = -1, unread = unread, subscriptionId = null)
}
