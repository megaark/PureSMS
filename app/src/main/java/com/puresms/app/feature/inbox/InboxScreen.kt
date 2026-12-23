package com.puresms.app.feature.inbox

import android.Manifest
import android.content.pm.PackageManager
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.puresms.app.core.design.components.PureSmsButton
import com.puresms.app.core.design.components.PureSmsButtonStyle
import com.puresms.app.core.design.components.PureSmsConversationItem
import com.puresms.app.core.design.components.PureSmsEmptyState
import com.puresms.app.core.design.components.PureSmsLoadingIndicator
import com.puresms.app.core.design.components.PureSmsTextField
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.data.sms.model.Conversation
import com.puresms.app.data.sms.model.normalizeConversationAddress

@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    onConversationClick: (Conversation) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()
    var search by rememberSaveable { mutableStateOf("") }
    var contactsPermissionMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val readSmsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val hasContactsPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
            viewModel.loadInbox(resolveContacts = hasContactsPermission)
        } else viewModel.onReadPermissionDenied()
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            contactsPermissionMessage = null
            viewModel.loadInbox(resolveContacts = true)
        } else {
            contactsPermissionMessage = "Contact names aren't available; showing phone numbers."
        }
    }

    fun refreshInbox() {
        val hasReadPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        val hasContactsPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasReadPermission) viewModel.loadInbox(resolveContacts = hasContactsPermission)
        else readSmsPermissionLauncher.launch(Manifest.permission.READ_SMS)
    }

    LaunchedEffect(Unit) { refreshInbox() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshInbox()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val filtered = state.conversations.filter { conversation ->
        search.isBlank() || conversation.displayName.contains(search, ignoreCase = true) ||
            conversation.address.contains(search, ignoreCase = true) ||
            conversation.latestMessage.body.contains(search, ignoreCase = true)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = MaterialTheme.pureSmsSpacing.screenHorizontal)
    ) {
        PureSmsTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Search messages",
            singleLine = true,
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                top = MaterialTheme.pureSmsSpacing.large,
                bottom = MaterialTheme.pureSmsSpacing.small
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CONVERSATIONS", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (!state.contactsResolved) {
                TextButton(onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) viewModel.loadInbox(resolveContacts = true)
                    else contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }) {
                    androidx.compose.material3.Icon(
                        Icons.Default.Contacts,
                        contentDescription = null,
                        modifier = Modifier.size(MaterialTheme.pureSmsSpacing.iconSmall)
                            .padding(end = MaterialTheme.pureSmsSpacing.xSmall)
                    )
                    Text("Show names")
                }
            }
        }
        contactsPermissionMessage?.let {
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = MaterialTheme.pureSmsSpacing.small))
        }

        when {
            state.isLoading && !state.hasLoaded -> PureSmsLoadingIndicator()
            state.errorMessage != null -> PureSmsEmptyState(
                icon = Icons.Default.Sms,
                title = "Your inbox is private to you",
                message = state.errorMessage.orEmpty(),
                action = {
                    PureSmsButton("Allow SMS access", ::refreshInbox,
                        style = PureSmsButtonStyle.SECONDARY,
                        modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.regular))
                }
            )
            state.conversations.isEmpty() -> PureSmsEmptyState(
                icon = Icons.Default.Sms,
                title = "Your inbox is empty",
                message = "Conversations from your Android SMS provider will appear here."
            )
            filtered.isEmpty() -> PureSmsEmptyState(
                icon = Icons.Default.Sms,
                title = "No matching conversations",
                message = "Try another name, number or phrase."
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.small)
            ) {
                items(filtered, key = { it.normalizedAddress }) { conversation ->
                    PureSmsConversationItem(
                        title = conversation.displayName,
                        preview = conversation.latestMessage.body,
                        timestamp = DateUtils.getRelativeTimeSpanString(
                            conversation.latestMessage.date
                        ).toString(),
                        unread = conversation.unreadCount > 0,
                        avatarLabel = conversation.displayName.take(1).uppercase(),
                        onClick = { onConversationClick(conversation) },
                        modifier = Modifier.padding(vertical = MaterialTheme.pureSmsSpacing.xSmall)
                    )
                }
            }
        }
    }
}
