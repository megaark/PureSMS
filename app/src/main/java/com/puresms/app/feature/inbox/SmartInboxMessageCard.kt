package com.puresms.app.feature.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.puresms.app.core.design.components.PureSmsCard
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.data.smartinbox.model.ClassificationSource
import com.puresms.app.data.smartinbox.model.ClassifiedSms
import com.puresms.app.data.smartinbox.model.CorrectionScope
import com.puresms.app.data.smartinbox.model.SmartCategory

@Composable
fun SmartInboxMessageCard(
    item: ClassifiedSms,
    canBlockSender: Boolean,
    onCorrect: (SmartCategory, CorrectionScope) -> Unit,
    onOpenConversation: () -> Unit,
    onBlockSender: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCorrection by remember(item.message.id) { mutableStateOf(false) }
    var showBlockConfirmation by remember(item.message.id) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    PureSmsCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(
            MaterialTheme.pureSmsSpacing.xSmall
        )) {
            Text(item.displayName, style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface)
            AssistChip(
                onClick = { showCorrection = true },
                label = { Text(item.decision.category.label) }
            )
        }
        Text(
            android.text.format.DateUtils.getRelativeTimeSpanString(item.message.date).toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            item.message.body,
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.xSmall),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            item.decision.detailsLabel(),
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.xSmall),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (item.decision.category == SmartCategory.OTP && item.decision.otpCode != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("One-time code: ${item.decision.otpCode}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(item.decision.otpCode))
                }) { Text("Copy code") }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onOpenConversation) { Text("Open conversation") }
            TextButton(onClick = { showCorrection = true }) { Text("Change category") }
        }
        if (item.decision.category == SmartCategory.SPAM && canBlockSender) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { showBlockConfirmation = true }) { Text("Block sender") }
            }
        }
    }

    if (showCorrection) {
        CategoryCorrectionDialog(
            currentCategory = item.decision.category,
            onDismiss = { showCorrection = false },
            onApply = { category, scope ->
                showCorrection = false
                onCorrect(category, scope)
            }
        )
    }
    if (showBlockConfirmation) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmation = false },
            title = { Text("Block this sender?") },
            text = {
                Text(
                    "This is separate from marking a message as spam. Android will add this sender address to its blocked-number list. Blocking does not verify sender identity and cannot guarantee every future message is prevented."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showBlockConfirmation = false
                    onBlockSender()
                }) { Text("Block sender") }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CategoryCorrectionDialog(
    currentCategory: SmartCategory,
    onDismiss: () -> Unit,
    onApply: (SmartCategory, CorrectionScope) -> Unit
) {
    var selectedCategory by remember(currentCategory) { mutableStateOf(currentCategory) }
    var selectedScope by remember { mutableStateOf(CorrectionScope.THIS_MESSAGE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct message category") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.xSmall)
            ) {
                SmartCategory.entries.forEach { category ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category }
                        )
                        Text(category.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("Apply correction", style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small))
                CorrectionScope.entries.forEach { scope ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedScope == scope,
                            onClick = { selectedScope = scope }
                        )
                        Text(scope.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(
                    "Sender rules match the sender address only; they do not verify who sent a message. Your individual message corrections remain more specific than sender rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(selectedCategory, selectedScope) }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun com.puresms.app.data.smartinbox.model.ClassificationDecision.detailsLabel(): String = when (source) {
    ClassificationSource.LOCAL_RULES ->
        "On-device rule · heuristic score $confidencePercent% · $reason"
    ClassificationSource.SENDER_RULE -> "Your sender rule matched this address"
    ClassificationSource.MESSAGE_CORRECTION -> "You classified this message"
}
