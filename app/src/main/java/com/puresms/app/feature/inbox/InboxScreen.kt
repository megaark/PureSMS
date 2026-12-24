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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.puresms.app.core.design.components.PureSmsButton
import com.puresms.app.core.design.components.PureSmsButtonStyle
import com.puresms.app.core.design.components.PureSmsCard
import com.puresms.app.core.design.components.PureSmsEmptyState
import com.puresms.app.core.design.components.PureSmsLoadingIndicator
import com.puresms.app.core.design.components.PureSmsTextField
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.core.permissions.DefaultSmsRoleCard
import com.puresms.app.core.permissions.MmsUnsupportedNoticeStore
import com.puresms.app.core.permissions.isDefaultSmsApp
import com.puresms.app.data.sms.model.Conversation
import com.puresms.app.data.sms.model.normalizeConversationAddress
import com.puresms.app.data.smartinbox.model.SmartCategory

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
    var roleHeld by remember(context) { mutableStateOf(isDefaultSmsApp(context)) }
    var hasAskedReadPermission by rememberSaveable { mutableStateOf(false) }
    var readPermissionRequestInFlight by remember { mutableStateOf(false) }
    var unsupportedMmsCount by remember(context) {
        mutableStateOf(MmsUnsupportedNoticeStore.pendingCount(context))
    }

    val readSmsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        readPermissionRequestInFlight = false
        hasAskedReadPermission = true
        if (granted && isDefaultSmsApp(context)) {
            roleHeld = true
            viewModel.loadInbox(resolveContacts = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED)
        } else if (!isDefaultSmsApp(context)) {
            roleHeld = false
            viewModel.onSmsRoleUnavailable()
        } else viewModel.onReadPermissionDenied()
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            contactsPermissionMessage = null
            viewModel.loadInbox(resolveContacts = true)
        } else contactsPermissionMessage = "Contact names aren't available; showing sender addresses."
    }

    fun requestReadPermission() {
        if (!isDefaultSmsApp(context)) {
            roleHeld = false
            viewModel.onSmsRoleUnavailable()
            return
        }
        hasAskedReadPermission = true
        readPermissionRequestInFlight = true
        readSmsPermissionLauncher.launch(Manifest.permission.READ_SMS)
    }

    fun refreshInbox() {
        roleHeld = isDefaultSmsApp(context)
        unsupportedMmsCount = MmsUnsupportedNoticeStore.pendingCount(context)
        if (!roleHeld) {
            viewModel.onSmsRoleUnavailable()
            return
        }
        val hasReadPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        val hasContactsPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasReadPermission) viewModel.loadInbox(resolveContacts = hasContactsPermission)
        else if (!hasAskedReadPermission) requestReadPermission()
        else if (!readPermissionRequestInFlight) viewModel.onReadPermissionDenied()
    }

    LaunchedEffect(Unit) { refreshInbox() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshInbox()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val visibleCategories = state.preferences.categoryOrder
        .filter { it in state.preferences.visibleCategories }
    val filteredMessages = state.classifiedMessages.filter { item ->
        val matchesCategory = state.selectedCategory == null || item.decision.category == state.selectedCategory
        val matchesSearch = search.isBlank() || item.displayName.contains(search, ignoreCase = true) ||
            item.message.address.contains(search, ignoreCase = true) ||
            item.message.body.contains(search, ignoreCase = true)
        matchesCategory && matchesSearch
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = MaterialTheme.pureSmsSpacing.screenHorizontal)
    ) {
        if (!roleHeld) {
            DefaultSmsRoleCard(onRoleChanged = { held ->
                roleHeld = held
                if (held) refreshInbox() else viewModel.onSmsRoleUnavailable()
            })
        }
        if (unsupportedMmsCount > 0) {
            PureSmsCard {
                Text("Incoming MMS was not handled", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error)
                Text(
                    "$unsupportedMmsCount MMS delivery notice(s). PureSMS did not download, save, or add this content to your inbox. Another app is not guaranteed to have received it.",
                    modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.xSmall),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = {
                    MmsUnsupportedNoticeStore.acknowledge(context)
                    unsupportedMmsCount = 0
                }) { Text("Dismiss notice") }
            }
        }
        state.canUndoClassification.let { canUndo ->
            if (canUndo) {
                PureSmsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(state.feedbackMessage ?: "Category updated",
                            style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = viewModel::undoClassification) { Text("Undo") }
                    }
                }
            }
        }
        state.feedbackMessage?.takeUnless { state.canUndoClassification }?.let { message ->
            PureSmsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(message, modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = viewModel::clearFeedback) { Text("Dismiss") }
                }
            }
        }

        PureSmsTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Search messages",
            singleLine = true,
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small)
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.pureSmsSpacing.small),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.xSmall)
        ) {
            item {
                FilterChip(
                    selected = state.selectedCategory == null,
                    onClick = { viewModel.selectCategory(null) },
                    label = { Text("All (${state.classifiedMessages.size})") }
                )
            }
            items(visibleCategories) { category ->
                FilterChip(
                    selected = state.selectedCategory == category,
                    onClick = { viewModel.selectCategory(category) },
                    label = { Text("${category.label} (${state.categoryCounts[category] ?: 0})") }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = MaterialTheme.pureSmsSpacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SMART INBOX", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (roleHeld && !state.contactsResolved) {
                TextButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                        PackageManager.PERMISSION_GRANTED
                    ) viewModel.loadInbox(resolveContacts = true)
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
                action = if (roleHeld) {
                    {
                        PureSmsButton("Allow SMS access", ::requestReadPermission,
                            style = PureSmsButtonStyle.SECONDARY,
                            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.regular))
                    }
                } else null
            )
            state.isLoading -> PureSmsLoadingIndicator()
            filteredMessages.isEmpty() -> PureSmsEmptyState(
                icon = Icons.Default.Sms,
                title = if (search.isBlank()) "No messages in this category" else "No matching messages",
                message = if (search.isBlank()) {
                    "Messages are read from Android's SMS provider. Change category visibility in Settings."
                } else "Try another sender or phrase."
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.small)
            ) {
                items(filteredMessages, key = { "sms-${it.message.id}" }) { item ->
                    SmartInboxMessageCard(
                        item = item,
                        canBlockSender = viewModel.canBlockSenders(),
                        onCorrect = { category, scope ->
                            viewModel.correctMessage(item.message, category, scope)
                        },
                        onOpenConversation = {
                            val key = normalizeConversationAddress(item.message.address)
                            state.conversations.firstOrNull { it.normalizedAddress == key }
                                ?.let(onConversationClick)
                        },
                        onBlockSender = { viewModel.blockSender(item.message.address) },
                        modifier = Modifier.padding(vertical = MaterialTheme.pureSmsSpacing.xSmall)
                    )
                }
            }
        }
    }
}
