package com.puresms.app.feature.conversation

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import com.puresms.app.core.design.components.PureSmsEmptyState
import com.puresms.app.core.design.components.PureSmsLoadingIndicator
import com.puresms.app.core.design.components.PureSmsMessageBubble
import com.puresms.app.core.design.components.PureSmsTextField
import com.puresms.app.core.design.components.PureSmsSubscriptionSelector
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.core.design.theme.pureSmsColors
import com.puresms.app.data.sms.model.SmsDeliveryState
import com.puresms.app.data.sms.model.SmsRecord
import com.puresms.app.data.sms.model.SmsSendState

@Composable
fun ConversationScreen(
    title: String,
    addresses: List<String>,
    viewModel: ConversationViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()
    val firstAddress = addresses.firstOrNull().orEmpty()
    var selectedSubscriptionId by androidx.compose.runtime.remember(addresses) {
        mutableStateOf<Int?>(null)
    }
    var subscriptionSelectionReady by androidx.compose.runtime.remember(addresses) {
        mutableStateOf(false)
    }

    LaunchedEffect(addresses) { viewModel.loadConversation(addresses) }
    DisposableEffect(lifecycleOwner, addresses) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.loadConversation(addresses)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val rowCount = state.messages.size + state.pendingOutgoing.size
    LaunchedEffect(rowCount) {
        if (rowCount > 0) listState.animateScrollToItem(rowCount - 1)
    }

    when {
        state.isLoading && !state.hasLoaded -> PureSmsLoadingIndicator()
        state.errorMessage != null -> PureSmsEmptyState(
            icon = Icons.Default.Sms,
            title = "Conversation unavailable",
            message = state.errorMessage.orEmpty()
        )
        else -> Column(Modifier.fillMaxSize()
            .background(MaterialTheme.pureSmsColors.conversationBackground)) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .padding(horizontal = MaterialTheme.pureSmsSpacing.screenHorizontal),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.small)
            ) {
                if (state.messages.isEmpty() && state.pendingOutgoing.isEmpty()) {
                    item {
                        PureSmsEmptyState(
                            icon = Icons.Default.Sms,
                            title = "No messages in this conversation",
                            message = "Messages from the Android SMS provider appear here."
                        )
                    }
                }
                items(state.messages, key = { "provider-${it.id}" }) { message ->
                    SmsRecordBubble(message)
                }
                items(state.pendingOutgoing, key = { "pending-${it.id}" }) { message ->
                    PureSmsMessageBubble(
                        message = message.body,
                        timestamp = DateUtils.getRelativeTimeSpanString(message.createdAt).toString(),
                        outgoing = true,
                        statusLabel = message.state.toUiLabel(),
                        modifier = Modifier.padding(vertical = MaterialTheme.pureSmsSpacing.xSmall)
                    )
                }
            }

            state.sendError?.let {
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = MaterialTheme.pureSmsSpacing.regular))
            }
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    PureSmsSubscriptionSelector(
                        conversationKey = firstAddress,
                        preferredSubscriptionId = if (state.isLoading || !state.hasLoaded) null else {
                            state.messages.lastOrNull { it.subscriptionId != null }?.subscriptionId
                        },
                        onSubscriptionChanged = {
                            selectedSubscriptionId = it
                            subscriptionSelectionReady = true
                        },
                        modifier = Modifier.fillMaxWidth().padding(
                            start = MaterialTheme.pureSmsSpacing.screenHorizontal,
                            end = MaterialTheme.pureSmsSpacing.screenHorizontal,
                            top = MaterialTheme.pureSmsSpacing.small
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(
                            horizontal = MaterialTheme.pureSmsSpacing.screenHorizontal,
                            vertical = MaterialTheme.pureSmsSpacing.small
                        ),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PureSmsTextField(
                            value = state.draft,
                            onValueChange = viewModel::updateDraft,
                            placeholder = "Write a message",
                            minLines = 1,
                            maxLines = 5,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(MaterialTheme.pureSmsSpacing.small))
                        IconButton(
                            enabled = state.draft.isNotBlank() && !state.isSubmitting &&
                                subscriptionSelectionReady && !state.isLoading,
                            onClick = {
                                viewModel.sendMessage(firstAddress, state.draft, selectedSubscriptionId)
                            },
                            modifier = Modifier.padding(bottom = MaterialTheme.pureSmsSpacing.xSmall)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send SMS",
                                modifier = Modifier.size(MaterialTheme.pureSmsSpacing.iconMedium),
                                tint = if (state.draft.isNotBlank() && !state.isSubmitting) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun SmsDeliveryState.toUiLabel() = when (this) {
    SmsDeliveryState.RECEIVED -> null
    SmsDeliveryState.QUEUED -> "Queued"
    SmsDeliveryState.SENT -> "Sent · delivery unconfirmed"
    SmsDeliveryState.DELIVERED -> "Delivered"
    SmsDeliveryState.DELIVERY_FAILED -> "Delivery failed"
    SmsDeliveryState.FAILED -> "Failed"
    SmsDeliveryState.UNKNOWN -> "Status unknown"
}

private fun SmsSendState.toUiLabel() = when (this) {
    SmsSendState.SUBMITTING -> "Sending"
    SmsSendState.SENT -> "Sent · delivery unconfirmed"
    SmsSendState.DELIVERED -> "Delivered"
    SmsSendState.DELIVERY_FAILED -> "Delivery failed"
    SmsSendState.FAILED -> "Failed"
}

@Composable
private fun SmsRecordBubble(message: SmsRecord) {
    PureSmsMessageBubble(
        message = message.body,
        timestamp = DateUtils.getRelativeTimeSpanString(message.date).toString(),
        outgoing = message.outgoing,
        statusLabel = message.deliveryState.toUiLabel(),
        modifier = Modifier.padding(vertical = MaterialTheme.pureSmsSpacing.xSmall)
    )
}
