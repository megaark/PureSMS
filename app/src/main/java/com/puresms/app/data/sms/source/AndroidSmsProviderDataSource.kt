package com.puresms.app.data.sms.source

import android.content.ContentResolver
import android.content.ContentValues
import android.database.ContentObserver
import android.provider.Telephony
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.puresms.app.data.sms.model.SmsThread
import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.sms.model.SmsSendState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

class AndroidSmsProviderDataSource(
    private val contentResolver: ContentResolver
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
        awaitClose { contentResolver.unregisterContentObserver(observer) }
    }.conflate()

    fun loadInbox(): List<SmsThread> {
        val latestByAddress = linkedMapOf<String, SmsThread>()
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.READ
        )

        val cursor = contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC"
        ) ?: throw IllegalStateException("SMS provider inbox query was unavailable")
        cursor.use {
            val addressIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val readIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)

            while (cursor.moveToNext()) {
                val address = cursor.getString(addressIndex) ?: "Unknown"
                if (address !in latestByAddress) {
                    latestByAddress[address] = SmsThread(
                        address = address,
                        body = cursor.getString(bodyIndex).orEmpty(),
                        date = cursor.getLong(dateIndex),
                        unread = cursor.getInt(readIndex) == 0
                    )
                }
            }
        }
        return latestByAddress.values.toList()
    }

    fun loadAllMessages(): List<SmsRecord> = queryMessages(
        selection = "${Telephony.Sms.TYPE} != ?",
        selectionArgs = arrayOf(Telephony.Sms.MESSAGE_TYPE_DRAFT.toString()),
        sortOrder = "${Telephony.Sms.DATE} DESC, ${Telephony.Sms._ID} DESC"
    )

    fun loadMessagesForAddresses(addresses: List<String>): List<SmsRecord> {
        if (addresses.isEmpty()) return emptyList()
        val placeholders = addresses.joinToString(",") { "?" }
        return queryMessages(
            selection = "${Telephony.Sms.TYPE} != ? AND ${Telephony.Sms.ADDRESS} IN ($placeholders)",
            selectionArgs = arrayOf(Telephony.Sms.MESSAGE_TYPE_DRAFT.toString()) + addresses,
            sortOrder = "${Telephony.Sms.DATE} ASC, ${Telephony.Sms._ID} ASC"
        )
    }

    fun loadMessageById(id: Long): SmsRecord? = queryMessages(
        selection = "${Telephony.Sms._ID} = ?",
        selectionArgs = arrayOf(id.toString()),
        sortOrder = null
    ).firstOrNull()

    fun insertOutgoingPending(address: String, body: String, subscriptionId: Int?): Long? {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, now)
            put(Telephony.Sms.DATE_SENT, 0L)
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX)
            put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_PENDING)
            subscriptionId?.let { put(Telephony.Sms.SUBSCRIPTION_ID, it) }
        }
        val uri = contentResolver.insert(Telephony.Sms.Outbox.CONTENT_URI, values)
            ?: throw IllegalStateException("SMS provider did not accept the outgoing message")
        return uri.lastPathSegment?.toLongOrNull()
            ?: throw IllegalStateException("SMS provider returned an invalid message identifier")
    }

    fun updateOutgoingStatus(id: Long, state: SmsSendState, deliveryStatus: Int? = null) {
        val values = when (state) {
            SmsSendState.SUBMITTING -> return
            SmsSendState.SENT -> ContentValues().apply {
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_PENDING)
                put(Telephony.Sms.DATE_SENT, System.currentTimeMillis())
            }
            SmsSendState.DELIVERED -> ContentValues().apply {
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                put(Telephony.Sms.STATUS, deliveryStatus ?: 0)
            }
            SmsSendState.DELIVERY_FAILED -> ContentValues().apply {
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_FAILED)
            }
            SmsSendState.FAILED -> ContentValues().apply {
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_FAILED)
                put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_FAILED)
            }
        }
        contentResolver.update(Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, id.toString()),
            values, null, null)
    }

    private fun queryMessages(
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): List<SmsRecord> {
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.STATUS,
            Telephony.Sms.READ,
            Telephony.Sms.SUBSCRIPTION_ID
        )
        val result = mutableListOf<SmsRecord>()
        val cursor = contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        ) ?: throw IllegalStateException("SMS provider message query was unavailable")
        cursor.use {
            val idIndex = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
            val addressIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val typeIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
            val statusIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.STATUS)
            val readIndex = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)
            val subscriptionIndex = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)
            while (cursor.moveToNext()) result += cursor.toSmsRecord(
                idIndex, addressIndex, bodyIndex, dateIndex, typeIndex,
                statusIndex, readIndex, subscriptionIndex
            )
        }
        return result
    }

    private fun Cursor.toSmsRecord(
        idIndex: Int,
        addressIndex: Int,
        bodyIndex: Int,
        dateIndex: Int,
        typeIndex: Int,
        statusIndex: Int,
        readIndex: Int,
        subscriptionIndex: Int
    ) = SmsRecord(
        id = getLong(idIndex),
        address = getString(addressIndex) ?: "Unknown",
        body = getString(bodyIndex).orEmpty(),
        date = getLong(dateIndex),
        type = getInt(typeIndex),
        status = getInt(statusIndex),
        unread = getInt(readIndex) == 0,
        subscriptionId = if (subscriptionIndex >= 0 && !isNull(subscriptionIndex)) {
            getInt(subscriptionIndex).takeIf { it >= 0 }
        } else null
    )
}
