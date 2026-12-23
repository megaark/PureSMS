package com.puresms.app.data.sms.source

import android.content.Context
import android.app.PendingIntent
import android.net.Uri
import android.telephony.SmsManager
import com.puresms.app.data.sms.model.SmsSubmission
import java.util.UUID

class SmsManagerDataSource(
    context: Context,
    private val pendingStore: SmsPendingSendStore
) {
    private val appContext = context.applicationContext

    @Suppress("DEPRECATION")
    fun submitTextMessage(address: String, body: String, subscriptionId: Int?, providerMessageId: Long?): SmsSubmission {
        val smsManager = if (subscriptionId != null && subscriptionId >= 0) {
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        } else {
            SmsManager.getDefault()
        }
        val parts = smsManager.divideMessage(body).toList().ifEmpty { listOf(body) }
        val requestId = UUID.randomUUID().toString()
        val sentIntents = parts.indices.map { index ->
            callbackPendingIntent(requestId, index, parts.size, providerMessageId, CALLBACK_SENT)
        }
        val deliveryIntents = parts.indices.map { index ->
            callbackPendingIntent(requestId, index, parts.size, providerMessageId, CALLBACK_DELIVERED)
        }

        pendingStore.create(requestId, parts.size, providerMessageId)
        if (parts.size == 1) {
            smsManager.sendTextMessage(address, null, parts.first(), sentIntents.first(), deliveryIntents.first())
        } else {
            smsManager.sendMultipartTextMessage(
                address,
                null,
                ArrayList(parts),
                ArrayList(sentIntents),
                ArrayList(deliveryIntents)
            )
        }
        return SmsSubmission(requestId, parts.size, providerMessageId)
    }

    private fun callbackPendingIntent(
        requestId: String,
        partIndex: Int,
        partCount: Int,
        providerMessageId: Long?,
        action: String
    ): PendingIntent {
        val uri = Uri.parse("puresms://sms/$requestId/$action/$partIndex")
        val intent = android.content.Intent(appContext, SmsStatusReceiver::class.java).apply {
            this.action = action
            data = uri
            putExtra(EXTRA_REQUEST_ID, requestId)
            putExtra(EXTRA_PART_INDEX, partIndex)
            putExtra(EXTRA_PART_COUNT, partCount)
            putExtra(EXTRA_PROVIDER_MESSAGE_ID, providerMessageId ?: -1L)
        }
        val requestCode = 31 * requestId.hashCode() + partIndex * action.hashCode()
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CALLBACK_SENT = "com.puresms.app.action.SMS_SENT"
        const val CALLBACK_DELIVERED = "com.puresms.app.action.SMS_DELIVERY_REPORT"
        const val EXTRA_REQUEST_ID = "com.puresms.app.extra.SMS_REQUEST_ID"
        const val EXTRA_PART_INDEX = "com.puresms.app.extra.SMS_PART_INDEX"
        const val EXTRA_PART_COUNT = "com.puresms.app.extra.SMS_PART_COUNT"
        const val EXTRA_PROVIDER_MESSAGE_ID = "com.puresms.app.extra.SMS_PROVIDER_MESSAGE_ID"
    }
}
