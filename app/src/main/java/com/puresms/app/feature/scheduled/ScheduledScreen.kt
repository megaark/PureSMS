package com.puresms.app.feature.scheduled

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.Composable
import com.puresms.app.core.design.components.PureSmsEmptyState

@Composable
fun ScheduledScreen() {
    PureSmsEmptyState(
        icon = Icons.Default.Schedule,
        title = "Scheduled messaging isn't implemented",
        message = "PureSMS does not queue or schedule messages yet."
    )
}
