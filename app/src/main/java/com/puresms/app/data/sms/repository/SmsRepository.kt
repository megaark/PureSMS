package com.puresms.app.data.sms.repository

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.puresms.app.core.permissions.SmsAccessPolicy
import com.puresms.app.core.permissions.SmsReadRequirement
import com.puresms.app.core.permissions.isDefaultSmsApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import com.puresms.app.data.sms.model.SmsThread
import com.puresms.app.data.sms.model.Conversation
import com.puresms.app.data.sms.model.SmsSendState
import com.puresms.app.data.sms.model.SmsSubmission
import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.sms.model.groupSmsMessages
import com.puresms.app.data.sms.model.groupSmsMessages
import com.puresms.app.data.sms.model.orderSmsChronologically
import com.puresms.app.data.sms.source.ContactsDataSource
import com.puresms.app.data.sms.source.AndroidSmsProviderDataSource
import com.puresms.app.data.sms.source.SmsManagerDataSource

class SmsRepository(
    private val provider: AndroidSmsProviderDataSource,
    private val sender: SmsManagerDataSource,
    private val contacts: ContactsDataSource,
    context: Context
) {
    private val appContext = context.applicationContext
    fun loadInbox(): List<SmsThread> {
        requireSmsReadAccess()
        return provider.loadInbox()
    }

    fun loadConversations(resolveContacts: Boolean): List<Conversation> {
        return loadSmartInboxData(resolveContacts).conversations
    }

    fun loadSmartInboxData(resolveContacts: Boolean): SmsInboxData {
        requireSmsReadAccess()
        val messages = provider.loadAllMessages()
        val contactNames = if (resolveContacts) contacts.loadDisplayNames(messages.map { it.address })
        else emptyMap()
        return SmsInboxData(
            messages = messages,
            conversations = groupSmsMessages(messages, contactNames),
            contactNamesByNormalizedAddress = contactNames
        )
    }

    fun loadMessages(addresses: List<String>) =
        orderSmsChronologically(run {
            requireSmsReadAccess()
            provider.loadMessagesForAddresses(addresses)
        })

    fun loadMessage(id: Long): SmsRecord? {
        requireSmsReadAccess()
        return provider.loadMessageById(id)
    }

    // The observer receives only a change signal; it emits only while role + read access remain.
    fun observeSmsChanges(): Flow<Unit> = provider.observeChanges().filter { canReadSmsNow() }

    fun submitTextMessage(
        address: String,
        body: String,
        subscriptionId: Int? = null
    ): SmsSubmission {
        val hasSendPermission = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!SmsAccessPolicy.canSend(isDefaultSmsApp(appContext), hasSendPermission)) {
            throw SecurityException("SMS sending requires the default SMS role and SEND_SMS permission")
        }
        val providerMessageId = provider.insertOutgoingPending(address, body, subscriptionId)
        return try {
            sender.submitTextMessage(address, body, subscriptionId, providerMessageId)
        } catch (error: Exception) {
            if (providerMessageId != null) {
                runCatching { provider.updateOutgoingStatus(providerMessageId, SmsSendState.FAILED) }
            }
            throw error
        }
    }

    fun canReadSmsNow(): Boolean = SmsAccessPolicy.readRequirement(
        roleHeld = isDefaultSmsApp(appContext),
        readPermissionGranted = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    ) == SmsReadRequirement.ALLOWED

    private fun requireSmsReadAccess() {
        if (!canReadSmsNow()) {
            throw SecurityException("Reading SMS requires the default SMS role and READ_SMS permission")
        }
    }
}

data class SmsInboxData(
    val messages: List<SmsRecord>,
    val conversations: List<Conversation>,
    val contactNamesByNormalizedAddress: Map<String, String>
)
