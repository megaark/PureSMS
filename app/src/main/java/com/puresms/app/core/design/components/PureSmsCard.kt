package com.puresms.app.core.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.puresms.app.core.design.theme.LocalPureSmsShapes
import com.puresms.app.core.design.theme.pureSmsSpacing

@Composable
fun PureSmsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = modifier.then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
    Card(
        modifier = cardModifier,
        shape = LocalPureSmsShapes.current.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(MaterialTheme.pureSmsSpacing.regular), content = content)
    }
}
