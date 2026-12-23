package com.puresms.app.data.sms.model

enum class SmsDeliveryState {
    RECEIVED,
    QUEUED,
    SENT,
    DELIVERED,
    DELIVERY_FAILED,
    FAILED,
    UNKNOWN
}

data class SmsRecord(
    val id: Long,
    val address: String,
    val body: String,
    val date: Long,
    val type: Int,
    val status: Int,
    val unread: Boolean,
    val subscriptionId: Int?
) {
    val outgoing: Boolean get() = type != android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX

    val deliveryState: SmsDeliveryState
        get() = when {
            !outgoing -> SmsDeliveryState.RECEIVED
            type == android.provider.Telephony.Sms.MESSAGE_TYPE_FAILED -> SmsDeliveryState.FAILED
            type == android.provider.Telephony.Sms.MESSAGE_TYPE_OUTBOX ||
                type == android.provider.Telephony.Sms.MESSAGE_TYPE_QUEUED -> SmsDeliveryState.QUEUED
            type == android.provider.Telephony.Sms.MESSAGE_TYPE_SENT && status in 0..31 ->
                SmsDeliveryState.DELIVERED
            type == android.provider.Telephony.Sms.MESSAGE_TYPE_SENT && status >= 64 ->
                SmsDeliveryState.DELIVERY_FAILED
            type == android.provider.Telephony.Sms.MESSAGE_TYPE_SENT -> SmsDeliveryState.SENT
            else -> SmsDeliveryState.UNKNOWN
        }
}
