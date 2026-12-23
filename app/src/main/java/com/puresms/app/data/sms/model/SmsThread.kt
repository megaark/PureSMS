package com.puresms.app.data.sms.model

data class SmsThread(
    val address: String,
    val body: String,
    val date: Long,
    val unread: Boolean
)

fun List<SmsThread>.matching(query: String): List<SmsThread> {
    if (query.isBlank()) return this
    return filter { thread ->
        thread.address.contains(query, ignoreCase = true) ||
            thread.body.contains(query, ignoreCase = true)
    }
}
