package com.puresms.app.core.permissions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.puresms.app.core.design.components.PureSmsButton
import com.puresms.app.core.design.components.PureSmsCard
import com.puresms.app.core.design.theme.pureSmsSpacing

@Composable
fun DefaultSmsRoleCard(
    modifier: Modifier = Modifier,
    onRoleChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var roleHeld by remember(context) { mutableStateOf(isDefaultSmsApp(context)) }
    var roleAvailable by remember(context) { mutableStateOf(isSmsRoleAvailable(context)) }
    var showRiskConfirmation by remember { mutableStateOf(false) }
    val roleRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        roleHeld = isDefaultSmsApp(context)
        roleAvailable = isSmsRoleAvailable(context)
        onRoleChanged(roleHeld)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                roleHeld = isDefaultSmsApp(context)
                roleAvailable = isSmsRoleAvailable(context)
                onRoleChanged(roleHeld)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PureSmsCard(modifier = modifier) {
        Text("Default SMS app", style = MaterialTheme.typography.titleMedium)
        Text(
            when {
                roleHeld -> "PureSMS currently holds the SMS role. This enables SMS provider access and incoming SMS handling."
                !roleAvailable -> "The SMS role is not available on this device."
                else -> "The SMS role is needed to read the Android SMS inbox, receive SMS deliveries, and write SMS history. Choosing PureSMS is optional."
            },
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Important: PureSMS does not handle MMS. If MMS delivery matters on this device, keep another messaging app as the default. Android does not guarantee that an unsupported MMS will be preserved or forwarded.",
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        if (!roleHeld && roleAvailable) {
            PureSmsButton(
                label = "Review and request SMS role",
                onClick = { showRiskConfirmation = true },
                modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.regular)
            )
        }
    }

    if (showRiskConfirmation) {
        AlertDialog(
            onDismissRequest = { showRiskConfirmation = false },
            title = { Text("MMS is not supported") },
            text = {
                Text(
                    "If PureSMS becomes the default, Android may deliver incoming MMS only to PureSMS. This app cannot download, save, or display that content, and Android does not promise another app will receive it. Continue only if this limitation is acceptable. The SMS role is requested only after you confirm, using Android's system UI."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRiskConfirmation = false
                    defaultSmsRoleRequestIntent(context)?.let(roleRequestLauncher::launch)
                        ?: run {
                            roleHeld = isDefaultSmsApp(context)
                            roleAvailable = isSmsRoleAvailable(context)
                            onRoleChanged(roleHeld)
                        }
                }) { Text("Continue to system role picker") }
            },
            dismissButton = {
                TextButton(onClick = { showRiskConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}
