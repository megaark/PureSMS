package com.puresms.app.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.puresms.app.core.design.components.PureSmsCard
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.data.smartinbox.model.SenderCategoryRule
import com.puresms.app.data.smartinbox.model.SmartCategory
import com.puresms.app.feature.inbox.InboxViewModel

@Composable
fun SmartInboxSettingsCard(viewModel: InboxViewModel) {
    val state by viewModel.uiState.collectAsState()
    var editingRule by remember { mutableStateOf<SenderCategoryRule?>(null) }
    var deletingRule by remember { mutableStateOf<SenderCategoryRule?>(null) }
    val preferences = state.preferences

    PureSmsCard {
        Text("Smart Inbox", style = MaterialTheme.typography.titleMedium)
        Text(
            "Classification runs locally on message text using small deterministic rules. This is not machine learning or an AI model; no message text is sent to a classifier service.",
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.pureSmsSpacing.regular),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Automatic banking classification", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Off by default. When enabled, local rules look only for banking-related wording; they do not extract amounts, balances, or build financial profiles. Manual categories remain user-controlled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = preferences.bankingAutoClassificationEnabled,
                enabled = state.metadataReady,
                onCheckedChange = { enabled ->
                    viewModel.updatePreferences(preferences.copy(bankingAutoClassificationEnabled = enabled))
                },
                modifier = Modifier.padding(start = MaterialTheme.pureSmsSpacing.small)
            )
        }

        Text(
            "Visible categories and order (All is always available)",
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.regular),
            style = MaterialTheme.typography.titleSmall
        )
        preferences.categoryOrder.forEachIndexed { index, category ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(
                    checked = category in preferences.visibleCategories,
                    enabled = state.metadataReady,
                    onCheckedChange = { visible ->
                        val next = if (visible) preferences.visibleCategories + category
                        else preferences.visibleCategories - category
                        viewModel.updatePreferences(preferences.copy(visibleCategories = next))
                    }
                )
                Text(category.label, modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium)
                IconButton(
                    enabled = state.metadataReady && index > 0,
                    onClick = {
                        val reordered = preferences.categoryOrder.toMutableList()
                        val previous = reordered[index - 1]
                        reordered[index - 1] = reordered[index]
                        reordered[index] = previous
                        viewModel.updatePreferences(preferences.copy(categoryOrder = reordered))
                    }
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${category.label} up")
                }
                IconButton(
                    enabled = state.metadataReady && index < preferences.categoryOrder.lastIndex,
                    onClick = {
                        val reordered = preferences.categoryOrder.toMutableList()
                        val next = reordered[index + 1]
                        reordered[index + 1] = reordered[index]
                        reordered[index] = next
                        viewModel.updatePreferences(preferences.copy(categoryOrder = reordered))
                    }
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${category.label} down")
                }
            }
        }

        Text(
            "Sender rules",
            modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.regular),
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            "Rules match normalized sender addresses only; they do not verify sender identity. Specific message corrections take precedence over sender rules, and sender rules take precedence over automatic local predictions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!state.metadataReady) {
            Text("Loading local classification settings…", style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (state.senderRules.isEmpty()) {
            Text("No sender rules", style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            state.senderRules.forEach { rule ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.pureSmsSpacing.xSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.senderKey, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${rule.category.label} · ${if (rule.appliesAfterMillis == Long.MIN_VALUE) "existing and future" else "future only"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(enabled = state.metadataReady, onClick = { editingRule = rule }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit rule for ${rule.senderKey}")
                    }
                    IconButton(enabled = state.metadataReady, onClick = { deletingRule = rule }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove rule for ${rule.senderKey}")
                    }
                }
            }
        }
        state.feedbackMessage?.let { message ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.pureSmsSpacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(message, modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
                TextButton(onClick = viewModel::clearFeedback) { Text("Dismiss") }
            }
        }
    }

    editingRule?.let { rule ->
        EditSenderRuleDialog(
            rule = rule,
            onDismiss = { editingRule = null },
            onSave = { category, includeExisting ->
                viewModel.updateSenderRule(rule.senderKey, category, includeExisting)
                editingRule = null
            }
        )
    }
    deletingRule?.let { rule ->
        AlertDialog(
            onDismissRequest = { deletingRule = null },
            title = { Text("Remove sender rule?") },
            text = { Text("Future and existing messages from this sender will use message corrections or local automatic classification again.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeSenderRule(rule.senderKey)
                    deletingRule = null
                }) { Text("Remove rule") }
            },
            dismissButton = { TextButton(onClick = { deletingRule = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EditSenderRuleDialog(
    rule: SenderCategoryRule,
    onDismiss: () -> Unit,
    onSave: (SmartCategory, Boolean) -> Unit
) {
    var selected by remember(rule.senderKey, rule.category) { mutableStateOf(rule.category) }
    var includeExisting by remember(rule.senderKey, rule.appliesAfterMillis) {
        mutableStateOf(rule.appliesAfterMillis == Long.MIN_VALUE)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit sender rule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.pureSmsSpacing.xSmall)
            ) {
                Text(rule.senderKey, style = MaterialTheme.typography.bodySmall)
                SmartCategory.entries.forEach { category ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { selected = category },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == category, onClick = { selected = category })
                        Text(category.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("Apply rule to", style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = MaterialTheme.pureSmsSpacing.small))
                listOf(false to "Future messages only", true to "Existing and future messages")
                    .forEach { (include, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { includeExisting = include },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = includeExisting == include,
                                onClick = { includeExisting = include }
                            )
                            Text(label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                Text(
                    "Sender address matching does not authenticate the sender.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(selected, includeExisting) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
