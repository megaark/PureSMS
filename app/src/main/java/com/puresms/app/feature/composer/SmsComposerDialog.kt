package com.puresms.app.feature.composer

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.puresms.app.core.design.components.PureSmsDialog
import com.puresms.app.core.design.components.PureSmsSubscriptionSelector
import com.puresms.app.core.design.components.PureSmsTextField
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.data.sms.model.normalizeConversationAddress
import com.puresms.app.core.permissions.isDefaultSmsApp

@Composable
fun SmsComposerDialog(
    initialAddress: String = "",
    initialBody: String = "",
    onDismiss: () -> Unit,
    onSubmit: (address: String, body: String, subscriptionId: Int?) -> Unit
) {
    val context = LocalContext.current
    var address by rememberSaveable(initialAddress, initialBody) { mutableStateOf(initialAddress) }
    var body by rememberSaveable(initialAddress, initialBody) { mutableStateOf(initialBody) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var pendingSubmission by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedSubscriptionId by remember(address) { mutableStateOf<Int?>(null) }
    var simChoiceReady by remember(address) { mutableStateOf(false) }

    val sendPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingSubmission
        pendingSubmission = null
        if (granted && pending != null) {
            onSubmit(pending.first, pending.second, selectedSubscriptionId)
            onDismiss()
        } else if (!granted) {
            permissionMessage = "SMS permission wasn't granted. No message was submitted."
        }
    }

    PureSmsDialog(
        onDismiss = onDismiss,
        title = "New message",
        confirmLabel = "Submit",
        confirmEnabled = address.isNotBlank() && body.isNotBlank() && simChoiceReady,
        onConfirm = {
            if (!isDefaultSmsApp(context)) {
                permissionMessage = "The default SMS role is required before requesting SMS sending access. Review the role warning in Settings."
                return@PureSmsDialog
            }
            val submission = address.trim() to body
            val permissionGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED

            if (permissionGranted) {
                onSubmit(submission.first, submission.second, selectedSubscriptionId)
                onDismiss()
            } else {
                pendingSubmission = submission
                sendPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
        },
        content = {
            Column {
                PureSmsTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = "Phone number",
                    singleLine = true
                )
                if (address.isNotBlank()) {
                    PureSmsSubscriptionSelector(
                        conversationKey = normalizeConversationAddress(address.trim()),
                        preferredSubscriptionId = null,
                        onSubscriptionChanged = {
                            selectedSubscriptionId = it
                            simChoiceReady = true
                        },
                        modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small)
                    )
                }
                PureSmsTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = "Message",
                    modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                    minLines = 3
                )
                Text(
                    "Android send and delivery reports appear when available.",
                    modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.medium),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                permissionMessage?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    )
}
