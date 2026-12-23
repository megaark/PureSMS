package com.puresms.app.data.sms.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SmsSegmentCombinerTest {
    @Test
    fun combinesMultipartSegmentsInProviderOrder() {
        assertEquals("Hello from PureSMS", combineSmsSegments(listOf("Hello ", "from ", "PureSMS")))
    }

    @Test
    fun emptySegmentListProducesEmptyBody() {
        assertEquals("", combineSmsSegments(emptyList()))
    }

    @Test
    fun preservesEmptyMultipartPartsWithoutInventingSeparators() {
        assertEquals("firstthird", combineSmsSegments(listOf("first", "", "third")))
    }

    @Test
    fun onePartMessageIsReturnedUnchanged() {
        assertEquals("message body", combineSmsSegments(listOf("message body")))
    }
}
