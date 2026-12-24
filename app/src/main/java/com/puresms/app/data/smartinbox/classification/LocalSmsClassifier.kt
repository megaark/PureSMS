package com.puresms.app.data.smartinbox.classification

import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.sms.model.normalizeSenderRuleAddress
import com.puresms.app.data.smartinbox.model.CategoryOverride
import com.puresms.app.data.smartinbox.model.ClassificationDecision
import com.puresms.app.data.smartinbox.model.ClassificationMetadata
import com.puresms.app.data.smartinbox.model.ClassificationSource
import com.puresms.app.data.smartinbox.model.ClassificationUndo
import com.puresms.app.data.smartinbox.model.CorrectionScope
import com.puresms.app.data.smartinbox.model.MetadataCorrection
import com.puresms.app.data.smartinbox.model.SenderCategoryRule
import com.puresms.app.data.smartinbox.model.SmartCategory
import com.puresms.app.data.smartinbox.model.SmartInboxPreferences
import java.util.Locale

/** Small deterministic on-device rules. This is not machine learning or an AI model. */
class LocalSmsClassifier {
    fun classify(body: String, preferences: SmartInboxPreferences): ClassificationDecision {
        val normalized = body.lowercase(Locale.ROOT)
        val otpMarker = OTP_MARKER.find(body)
        if (otpMarker != null) {
            val code = extractOtpCode(body, otpMarker.range.first, otpMarker.range.last)
            return ClassificationDecision(
                category = SmartCategory.OTP,
                confidencePercent = if (code != null) 98 else 84,
                reason = if (code != null) "Explicit verification-code wording and one nearby code" else "Explicit verification-code wording",
                source = ClassificationSource.LOCAL_RULES,
                otpCode = code
            )
        }

        val suspiciousLanguage = SUSPICIOUS_LANGUAGE.containsMatchIn(normalized)
        val urgentLanguage = URGENT_LANGUAGE.containsMatchIn(normalized)
        val containsLink = LINK.containsMatchIn(normalized)
        if ((suspiciousLanguage && (containsLink || urgentLanguage)) || PRIZE_SCAM.containsMatchIn(normalized)) {
            return local(SmartCategory.SPAM, 88, "Suspicious solicitation or urgent link wording")
        }

        if (preferences.bankingAutoClassificationEnabled && BANKING_MARKER.containsMatchIn(normalized)) {
            return local(SmartCategory.BANKING, 82, "Banking-related wording; no financial values are extracted")
        }
        if (PROMOTION_MARKER.containsMatchIn(normalized)) {
            return local(SmartCategory.PROMOTIONS, 78, "Promotion-related wording")
        }
        if (SERVICE_MARKER.containsMatchIn(normalized)) {
            return local(SmartCategory.SERVICES, 76, "Service or delivery update wording")
        }
        if (PERSONAL_MARKER.containsMatchIn(normalized)) {
            return local(SmartCategory.PERSONAL, 67, "Conversational wording")
        }
        return local(SmartCategory.UNKNOWN, 35, "No strong local classification signal")
    }

    private fun extractOtpCode(body: String, markerStart: Int, markerEnd: Int): String? {
        val candidates = CODE.findAll(body).filter { match ->
            val distance = when {
                match.range.last < markerStart -> markerStart - match.range.last
                match.range.first > markerEnd -> match.range.first - markerEnd
                else -> 0
            }
            distance <= MAX_OTP_MARKER_DISTANCE
        }.toList()
        return candidates.singleOrNull()?.value
    }

    private fun local(category: SmartCategory, confidence: Int, reason: String) =
        ClassificationDecision(category, confidence, reason, ClassificationSource.LOCAL_RULES)

    private companion object {
        const val MAX_OTP_MARKER_DISTANCE = 48
        val OTP_MARKER = Regex("\\b(?:otp|one[- ]time (?:password|passcode|code)|verification code|security code|passcode)\\b", RegexOption.IGNORE_CASE)
        val CODE = Regex("(?<!\\d)\\d{4,8}(?!\\d)")
        val LINK = Regex("\\bhttps?://|\\bwww\\.")
        val SUSPICIOUS_LANGUAGE = Regex("\\b(?:account suspended|verify your account|claim your prize|unusual activity)\\b")
        val URGENT_LANGUAGE = Regex("\\b(?:urgent|immediately|act now|click here)\\b")
        val PRIZE_SCAM = Regex("\\b(?:you have won|claim your prize|selected winner)\\b")
        val BANKING_MARKER = Regex("\\b(?:bank(?:ing)?|debit card|credit card|transaction alert|account activity|upi|payment received|withdrawal)\\b")
        val PROMOTION_MARKER = Regex("\\b(?:promotion|promo|discount|sale|special offer|unsubscribe|limited offer)\\b")
        val SERVICE_MARKER = Regex("\\b(?:delivery update|shipment|appointment reminder|reservation|service update|order status|ticket confirmation)\\b")
        val PERSONAL_MARKER = Regex("\\b(?:hello|hi there|how are you|see you|on my way|thank you|thanks)\\b")
    }
}

fun resolveClassification(
    message: SmsRecord,
    metadata: ClassificationMetadata,
    classifier: LocalSmsClassifier
): ClassificationDecision {
    val senderKey = normalizeSenderRuleAddress(message.address)
    val explicitOverride = metadata.messageOverrides[message.id]
        ?.takeIf { it.senderKey == senderKey }
    if (explicitOverride != null) {
        return ClassificationDecision(
            category = explicitOverride.category,
            confidencePercent = 100,
            reason = "You classified this message",
            source = ClassificationSource.MESSAGE_CORRECTION
        )
    }

    val senderRule = metadata.senderRules[senderKey]
        ?.takeIf { message.date >= it.appliesAfterMillis }
    if (senderRule != null) {
        return ClassificationDecision(
            category = senderRule.category,
            confidencePercent = 100,
            reason = "Your sender rule matched this address",
            source = ClassificationSource.SENDER_RULE
        )
    }
    return classifier.classify(message.body, metadata.preferences)
}

fun applyCategoryCorrection(
    metadata: ClassificationMetadata,
    messageId: Long,
    senderAddress: String,
    category: SmartCategory,
    scope: CorrectionScope,
    nowMillis: Long
): MetadataCorrection {
    val senderKey = normalizeSenderRuleAddress(senderAddress)
    val undo = ClassificationUndo(
        messageId = messageId,
        senderKey = senderKey,
        previousOverride = metadata.messageOverrides[messageId],
        previousSenderRule = metadata.senderRules[senderKey]
    )
    val overrides = metadata.messageOverrides.toMutableMap()
    val rules = metadata.senderRules.toMutableMap()
    when (scope) {
        CorrectionScope.THIS_MESSAGE -> overrides[messageId] = CategoryOverride(messageId, senderKey, category)
        CorrectionScope.FUTURE_FROM_SENDER -> {
            overrides[messageId] = CategoryOverride(messageId, senderKey, category)
            rules[senderKey] = SenderCategoryRule(senderKey, category, nowMillis, nowMillis)
        }
        CorrectionScope.EXISTING_AND_FUTURE_FROM_SENDER -> {
            rules[senderKey] = SenderCategoryRule(senderKey, category, Long.MIN_VALUE, nowMillis)
        }
    }
    return MetadataCorrection(metadata.copy(messageOverrides = overrides, senderRules = rules), undo)
}

fun undoCategoryCorrection(metadata: ClassificationMetadata, undo: ClassificationUndo): ClassificationMetadata {
    val overrides = metadata.messageOverrides.toMutableMap()
    if (undo.previousOverride == null) overrides.remove(undo.messageId)
    else overrides[undo.messageId] = undo.previousOverride

    val rules = metadata.senderRules.toMutableMap()
    if (undo.previousSenderRule == null) rules.remove(undo.senderKey)
    else rules[undo.senderKey] = undo.previousSenderRule
    return metadata.copy(messageOverrides = overrides, senderRules = rules)
}

fun updateSenderRule(
    metadata: ClassificationMetadata,
    senderAddress: String,
    category: SmartCategory,
    nowMillis: Long,
    includeExisting: Boolean? = null
): ClassificationMetadata {
    val senderKey = normalizeSenderRuleAddress(senderAddress)
    val appliesAfter = when (includeExisting) {
        true -> Long.MIN_VALUE
        false -> nowMillis
        null -> metadata.senderRules[senderKey]?.appliesAfterMillis ?: Long.MIN_VALUE
    }
    return metadata.copy(senderRules = metadata.senderRules + (
        senderKey to SenderCategoryRule(senderKey, category, appliesAfter, nowMillis)
    ))
}

fun removeSenderRule(metadata: ClassificationMetadata, senderAddress: String): ClassificationMetadata {
    val senderKey = normalizeSenderRuleAddress(senderAddress)
    return metadata.copy(senderRules = metadata.senderRules - senderKey)
}
