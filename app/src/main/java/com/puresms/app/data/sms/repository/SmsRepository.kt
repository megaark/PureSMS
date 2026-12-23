package com.puresms.app.data.sms.repository

import android.content.Context
import android.provider.Telephony
import kotlinx.coroutines.flow.Flow
import com.puresms.app.data.sms.model.SmsThread
import com.puresms.app.data.sms.model.Conversation
import com.puresms.app.data.sms.model.SmsSendState
import com.puresms.app.data.sms.model.SmsSubmission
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
    fun loadInbox(): List<SmsThread> = provider.loadInbox()

    fun loadConversations(resolveContacts: Boolean): List<Conversation> {
        val messages = provider.loadAllMessages()
        val contactNames = if (resolveContacts) {
            contacts.loadDisplayNames(messages.map { it.address })
        } else emptyMap()
        return groupSmsMessages(messages, contactNames)
    }

    fun loadMessages(addresses: List<String>) =
        orderSmsChronologically(provider.loadMessagesForAddresses(addresses))

    fun loadMessage(id: Long) = provider.loadMessageById(id)

    fun observeSmsChanges(): Flow<Unit> = provider.observeChanges()

    fun submitTextMessage(
        address: String,
        body: String,
        subscriptionId: Int? = null
    ): SmsSubmission {
        val isDefaultHandler = Telephony.Sms.getDefaultSmsPackage(appContext) == appContext.packageName
        val providerMessageId = if (isDefaultHandler) {
            provider.insertOutgoingPending(address, body, subscriptionId)
        } else null
        return try {
            sender.submitTextMessage(address, body, subscriptionId, providerMessageId)
        } catch (error: Exception) {
            if (providerMessageId != null) {
                runCatching { provider.updateOutgoingStatus(providerMessageId, SmsSendState.FAILED) }
            }
            throw error
        }
    }
}
