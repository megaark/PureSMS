package com.puresms.app.feature.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import com.puresms.app.data.sms.model.Conversation
import com.puresms.app.data.sms.repository.SmsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InboxUiState(
    val conversations: List<Conversation> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    val contactsResolved: Boolean = false
)

class InboxViewModel(
    private val repository: SmsRepository
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(InboxUiState())
    val uiState = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeSmsChanges().collect {
                val current = mutableUiState.value
                if (current.hasLoaded && !current.isLoading) {
                    loadInbox(resolveContacts = current.contactsResolved)
                }
            }
        }
    }

    fun loadInbox(resolveContacts: Boolean = false) {
        if (mutableUiState.value.isLoading) return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val conversations = withContext(Dispatchers.IO) {
                    repository.loadConversations(resolveContacts)
                }
                mutableUiState.value = InboxUiState(
                    conversations = conversations,
                    hasLoaded = true,
                    contactsResolved = resolveContacts
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: SecurityException) {
                mutableUiState.update {
                    it.copy(
                        isLoading = false,
                        hasLoaded = true,
                        errorMessage = "SMS access is needed to read your inbox."
                    )
                }
            } catch (_: Exception) {
                mutableUiState.update {
                    it.copy(
                        isLoading = false,
                        hasLoaded = true,
                        errorMessage = "Couldn't load your inbox. Try again."
                    )
                }
            }
        }
    }

    fun onReadPermissionDenied() {
        mutableUiState.update {
            it.copy(
                isLoading = false,
                hasLoaded = true,
                errorMessage = "Allow SMS access to display messages from your inbox."
            )
        }
    }

    fun onSmsRoleUnavailable() {
        mutableUiState.value = InboxUiState(
            hasLoaded = true,
            errorMessage = "Set PureSMS as the default SMS app before requesting restricted SMS access."
        )
    }

    class Factory(private val repository: SmsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (!modelClass.isAssignableFrom(InboxViewModel::class.java)) {
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
            return InboxViewModel(repository) as T
        }
    }
}
