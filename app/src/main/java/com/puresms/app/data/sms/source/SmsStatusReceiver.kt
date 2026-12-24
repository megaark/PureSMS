package com.puresms.app.data.sms.source

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.telephony.SmsMessage
import android.util.Log
import com.puresms.app.core.permissions.isDefaultSmsApp
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val callbackResultCode = resultCode
        val pendingResult = goAsync()
        try {
            callbackExecutor.execute {
                try {
                    handleCallback(context.applicationContext, intent, callbackResultCode)
                } catch (error: Exception) {
                    // Leave status unconfirmed without logging message or address data.
                    Log.e(TAG, "Could not process SMS status callback", error)
                } finally {
                    pendingResult.finish()
                }
            }
        } catch (error: RuntimeException) {
            pendingResult.finish()
            Log.e(TAG, "Could not schedule SMS status callback", error)
        }
    }

    private fun handleCallback(context: Context, intent: Intent, callbackResultCode: Int) {
        val requestId = intent.getStringExtra(SmsManagerDataSource.EXTRA_REQUEST_ID) ?: return
        val partIndex = intent.getIntExtra(SmsManagerDataSource.EXTRA_PART_INDEX, -1)
        val partCount = intent.getIntExtra(SmsManagerDataSource.EXTRA_PART_COUNT, 0)
        val providerMessageId = intent.getLongExtra(
            SmsManagerDataSource.EXTRA_PROVIDER_MESSAGE_ID, -1L
        ).takeIf { it >= 0 }
        if (partIndex < 0 || partCount < 1) return

        val store = SmsPendingSendStore(context)
        val update = when (intent.action) {
            SmsManagerDataSource.CALLBACK_SENT -> store.recordSentPart(
                requestId = requestId,
                partIndex = partIndex,
                partCount = partCount,
                providerMessageId = providerMessageId,
                succeeded = callbackResultCode == SmsManager.RESULT_ERROR_NONE ||
                    callbackResultCode == Activity.RESULT_OK
            )
            SmsManagerDataSource.CALLBACK_DELIVERED -> {
                val status = parseDeliveryStatus(intent) ?: return
                store.recordDeliveryReport(
                    requestId, partIndex, partCount, providerMessageId, status
                )
            }
            else -> return
        }

        if (providerMessageId != null && isDefaultSmsApp(context)) {
            try {
                AndroidSmsProviderDataSource(context.contentResolver).updateOutgoingStatus(
                    providerMessageId,
                    update.state,
                    parseDeliveryStatus(intent)
                )
            } catch (error: Exception) {
                Log.e(TAG, "Could not update SMS provider send status", error)
            }
        }
        SmsSendEventBus.publish(update)
    }

    private fun parseDeliveryStatus(intent: Intent): Int? {
        val pdu = intent.getByteArrayExtra("pdu") ?: return null
        val format = intent.getStringExtra("format") ?: return null
        return runCatching { SmsMessage.createFromPdu(pdu, format)?.status }.getOrNull()
    }

    companion object {
        private const val TAG = "PureSmsSmsStatus"
        private val callbackExecutor = ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(32),
            { runnable -> Thread(runnable, "PureSMS-SMS-status").apply { isDaemon = true } },
            ThreadPoolExecutor.AbortPolicy()
        )
    }
}
