package com.puresms.app.core.design.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.data.sim.SimSubscription
import com.puresms.app.data.sim.SubscriptionSelectionStore
import com.puresms.app.data.sim.resolveSubscriptionSelection

@Composable
fun PureSmsSubscriptionSelector(
    conversationKey: String,
    preferredSubscriptionId: Int?,
    onSubscriptionChanged: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val store = remember(context) { SubscriptionSelectionStore(context) }
    var permissionGranted by remember { mutableStateOf(store.hasPhoneStatePermission()) }
    var subscriptions by remember { mutableStateOf(emptyList<SimSubscription>()) }
    var selectedId by remember(conversationKey) {
        mutableStateOf(if (store.hasSavedChoice(conversationKey)) {
            store.savedSubscriptionId(conversationKey)
        } else preferredSubscriptionId)
    }
    var expanded by remember { mutableStateOf(false) }
    var refreshToken by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshToken++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> permissionGranted = granted }

    LaunchedEffect(conversationKey, preferredSubscriptionId, permissionGranted, refreshToken) {
        permissionGranted = store.hasPhoneStatePermission()
        if (permissionGranted) {
            subscriptions = store.activeSubscriptions()
            val savedChoiceExists = store.hasSavedChoice(conversationKey)
            val savedChoice = store.savedSubscriptionId(conversationKey)
            selectedId = if (savedChoiceExists && savedChoice == null) null else {
                resolveSubscriptionSelection(
                    subscriptions,
                    conversationSubscriptionId = preferredSubscriptionId,
                    savedSubscriptionId = savedChoice
                )
            }
            if (savedChoiceExists && savedChoice != null && selectedId != savedChoice) {
                store.saveSubscriptionId(conversationKey, selectedId)
            }
        } else {
            subscriptions = emptyList()
            selectedId = if (store.hasSavedChoice(conversationKey)) {
                store.savedSubscriptionId(conversationKey)
            } else preferredSubscriptionId
        }
        onSubscriptionChanged(selectedId)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.xSmall)) {
        Text("SIM for this conversation", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            !permissionGranted -> {
                Text("Allow phone-state access to view SIM names. Otherwise Android will use its default SIM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {
                    permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                }) { Text("Choose SIM") }
            }
            subscriptions.isEmpty() -> Text("No active SIM found; Android's default will be used.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            subscriptions.size == 1 -> Text("Using ${subscriptions.single().label()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val selectedLabel = subscriptions.firstOrNull { it.id == selectedId }?.label()
                    ?: "Android default SIM"
                Row(modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { expanded = true }) { Text(selectedLabel) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Android default SIM") },
                            onClick = {
                                expanded = false
                                selectedId = null
                                store.saveSubscriptionId(conversationKey, null)
                                onSubscriptionChanged(null)
                            }
                        )
                        subscriptions.forEach { subscription ->
                            DropdownMenuItem(
                                text = { Text(subscription.label()) },
                                onClick = {
                                    expanded = false
                                    selectedId = subscription.id
                                    store.saveSubscriptionId(conversationKey, subscription.id)
                                    onSubscriptionChanged(subscription.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
