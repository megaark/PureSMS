package com.puresms.app.feature.conversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.sms.model.SmsDeliveryState
import com.puresms.app.data.sms.model.SmsSendState
import com.puresms.app.data.sms.model.normalizeConversationAddress
import com.puresms.app.data.sms.repository.SmsRepository
import com.puresms.app.data.sms.source.SmsSendEventBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingOutgoingMessage(
    val id: String,
    val body: String,
    val createdAt: Long,
    val state: SmsSendState,
    val providerMessageId: Long?,
    val conversationKey: String
)

data class ConversationUiState(
    val messages: List<SmsRecord> = emptyList(),
    val pendingOutgoing: List<PendingOutgoingMessage> = emptyList(),
    val draft: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    val sendError: String? = null
)

class ConversationViewModel(private val repository: SmsRepository) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ConversationUiState())
    val uiState = mutableUiState.asStateFlow()
    private var currentAddresses: List<String> = emptyList()
    private var currentConversationKey: String? = null
    private val latestSendUpdates = linkedMapOf<String, SmsSendState>()
    private val draftsByConversation = mutableMapOf<String, String>()
    private val pendingByConversation = mutableMapOf<String, MutableList<PendingOutgoingMessage>>()

    init {
        viewModelScope.launch {
            repository.observeSmsChanges().collect {
                if (currentAddresses.isNotEmpty() && mutableUiState.value.hasLoaded) {
                    loadConversation(currentAddresses)
                }
            }
        }
        viewModelScope.launch {
            SmsSendEventBus.events.collect { update ->
                latestSendUpdates[update.requestId] = update.state
                pendingByConversation.replaceAll { _, pending ->
                    pending.map { message ->
                        if (message.id == update.requestId) message.copy(state = update.state) else message
                    }.toMutableList()
                }
                mutableUiState.update { current ->
                    current.copy(pendingOutgoing = pendingByConversation[
                        currentConversationKey
                    ].orEmpty())
                }
                if (update.providerMessageId != null && currentAddresses.isNotEmpty()) {
                    loadConversation(currentAddresses)
                }
            }
        }
    }

    fun loadConversation(addresses: List<String>) {
        if (addresses.isEmpty()) {
            mutableUiState.update { it.copy(hasLoaded = true, errorMessage = "Conversation address is unavailable.") }
            return
        }
        currentAddresses = addresses
        val conversationKey = normalizeConversationAddress(addresses.first())
        currentConversationKey = conversationKey
        mutableUiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                draft = draftsByConversation[conversationKey].orEmpty(),
                pendingOutgoing = pendingByConversation[conversationKey].orEmpty()
            )
        }
        viewModelScope.launch {
            try {
                val messages = withContext(Dispatchers.IO) { repository.loadMessages(addresses) }
                if (!repository.canReadSmsNow()) throw SecurityException("SMS access was revoked")
                if (currentConversationKey != conversationKey) return@launch
                val providerMessages = messages.associateBy { it.id }
                mutableUiState.update {
                    it.copy(
                        messages = messages,
                        pendingOutgoing = pendingByConversation[conversationKey].orEmpty().filterNot { pending ->
                            val stored = pending.providerMessageId?.let(providerMessages::get)
                            stored != null && stored.statusReflects(pending.state)
                        },
                        isLoading = false,
                        hasLoaded = true
                    )
                }
                pendingByConversation[conversationKey]?.removeAll { pending ->
                    val stored = pending.providerMessageId?.let(providerMessages::get)
                    stored != null && stored.statusReflects(pending.state)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: SecurityException) {
                if (currentConversationKey != conversationKey) return@launch
                mutableUiState.update {
                    it.copy(messages = emptyList(), isLoading = false, hasLoaded = true,
                        errorMessage = "SMS permission is needed to read this conversation.")
                }
            } catch (_: Exception) {
                if (currentConversationKey != conversationKey) return@launch
                mutableUiState.update {
                    it.copy(isLoading = false, hasLoaded = true,
                        errorMessage = "Couldn't load this conversation. Try again.")
                }
            }
        }
    }

    fun updateDraft(value: String) {
        val conversationKey = currentConversationKey ?: return
        draftsByConversation[conversationKey] = value
        mutableUiState.update { it.copy(draft = value) }
    }

    fun onSmsRoleUnavailable() {
        mutableUiState.update {
            it.copy(
                messages = emptyList(),
                isLoading = false,
                hasLoaded = true,
                errorMessage = "PureSMS must hold the default SMS role to read this conversation."
            )
        }
    }

    fun sendMessage(address: String, body: String, subscriptionId: Int?): Boolean {
        if (mutableUiState.value.isSubmitting || address.isBlank() || body.isBlank()) return false
        val conversationKey = currentConversationKey ?: normalizeConversationAddress(address)
        val addressesAtSend = currentAddresses.toList()
        mutableUiState.update { it.copy(isSubmitting = true, sendError = null) }
        viewModelScope.launch {
            try {
                val submission = withContext(Dispatchers.IO) {
                    repository.submitTextMessage(address, body, subscriptionId)
                }
                val pending = PendingOutgoingMessage(
                    id = submission.requestId,
                    body = body,
                    createdAt = System.currentTimeMillis(),
                    state = latestSendUpdates[submission.requestId] ?: SmsSendState.SUBMITTING,
                    providerMessageId = submission.providerMessageId,
                    conversationKey = conversationKey
                )
                pendingByConversation.getOrPut(conversationKey) { mutableListOf() }.add(pending)
                draftsByConversation[conversationKey] = ""
                mutableUiState.update {
                    if (currentConversationKey == conversationKey) {
                        it.copy(isSubmitting = false, draft = "", sendError = null,
                            pendingOutgoing = pendingByConversation[conversationKey].orEmpty())
                    } else it.copy(isSubmitting = false)
                }
                if (currentConversationKey == conversationKey && addressesAtSend.isNotEmpty()) {
                    loadConversation(addressesAtSend)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: IllegalArgumentException) {
                mutableUiState.update {
                    if (currentConversationKey == conversationKey) {
                        it.copy(isSubmitting = false,
                            sendError = "The selected SIM is unavailable. Choose another SIM or Android default.")
                    } else it.copy(isSubmitting = false)
                }
            } catch (_: Exception) {
                mutableUiState.update {
                    if (currentConversationKey == conversationKey) {
                        it.copy(isSubmitting = false,
                            sendError = "Android couldn't accept this SMS request.")
                    } else it.copy(isSubmitting = false)
                }
            }
        }
        return true
    }

    class Factory(private val repository: SmsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (!modelClass.isAssignableFrom(ConversationViewModel::class.java)) {
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
            return ConversationViewModel(repository) as T
        }
    }
}

private fun SmsRecord.statusReflects(state: SmsSendState): Boolean = when (state) {
    SmsSendState.SUBMITTING -> false
    SmsSendState.SENT -> deliveryState in setOf(
        SmsDeliveryState.SENT,
        SmsDeliveryState.DELIVERED,
        SmsDeliveryState.DELIVERY_FAILED
    )
    SmsSendState.DELIVERED ->
        deliveryState == SmsDeliveryState.DELIVERED
    SmsSendState.DELIVERY_FAILED ->
        deliveryState == SmsDeliveryState.DELIVERY_FAILED
    SmsSendState.FAILED ->
        deliveryState == SmsDeliveryState.FAILED
}
