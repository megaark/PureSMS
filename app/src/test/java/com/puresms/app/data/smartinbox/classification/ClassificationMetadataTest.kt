package com.puresms.app.data.smartinbox.classification

import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.sms.model.normalizeSenderRuleAddress
import com.puresms.app.data.smartinbox.model.ClassificationMetadata
import com.puresms.app.data.smartinbox.model.ClassificationSource
import com.puresms.app.data.smartinbox.model.ClassificationDecision
import com.puresms.app.data.smartinbox.model.ClassifiedSms
import com.puresms.app.data.smartinbox.model.CorrectionScope
import com.puresms.app.data.smartinbox.model.SmartCategory
import com.puresms.app.data.smartinbox.model.SmartInboxPreferences
import com.puresms.app.data.smartinbox.model.countSmartInboxCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassificationMetadataTest {
    private val classifier = LocalSmsClassifier()

    @Test
    fun senderRuleTakesPrecedenceOverAutomaticPredictionAndSpecificCorrectionWins() {
        val message = fixtureMessage(8, "Fixture-Sender", "Fixture promotion special offer")
        val seeded = applyCategoryCorrection(
            ClassificationMetadata(), message.id, message.address, SmartCategory.SERVICES,
            CorrectionScope.EXISTING_AND_FUTURE_FROM_SENDER, nowMillis = 2_000L
        ).metadata
        val ruleDecision = resolveClassification(message, seeded, classifier)
        assertEquals(SmartCategory.SERVICES, ruleDecision.category)
        assertEquals(ClassificationSource.SENDER_RULE, ruleDecision.source)

        val specific = applyCategoryCorrection(
            seeded, message.id, message.address, SmartCategory.PERSONAL,
            CorrectionScope.THIS_MESSAGE, nowMillis = 3_000L
        ).metadata
        assertEquals(SmartCategory.PERSONAL, resolveClassification(message, specific, classifier).category)
    }

    @Test
    fun futureOnlyRuleDoesNotRetroactivelyChangeOlderMessages() {
        val current = fixtureMessage(9, "Fixture-Sender", "Fixture service update", date = 5_000L)
        val older = fixtureMessage(10, "Fixture-Sender", "Fixture service update", date = 4_000L)
        val change = applyCategoryCorrection(
            ClassificationMetadata(), current.id, current.address, SmartCategory.SPAM,
            CorrectionScope.FUTURE_FROM_SENDER, nowMillis = 5_000L
        )
        assertEquals(SmartCategory.SPAM, resolveClassification(current, change.metadata, classifier).category)
        assertEquals(SmartCategory.SERVICES, resolveClassification(older, change.metadata, classifier).category)
        assertEquals(5_000L, change.metadata.senderRules.values.single().appliesAfterMillis)
    }

    @Test
    fun correctionUndoRestoresPreviousMessageOverrideAndSenderRule() {
        val message = fixtureMessage(11, "Fixture-Sender", "Fixture unknown text")
        val initial = applyCategoryCorrection(
            ClassificationMetadata(), message.id, message.address, SmartCategory.PERSONAL,
            CorrectionScope.THIS_MESSAGE, nowMillis = 1_000L
        ).metadata
        val changed = applyCategoryCorrection(
            initial, message.id, message.address, SmartCategory.SPAM,
            CorrectionScope.FUTURE_FROM_SENDER, nowMillis = 2_000L
        )
        assertEquals(SmartCategory.SPAM, resolveClassification(message, changed.metadata, classifier).category)

        val undone = undoCategoryCorrection(changed.metadata, changed.undo)
        assertEquals(SmartCategory.PERSONAL, resolveClassification(message, undone, classifier).category)
        assertFalse(undone.senderRules.containsKey("fixture-sender"))
    }

    @Test
    fun senderRulesCanBeEditedAndRemovedWithoutChangingTheEffectiveDate() {
        val initial = updateSenderRule(
            ClassificationMetadata(), "Fixture-Sender", SmartCategory.PROMOTIONS, 2_000L
        )
        val edited = updateSenderRule(initial, "fixture-sender", SmartCategory.SERVICES, 8_000L)
        val rule = edited.senderRules.values.single()
        assertEquals(SmartCategory.SERVICES, rule.category)
        assertEquals(Long.MIN_VALUE, rule.appliesAfterMillis)

        val removed = removeSenderRule(edited, "FIXTURE-SENDER")
        assertTrue(removed.senderRules.isEmpty())

        val futureOnly = updateSenderRule(
            ClassificationMetadata(), "Fixture-Sender", SmartCategory.PROMOTIONS,
            nowMillis = 4_000L, includeExisting = false
        )
        val expanded = updateSenderRule(
            futureOnly, "Fixture-Sender", SmartCategory.SERVICES,
            nowMillis = 8_000L, includeExisting = true
        )
        assertEquals(Long.MIN_VALUE, expanded.senderRules.values.single().appliesAfterMillis)
    }

    @Test
    fun existingAndFutureSenderRuleAppliesAcrossDatesAndSpamCanBeRecovered() {
        val earlier = fixtureMessage(12, "Fixture-Sender", "Fixture unknown text", date = 1_000L)
        val later = fixtureMessage(13, "Fixture-Sender", "Fixture unknown text", date = 9_000L)
        val rule = applyCategoryCorrection(
            ClassificationMetadata(), later.id, later.address, SmartCategory.SPAM,
            CorrectionScope.EXISTING_AND_FUTURE_FROM_SENDER, nowMillis = 9_000L
        ).metadata
        assertEquals(SmartCategory.SPAM, resolveClassification(earlier, rule, classifier).category)
        assertEquals(SmartCategory.SPAM, resolveClassification(later, rule, classifier).category)

        val recovered = applyCategoryCorrection(
            rule, earlier.id, earlier.address, SmartCategory.PERSONAL,
            CorrectionScope.THIS_MESSAGE, nowMillis = 10_000L
        ).metadata
        assertEquals(SmartCategory.PERSONAL, resolveClassification(earlier, recovered, classifier).category)
        assertEquals(SmartCategory.SPAM, resolveClassification(later, recovered, classifier).category)
    }

    @Test
    fun disabledBankingRuleDoesNotOverrideExplicitUserBankingCategory() {
        val message = fixtureMessage(14, "Fixture-Bank", "Fixture bank transaction alert")
        val metadata = applyCategoryCorrection(
            ClassificationMetadata(preferences = SmartInboxPreferences(bankingAutoClassificationEnabled = false)),
            message.id, message.address, SmartCategory.BANKING,
            CorrectionScope.THIS_MESSAGE, nowMillis = 7_000L
        ).metadata
        val decision = resolveClassification(message, metadata, classifier)
        assertEquals(SmartCategory.BANKING, decision.category)
        assertEquals(ClassificationSource.MESSAGE_CORRECTION, decision.source)
        assertNull(decision.otpCode)
    }

    @Test
    fun categoryVisibilityOrderingAndCountsRemainAccurate() {
        val preferences = SmartInboxPreferences(
            visibleCategories = setOf(SmartCategory.OTP, SmartCategory.SPAM),
            categoryOrder = listOf(SmartCategory.SPAM, SmartCategory.OTP)
        ).normalized()
        assertEquals(listOf(SmartCategory.SPAM, SmartCategory.OTP) +
            SmartCategory.entries.filter { it !in setOf(SmartCategory.SPAM, SmartCategory.OTP) },
            preferences.categoryOrder)
        assertEquals(setOf(SmartCategory.OTP, SmartCategory.SPAM), preferences.visibleCategories)

        val messages = listOf(
            classified(SmartCategory.OTP, id = 21),
            classified(SmartCategory.SPAM, id = 22),
            classified(SmartCategory.OTP, id = 23)
        )
        val counts = countSmartInboxCategories(messages)
        assertEquals(messages.size, counts.values.sum())
        assertEquals(2, counts[SmartCategory.OTP])
        assertEquals(1, counts[SmartCategory.SPAM])
        assertEquals(0, counts[SmartCategory.UNKNOWN])
    }

    @Test
    fun senderRuleKeyPreservesPunctuationInSyntheticAlphanumericAddresses() {
        assertEquals("fixture-sender", normalizeSenderRuleAddress(" FIXTURE-SENDER "))
        assertNotEquals(
            normalizeSenderRuleAddress("fixture.sender@example.invalid"),
            normalizeSenderRuleAddress("fixturesender@example.invalid")
        )
    }

    @Test
    fun correctionMetadataDoesNotMutateTheProviderMessage() {
        val message = fixtureMessage(24, "fixture-sender", "Fixture original body")
        val bodyBefore = message.body
        applyCategoryCorrection(
            ClassificationMetadata(), message.id, message.address, SmartCategory.PROMOTIONS,
            CorrectionScope.THIS_MESSAGE, nowMillis = 9_000L
        )
        assertEquals(bodyBefore, message.body)
    }

    private fun classified(category: SmartCategory, id: Long): ClassifiedSms {
        val message = fixtureMessage(id, "fixture-$id", "Fixture content")
        return ClassifiedSms(
            message,
            message.address,
            ClassificationDecision(category, 100, "Synthetic fixture", ClassificationSource.MESSAGE_CORRECTION)
        )
    }

    private fun fixtureMessage(id: Long, address: String, body: String, date: Long = 5_000L) =
        SmsRecord(id, address, body, date, type = 1, status = 0, unread = true, subscriptionId = null)
}
