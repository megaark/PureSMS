package com.puresms.app

import android.app.IntentService
import android.content.Intent
import android.net.Uri
import android.telephony.SmsManager
import android.util.Log
import com.puresms.app.core.permissions.MessagingUserNotice
import com.puresms.app.core.permissions.isDefaultSmsApp
import com.puresms.app.data.sms.repository.SmsRepository
import com.puresms.app.data.sms.source.AndroidSmsProviderDataSource
import com.puresms.app.data.sms.source.ContactsDataSource
import com.puresms.app.data.sms.source.SmsManagerDataSource
import com.puresms.app.data.sms.source.SmsPendingSendStore

/** Handles framework quick replies for SMS only; MMS reply schemes are explicitly unsupported. */
class RespondViaMessageService : IntentService("PureSMS-RespondViaMessage") {
    override fun onHandleIntent(intent: Intent?) {
        if (intent?.action != ACTION_RESPOND_VIA_MESSAGE) return
        val uri = intent.data ?: return reportFailure("The reply request did not contain a recipient.")
        if (uri.scheme !in SMS_SCHEMES) {
            reportFailure("PureSMS cannot send MMS replies. Nothing was sent.")
            return
        }
        if (!isDefaultSmsApp(this)) {
            reportFailure("PureSMS is no longer the default SMS app. Open PureSMS to continue.")
            return
        }
        val address = recipientFrom(uri)
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: intent.getStringExtra("sms_body")
        if (address.isBlank() || body.isNullOrBlank()) {
            reportFailure("The SMS reply request was incomplete. Nothing was sent.")
            return
        }

        try {
            val provider = AndroidSmsProviderDataSource(contentResolver)
            SmsRepository(
                provider = provider,
                sender = SmsManagerDataSource(this, SmsPendingSendStore(this)),
                contacts = ContactsDataSource(contentResolver),
                context = this
            ).submitTextMessage(address, body)
        } catch (error: Exception) {
            Log.e(TAG, "Could not submit framework SMS reply", error)
            reportFailure("Android could not submit the SMS reply. Open PureSMS to review access and try again.")
        }
    }

    private fun recipientFrom(uri: Uri): String =
        Uri.decode(uri.encodedSchemeSpecificPart.orEmpty().substringBefore('?')).trim()

    private fun reportFailure(message: String) {
        try {
            MessagingUserNotice.respondFailure(this, message)
        } catch (_: SecurityException) {
            Log.w(TAG, "Could not post SMS quick-reply failure notice; notification access unavailable")
        }
    }

    private companion object {
        const val TAG = "PureSmsRespondMessage"
        const val ACTION_RESPOND_VIA_MESSAGE = "android.intent.action.RESPOND_VIA_MESSAGE"
        val SMS_SCHEMES = setOf("sms", "smsto")
    }
}
