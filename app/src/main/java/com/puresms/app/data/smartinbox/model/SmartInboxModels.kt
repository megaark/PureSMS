package com.puresms.app.data.smartinbox.model

import com.puresms.app.data.sms.model.SmsRecord

enum class SmartCategory(val label: String) {
    PERSONAL("Personal"),
    OTP("OTP"),
    BANKING("Banking"),
    PROMOTIONS("Promotions"),
    SERVICES("Services"),
    SPAM("Spam/Suspicious"),
    UNKNOWN("Unknown")
}

enum class ClassificationSource {
    LOCAL_RULES,
    SENDER_RULE,
    MESSAGE_CORRECTION
}

enum class CorrectionScope(val label: String) {
    THIS_MESSAGE("Apply to this message only"),
    FUTURE_FROM_SENDER("Apply to this message and all future messages from this sender"),
    EXISTING_AND_FUTURE_FROM_SENDER("Apply to existing and future messages from this sender")
}

data class ClassificationDecision(
    val category: SmartCategory,
    val confidencePercent: Int,
    val reason: String,
    val source: ClassificationSource,
    val otpCode: String? = null
)

data class ClassifiedSms(
    val message: SmsRecord,
    val displayName: String,
    val decision: ClassificationDecision
)

fun countSmartInboxCategories(messages: List<ClassifiedSms>): Map<SmartCategory, Int> =
    SmartCategory.entries.associateWith { category ->
        messages.count { item -> item.decision.category == category }
    }

data class SenderCategoryRule(
    val senderKey: String,
    val category: SmartCategory,
    /** Provider message dates at or after this value match; Long.MIN_VALUE means include existing. */
    val appliesAfterMillis: Long,
    val updatedAtMillis: Long
)

data class CategoryOverride(
    val messageId: Long,
    val senderKey: String,
    val category: SmartCategory
)

data class SmartInboxPreferences(
    val bankingAutoClassificationEnabled: Boolean = false,
    val visibleCategories: Set<SmartCategory> = SmartCategory.entries.toSet(),
    val categoryOrder: List<SmartCategory> = SmartCategory.entries
) {
    fun normalized(): SmartInboxPreferences {
        val validOrder = (categoryOrder + SmartCategory.entries).distinct()
        return copy(
            visibleCategories = visibleCategories.intersect(SmartCategory.entries.toSet()),
            categoryOrder = validOrder
        )
    }
}

data class ClassificationMetadata(
    val messageOverrides: Map<Long, CategoryOverride> = emptyMap(),
    val senderRules: Map<String, SenderCategoryRule> = emptyMap(),
    val preferences: SmartInboxPreferences = SmartInboxPreferences()
)

data class ClassificationUndo(
    val messageId: Long,
    val senderKey: String,
    val previousOverride: CategoryOverride?,
    val previousSenderRule: SenderCategoryRule?
)

data class MetadataCorrection(
    val metadata: ClassificationMetadata,
    val undo: ClassificationUndo
)

/** Local, content-free diagnostic fields. Message text, OTP values and sender addresses are absent. */
data class SafeClassificationDiagnostic(
    val category: SmartCategory,
    val source: ClassificationSource,
    val confidencePercent: Int
) {
    fun format(): String = "category=${category.name} source=${source.name} confidence=$confidencePercent"
}
