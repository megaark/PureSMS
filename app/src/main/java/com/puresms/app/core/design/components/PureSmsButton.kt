package com.puresms.app.core.design.components

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.puresms.app.core.design.theme.pureSmsSpacing

enum class PureSmsButtonStyle { PRIMARY, SECONDARY }

@Composable
fun PureSmsButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: PureSmsButtonStyle = PureSmsButtonStyle.PRIMARY
) {
    val content: @Composable () -> Unit = {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    when (style) {
        PureSmsButtonStyle.PRIMARY -> Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = MaterialTheme.shapes.large,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = MaterialTheme.pureSmsSpacing.regular,
                vertical = MaterialTheme.pureSmsSpacing.small
            ),
            content = { content() }
        )
        PureSmsButtonStyle.SECONDARY -> OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = MaterialTheme.shapes.large,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = MaterialTheme.pureSmsSpacing.regular,
                vertical = MaterialTheme.pureSmsSpacing.small
            ),
            content = { content() }
        )
    }
}
