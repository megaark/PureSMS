package com.puresms.app.core.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import com.puresms.app.core.design.theme.LocalPureSmsShapes
import com.puresms.app.core.design.theme.pureSmsColors
import com.puresms.app.core.design.theme.pureSmsSpacing

@Composable
fun PureSmsConversationItem(
    title: String,
    preview: String,
    timestamp: String,
    unread: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarLabel: String = title.take(1).uppercase()
) {
    val tokens = MaterialTheme.pureSmsColors
    Surface(
        onClick = onClick,
        shape = LocalPureSmsShapes.current.conversationItem,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = MaterialTheme.pureSmsSpacing.regular,
                vertical = MaterialTheme.pureSmsSpacing.medium
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(MaterialTheme.pureSmsSpacing.avatar)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(avatarLabel, color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(MaterialTheme.pureSmsSpacing.medium))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(title, style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(preview, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(MaterialTheme.pureSmsSpacing.small))
            Column(horizontalAlignment = Alignment.End) {
                Text(timestamp, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (unread) {
                    Spacer(Modifier.size(MaterialTheme.pureSmsSpacing.xSmall))
                    Box(Modifier.size(MaterialTheme.pureSmsSpacing.small)
                        .background(tokens.unreadIndicator, CircleShape))
                }
            }
        }
    }
}
