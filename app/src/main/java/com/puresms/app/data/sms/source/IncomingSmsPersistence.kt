package com.puresms.app.data.sms.source

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import com.puresms.app.data.sms.model.IncomingSmsPayload

object IncomingSmsPersistence {
    enum class Result { INSERTED, DUPLICATE, FAILED }

    @Synchronized
    fun persist(context: Context, payload: IncomingSmsPayload): Result {
        val resolver = context.contentResolver
        val duplicateExists = resolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.DATE,
                Telephony.Sms.BODY,
                Telephony.Sms.SUBSCRIPTION_ID
            ),
            "${Telephony.Sms.ADDRESS} = ? AND ${Telephony.Sms.DATE} = ?",
            arrayOf(payload.address, payload.timestamp.toString()),
            null
        )?.use { cursor ->
            val addressIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val dateIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val bodyIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val subscriptionIndex = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)
            var duplicate = false
            while (!duplicate && cursor.moveToNext()) {
                duplicate = payload.matchesStoredMessage(
                    cursor.getString(addressIndex).orEmpty(),
                    cursor.getLong(dateIndex),
                    cursor.getString(bodyIndex).orEmpty(),
                    if (subscriptionIndex >= 0 && !cursor.isNull(subscriptionIndex)) {
                        cursor.getInt(subscriptionIndex).takeIf { it >= 0 }
                    } else null
                )
            }
            duplicate
        } ?: throw IllegalStateException("SMS provider duplicate check was unavailable")
        if (duplicateExists) return Result.DUPLICATE

        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, payload.address)
            put(Telephony.Sms.BODY, payload.body)
            put(Telephony.Sms.DATE, payload.timestamp)
            put(Telephony.Sms.DATE_SENT, 0L)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.SEEN, 0)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_NONE)
            payload.serviceCenter?.let { put(Telephony.Sms.SERVICE_CENTER, it) }
            payload.subscriptionId?.let { put(Telephony.Sms.SUBSCRIPTION_ID, it) }
        }
        return if (resolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values) != null) {
            Result.INSERTED
        } else Result.FAILED
    }
}
