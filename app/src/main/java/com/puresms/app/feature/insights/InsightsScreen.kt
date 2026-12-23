package com.puresms.app.feature.insights

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.runtime.Composable
import com.puresms.app.core.design.components.PureSmsEmptyState

@Composable
fun InsightsScreen() {
    PureSmsEmptyState(
        icon = Icons.Default.Insights,
        title = "Insights are not available yet",
        message = "PureSMS isn't analyzing or summarizing your messages."
    )
}
