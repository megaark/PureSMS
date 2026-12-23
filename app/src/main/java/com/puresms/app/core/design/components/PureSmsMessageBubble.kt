package com.puresms.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.puresms.app.core.design.theme.LocalPureSmsShapes
import com.puresms.app.core.design.theme.pureSmsColors
import com.puresms.app.core.design.theme.pureSmsSpacing
import com.puresms.app.core.design.theme.pureSmsTypography

@Composable
fun PureSmsMessageBubble(
    message: String,
    timestamp: String,
    outgoing: Boolean,
    statusLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pureSmsColors
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val bubbleMaxWidth = maxWidth * 0.84f
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start
        ) {
            Surface(
                modifier = Modifier.widthIn(max = bubbleMaxWidth),
                shape = LocalPureSmsShapes.current.messageBubble,
                color = if (outgoing) colors.outgoingMessageBubble else colors.incomingMessageBubble,
                contentColor = if (outgoing) colors.onOutgoingMessage else colors.onIncomingMessage
            ) {
                Column(Modifier.padding(
                    horizontal = MaterialTheme.pureSmsSpacing.regular,
                    vertical = MaterialTheme.pureSmsSpacing.medium
                )) {
                    Text(message, style = MaterialTheme.pureSmsTypography.message)
                    Row(
                        modifier = Modifier.align(Alignment.End)
                            .padding(top = MaterialTheme.pureSmsSpacing.xSmall),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(timestamp, style = MaterialTheme.pureSmsTypography.timestamp,
                            textAlign = TextAlign.End)
                        statusLabel?.let {
                            Text(" · $it", style = MaterialTheme.pureSmsTypography.timestamp)
                        }
                    }
                }
            }
        }
    }
}
