package com.puresms.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SmsMessage
import android.util.Log
import com.puresms.app.data.sms.source.IncomingSmsPersistence
import com.puresms.app.data.sms.model.IncomingSmsPayload
import com.puresms.app.data.sms.model.combineSmsSegments
import com.puresms.app.data.sms.model.normalizeConversationAddress
import java.util.concurrent.Executors

/** Handles the SMS_DELIVER broadcast. MMS and complete default-handler support remain incomplete. */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = try {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)?.toList().orEmpty()
        } catch (error: RuntimeException) {
            Log.e(TAG, "Could not parse SMS_DELIVER PDUs", error)
            return
        }
        // SMS_DELIVER defines this extra as an optional Long, not the SMS record's int column.
        val subscriptionId = intent.getLongExtra("subscription", -1L)
            .takeIf { it >= 0L && it <= Int.MAX_VALUE }?.toInt()
        val payload = incomingPayload(parts, subscriptionId) ?: run {
            Log.e(TAG, "SMS_DELIVER contained no usable message segments")
            return
        }
        val pendingResult = goAsync()
        try {
            receiverExecutor.execute {
                try {
                    when (IncomingSmsPersistence.persist(context.applicationContext, payload)) {
                        IncomingSmsPersistence.Result.INSERTED -> Unit
                        IncomingSmsPersistence.Result.DUPLICATE -> Log.i(TAG, "Ignored duplicate delivered SMS")
                        IncomingSmsPersistence.Result.FAILED -> Log.e(TAG, "SMS provider rejected delivered message")
                    }
                } catch (error: Exception) {
                    // Report operational failure without logging message content or phone numbers.
                    Log.e(TAG, "Could not persist delivered SMS", error)
                } finally {
                    pendingResult.finish()
                }
            }
        } catch (error: RuntimeException) {
            pendingResult.finish()
            Log.e(TAG, "Could not schedule SMS persistence", error)
        }
    }

    companion object {
        private const val TAG = "PureSmsSmsDeliver"
        private val receiverExecutor = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "PureSMS-SMS-deliver").apply { isDaemon = true }
        }
    }
}

fun incomingPayload(parts: List<SmsMessage>, subscriptionId: Int? = null): IncomingSmsPayload? {
    if (parts.isEmpty()) return null
    val address = parts.first().displayOriginatingAddress?.takeIf(String::isNotBlank) ?: return null
    val normalizedAddress = normalizeConversationAddress(address)
    if (parts.any {
            normalizeConversationAddress(it.displayOriginatingAddress.orEmpty()) != normalizedAddress
        }
    ) return null
    val body = combineSmsSegments(parts.map { it.messageBody.orEmpty() })
    return IncomingSmsPayload(
        address = address,
        body = body,
        timestamp = parts.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis(),
        serviceCenter = parts.first().serviceCenterAddress,
        subscriptionId = subscriptionId
    )
}
