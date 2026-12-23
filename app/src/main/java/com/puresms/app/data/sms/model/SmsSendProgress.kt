package com.puresms.app.data.sms.model

enum class SmsSendState {
    SUBMITTING,
    SENT,
    DELIVERED,
    DELIVERY_FAILED,
    FAILED
}

data class SmsSendProgress(
    val partCount: Int,
    val sentParts: Set<Int> = emptySet(),
    val deliveredParts: Set<Int> = emptySet(),
    val failedParts: Set<Int> = emptySet(),
    val deliveryFailedParts: Set<Int> = emptySet()
) {
    init {
        require(partCount > 0)
    }

    val state: SmsSendState
        get() = when {
            failedParts.isNotEmpty() -> SmsSendState.FAILED
            sentParts.size < partCount -> SmsSendState.SUBMITTING
            deliveryFailedParts.isNotEmpty() -> SmsSendState.DELIVERY_FAILED
            deliveredParts.size == partCount -> SmsSendState.DELIVERED
            else -> SmsSendState.SENT
        }

    fun recordSentPart(index: Int, succeeded: Boolean): SmsSendProgress {
        require(index in 0 until partCount)
        return if (succeeded) copy(sentParts = sentParts + index)
        else copy(failedParts = failedParts + index)
    }

    fun recordDeliveryReport(index: Int, status: Int): SmsSendProgress {
        require(index in 0 until partCount)
        return when {
            status in 0..31 -> copy(deliveredParts = deliveredParts + index)
            status >= 64 -> copy(deliveryFailedParts = deliveryFailedParts + index)
            else -> this // A temporary TP-Status is not a delivery confirmation.
        }
    }
}

data class SmsSendUpdate(
    val requestId: String,
    val state: SmsSendState,
    val partCount: Int,
    val providerMessageId: Long?
)

data class SmsSubmission(
    val requestId: String,
    val partCount: Int,
    val providerMessageId: Long?
)
