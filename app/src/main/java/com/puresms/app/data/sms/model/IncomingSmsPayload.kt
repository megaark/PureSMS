package com.puresms.app.data.sms.model

data class IncomingSmsPayload(
    val address: String,
    val body: String,
    val timestamp: Long,
    val serviceCenter: String?,
    val subscriptionId: Int? = null
) {
    fun matchesStoredMessage(
        storedAddress: String,
        storedDate: Long,
        storedBody: String,
        storedSubscriptionId: Int? = null
    ) = address == storedAddress && timestamp == storedDate && body == storedBody &&
        (subscriptionId == null || subscriptionId == storedSubscriptionId)
}
