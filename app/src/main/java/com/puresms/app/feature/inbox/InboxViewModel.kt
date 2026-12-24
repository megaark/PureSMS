package com.puresms.app.feature.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.puresms.app.data.sms.model.Conversation
import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.sms.repository.SmsRepository
import com.puresms.app.data.sms.source.AndroidBlockedSenderDataSource
import com.puresms.app.data.smartinbox.classification.LocalSmsClassifier
import com.puresms.app.data.smartinbox.classification.resolveClassification
import com.puresms.app.data.smartinbox.model.ClassificationMetadata
import com.puresms.app.data.smartinbox.model.ClassificationUndo
import com.puresms.app.data.smartinbox.model.ClassifiedSms
import com.puresms.app.data.smartinbox.model.countSmartInboxCategories
import com.puresms.app.data.smartinbox.model.CorrectionScope
import com.puresms.app.data.smartinbox.model.SmartCategory
import com.puresms.app.data.smartinbox.model.SmartInboxPreferences
import com.puresms.app.data.smartinbox.source.SmartInboxMetadataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InboxUiState(
    val conversations: List<Conversation> = emptyList(),
    val classifiedMessages: List<ClassifiedSms> = emptyList(),
    val categoryCounts: Map<SmartCategory, Int> = SmartCategory.entries.associateWith { 0 },
    val preferences: SmartInboxPreferences = SmartInboxPreferences(),
    val senderRules: List<com.puresms.app.data.smartinbox.model.SenderCategoryRule> = emptyList(),
    val metadataReady: Boolean = false,
    val selectedCategory: SmartCategory? = null,
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    val contactsResolved: Boolean = false,
    val canUndoClassification: Boolean = false,
    val feedbackMessage: String? = null
)

class InboxViewModel(
    private val repository: SmsRepository,
    private val metadataStore: SmartInboxMetadataStore,
    private val blocker: AndroidBlockedSenderDataSource,
    private val classifier: LocalSmsClassifier = LocalSmsClassifier()
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(InboxUiState())
    val uiState = mutableUiState.asStateFlow()

    private var currentRecords: List<SmsRecord> = emptyList()
    private var currentConversations: List<Conversation> = emptyList()
    private var currentContactNames: Map<String, String> = emptyMap()
    private var currentMetadata = ClassificationMetadata()
    private var undo: ClassificationUndo? = null
    private var classificationJob: Job? = null
    private var providerRefreshPending = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { metadataStore.refresh() }
                .onFailure {
                    withContext(Dispatchers.Main) {
                        mutableUiState.update { state ->
                            state.copy(feedbackMessage = "Local classification settings could not be loaded")
                        }
                    }
                }
        }
        viewModelScope.launch {
            metadataStore.isReady.collect { ready ->
                mutableUiState.update { it.copy(metadataReady = ready) }
            }
        }
        viewModelScope.launch {
            metadataStore.metadata.collect { metadata ->
                currentMetadata = metadata
                publishClassifications()
            }
        }
        viewModelScope.launch {
            repository.observeSmsChanges().collect {
                val current = mutableUiState.value
                if (current.hasLoaded) {
                    if (current.isLoading) providerRefreshPending = true
                    else loadInbox(resolveContacts = current.contactsResolved)
                }
            }
        }
    }

    fun loadInbox(resolveContacts: Boolean = false) {
        if (mutableUiState.value.isLoading) {
            providerRefreshPending = true
            return
        }
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val data = withContext(Dispatchers.IO) {
                    repository.loadSmartInboxData(resolveContacts)
                }
                if (!repository.canReadSmsNow()) throw SecurityException("SMS access was revoked")
                currentRecords = data.messages
                currentConversations = data.conversations
                currentContactNames = data.contactNamesByNormalizedAddress
                withContext(Dispatchers.IO) {
                    metadataStore.pruneMessageOverrides(data.messages.mapTo(mutableSetOf()) { it.id })
                }
                val classified = withContext(Dispatchers.Default) {
                    classifyRecords(data.messages, currentMetadata, data.contactNamesByNormalizedAddress)
                }
                if (!repository.canReadSmsNow()) throw SecurityException("SMS access was revoked")
                mutableUiState.update {
                    it.copy(
                        conversations = data.conversations,
                        classifiedMessages = classified,
                        categoryCounts = countSmartInboxCategories(classified),
                        preferences = currentMetadata.preferences,
                        senderRules = currentMetadata.senderRules.values.sortedBy { rule -> rule.senderKey },
                        isLoading = false,
                        hasLoaded = true,
                        errorMessage = null,
                        contactsResolved = resolveContacts
                    )
                }
                reloadIfProviderChanged(resolveContacts)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: SecurityException) {
                clearLoadedSmsData()
                mutableUiState.update {
                    it.copy(
                        conversations = emptyList(),
                        classifiedMessages = emptyList(),
                        categoryCounts = emptyCounts(),
                        isLoading = false,
                        hasLoaded = true,
                        errorMessage = "SMS access is needed to read your inbox."
                    )
                }
                reloadIfProviderChanged(resolveContacts)
            } catch (_: Exception) {
                clearLoadedSmsData()
                mutableUiState.update {
                    it.copy(isLoading = false, hasLoaded = true,
                        errorMessage = "Couldn't load your inbox. Try again.")
                }
                reloadIfProviderChanged(resolveContacts)
            }
        }
    }

    fun selectCategory(category: SmartCategory?) {
        mutableUiState.update { it.copy(selectedCategory = category) }
    }

    fun correctMessage(message: SmsRecord, category: SmartCategory, scope: CorrectionScope) {
        viewModelScope.launch {
            try {
                undo = withContext(Dispatchers.IO) {
                    metadataStore.correctMessage(
                        message.id, message.address, category, scope, System.currentTimeMillis()
                    )
                }
                mutableUiState.update { it.copy(canUndoClassification = true, feedbackMessage = "Category updated") }
            } catch (_: Exception) {
                mutableUiState.update { it.copy(feedbackMessage = "Category could not be saved") }
            }
        }
    }

    fun undoClassification() {
        val token = undo ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { metadataStore.undoCorrection(token) }
                undo = null
                mutableUiState.update { it.copy(canUndoClassification = false, feedbackMessage = "Classification change undone") }
            } catch (_: Exception) {
                mutableUiState.update { it.copy(feedbackMessage = "Undo could not be saved") }
            }
        }
    }

    fun clearFeedback() {
        mutableUiState.update { it.copy(feedbackMessage = null) }
    }

    fun updatePreferences(preferences: SmartInboxPreferences) {
        if (!mutableUiState.value.metadataReady) return
        val normalized = preferences.normalized()
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { metadataStore.updatePreferences(normalized) }
            } catch (_: Exception) {
                mutableUiState.update {
                    it.copy(
                        preferences = metadataStore.metadata.value.preferences,
                        feedbackMessage = "Inbox settings could not be saved"
                    )
                }
            }
        }
    }

    fun updateSenderRule(
        senderAddress: String,
        category: SmartCategory,
        includeExisting: Boolean? = null
    ) {
        if (!mutableUiState.value.metadataReady) return
        undo = null
        mutableUiState.update { it.copy(canUndoClassification = false) }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    metadataStore.updateRule(
                        senderAddress, category, System.currentTimeMillis(), includeExisting
                    )
                }
            }.onFailure { mutableUiState.update { it.copy(feedbackMessage = "Sender rule could not be saved") } }
        }
    }

    fun removeSenderRule(senderAddress: String) {
        if (!mutableUiState.value.metadataReady) return
        undo = null
        mutableUiState.update { it.copy(canUndoClassification = false) }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { metadataStore.removeRule(senderAddress) } }
                .onFailure { mutableUiState.update { it.copy(feedbackMessage = "Sender rule could not be removed") } }
        }
    }

    fun canBlockSenders(): Boolean = blocker.canCurrentUserBlockNumbers()

    fun blockSender(senderAddress: String) {
        viewModelScope.launch {
            val blocked = withContext(Dispatchers.IO) { blocker.block(senderAddress) }
            mutableUiState.update {
                it.copy(feedbackMessage = if (blocked) {
                    "Sender added to Android's blocked numbers list. Blocking cannot guarantee every future message is prevented."
                } else "Android could not add this sender to the blocked numbers list."
                )
            }
        }
    }

    fun onReadPermissionDenied() {
        clearLoadedSmsData()
        mutableUiState.update {
            it.copy(
                conversations = emptyList(),
                classifiedMessages = emptyList(),
                categoryCounts = emptyCounts(),
                isLoading = false,
                hasLoaded = true,
                errorMessage = "Allow SMS access to display messages from your inbox.")
        }
    }

    fun onSmsRoleUnavailable() {
        clearLoadedSmsData()
        mutableUiState.value = InboxUiState(
            hasLoaded = true,
            errorMessage = "Set PureSMS as the default SMS app before requesting restricted SMS access."
        )
    }

    private fun publishClassifications() {
        if (currentRecords.isEmpty() && mutableUiState.value.classifiedMessages.isEmpty()) {
            mutableUiState.update {
                it.copy(
                    preferences = currentMetadata.preferences,
                    selectedCategory = it.selectedCategory?.takeIf {
                        it in currentMetadata.preferences.visibleCategories
                    },
                    senderRules = currentMetadata.senderRules.values.sortedBy { rule -> rule.senderKey })
            }
            return
        }
        classificationJob?.cancel()
        classificationJob = viewModelScope.launch {
            val classified = withContext(Dispatchers.Default) {
                classifyRecords(currentRecords, currentMetadata, currentContactNames)
            }
            mutableUiState.update {
                it.copy(
                    conversations = currentConversations,
                    classifiedMessages = classified,
                    categoryCounts = countSmartInboxCategories(classified),
                    preferences = currentMetadata.preferences,
                    selectedCategory = it.selectedCategory?.takeIf {
                        it in currentMetadata.preferences.visibleCategories
                    },
                    senderRules = currentMetadata.senderRules.values.sortedBy { rule -> rule.senderKey }
                )
            }
        }
    }

    private fun clearLoadedSmsData() {
        classificationJob?.cancel()
        currentRecords = emptyList()
        currentConversations = emptyList()
        currentContactNames = emptyMap()
    }

    private fun reloadIfProviderChanged(resolveContacts: Boolean) {
        if (providerRefreshPending) {
            providerRefreshPending = false
            loadInbox(resolveContacts)
        }
    }

    private fun classifyRecords(
        messages: List<SmsRecord>,
        metadata: ClassificationMetadata,
        contactNames: Map<String, String>
    ): List<ClassifiedSms> = messages.map { message ->
        val senderKey = com.puresms.app.data.sms.model.normalizeConversationAddress(message.address)
        ClassifiedSms(
            message = message,
            displayName = contactNames[senderKey] ?: message.address,
            decision = resolveClassification(message, metadata, classifier)
        )
    }

    private fun emptyCounts() = SmartCategory.entries.associateWith { 0 }

    class Factory(
        private val repository: SmsRepository,
        private val metadataStore: SmartInboxMetadataStore,
        private val blocker: AndroidBlockedSenderDataSource
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (!modelClass.isAssignableFrom(InboxViewModel::class.java)) {
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
            return InboxViewModel(repository, metadataStore, blocker) as T
        }
    }
}
