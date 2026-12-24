package com.puresms.app.data.smartinbox.classification

import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.smartinbox.model.ClassificationSource
import com.puresms.app.data.smartinbox.model.ClassificationMetadata
import com.puresms.app.data.smartinbox.model.SafeClassificationDiagnostic
import com.puresms.app.data.smartinbox.model.SmartCategory
import com.puresms.app.data.smartinbox.model.SmartInboxPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSmsClassifierTest {
    private val classifier = LocalSmsClassifier()

    @Test
    fun syntheticMessagesMatchExpectedLocalCategories() {
        assertEquals(SmartCategory.OTP, classifier.classify(
            "Fixture: your verification code is 482731.", SmartInboxPreferences()
        ).category)
        assertEquals(SmartCategory.PROMOTIONS, classifier.classify(
            "Fixture promotion: special offer for members.", SmartInboxPreferences()
        ).category)
        assertEquals(SmartCategory.SERVICES, classifier.classify(
            "Fixture delivery update: shipment scheduled.", SmartInboxPreferences()
        ).category)
        assertEquals(SmartCategory.PERSONAL, classifier.classify(
            "Fixture hello, thanks for checking in.", SmartInboxPreferences()
        ).category)
        assertEquals(SmartCategory.UNKNOWN, classifier.classify(
            "Fixture status update.", SmartInboxPreferences()
        ).category)
        assertEquals(SmartCategory.SPAM, classifier.classify(
            "Fixture: account suspended. Urgent, click here at https://invalid.example.",
            SmartInboxPreferences()
        ).category)
    }

    @Test
    fun otpCodeRequiresOneNearbyCandidateAndExplicitWording() {
        val otp = classifier.classify(
            "Fixture verification code: 482731.", SmartInboxPreferences()
        )
        assertEquals("482731", otp.otpCode)
        assertTrue(otp.confidencePercent >= 90)

        assertNull(classifier.classify(
            "Fixture order reference 482731.", SmartInboxPreferences()
        ).otpCode)
        assertNull(classifier.classify(
            "Fixture one-time payment of 482731 units.", SmartInboxPreferences()
        ).otpCode)
        assertNull(classifier.classify(
            "Fixture OTP reference 123456789.", SmartInboxPreferences()
        ).otpCode)
        assertNull(classifier.classify(
            "Fixture OTP has two values 482731 and 193847.", SmartInboxPreferences()
        ).otpCode)
    }

    @Test
    fun bankingAutomationIsOffByDefaultAndExtractsNoFinancialValue() {
        val fixture = "Fixture bank transaction alert for the sample account."
        assertEquals(SmartCategory.UNKNOWN, classifier.classify(fixture, SmartInboxPreferences()).category)
        val enabled = classifier.classify(
            fixture, SmartInboxPreferences(bankingAutoClassificationEnabled = true)
        )
        assertEquals(SmartCategory.BANKING, enabled.category)
        assertNull(enabled.otpCode)
    }

    @Test
    fun classificationReasonsAndDiagnosticFieldsDoNotContainMessageContent() {
        val privateFixture = "Fixture OTP value 482731 from private-sender-marker"
        val decision = classifier.classify(privateFixture, SmartInboxPreferences())
        val diagnostic = SafeClassificationDiagnostic(
            decision.category, decision.source, decision.confidencePercent
        ).format()

        assertFalse(decision.reason.contains("482731"))
        assertFalse(decision.reason.contains("private-sender-marker"))
        assertFalse(diagnostic.contains("482731"))
        assertFalse(diagnostic.contains("private-sender-marker"))
        assertEquals(ClassificationSource.LOCAL_RULES, decision.source)
    }

    @Test
    fun classifierIsPureLocalCodeWithNoPlatformOrNetworkInput() {
        val record = fixtureMessage(id = 7, address = "synthetic-sender", body = "Fixture hello")
        val decision = resolveClassification(record, ClassificationMetadata(), classifier)
        assertEquals(SmartCategory.PERSONAL, decision.category)
    }

    private fun fixtureMessage(id: Long, address: String, body: String, date: Long = 1_000L) =
        SmsRecord(id, address, body, date, type = 1, status = 0, unread = true, subscriptionId = null)
}
