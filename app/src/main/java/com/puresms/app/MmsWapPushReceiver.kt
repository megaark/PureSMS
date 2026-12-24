package com.puresms.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.puresms.app.core.permissions.MessagingUserNotice
import com.puresms.app.core.permissions.MmsUnsupportedNoticeStore
import com.puresms.app.core.permissions.isDefaultSmsApp

/** Makes the unsupported MMS delivery visible without parsing or fabricating a message record. */
class MmsWapPushReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION ||
            intent.type != MMS_MIME_TYPE
        ) return
        if (!isDefaultSmsApp(context)) {
            Log.w(TAG, "Ignored WAP-Push delivery because PureSMS no longer holds the SMS role")
            return
        }

        try {
            // This is a local reminder marker only; no MMS row or payload is stored.
            if (!MmsUnsupportedNoticeStore.record(context)) {
                throw IllegalStateException("Local unsupported-delivery notice could not be persisted")
            }
            try {
                MessagingUserNotice.unsupportedMms(context)
            } catch (_: SecurityException) {
                // POST_NOTIFICATIONS may be denied. The local marker is shown on next app launch.
                Log.w(TAG, "MMS unsupported notice could not be posted; notification access unavailable")
            }
            // This reports failure only. Android does not document it as preservation or fallback.
            resultCode = Telephony.Sms.Intents.RESULT_SMS_GENERIC_ERROR
        } catch (error: Exception) {
            Log.e(TAG, "Could not record unsupported WAP-Push delivery notice", error)
            resultCode = Telephony.Sms.Intents.RESULT_SMS_GENERIC_ERROR
        }
    }

    private companion object {
        const val TAG = "PureSmsMmsWapPush"
        const val MMS_MIME_TYPE = "application/vnd.wap.mms-message"
    }
}
