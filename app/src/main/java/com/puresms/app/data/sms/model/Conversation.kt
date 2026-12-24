package com.puresms.app.data.sms.model

import java.util.Locale

data class Conversation(
    val normalizedAddress: String,
    val address: String,
    val addressAliases: List<String>,
    val contactName: String?,
    val latestMessage: SmsRecord,
    val unreadCount: Int
) {
    val displayName: String get() = contactName?.takeIf(String::isNotBlank) ?: address
}

fun normalizeConversationAddress(address: String): String {
    val trimmed = address.trim()
    if (trimmed.any(Char::isLetter)) {
        return trimmed.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
    }
    val normalized = trimmed.filter { it.isDigit() || it == '*' || it == '#' }
    if (normalized.isNotEmpty()) {
        return (if (trimmed.startsWith('+')) "+" else "") + normalized
    }
    return trimmed.lowercase(Locale.ROOT).filterNot(Char::isWhitespace)
}

/** Sender-rule key preserves punctuation in alphanumeric/email addresses to avoid false collisions. */
fun normalizeSenderRuleAddress(address: String): String {
    val trimmed = address.trim()
    return if (trimmed.any(Char::isLetter)) trimmed.lowercase(Locale.ROOT)
    else normalizeConversationAddress(trimmed)
}

fun orderSmsChronologically(messages: List<SmsRecord>): List<SmsRecord> =
    messages.sortedWith(compareBy<SmsRecord> { it.date }.thenBy { it.id })

fun groupSmsMessages(
    messages: List<SmsRecord>,
    contactNamesByNormalizedAddress: Map<String, String> = emptyMap()
): List<Conversation> = messages
    .groupBy { normalizeConversationAddress(it.address) }
    .mapNotNull { (normalizedAddress, threadMessages) ->
        val latest = threadMessages.maxWithOrNull(compareBy<SmsRecord> { it.date }.thenBy { it.id })
            ?: return@mapNotNull null
        val aliases = threadMessages.map(SmsRecord::address).distinct()
        Conversation(
            normalizedAddress = normalizedAddress,
            address = latest.address,
            addressAliases = aliases,
            contactName = contactNamesByNormalizedAddress[normalizedAddress],
            latestMessage = latest,
            unreadCount = threadMessages.count { it.unread && !it.outgoing }
        )
    }
    .sortedWith(compareByDescending<Conversation> { it.latestMessage.date }
        .thenByDescending { it.latestMessage.id })
