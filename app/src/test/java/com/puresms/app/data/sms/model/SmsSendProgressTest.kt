package com.puresms.app.data.sms.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SmsSendProgressTest {
    @Test
    fun multipartMustHaveEveryPartSentBeforeReportingSent() {
        val progress = SmsSendProgress(partCount = 2)
            .recordSentPart(0, succeeded = true)
        assertEquals(SmsSendState.SUBMITTING, progress.state)
        assertEquals(SmsSendState.SENT,
            progress.recordSentPart(1, succeeded = true).state)
    }

    @Test
    fun onlySuccessfulReportsForEveryPartConfirmDelivery() {
        val firstReport = SmsSendProgress(partCount = 2)
            .recordSentPart(0, true)
            .recordSentPart(1, true)
            .recordDeliveryReport(0, status = 0)
        assertEquals(SmsSendState.SENT, firstReport.state)
        assertEquals(SmsSendState.DELIVERED,
            firstReport.recordDeliveryReport(1, status = 31).state)
    }

    @Test
    fun sendFailureAndPermanentDeliveryFailureRemainDistinct() {
        assertEquals(
            SmsSendState.FAILED,
            SmsSendProgress(1).recordSentPart(0, succeeded = false).state
        )
        assertEquals(
            SmsSendState.DELIVERY_FAILED,
            SmsSendProgress(1).recordSentPart(0, succeeded = true)
                .recordDeliveryReport(0, status = 64).state
        )
    }

    @Test
    fun duplicatePartCallbacksDoNotOvercount() {
        val progress = SmsSendProgress(2)
            .recordSentPart(0, succeeded = true)
            .recordSentPart(0, succeeded = true)
        assertEquals(SmsSendState.SUBMITTING, progress.state)
        assertEquals(setOf(0), progress.sentParts)
    }

    @Test
    fun deliveryReportMayArriveBeforeSentCallbackWithoutPrematureSuccess() {
        val reportFirst = SmsSendProgress(1).recordDeliveryReport(0, status = 0)
        assertEquals(SmsSendState.SUBMITTING, reportFirst.state)
        assertEquals(SmsSendState.DELIVERED, reportFirst.recordSentPart(0, true).state)
    }

    @Test
    fun repeatedDeliveryReportsDoNotChangeMultipartCompletionCount() {
        val progress = SmsSendProgress(2)
            .recordDeliveryReport(0, 0)
            .recordDeliveryReport(0, 0)
        assertEquals(setOf(0), progress.deliveredParts)
        assertEquals(SmsSendState.SUBMITTING, progress.state)
    }
}
